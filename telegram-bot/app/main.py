"""Точка входа Telegram-бота.

Если BOT_TOKEN не задан, сервис не падает: поднимается только HTTP-приёмник
уведомлений, а сообщения пишутся в лог. Это удобно для локального docker-compose.
"""
from __future__ import annotations

import asyncio
import logging
import signal

from aiogram import Bot, Dispatcher
from aiogram.client.default import DefaultBotProperties
from aiogram.enums import ParseMode
from aiogram.types import BotCommand
from aiohttp import web

from . import handlers
from .api_client import BackendClient
from .config import Settings
from .notify_server import build_app
from .session import SessionStore

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s %(levelname)s [%(name)s] %(message)s",
)
log = logging.getLogger("tutandtam.bot")


async def main() -> None:
    settings = Settings.from_env()
    client = BackendClient(settings.api_base_url, settings.request_timeout)
    sessions = SessionStore()

    bot: Bot | None = None
    dispatcher: Dispatcher | None = None
    if settings.telegram_enabled:
        bot = Bot(settings.bot_token, default=DefaultBotProperties(parse_mode=ParseMode.HTML))
        dispatcher = Dispatcher()
        dispatcher.include_router(handlers.router)
    else:
        log.warning("BOT_TOKEN не задан: работает только приёмник уведомлений (без Telegram)")

    app = build_app(bot, settings.bot_secret, settings.mailer_url)
    runner = web.AppRunner(app)
    await runner.setup()
    site = web.TCPSite(runner, "0.0.0.0", settings.webhook_port)
    await site.start()
    log.info("HTTP-приёмник уведомлений слушает :%s", settings.webhook_port)

    try:
        if dispatcher and bot:
            await bot.set_my_commands(
                [
                    BotCommand(command="start", description="Главное меню"),
                    BotCommand(command="help", description="Справка"),
                    BotCommand(command="logout", description="Выйти из аккаунта"),
                ]
            )
            log.info("Бот запущен, API: %s", settings.api_base_url)
            await dispatcher.start_polling(bot, client=client, sessions=sessions)
        else:
            stop = asyncio.Event()
            loop = asyncio.get_running_loop()
            for sig in (signal.SIGINT, signal.SIGTERM):
                try:
                    loop.add_signal_handler(sig, stop.set)
                except NotImplementedError:  # Windows
                    pass
            await stop.wait()
    finally:
        await runner.cleanup()
        await client.close()
        if bot:
            await bot.session.close()


if __name__ == "__main__":
    try:
        asyncio.run(main())
    except (KeyboardInterrupt, SystemExit):
        log.info("Бот остановлен")
