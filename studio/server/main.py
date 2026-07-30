from __future__ import annotations

import sys
from pathlib import Path

# Make sibling modules importable regardless of the launch directory.
sys.path.insert(0, str(Path(__file__).resolve().parent))

import yaml
from fastapi import FastAPI, HTTPException
from fastapi.responses import FileResponse
from fastapi.staticfiles import StaticFiles
from pydantic import BaseModel

from build_jobs import manager

STUDIO_DIR = Path(__file__).resolve().parents[1]
DIST_DIR = STUDIO_DIR / "dist"

app = FastAPI(title="Magec Studio API", version="0.1.0")


class BuildRequest(BaseModel):
    yaml: str
    app_name: str = ""


@app.get("/api/health")
def health() -> dict:
    return {"ok": True, "service": "magec-studio"}


@app.post("/api/build")
def create_build(req: BuildRequest) -> dict:
    text = req.yaml or ""
    if not text.strip():
        raise HTTPException(status_code=400, detail="yaml is empty")
    try:
        data = yaml.safe_load(text)
    except yaml.YAMLError as exc:
        raise HTTPException(status_code=400, detail=f"invalid YAML: {exc}")
    if not isinstance(data, dict):
        raise HTTPException(status_code=400, detail="YAML must be a mapping")
    app_name = req.app_name or (data.get("app", {}) or {}).get("name", "app")
    job = manager.submit(text, app_name)
    return {"job_id": job.id, "status": job.status}


@app.get("/api/builds")
def list_builds() -> dict:
    return {"jobs": [j.to_dict(include_log=False) for j in manager.list()]}


@app.get("/api/build/{job_id}")
def build_status(job_id: str) -> dict:
    job = manager.get(job_id)
    if not job:
        raise HTTPException(status_code=404, detail="job not found")
    return job.to_dict(include_log=True)


@app.get("/api/build/{job_id}/apk")
def download_apk(job_id: str) -> FileResponse:
    job = manager.get(job_id)
    if not job:
        raise HTTPException(status_code=404, detail="job not found")
    if job.status != "success" or not job.apk_path or not Path(job.apk_path).exists():
        raise HTTPException(status_code=409, detail="APK not available")
    safe = (job.app_name or "app").strip().lower().replace(" ", "-") or "app"
    return FileResponse(
        job.apk_path,
        media_type="application/vnd.android.package-archive",
        filename=f"{safe}-debug.apk",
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
