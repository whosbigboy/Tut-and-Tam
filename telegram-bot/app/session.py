"""Хранилище сессий пользователей бота (chat_id -> роль и токен).

В памяти процесса: после рестарта бота турист просто авторизуется повторно
по номеру договора. Токен живёт 8 часов и проверяется сервером.
"""
from __future__ import annotations

from dataclasses import dataclass
from typing import Optional


@dataclass
class Session:
    token: str
    role: str
    user_id: str
    fio: str


class SessionStore:
    def __init__(self) -> None:
        self._sessions: dict[int, Session] = {}

    def set(self, chat_id: int, session: Session) -> None:
        self._sessions[chat_id] = session

    def get(self, chat_id: int) -> Optional[Session]:
        return self._sessions.get(chat_id)

    def clear(self, chat_id: int) -> None:
        self._sessions.pop(chat_id, None)

    def require(self, chat_id: int) -> Optional[Session]:
        return self.get(chat_id)
