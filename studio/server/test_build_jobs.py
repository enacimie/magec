"""Tests for the Studio build-job manager.

Pure stdlib + pytest: no FastAPI/network needed. The module-level
``manager = JobManager()`` runs on import, so ``MAGEC_STUDIO_BUILDS`` is
redirected to a temp dir *before* importing ``build_jobs`` to avoid creating
``studio/builds`` in the checkout.
"""

import os
import tempfile
from pathlib import Path

os.environ.setdefault("MAGEC_STUDIO_BUILDS", tempfile.mkdtemp(prefix="magec-test-builds-"))

import build_jobs  # noqa: E402  (import after env setup)


def _fake_cli(tmp_path: Path, body: str) -> Path:
    cli = tmp_path / "magec"
    cli.write_text("#!/bin/sh\n" + body + "\n")
    cli.chmod(0o755)
    return cli


def test_missing_cli_fails_fast(tmp_path, monkeypatch):
    monkeypatch.setattr(build_jobs, "BUILD_ROOT", tmp_path / "builds")
    monkeypatch.setattr(build_jobs, "MAGEC_CLI", str(tmp_path / "does-not-exist"))
    job = build_jobs.Job(id="t1")

    build_jobs.JobManager()._run(job, "schema: '1.0'\n")

    assert job.status == "error"
    assert "not found" in (job.error or "")
    assert "MAGEC_CLI" in job.log


def test_success_when_apk_is_produced(tmp_path, monkeypatch):
    monkeypatch.setattr(build_jobs, "BUILD_ROOT", tmp_path / "builds")
    cli = _fake_cli(
        tmp_path,
        "mkdir -p .android-generated/app/build/outputs/apk/debug\n"
        "touch .android-generated/app/build/outputs/apk/debug/app-debug.apk",
    )
    monkeypatch.setattr(build_jobs, "MAGEC_CLI", str(cli))
    job = build_jobs.Job(id="t2")

    build_jobs.JobManager()._run(job, "schema: '1.0'\n")

    assert job.status == "success"
    assert job.apk_path is not None and Path(job.apk_path).exists()


def test_exit_zero_without_apk_is_an_error(tmp_path, monkeypatch):
    monkeypatch.setattr(build_jobs, "BUILD_ROOT", tmp_path / "builds")
    monkeypatch.setattr(build_jobs, "MAGEC_CLI", str(_fake_cli(tmp_path, "exit 0")))
    job = build_jobs.Job(id="t3")

    build_jobs.JobManager()._run(job, "schema: '1.0'\n")

    assert job.status == "error"
    assert "no APK" in (job.error or "")


def test_nonzero_exit_is_reported(tmp_path, monkeypatch):
    monkeypatch.setattr(build_jobs, "BUILD_ROOT", tmp_path / "builds")
    monkeypatch.setattr(build_jobs, "MAGEC_CLI", str(_fake_cli(tmp_path, "exit 3")))
    job = build_jobs.Job(id="t4")

    build_jobs.JobManager()._run(job, "schema: '1.0'\n")

    assert job.status == "error"
    assert "code 3" in (job.error or "")
