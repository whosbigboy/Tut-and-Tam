"""HTTP-приёмник уведомлений от сервера.

Сервер сам решает, кому писать (напоминание за 30 минут, изменение тура,
рассылка гида, обращение в поддержку) и присылает сюда пакет:
{"kind": "...", "text": "...", "chatIds": ["123"], "email": "manager@...", "subject": "..."}
"""
from __future__ import annotations

import logging
from typing import Any, Optional

import httpx
from aiohttp import web

log = logging.getLogger(__name__)


def build_app(bot: Optional[Any], bot_secret: str, mailer_url: str) -> web.Application:
    app = web.Application()
    app["bot"] = bot
    app["mailer_url"] = mailer_url.rstrip("/")

    async def health(_: web.Request) -> web.Response:
        return web.json_response({"status": "ok", "telegram": bot is not None})

    async def notify(request: web.Request) -> web.Response:
        if bot_secret and request.headers.get("X-Bot-Secret", "") != bot_secret:
            return web.json_response({"error": "forbidden"}, status=403)
        try:
            payload = await request.json()
        except Exception:  # noqa: BLE001
            return web.json_response({"error": "invalid json"}, status=400)

        kind = str(payload.get("kind") or "INFO")
        text = str(payload.get("text") or "")
        chat_ids = payload.get("chatIds") or []
        emails = [str(item) for item in (payload.get("emails") or []) if str(item).strip()]
        legacy_email = payload.get("email")
        if legacy_email and str(legacy_email) not in emails:
            emails.append(str(legacy_email))
        subject = payload.get("subject") or "Уведомление «Тут-И-Там»"

        delivered = 0
        if bot is not None:
            for chat_id in chat_ids:
                try:
                    await bot.send_message(chat_id=chat_id, text=text)
                    delivered += 1
                except Exception as error:  # noqa: BLE001 — один недоступный чат не должен ломать рассылку
                    log.warning("Не удалось отправить сообщение в %s: %s", chat_id, error)
        else:
            log.info("[notify без Telegram] %s -> %s: %s", kind, chat_ids, text)

        mail_sent = 0
        if emails:
            try:
                async with httpx.AsyncClient(timeout=20) as http:
                    response = await http.post(
                        f"{app['mailer_url']}/send-bulk",
                        json={"recipients": emails, "subject": subject, "text": text},
                    )
                    response.raise_for_status()
                    mail_sent = int(response.json().get("count", len(emails)))
            except Exception as error:  # noqa: BLE001
                log.warning("Почтовый сервис недоступен: %s", error)

        log.info("notify %s: telegram=%s/%s email=%s/%s", kind, delivered, len(chat_ids), mail_sent, len(emails))
        return web.json_response(
            {"ok": True, "kind": kind, "telegram": delivered, "emails": mail_sent},
        )

    app.router.add_get("/health", health)
    app.router.add_post("/api/notify", notify)
    return app
