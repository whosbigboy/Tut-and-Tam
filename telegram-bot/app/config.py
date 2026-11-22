"""Настройки бота из переменных окружения."""
from __future__ import annotations

import os
from dataclasses import dataclass


def _env(name: str, default: str = "") -> str:
    return os.getenv(name, default).strip()


@dataclass(frozen=True)
class Settings:
    bot_token: str
    api_base_url: str
    bot_secret: str
    mailer_url: str
    webhook_port: int
    request_timeout: float

    @property
    def telegram_enabled(self) -> bool:
        return bool(self.bot_token)

    @classmethod
    def from_env(cls) -> "Settings":
        return cls(
            bot_token=_env("BOT_TOKEN"),
            api_base_url=_env("API_BASE_URL", "http://backend:8080").rstrip("/"),
            bot_secret=_env("BOT_SECRET"),
            mailer_url=_env("MAILER_URL", "http://mailer:8025").rstrip("/"),
            webhook_port=int(_env("BOT_WEBHOOK_PORT", "8081")),
            request_timeout=float(_env("BOT_REQUEST_TIMEOUT", "15")),
        )
