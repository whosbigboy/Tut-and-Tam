"""Тексты сообщений бота. Вынесены отдельно, чтобы их можно было тестировать."""
from __future__ import annotations

import html
from typing import Any

COLOR_EMOJI = {"green": "🟢", "blue": "🔵", "red": "🔴", "gray": "⚪"}


def money(value: Any) -> str:
    if value in (None, ""):
        return "цена по запросу"
    try:
        return f"{int(float(value)):,}".replace(",", " ") + " ₽"
    except (TypeError, ValueError):
        return str(value)


def welcome(name: str = "") -> str:
    hello = f"Здравствуйте, {html.escape(name)}!" if name else "Здравствуйте!"
    return (
        f"<b>{hello}</b>\n"
        "Это бот туроператора «Тут-И-Там».\n\n"
        "Здесь можно посмотреть свою группу и программу тура, написать гиду или менеджеру, "
        "оставить отзыв после поездки."
    )


def tour_card(tour: dict[str, Any], index: int) -> str:
    return (
        f"<b>{index}. {html.escape(str(tour.get('name', 'Тур')))}</b>\n"
        f"Направление: {html.escape(str(tour.get('direction') or 'уточняется'))}\n"
        f"Стоимость: {money(tour.get('price'))}\n"
        f"{html.escape(str(tour.get('description') or ''))}"
    )


def group_card(group: dict[str, Any]) -> str:
    members = group.get("members") or []
    lines = [
        f"<b>Группа «{html.escape(str(group.get('groupName')))}»</b>",
        f"Тур: {html.escape(str(group.get('tourName') or 'не назначен'))}",
        f"Участников: {group.get('participants', len(members))}",
        "",
    ]
    for member in members:
        lines.append(f"• {html.escape(str(member.get('fio')))}")
    return "\n".join(lines)


def tour_card_details(tour: dict[str, Any]) -> str:
    lines = [
        f"<b>{html.escape(str(tour.get('tourName')))}</b>",
        html.escape(str(tour.get("description") or "")),
        "",
        f"Прогресс: {tour.get('progressPercent', 0)}%",
    ]
    next_event = tour.get("nextEvent")
    if next_event:
        lines.append(
            f"Следующее: {html.escape(str(next_event.get('eventName')))} "
            f"({str(next_event.get('eventDate', ''))[:16].replace('T', ' ')})"
        )
    lines.append("")
    for event in tour.get("events") or []:
        emoji = COLOR_EMOJI.get(str(event.get("colorStatus")), "⚪")
        when = str(event.get("eventDate") or "")[:16].replace("T", " ")
        lines.append(f"{emoji} {html.escape(str(event.get('eventName')))} — {when} · {event.get('statusLabel')}")
    return "\n".join(lines)


def guide_contact(contact: dict[str, Any]) -> str:
    phone = contact.get("guidePhone") or "телефон не указан"
    telegram = contact.get("guideSocialId")
    lines = [
        f"<b>Ваш гид: {html.escape(str(contact.get('guideFio')))}</b>",
        f"Телефон: {html.escape(str(phone))}",
    ]
    if telegram:
        lines.append(f'Telegram: <a href="tg://user?id={html.escape(str(telegram))}">написать</a>')
    return "\n".join(lines)
