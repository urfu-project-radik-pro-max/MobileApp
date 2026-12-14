"""
Tests for auth: register, login, refresh, logout, me + full cycle
"""
import pytest
from fastapi.testclient import TestClient
from main import app
from database import engine, Base
from models_db import User, AuthSession, QuotaLog
from sqlalchemy.orm import Session

client = TestClient(app)


@pytest.fixture(autouse=True)
def setup_db():
    Base.metadata.create_all(bind=engine)
    yield
    Base.metadata.drop_all(bind=engine)


def test_register_success():
    response = client.post("/auth/register", json={
        "email": "test@example.com",
        "password": "test12345678"
    })
    assert response.status_code == 201
    data = response.json()
    assert "access_token" in data
    assert "refresh_token" in data
    assert data["token_type"] == "bearer"
    assert data["expires_in"] == 900


def test_register_duplicate():
    client.post("/auth/register", json={
        "email": "test@example.com",
        "password": "test12345678"
    })
    response = client.post("/auth/register", json={
        "email": "test@example.com",
        "password": "test12345678"
    })
    assert response.status_code == 409


def test_login_success():
    client.post("/auth/register", json={
        "email": "test@example.com",
        "password": "test12345678"
    })
    response = client.post("/auth/login", json={
        "email": "test@example.com",
        "password": "test12345678"
    })
    assert response.status_code == 200
    data = response.json()
    assert "access_token" in data


def test_login_wrong_password():
    client.post("/auth/register", json={
        "email": "test@example.com",
        "password": "test12345678"
    })
    response = client.post("/auth/login", json={
        "email": "test@example.com",
        "password": "wrongpassword"
    })
    assert response.status_code in [401, 403]


def test_me_with_token():
    reg = client.post("/auth/register", json={
        "email": "test@example.com",
        "password": "test12345678"
    })
    token = reg.json()["access_token"]
    response = client.get("/auth/me", headers={"Authorization": f"Bearer {token}"})
    assert response.status_code == 200
    data = response.json()
    assert data["email"] == "test@example.com"
    assert data["daily_quota"] == 50


def test_me_without_token():
    response = client.get("/auth/me")
    assert response.status_code in [401, 403]


def test_refresh_token():
    reg = client.post("/auth/register", json={
        "email": "test@example.com",
        "password": "test12345678"
    })
    refresh_token = reg.json()["refresh_token"]
    response = client.post("/auth/refresh", json={
        "refresh_token": refresh_token
    })
    assert response.status_code == 200
    data = response.json()
    assert "access_token" in data
    assert "refresh_token" in data
    assert data["refresh_token"] != refresh_token


def test_logout():
    reg = client.post("/auth/register", json={
        "email": "test@example.com",
        "password": "test12345678"
    })
    token = reg.json()["access_token"]
    refresh_token = reg.json()["refresh_token"]
    response = client.post("/auth/logout",
        json={"refresh_token": refresh_token},
        headers={"Authorization": f"Bearer {token}"}
    )
    assert response.status_code == 200
    refresh_response = client.post("/auth/refresh", json={
        "refresh_token": refresh_token
    })
    assert refresh_response.status_code == 401


def test_full_cycle_register_login_translation():
    reg = client.post("/auth/register", json={
        "email": "test@example.com",
        "password": "test12345678"
    })
    assert reg.status_code == 201
    token = reg.json()["access_token"]

    me = client.get("/auth/me", headers={"Authorization": f"Bearer {token}"})
    assert me.status_code == 200
    assert me.json()["quota_left"] == 50

    trans = client.post("/api/contextual-translation",
        json={
            "selectedText": "hello",
            "context": "hello world",
            "sourceLanguage": "en"
        },
        headers={"Authorization": f"Bearer {token}"}
    )
    assert trans.status_code in [200, 502, 504]

    me2 = client.get("/auth/me", headers={"Authorization": f"Bearer {token}"})
    if trans.status_code == 200:
        assert me2.json()["quota_left"] == 49
    else:
        assert me2.json()["quota_left"] == 50

