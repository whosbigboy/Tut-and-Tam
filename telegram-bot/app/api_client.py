"""HTTP-клиент к серверу «Тут-И-Там».

Вынесен отдельно от хендлеров, чтобы бот можно было тестировать без Telegram.
"""
from __future__ import annotations

from typing import Any, Optional

import httpx


class BackendError(Exception):
    """Ошибка API с человекочитаемым сообщением."""

    def __init__(self, message: str, status: int = 0) -> None:
        super().__init__(message)
        self.message = message
        self.status = status


class BackendClient:
    def __init__(self, base_url: str, timeout: float = 15.0, transport: Optional[httpx.AsyncBaseTransport] = None):
        self._client = httpx.AsyncClient(base_url=base_url.rstrip("/"), timeout=timeout, transport=transport)

    async def close(self) -> None:
        await self._client.aclose()

    # ---------- низкий уровень ----------

    async def _request(
        self,
        method: str,
        path: str,
        *,
        token: Optional[str] = None,
        json: Optional[dict[str, Any]] = None,
    ) -> Any:
        headers = {}
        if token:
            headers["Authorization"] = f"Bearer {token}"
        try:
            response = await self._client.request(method, path, headers=headers, json=json)
        except httpx.HTTPError as exc:  # сеть/таймаут
            raise BackendError("Сервер недоступен, попробуйте позже", 0) from exc

        if response.status_code == 204:
            return None
        try:
            payload = response.json()
        except ValueError:
            payload = None
        if response.status_code >= 400:
            message = "Не удалось выполнить действие"
            if isinstance(payload, dict) and payload.get("message"):
                message = payload["message"]
            raise BackendError(message, response.status_code)
        return payload

    # ---------- авторизация ----------

    async def public_tours(self) -> list[dict[str, Any]]:
        return await self._request("GET", "/api/auth/tours") or []

    async def contract_check(self, contract_number: str) -> dict[str, Any]:
        return await self._request(
            "POST", "/api/auth/tourist/contract-check", json={"contractNumber": contract_number}
        )

    async def tourist_login(self, contract_number: str, tourist_id: str) -> dict[str, Any]:
        return await self._request(
            "POST",
            "/api/auth/tourist/login",
            json={"contractNumber": contract_number, "touristId": tourist_id},
        )

    async def guide_login(self, email: str, password: str) -> dict[str, Any]:
        return await self._request("POST", "/api/auth/guide/login", json={"email": email, "password": password})

    # ---------- общее ----------

    async def link_social(self, token: str, chat_id: int) -> None:
        await self._request("POST", "/api/tourists/me/social-id", token=token, json={"socialId": str(chat_id)})

    async def link_social_guide(self, token: str, chat_id: int) -> None:
        await self._request("POST", "/api/guides/me/social-id", token=token, json={"socialId": str(chat_id)})

    # ---------- турист ----------

    async def my_group(self, token: str) -> dict[str, Any]:
        return await self._request("GET", "/api/tourists/me/group", token=token)

    async def my_tour(self, token: str) -> dict[str, Any]:
        return await self._request("GET", "/api/tourists/me/tour", token=token)

    async def guide_contact(self, token: str) -> dict[str, Any]:
        return await self._request("GET", "/api/tourists/me/guide-contact", token=token)

    async def send_support(self, token: str, message: str) -> None:
        await self._request("POST", "/api/tourists/me/support", token=token, json={"message": message})

    async def send_feedback(self, token: str, tour_id: str, rating: int, text: str) -> None:
        await self._request(
            "POST",
            "/api/tourists/me/feedback",
            token=token,
            json={"tourId": tour_id, "rating": rating, "text": text},
        )

    # ---------- гид ----------

    async def guide_group(self, token: str) -> dict[str, Any]:
        return await self._request("GET", "/api/guides/me/group", token=token)

    async def guide_tour(self, token: str) -> dict[str, Any]:
        return await self._request("GET", "/api/guides/me/tour", token=token)

    async def broadcast(self, token: str, message: str) -> dict[str, Any]:
        return await self._request("POST", "/api/guides/me/broadcast", token=token, json={"message": message})
