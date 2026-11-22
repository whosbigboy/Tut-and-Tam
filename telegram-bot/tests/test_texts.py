from app import texts


def test_group_card_lists_members_and_escapes_html():
    card = texts.group_card(
        {
            "groupName": "Кедр & Co",
            "tourName": "Алтай",
            "participants": 2,
            "members": [{"fio": "<Мария>"}, {"fio": "Алексей"}],
        }
    )
    assert "Кедр &amp; Co" in card
    assert "&lt;Мария&gt;" in card
    assert "Участников: 2" in card


def test_tour_details_use_status_emoji():
    card = texts.tour_card_details(
        {
            "tourName": "Алтай",
            "description": "Горы",
            "progressPercent": 50,
            "nextEvent": {"eventName": "Треккинг", "eventDate": "2026-05-01T09:00:00Z"},
            "events": [
                {"eventName": "Завтрак", "eventDate": "2026-05-01T08:00:00Z", "statusLabel": "В плане",
                 "colorStatus": "green"},
                {"eventName": "Треккинг", "eventDate": "2026-05-01T09:00:00Z", "statusLabel": "Пройдено",
                 "colorStatus": "blue"},
            ],
        }
    )
    assert "🟢 Завтрак" in card
    assert "🔵 Треккинг" in card
    assert "Прогресс: 50%" in card


def test_price_formatting():
    assert "78 000 ₽" in texts.money(78000)
    assert texts.money(None) == "цена по запросу"


def test_guide_contact_includes_phone_and_link():
    text = texts.guide_contact({"guideFio": "Игорь", "guidePhone": "900", "guideSocialId": "42"})
    assert "Игорь" in text
    assert "900" in text
    assert "tg://user?id=42" in text
