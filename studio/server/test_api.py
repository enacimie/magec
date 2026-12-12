"""API tests for the Studio build server (no real Gradle build is started)."""

from fastapi.testclient import TestClient

import main


client = TestClient(main.app)


def test_health_is_public():
    r = client.get("/api/health")
    assert r.status_code == 200
    assert r.json()["ok"] is True


def test_invalid_yaml_is_rejected_before_queueing():
    r = client.post("/api/build", json={"yaml": "app: ["})
    assert r.status_code == 400
    assert "invalid YAML" in r.json()["detail"]


def test_schema_invalid_spec_returns_the_field_errors():
    spec = (
        "schema: '1.0'\n"
        "app: {name: '', id: '', version: '', versionCode: 0}\n"
    )
    r = client.post("/api/build", json={"yaml": spec})
    assert r.status_code == 422
    detail = r.json()["detail"]
    assert detail["message"] == "spec does not conform to appspec-v1"
    assert any("app/id" in e or "app/version" in e for e in detail["errors"])


def test_unknown_job_is_404():
    assert client.get("/api/build/does-not-exist").status_code == 404


def test_apk_is_unavailable_until_the_build_succeeds():
    assert client.get("/api/build/does-not-exist/apk").status_code == 404


def test_token_guard_is_opt_in(monkeypatch):
    # No token configured: the endpoint is public (local dev).
    assert client.get("/api/builds").status_code == 200

    monkeypatch.setattr(main, "STUDIO_TOKEN", "s3cret")
    assert client.get("/api/builds").status_code == 401
    assert client.get("/api/builds", headers={"X-Studio-Token": "wrong"}).status_code == 401
    assert client.get("/api/builds", headers={"X-Studio-Token": "s3cret"}).status_code == 200


def test_download_filename_is_sanitized():
    assert main.sanitize_filename('My "App"\r\nX') == "My-AppX"
    assert main.sanitize_filename("") == "app"
    assert main.sanitize_filename("a" * 200) == "a" * 60
