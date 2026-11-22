"""Клавиатуры бота."""
from __future__ import annotations

from aiogram.types import InlineKeyboardButton, InlineKeyboardMarkup
from aiogram.utils.keyboard import InlineKeyboardBuilder


def start_menu() -> InlineKeyboardMarkup:
    builder = InlineKeyboardBuilder()
    builder.button(text="🔑 Авторизация", callback_data="auth")
    builder.button(text="🗺 Посмотреть туры", callback_data="tours")
    builder.adjust(1)
    return builder.as_markup()


def role_menu() -> InlineKeyboardMarkup:
    builder = InlineKeyboardBuilder()
    builder.button(text="Я турист", callback_data="auth:tourist")
    builder.button(text="Я гид", callback_data="auth:guide")
    builder.button(text="← Назад", callback_data="start")
    builder.adjust(1)
    return builder.as_markup()


def members_menu(members: list[dict]) -> InlineKeyboardMarkup:
    builder = InlineKeyboardBuilder()
    for member in members[:8]:
        builder.button(text=str(member.get("fio"))[:50], callback_data=f"tourist:{member.get('touristId')}")
    builder.button(text="← Назад", callback_data="auth")
    builder.adjust(1)
    return builder.as_markup()


def tourist_menu() -> InlineKeyboardMarkup:
    builder = InlineKeyboardBuilder()
    builder.button(text="👥 Моя группа", callback_data="m:group")
    builder.button(text="🧭 Мой тур", callback_data="m:tour")
    builder.button(text="📞 Связь с гидом", callback_data="m:guide")
    builder.button(text="🆘 Связь с менеджером", callback_data="m:support")
    builder.button(text="⭐ Обратная связь", callback_data="m:feedback")
    builder.button(text="🚪 Выйти", callback_data="m:logout")
    builder.adjust(2, 2, 1, 1)
    return builder.as_markup()


def guide_menu() -> InlineKeyboardMarkup:
    builder = InlineKeyboardBuilder()
    builder.button(text="👥 Моя группа", callback_data="m:group")
    builder.button(text="🧭 Мой тур", callback_data="m:tour")
    builder.button(text="📣 Массовая рассылка", callback_data="m:broadcast")
    builder.button(text="🚪 Выйти", callback_data="m:logout")
    builder.adjust(2, 1, 1)
    return builder.as_markup()


def back_to_menu() -> InlineKeyboardMarkup:
    return InlineKeyboardMarkup(inline_keyboard=[[InlineKeyboardButton(text="← В меню", callback_data="menu")]])
