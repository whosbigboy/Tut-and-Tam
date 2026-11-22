"""Почтовый сервис «Тут-И-Там».

Минимальный HTTP-сервис без внешних зависимостей:
  POST /send  {"to": "...", "subject": "...", "text": "..."}
  GET  /health

Если SMTP не настроен, письмо не отправляется, а пишется в лог и в outbox-файл —
это позволяет демонстрировать интеграцию в docker-compose без реального ящика.
"""
from __future__ import annotations

import json
import logging
import os
import smtplib
from email.message import EmailMessage
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s [mailer] %(message)s")
log = logging.getLogger("mailer")

SMTP_HOST = os.getenv("SMTP_HOST", "").strip()
SMTP_PORT = int(os.getenv("SMTP_PORT", "587"))
SMTP_USER = os.getenv("SMTP_USER", "").strip()
SMTP_PASSWORD = os.getenv("SMTP_PASSWORD", "")
SMTP_FROM = os.getenv("SMTP_FROM", "noreply@tutandtam.ru").strip()
SMTP_TLS = os.getenv("SMTP_TLS", "true").lower() != "false"
# Для демо: все письма уходят на один адрес, чтобы не спамить реальных туристов.
MAIL_TO_OVERRIDE = os.getenv("MAIL_TO_OVERRIDE", "").strip()
OUTBOX = Path(os.getenv("OUTBOX_PATH", "/data/outbox.log"))
PORT = int(os.getenv("MAILER_PORT", "8025"))


def deliver(to: str, subject: str, text: str) -> str:
    recipient = MAIL_TO_OVERRIDE or to
    if not recipient:
        raise ValueError("recipient is empty")

    if not SMTP_HOST:
        record = {"to": recipient, "subject": subject, "text": text, "transport": "dry-run"}
        log.info("SMTP не настроен, письмо записано в outbox: %s", json.dumps(record, ensure_ascii=False))
        try:
            OUTBOX.parent.mkdir(parents=True, exist_ok=True)
            with OUTBOX.open("a", encoding="utf-8") as handle:
                handle.write(json.dumps(record, ensure_ascii=False) + "\n")
        except OSError as error:
            log.warning("Не удалось записать outbox: %s", error)
        return "dry-run"

    message = EmailMessage()
    message["From"] = SMTP_FROM
    message["To"] = recipient
    message["Subject"] = subject
    message.set_content(text)

    with smtplib.SMTP(SMTP_HOST, SMTP_PORT, timeout=15) as smtp:
        if SMTP_TLS:
            smtp.starttls()
        if SMTP_USER:
            smtp.login(SMTP_USER, SMTP_PASSWORD)
        smtp.send_message(message)
    log.info("Письмо отправлено: %s -> %s", subject, recipient)
    return "smtp"


class Handler(BaseHTTPRequestHandler):
    server_version = "TutAndTamMailer/1.0"

    def _json(self, status: int, payload: dict) -> None:
        body = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self) -> None:  # noqa: N802 — API http.server
        if self.path.startswith("/health"):
            self._json(200, {"status": "ok", "smtp": bool(SMTP_HOST)})
        else:
            self._json(404, {"error": "not found"})

    def do_POST(self) -> None:  # noqa: N802 — API http.server
        if self.path.startswith("/send-bulk"):
            self._handle_bulk()
            return
        if not self.path.startswith("/send"):
            self._json(404, {"error": "not found"})
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
            payload = json.loads(self.rfile.read(length) or b"{}")
            to = str(payload.get("to") or MAIL_TO_OVERRIDE or "")
            subject = str(payload.get("subject") or "Уведомление «Тут-И-Там»")
            text = str(payload.get("text") or "")
            transport = deliver(to, subject, text)
            self._json(200, {"status": "sent", "transport": transport})
        except ValueError as error:
            self._json(400, {"error": str(error)})
        except Exception as error:  # noqa: BLE001 — сервис не должен падать из-за письма
            log.exception("Ошибка отправки письма")
            self._json(502, {"error": str(error)})

    def _handle_bulk(self) -> None:
        """Рассылка одного уведомления нескольким получателям (напоминания группам)."""
        try:
            length = int(self.headers.get("Content-Length", "0"))
            payload = json.loads(self.rfile.read(length) or b"{}")
            recipients = [str(item).strip() for item in (payload.get("recipients") or []) if str(item).strip()]
            if not recipients and not MAIL_TO_OVERRIDE:
                raise ValueError("recipients is empty")
            subject = str(payload.get("subject") or "Уведомление «Тут-И-Там»")
            text = str(payload.get("text") or "")

            sent = 0
            transports: set[str] = set()
            errors: list[str] = []
            for recipient in recipients:
                try:
                    transports.add(deliver(recipient, subject, text))
                    sent += 1
                except Exception as error:  # noqa: BLE001 — одно письмо не должно ронять пачку
                    log.warning("Не удалось отправить %s: %s", recipient, error)
                    errors.append(recipient)

            self._json(200, {
                "status": "sent",
                "count": sent,
                "failed": errors,
                "transport": sorted(transports),
            })
        except ValueError as error:
            self._json(400, {"error": str(error)})
        except Exception as error:  # noqa: BLE001
            log.exception("Ошибка пакетной отправки")
            self._json(502, {"error": str(error)})

    def log_message(self, format: str, *args) -> None:  # тише в логах
        log.debug(format, *args)


if __name__ == "__main__":
    log.info("Почтовый сервис слушает :%s (SMTP: %s)", PORT, SMTP_HOST or "dry-run")
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
