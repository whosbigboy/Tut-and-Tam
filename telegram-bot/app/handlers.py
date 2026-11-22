"""Хендлеры бота: авторизация, меню туриста и гида, поддержка, отзывы, рассылка."""
from __future__ import annotations

import logging

from aiogram import F, Router
from aiogram.filters import Command, CommandStart
from aiogram.fsm.context import FSMContext
from aiogram.fsm.state import State, StatesGroup
from aiogram.types import CallbackQuery, Message

from . import texts
from .api_client import BackendClient, BackendError
from .keyboards import (
    back_to_menu,
    guide_menu,
    members_menu,
    role_menu,
    start_menu,
    tourist_menu,
)
from .session import Session, SessionStore

log = logging.getLogger(__name__)
router = Router()


class Auth(StatesGroup):
    contract = State()
    guide_email = State()
    guide_password = State()


class Support(StatesGroup):
    message = State()


class Feedback(StatesGroup):
    rating = State()
    text = State()


class Broadcast(StatesGroup):
    message = State()


def menu_for(role: str):
    return guide_menu() if role == "GUIDE" else tourist_menu()


# ---------------- старт ----------------

@router.message(CommandStart())
async def start(message: Message, state: FSMContext, sessions: SessionStore) -> None:
    await state.clear()
    session = sessions.get(message.chat.id)
    text = texts.welcome(message.from_user.full_name if message.from_user else "")
    if session:
        text += f"\n\nВы вошли как <b>{session.fio}</b>."
        await message.answer(text, reply_markup=menu_for(session.role))
    else:
        await message.answer(text, reply_markup=start_menu())


@router.message(Command("help"))
async def help_command(message: Message) -> None:
    await message.answer(
        "Доступные команды:\n"
        "/start — главное меню\n"
        "/logout — выйти из аккаунта\n\n"
        "Если тур уже начался, откройте «Мой тур» — там программа и статусы мероприятий."
    )


@router.message(Command("logout"))
async def logout_command(message: Message, sessions: SessionStore, state: FSMContext) -> None:
    sessions.clear(message.chat.id)
    await state.clear()
    await message.answer("Вы вышли из аккаунта.", reply_markup=start_menu())


@router.callback_query(F.data == "start")
async def back_to_start(callback: CallbackQuery, state: FSMContext, sessions: SessionStore) -> None:
    await callback.answer()
    await state.clear()
    session = sessions.get(callback.message.chat.id)
    if session and callback.message:
        await callback.message.edit_text(
            texts.welcome(session.fio) + f"\n\nВы вошли как <b>{session.fio}</b>.",
            reply_markup=menu_for(session.role),
        )
    elif callback.message:
        await callback.message.edit_text(texts.welcome(), reply_markup=start_menu())


# ---------------- туры без авторизации ----------------

@router.callback_query(F.data == "tours")
async def public_tours(callback: CallbackQuery, client: BackendClient) -> None:
    await callback.answer()
    try:
        tours = await client.public_tours()
    except BackendError as error:
        await callback.message.answer(f"Не удалось получить туры: {error.message}")
        return
    if not tours:
        await callback.message.answer("Сейчас нет активных туров. Загляните позже.")
        return
    cards = [texts.tour_card(tour, index) for index, tour in enumerate(tours[:10], start=1)]
    await callback.message.answer("\n\n".join(cards), reply_markup=start_menu(), disable_web_page_preview=True)


# ---------------- авторизация ----------------

@router.callback_query(F.data == "auth")
async def auth(callback: CallbackQuery, state: FSMContext) -> None:
    await callback.answer()
    await state.clear()
    await callback.message.edit_text("Кто вы в поездке?", reply_markup=role_menu())


@router.callback_query(F.data == "auth:tourist")
async def auth_tourist(callback: CallbackQuery, state: FSMContext) -> None:
    await callback.answer()
    await state.set_state(Auth.contract)
    await state.update_data(contract=None)
    await callback.message.edit_text(
        "Пришлите номер договора (как в путевке), например <code>CN-2026-001</code>."
    )


@router.callback_query(F.data == "auth:guide")
async def auth_guide(callback: CallbackQuery, state: FSMContext) -> None:
    await callback.answer()
    await state.set_state(Auth.guide_email)
    await callback.message.edit_text("Пришлите вашу рабочую почту.")


@router.message(Auth.contract)
async def contract_number(message: Message, state: FSMContext, client: BackendClient) -> None:
    contract = (message.text or "").strip()
    if len(contract) < 3:
        await message.answer("Номер договора слишком короткий. Попробуйте ещё раз.")
        return
    try:
        result = await client.contract_check(contract)
    except BackendError as error:
        await message.answer(f"Ошибка проверки договора: {error.message}")
        return
    if not result.get("found") or not result.get("members"):
        await message.answer(
            "Такого договора не нашлось. Проверьте номер на путевке и пришлите снова.",
        )
        return
    await state.update_data(contract=contract)
    await message.answer(
        "Договор найден. Выберите, под чьим именем войти:",
        reply_markup=members_menu(result["members"]),
    )


@router.callback_query(F.data.startswith("tourist:"))
async def tourist_login(callback: CallbackQuery, state: FSMContext, client: BackendClient, sessions: SessionStore) -> None:
    await callback.answer()
    tourist_id = callback.data.split(":", 1)[1]
    data = await state.get_data()
    contract = data.get("contract")
    if not contract:
        await callback.message.answer("Сначала пришлите номер договора: /start → Авторизация.")
        return
    try:
        result = await client.tourist_login(contract, tourist_id)
    except BackendError as error:
        await callback.message.answer(f"Не удалось войти: {error.message}")
        return
    if not result.get("authenticated") or not result.get("token"):
        await callback.message.answer("Не удалось войти по этому договору.")
        return

    session = Session(result["token"], result.get("role", "TOURIST"), result.get("userId", ""), result.get("fio", ""))
    sessions.set(callback.message.chat.id, session)
    await state.clear()
    try:
        await client.link_social(session.token, callback.message.chat.id)
    except BackendError as error:
        log.warning("Не удалось привязать chat id: %s", error.message)

    await callback.message.edit_text(
        f"Готово! Вы вошли как <b>{session.fio}</b>. Вот что можно сделать:",
        reply_markup=tourist_menu(),
    )


@router.message(Auth.guide_email)
async def guide_email(message: Message, state: FSMContext) -> None:
    email = (message.text or "").strip()
    if "@" not in email:
        await message.answer("Похоже, это не почта. Пришлите адрес вида name@example.ru.")
        return
    await state.update_data(email=email)
    await state.set_state(Auth.guide_password)
    await message.answer("Теперь пришлите пароль. Сообщение с паролем лучше удалить после входа.")


@router.message(Auth.guide_password)
async def guide_password(message: Message, state: FSMContext, client: BackendClient, sessions: SessionStore) -> None:
    data = await state.get_data()
    email = data.get("email", "")
    password = (message.text or "").strip()
    if not password:
        await message.answer("Пароль пустой. Пришлите пароль ещё раз.")
        return
    try:
        result = await client.guide_login(email, password)
    except BackendError as error:
        await message.answer(f"Не удалось войти: {error.message}")
        return
    if not result.get("authenticated") or not result.get("token"):
        await message.answer("Такого гида нет или пароль неверный. Попробуйте снова: /start → Авторизация.")
        await state.clear()
        return

    session = Session(result["token"], "GUIDE", result.get("userId", ""), result.get("fio", ""))
    sessions.set(message.chat.id, session)
    await state.clear()
    try:
        await message.delete()
    except Exception:  # noqa: BLE001 — удаление не критично
        pass
    try:
        await client.link_social_guide(session.token, message.chat.id)
    except BackendError as error:
        log.warning("Не удалось привязать chat id гида: %s", error.message)

    await message.answer(
        f"Здравствуйте, <b>{session.fio}</b>! Вы вошли как гид.",
        reply_markup=guide_menu(),
    )


# ---------------- меню ----------------

@router.callback_query(F.data == "menu")
async def menu(callback: CallbackQuery, sessions: SessionStore) -> None:
    await callback.answer()
    session = sessions.get(callback.message.chat.id)
    if not session:
        await callback.message.edit_text(texts.welcome(), reply_markup=start_menu())
        return
    await callback.message.edit_text(
        f"<b>{session.fio}</b>\nВыберите раздел:",
        reply_markup=menu_for(session.role),
    )


@router.callback_query(F.data == "m:logout")
async def logout(callback: CallbackQuery, sessions: SessionStore, state: FSMContext) -> None:
    await callback.answer()
    sessions.clear(callback.message.chat.id)
    await state.clear()
    await callback.message.edit_text("Вы вышли из аккаунта.\n\n" + texts.welcome(), reply_markup=start_menu())


@router.callback_query(F.data == "m:group")
async def my_group(callback: CallbackQuery, sessions: SessionStore, client: BackendClient) -> None:
    await callback.answer()
    session = sessions.get(callback.message.chat.id)
    if not session:
        await callback.message.answer("Сначала войдите: /start → Авторизация.")
        return
    try:
        group = await client.guide_group(session.token) if session.role == "GUIDE" else await client.my_group(session.token)
    except BackendError as error:
        await callback.message.answer(f"Не удалось загрузить группу: {error.message}", reply_markup=back_to_menu())
        return
    await callback.message.answer(texts.group_card(group), reply_markup=back_to_menu())


@router.callback_query(F.data == "m:tour")
async def my_tour(callback: CallbackQuery, sessions: SessionStore, client: BackendClient) -> None:
    await callback.answer()
    session = sessions.get(callback.message.chat.id)
    if not session:
        await callback.message.answer("Сначала войдите: /start → Авторизация.")
        return
    try:
        tour = await client.guide_tour(session.token) if session.role == "GUIDE" else await client.my_tour(session.token)
    except BackendError as error:
        await callback.message.answer(f"Не удалось загрузить тур: {error.message}", reply_markup=back_to_menu())
        return
    await callback.message.answer(texts.tour_card_details(tour), reply_markup=back_to_menu())


@router.callback_query(F.data == "m:guide")
async def guide_contact(callback: CallbackQuery, sessions: SessionStore, client: BackendClient) -> None:
    await callback.answer()
    session = sessions.get(callback.message.chat.id)
    if not session:
        await callback.message.answer("Сначала войдите: /start → Авторизация.")
        return
    try:
        contact = await client.guide_contact(session.token)
    except BackendError as error:
        await callback.message.answer(f"Гид недоступен: {error.message}", reply_markup=back_to_menu())
        return
    await callback.message.answer(texts.guide_contact(contact), reply_markup=back_to_menu())


@router.callback_query(F.data == "m:support")
async def support_start(callback: CallbackQuery, state: FSMContext, sessions: SessionStore) -> None:
    await callback.answer()
    if not sessions.get(callback.message.chat.id):
        await callback.message.answer("Сначала войдите: /start → Авторизация.")
        return
    await state.set_state(Support.message)
    await callback.message.answer(
        "Опишите проблему одним сообщением — передадим менеджеру поддержки."
    )


@router.message(Support.message)
async def support_message(message: Message, state: FSMContext, client: BackendClient, sessions: SessionStore) -> None:
    session = sessions.get(message.chat.id)
    if not session:
        await state.clear()
        await message.answer("Сессия истекла, войдите заново: /start → Авторизация.")
        return
    text = (message.text or "").strip()
    if len(text) < 3:
        await message.answer("Слишком коротко. Опишите проблему подробнее.")
        return
    try:
        await client.send_support(session.token, text)
    except BackendError as error:
        await message.answer(f"Не удалось отправить: {error.message}", reply_markup=back_to_menu())
        return
    await state.clear()
    await message.answer(
        "Передал ваше обращение менеджеру — он свяжется с вами. Спасибо!",
        reply_markup=menu_for(session.role),
    )


@router.callback_query(F.data == "m:feedback")
async def feedback_start(callback: CallbackQuery, state: FSMContext, sessions: SessionStore, client: BackendClient) -> None:
    await callback.answer()
    session = sessions.get(callback.message.chat.id)
    if not session:
        await callback.message.answer("Сначала войдите: /start → Авторизация.")
        return
    try:
        tour = await client.my_tour(session.token)
    except BackendError as error:
        await callback.message.answer(f"Не удалось загрузить тур: {error.message}", reply_markup=back_to_menu())
        return
    await state.update_data(tour_id=tour.get("tourId"), tour_name=tour.get("tourName"))
    await state.set_state(Feedback.rating)
    await callback.message.answer(
        f"Оцените тур «{tour.get('tourName')}» от 1 до 5.\n"
        "Отзыв можно оставить только после завершения поездки."
    )


@router.message(Feedback.rating)
async def feedback_rating(message: Message, state: FSMContext) -> None:
    raw = (message.text or "").strip()
    if not raw.isdigit() or not 1 <= int(raw) <= 5:
        await message.answer("Оценка должна быть числом от 1 до 5. Напишите, например, 4.")
        return
    await state.update_data(rating=int(raw))
    await state.set_state(Feedback.text)
    await message.answer("Спасибо! Теперь напишите пару слов о поездке.")


@router.message(Feedback.text)
async def feedback_text(message: Message, state: FSMContext, client: BackendClient, sessions: SessionStore) -> None:
    session = sessions.get(message.chat.id)
    data = await state.get_data()
    text = (message.text or "").strip()
    if not session:
        await state.clear()
        await message.answer("Сессия истекла, войдите заново: /start → Авторизация.")
        return
    if len(text) < 2:
        await message.answer("Напишите хотя бы несколько слов.")
        return
    try:
        await client.send_feedback(session.token, str(data.get("tour_id")), int(data.get("rating", 5)), text[:255])
    except BackendError as error:
        await message.answer(f"Не удалось сохранить отзыв: {error.message}", reply_markup=back_to_menu())
        await state.clear()
        return
    await state.clear()
    await message.answer("Отзыв сохранён, спасибо! Он поможет нам сделать туры лучше.", reply_markup=menu_for(session.role))


@router.callback_query(F.data == "m:broadcast")
async def broadcast_start(callback: CallbackQuery, state: FSMContext, sessions: SessionStore) -> None:
    await callback.answer()
    session = sessions.get(callback.message.chat.id)
    if not session or session.role != "GUIDE":
        await callback.message.answer("Рассылка доступна только гиду.")
        return
    await state.set_state(Broadcast.message)
    await callback.message.answer("Напишите сообщение для всей группы — отправлю после вашего подтверждения.")


@router.message(Broadcast.message)
async def broadcast_message(message: Message, state: FSMContext, client: BackendClient, sessions: SessionStore) -> None:
    session = sessions.get(message.chat.id)
    if not session:
        await state.clear()
        await message.answer("Сессия истекла, войдите заново: /start → Авторизация.")
        return
    text = (message.text or "").strip()
    if len(text) < 2:
        await message.answer("Сообщение пустое. Напишите текст рассылки.")
        return
    try:
        result = await client.broadcast(session.token, text)
    except BackendError as error:
        await message.answer(f"Рассылка не отправлена: {error.message}", reply_markup=back_to_menu())
        await state.clear()
        return
    await state.clear()
    await message.answer(
        f"Отправлено {result.get('recipients', 0)} участникам группы.",
        reply_markup=guide_menu(),
    )


@router.message()
async def fallback(message: Message, sessions: SessionStore) -> None:
    session = sessions.get(message.chat.id)
    if session:
        await message.answer("Не понял. Воспользуйтесь меню ниже.", reply_markup=menu_for(session.role))
    else:
        await message.answer("Не понял. Начните с /start.", reply_markup=start_menu())
