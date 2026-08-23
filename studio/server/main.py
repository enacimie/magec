from __future__ import annotations

import json
import os
import re
import sys
from pathlib import Path

# Make sibling modules importable regardless of the launch directory.
sys.path.insert(0, str(Path(__file__).resolve().parent))

import yaml


class _NoTimestampLoader(yaml.SafeLoader):
    """SafeLoader without the timestamp implicit resolver.

    PyYAML turns unquoted `2026-01-15` into datetime.date, which then
    round-trips through dumps as a UTC-midnight datetime and fails our
    string-based `format: date` checks. Dates must stay strings, matching
    the frontend (js-yaml JSON_SCHEMA).
    """


_NoTimestampLoader.yaml_implicit_resolvers = {
    prefix: [
        (tag, regexp)
        for tag, regexp in resolvers
        if tag != "tag:yaml.org,2002:timestamp"
    ]
    for prefix, resolvers in yaml.SafeLoader.yaml_implicit_resolvers.items()
}
from fastapi import Depends, FastAPI, Header, HTTPException, Request
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel

from build_jobs import manager

STUDIO_DIR = Path(__file__).resolve().parents[1]
REPO_ROOT = Path(__file__).resolve().parents[2]
DIST_DIR = STUDIO_DIR / "dist"

# ---------------------------------------------------------------- security --
# Shared-token auth is opt-in for local dev; set STUDIO_TOKEN when the server
# is reachable beyond localhost (builds are expensive and logs are readable).
STUDIO_TOKEN = os.environ.get("STUDIO_TOKEN", "").strip()

# Refuse oversized bodies before parsing: each queued job would otherwise pin
# its full YAML in memory until a worker frees up.
MAX_BODY_BYTES = int(os.environ.get("MAGEC_MAX_BODY", str(256 * 1024)))


def require_token(x_studio_token: str | None = Header(default=None)) -> None:
    if STUDIO_TOKEN and x_studio_token != STUDIO_TOKEN:
        raise HTTPException(status_code=401, detail="invalid or missing X-Studio-Token")


# ------------------------------------------------------------ schema check --
def _load_spec_schema() -> dict | None:
    """Canonical DSL schema first (repo), bundled copy as fallback."""
    candidates = [
        REPO_ROOT / "dsl/magec-dsl-schema/src/main/resources/schemas/appspec-v1.json",
        STUDIO_DIR / "src/schema/appspec-v1.json",
        STUDIO_DIR / "public/schema/appspec-v1.json",
    ]
    for candidate in candidates:
        if candidate.exists():
            return json.loads(candidate.read_text(encoding="utf-8"))
    return None


_SCHEMA = _load_spec_schema()
_VALIDATOR = None
if _SCHEMA is not None:
    try:
        from jsonschema import Draft202012Validator

        _VALIDATOR = Draft202012Validator(
            _SCHEMA, format_checker=Draft202012Validator.FORMAT_CHECKER
        )
        if "uri" not in Draft202012Validator.FORMAT_CHECKER.checkers:
            # jsonschema silently skips formats whose checker lib is missing.
            # uri needs rfc3987; without it, invalid baseUrl/url defaults pass.
            if STUDIO_TOKEN:
                raise RuntimeError(
                    "STUDIO_TOKEN is set but rfc3987 is unavailable; "
                    "URI format checks would be silently skipped. "
                    "Install requirements.txt before exposing this server."
                )
            print(
                "[studio] WARNING: rfc3987 not installed — URI format "
                "validation is disabled (install requirements.txt)"
            )
    except ImportError:
        _VALIDATOR = None


def validate_spec_payload(data: object) -> list[str]:
    """Returns human-readable schema violations (empty list = OK)."""
    if _VALIDATOR is None:
        # Fail closed for exposed deployments; local dev without jsonschema
        # still works but is warned about once per request path.
        if STUDIO_TOKEN:
            raise RuntimeError(
                "STUDIO_TOKEN is set but jsonschema is unavailable; "
                "install requirements.txt before exposing this server."
            )
        return []
    errors = sorted(_VALIDATOR.iter_errors(data), key=lambda e: list(e.absolute_path))
    messages = []
    for err in errors[:5]:
        path = "/".join(str(p) for p in err.absolute_path) or "<root>"
        messages.append(f"{path}: {err.message}")
    if len(errors) > 5:
        messages.append(f"... and {len(errors) - 5} more")
    return messages


def sanitize_filename(name: str) -> str:
    """Filename-safe slug: no quotes/CRLF/control chars in Content-Disposition."""
    cleaned = re.sub(r"[^A-Za-z0-9._ -]", "", name).strip().replace(" ", "-")
    return (cleaned or "app")[:60]


app = FastAPI(title="Magec Studio API", version="0.2.0")


class BuildRequest(BaseModel):
    yaml: str
    app_name: str = ""


@app.get("/api/health")
def health() -> dict:
    return {"ok": True, "service": "magec-studio"}


@app.post("/api/build", dependencies=[Depends(require_token)])
async def create_build(request: Request) -> dict:
    body = await request.body()
    if len(body) > MAX_BODY_BYTES:
        raise HTTPException(status_code=413, detail="payload too large")
    try:
        payload = json.loads(body or b"{}")
    except json.JSONDecodeError as exc:
        raise HTTPException(status_code=400, detail=f"invalid JSON body: {exc}")
    try:
        req = BuildRequest.model_validate(payload)
    except Exception as exc:  # noqa: BLE001
        raise HTTPException(status_code=400, detail=f"missing/invalid fields: {exc}")

    text = req.yaml or ""
    if not text.strip():
        raise HTTPException(status_code=400, detail="yaml is empty")
    try:
        data = yaml.load(text, Loader=_NoTimestampLoader)
    except yaml.YAMLError as exc:
        raise HTTPException(status_code=400, detail=f"invalid YAML: {exc}")
    if not isinstance(data, dict):
        raise HTTPException(status_code=400, detail="YAML must be a mapping")

    violations = validate_spec_payload(data)
    if violations:
        raise HTTPException(
            status_code=422,
            detail={"message": "spec does not conform to appspec-v1", "errors": violations},
        )

    raw_name = req.app_name or str((data.get("app", {}) or {}).get("name") or "app")
    job = manager.submit(text, sanitize_filename(raw_name))
    return {"job_id": job.id, "status": job.status}


@app.get("/api/builds", dependencies=[Depends(require_token)])
def list_builds() -> dict:
    return {"jobs": [j.to_dict(include_log=False) for j in manager.list()]}


@app.get("/api/build/{job_id}", dependencies=[Depends(require_token)])
def build_status(job_id: str) -> dict:
    job = manager.get(job_id)
    if not job:
        raise HTTPException(status_code=404, detail="job not found")
    return job.to_dict(include_log=True)


@app.get("/api/build/{job_id}/apk", dependencies=[Depends(require_token)])
def download_apk(job_id: str) -> FileResponse:
    job = manager.get(job_id)
    if not job:
        raise HTTPException(status_code=404, detail="job not found")
    if job.status != "success" or not job.apk_path or not Path(job.apk_path).exists():
        raise HTTPException(status_code=409, detail="APK not available")
    return FileResponse(
        job.apk_path,
        media_type="application/vnd.android.package-archive",
        filename=f"{sanitize_filename(job.app_name)}-debug.apk",
    )


# Serve the built SPA last so /api routes take precedence.
if DIST_DIR.exists():
    app.mount("/", StaticFiles(directory=DIST_DIR, html=True), name="studio")
else:  # pragma: no cover
    @app.get("/")
    def no_dist() -> dict:
        return {
            "hint": "Frontend not built. Run `npm run build` in studio/ first."
        }
