from __future__ import annotations

import os
import subprocess
import tempfile
import threading
import time
import uuid
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass, field
from pathlib import Path
from typing import Optional

REPO_ROOT = Path(__file__).resolve().parents[2]
STUDIO_DIR = Path(__file__).resolve().parents[1]
MAGEC_CLI = os.environ.get("MAGEC_CLI") or str(REPO_ROOT / "dist" / "magec")
# Build workdirs must sit exactly three levels below the repo root so the
# Magec CLI's relative runtime lookup ("../../../runtime/magec-runtime-android")
# resolves. studio/builds/<job> -> <repo>/studio/builds/<job> satisfies this.
BUILD_ROOT = Path(
    os.environ.get("MAGEC_STUDIO_BUILDS") or (STUDIO_DIR / "builds")
)
BUILD_TIMEOUT = int(os.environ.get("MAGEC_BUILD_TIMEOUT", "900"))
MAX_CONCURRENT = int(os.environ.get("MAGEC_MAX_CONCURRENT_BUILDS", "1"))
APK_RELPATH = ".android-generated/app/build/outputs/apk/debug/app-debug.apk"


@dataclass
class Job:
    id: str
    status: str = "queued"  # queued | running | success | error
    created_at: float = field(default_factory=time.time)
    app_name: str = ""
    log: str = ""
    apk_path: Optional[str] = None
    error: Optional[str] = None
    workdir: Optional[str] = None

    def to_dict(self, include_log: bool = True) -> dict:
        data = {
            "id": self.id,
            "status": self.status,
            "app_name": self.app_name,
            "created_at": self.created_at,
            "error": self.error,
            "has_apk": self.apk_path is not None and Path(self.apk_path).exists(),
        }
        if include_log:
            data["log"] = self.log
        return data


class JobManager:
    """Runs `magec build` jobs in a bounded thread pool and tracks their state."""

    def __init__(self) -> None:
        self._jobs: dict[str, Job] = {}
        self._lock = threading.Lock()
        self._pool = ThreadPoolExecutor(max_workers=MAX_CONCURRENT)
        BUILD_ROOT.mkdir(parents=True, exist_ok=True)

    def submit(self, yaml_text: str, app_name: str = "") -> Job:
        job = Job(id=uuid.uuid4().hex[:12], app_name=app_name)
        with self._lock:
            self._jobs[job.id] = job
        self._pool.submit(self._run, job, yaml_text)
        return job

    def get(self, job_id: str) -> Optional[Job]:
        with self._lock:
            return self._jobs.get(job_id)

    def list(self) -> list[Job]:
        with self._lock:
            return sorted(
                self._jobs.values(), key=lambda j: j.created_at, reverse=True
            )

    def _run(self, job: Job, yaml_text: str) -> None:
        job.status = "running"
        workdir = Path(tempfile.mkdtemp(prefix=f"magec-{job.id}-", dir=BUILD_ROOT))
        job.workdir = str(workdir)
        (workdir / "app.yaml").write_text(yaml_text, encoding="utf-8")
        (workdir / "assets").mkdir(exist_ok=True)

        cmd = [MAGEC_CLI, "build"]
        job.log += f"$ {' '.join(cmd)}\n$ cwd: {workdir}\n\n"
        start = time.time()
        try:
            proc = subprocess.Popen(
                cmd,
                cwd=workdir,
                stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT,
                text=True,
                bufsize=1,
                env=os.environ.copy(),
            )
            assert proc.stdout is not None
            for line in proc.stdout:
                job.log += line
                if time.time() - start > BUILD_TIMEOUT:
                    proc.kill()
                    raise subprocess.TimeoutExpired(cmd, BUILD_TIMEOUT)
            proc.wait()
            apk = workdir / APK_RELPATH
            if apk.exists():
                # The CLI may exit 0 even when Gradle fails, so the APK's
                # presence is the authoritative success signal.
                job.apk_path = str(apk)
                job.status = "success"
            elif proc.returncode != 0:
                job.status = "error"
                job.error = f"magec build exited with code {proc.returncode}"
            else:
                job.status = "error"
                job.error = "build finished but produced no APK (see log)"
        except subprocess.TimeoutExpired:
            job.status = "error"
            job.error = f"build timed out after {BUILD_TIMEOUT}s"
            job.log += f"\n[timeout after {BUILD_TIMEOUT}s]\n"
        except Exception as exc:  # noqa: BLE001
            job.status = "error"
            job.error = str(exc)
            job.log += f"\n[error] {exc}\n"


manager = JobManager()
