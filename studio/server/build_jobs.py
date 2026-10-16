from __future__ import annotations

import os
import shutil
import signal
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
# Workdir depth no longer matters: the CLI resolves its runtime via
# MAGEC_RUNTIME_DIR, repo-relative paths, ~/.magec or the jar bundle.
BUILD_ROOT = Path(
    os.environ.get("MAGEC_STUDIO_BUILDS") or (STUDIO_DIR / "builds")
)

# Minimal environment for build subprocesses. Inheriting os.environ leaks
# server secrets (STUDIO_TOKEN, proxy vars, ...) into every job and makes
# builds depend on ambient state.
_BUILD_ENV_WHITELIST = (
    "PATH", "HOME", "LANG", "LC_ALL", "TZ",
    "JAVA_HOME", "JAVA_TOOL_OPTIONS", "GRADLE_USER_HOME",
    "ANDROID_HOME", "ANDROID_SDK_ROOT", "ANDROID_USER_HOME",
    "MAGEC_RUNTIME_DIR", "MAGEC_CLI",
)


def _build_env() -> dict:
    env = {k: v for k, v in os.environ.items() if k in _BUILD_ENV_WHITELIST}
    # Prefer an explicit runtime; fall back to the repo checkout when present
    # (otherwise the CLI uses its bundled runtime).
    if "MAGEC_RUNTIME_DIR" not in env and (REPO_ROOT / "runtime").is_dir():
        env["MAGEC_RUNTIME_DIR"] = str(REPO_ROOT / "runtime")
    env.setdefault("HOME", str(Path.home()))
    return env
BUILD_TIMEOUT = int(os.environ.get("MAGEC_BUILD_TIMEOUT", "900"))
MAX_CONCURRENT = int(os.environ.get("MAGEC_MAX_CONCURRENT_BUILDS", "1"))
APK_RELPATH = ".android-generated/app/build/outputs/apk/debug/app-debug.apk"

# Retention / resource caps (the CLI regenerates everything per build, so old
# workdirs are pure disk weight — hundreds of MB each).
LOG_MAX_BYTES = int(os.environ.get("MAGEC_LOG_MAX_BYTES", "200000"))
MAX_JOBS = int(os.environ.get("MAGEC_MAX_JOBS", "20"))
RETENTION_HOURS = float(os.environ.get("MAGEC_RETENTION_HOURS", "24"))
SWEEP_INTERVAL_SECONDS = 1800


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
    timed_out: bool = False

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


def _kill_process_tree(proc: subprocess.Popen) -> None:
    """Kill the whole process group: Gradle spawns daemons/workers that would
    otherwise survive a plain proc.kill() and hold locks/RAM forever."""
    try:
        os.killpg(os.getpgid(proc.pid), signal.SIGKILL)
    except (ProcessLookupError, PermissionError, OSError):
        try:
            proc.kill()
        except OSError:
            pass
    try:
        proc.wait(timeout=10)
    except Exception:  # noqa: BLE001
        pass


class JobManager:
    """Runs `magec build` jobs in a bounded thread pool and tracks their state."""

    def __init__(self) -> None:
        self._jobs: dict[str, Job] = {}
        self._lock = threading.Lock()
        self._pool = ThreadPoolExecutor(max_workers=MAX_CONCURRENT)
        BUILD_ROOT.mkdir(parents=True, exist_ok=True)
        self.sweep_old_builds()
        retention = threading.Thread(target=self._retention_loop, daemon=True)
        retention.start()

    # ------------------------------------------------------------------ API

    def submit(self, yaml_text: str, app_name: str = "") -> Job:
        self._prune_jobs()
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

    def sweep_old_builds(self, max_age_hours: float = RETENTION_HOURS) -> int:
        """Delete build workdirs older than the retention window."""
        cutoff = time.time() - max_age_hours * 3600
        removed = 0
        if not BUILD_ROOT.exists():
            return 0
        for child in BUILD_ROOT.glob("magec-*"):
            try:
                if child.stat().st_mtime < cutoff:
                    shutil.rmtree(child, ignore_errors=True)
                    removed += 1
            except OSError:
                continue
        return removed

    # ------------------------------------------------------------- internals

    def _append_log(self, job: Job, line: str) -> None:
        job.log += line
        if len(job.log) > LOG_MAX_BYTES:
            job.log = job.log[-LOG_MAX_BYTES:]

    def _prune_jobs(self) -> None:
        """Keep memory bounded: cap stored jobs, dropping oldest finished ones."""
        with self._lock:
            if len(self._jobs) <= MAX_JOBS:
                return
            ordered = sorted(self._jobs.values(), key=lambda j: j.created_at)
            finished_ids = [
                j.id for j in ordered if j.status in ("success", "error")
            ]
            excess = len(self._jobs) - MAX_JOBS
            for jid in finished_ids[:excess]:
                self._jobs.pop(jid, None)

    def _retention_loop(self) -> None:
        while True:
            time.sleep(SWEEP_INTERVAL_SECONDS)
            try:
                self.sweep_old_builds()
            except Exception:  # noqa: BLE001
                pass

    def _run(self, job: Job, yaml_text: str) -> None:
        job.status = "running"
        # Precheck: a missing launcher would otherwise surface as an opaque
        # "command not found" after the job is already queued.
        if not Path(MAGEC_CLI).exists():
            job.status = "error"
            job.error = f"magec CLI not found: {MAGEC_CLI}"
            self._append_log(
                job,
                f"magec CLI not found at {MAGEC_CLI}\n"
                "Set MAGEC_CLI to the CLI launcher (e.g. dist/magec) and retry.\n",
            )
            return
        workdir = Path(tempfile.mkdtemp(prefix=f"magec-{job.id}-", dir=BUILD_ROOT))
        job.workdir = str(workdir)
        (workdir / "app.yaml").write_text(yaml_text, encoding="utf-8")
        (workdir / "assets").mkdir(exist_ok=True)

        cmd = [MAGEC_CLI, "build"]
        self._append_log(job, f"$ {' '.join(cmd)}\n$ cwd: {workdir}\n\n")
        start = time.time()

        proc: Optional[subprocess.Popen] = None
        watchdog: Optional[threading.Timer] = None
        try:
            # start_new_session => the process gets its own group, so the
            # watchdog can kill Gradle daemons/workers via killpg().
            proc = subprocess.Popen(
                cmd,
                cwd=workdir,
                stdout=subprocess.PIPE,
                stderr=subprocess.STDOUT,
                text=True,
                bufsize=1,
                env=_build_env(),
                start_new_session=True,
            )

            def _on_timeout() -> None:
                job.timed_out = True
                if proc is not None:
                    _kill_process_tree(proc)

            # Independent-of-output watchdog: a hung build that stops writing
            # must still be killed (a readline loop alone never times out).
            watchdog = threading.Timer(BUILD_TIMEOUT, _on_timeout)
            watchdog.daemon = True
            watchdog.start()

            assert proc.stdout is not None
            for line in proc.stdout:
                self._append_log(job, line)
            proc.wait()

            apk = workdir / APK_RELPATH
            if job.timed_out:
                job.status = "error"
                job.error = f"build timed out after {BUILD_TIMEOUT}s and was terminated"
                self._append_log(job, f"\n[timeout after {BUILD_TIMEOUT}s]\n")
            elif apk.exists():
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
            self._append_log(job, f"\n[timeout after {BUILD_TIMEOUT}s]\n")
            if proc is not None:
                _kill_process_tree(proc)
        except Exception as exc:  # noqa: BLE001
            job.status = "error"
            job.error = str(exc)
            self._append_log(job, f"\n[error] {exc}\n")
        finally:
            if watchdog is not None:
                watchdog.cancel()


manager = JobManager()
