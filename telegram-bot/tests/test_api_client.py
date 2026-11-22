import asyncio
import json

import httpx
import pytest

from app.api_client import BackendClient, BackendError


def run(coro):
    return asyncio.run(coro)


def make_client(handler):
    return BackendClient("http://backend:8080", transport=httpx.MockTransport(handler))


def test_contract_check_success():
    def handler(request: httpx.Request) -> httpx.Response:
        assert request.url.path == "/api/auth/tourist/contract-check"
        body = json.loads(request.content)
        assert body["contractNumber"] == "CN-2026-001"
        return httpx.Response(200, json={"found": True, "members": [{"touristId": "t1", "fio": "Мария"}]})

    client = make_client(handler)
    result = run(client.contract_check("CN-2026-001"))
    assert result["found"] is True
    assert result["members"][0]["fio"] == "Мария"
    run(client.close())


def test_login_and_link_social_use_token():
    seen = {}

    def handler(request: httpx.Request) -> httpx.Response:
        if request.url.path.endswith("/login"):
            return httpx.Response(200, json={
                "authenticated": True, "userId": "u1", "fio": "Мария", "role": "TOURIST", "token": "jwt-token",
            })
        seen["auth"] = request.headers.get("Authorization")
        assert json.loads(request.content)["socialId"] == "777"
        return httpx.Response(204)

    client = make_client(handler)
    login = run(client.tourist_login("CN-2026-001", "t1"))
    assert login["token"] == "jwt-token"
    run(client.link_social(login["token"], 777))
    assert seen["auth"] == "Bearer jwt-token"
    run(client.close())


def test_backend_error_message_is_surfaced():
    def handler(request: httpx.Request) -> httpx.Response:
        return httpx.Response(400, json={"message": "Оценка должна быть от 1 до 5"})

    client = make_client(handler)
    with pytest.raises(BackendError) as error:
        run(client.send_feedback("token", "tour-1", 9, "плохо"))
    assert "Оценка должна быть от 1 до 5" in error.value.message
    assert error.value.status == 400
    run(client.close())


def test_network_error_is_wrapped():
    def handler(request: httpx.Request) -> httpx.Response:
        raise httpx.ConnectError("no route", request=request)

    client = make_client(handler)
    with pytest.raises(BackendError) as error:
        run(client.public_tours())
    assert "недоступен" in error.value.message
    run(client.close())


def test_group_and_tour_shapes():
    def handler(request: httpx.Request) -> httpx.Response:
        if request.url.path.endswith("/group"):
            return httpx.Response(200, json={"groupId": "g1", "groupName": "Кедр", "participants": 2, "members": []})
        return httpx.Response(200, json={
            "tourId": "t1", "tourName": "Алтай", "events": [], "progressPercent": 0, "nextEvent": None,
        })

    client = make_client(handler)
    group = run(client.my_group("token"))
    tour = run(client.my_tour("token"))
    assert group["groupName"] == "Кедр"
    assert tour["tourName"] == "Алтай"
    run(client.close())
