#!/usr/bin/env python3
"""Smoke-тест REST API «Тут-И-Там» (stdlib only).

Использование:
    python scripts/smoke_backend.py [http://localhost:8080]

Проверяет вход всех ролей, дашборд, CRUD, таймлайн, XLSX-отчёты,
защиту ролей и валидацию. Код возврата 1 при любом провале.
"""
from __future__ import annotations

import json
import sys
import urllib.error
import urllib.parse
import urllib.request
from typing import Any

BASE = (sys.argv[1] if len(sys.argv) > 1 else "http://localhost:8080").rstrip("/")
failures: list[str] = []
checks = 0


def call(method: str, path: str, token: str | None = None, body: dict | None = None,
         raw: bool = False) -> tuple[int, Any, dict]:
    data = None
    headers = {"Accept": "application/json"}
    if body is not None:
        data = json.dumps(body).encode("utf-8")
        headers["Content-Type"] = "application/json"
    if token:
        headers["Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(request, timeout=20) as response:
            payload = response.read()
            content_type = response.headers.get("Content-Type", "")
            if raw:
                return response.status, payload, {"content-type": content_type}
            return response.status, json.loads(payload or b"null"), {"content-type": content_type}
    except urllib.error.HTTPError as error:
        payload = error.read()
        try:
            parsed = json.loads(payload or b"null")
        except json.JSONDecodeError:
            parsed = payload.decode("utf-8", "replace")
        return error.code, parsed, {"content-type": error.headers.get("Content-Type", "")}


def check(name: str, condition: bool, detail: object = "") -> None:
    global checks
    checks += 1
    if condition:
        print(f"  PASS  {name}")
    else:
        print(f"  FAIL  {name} -> {detail}")
        failures.append(name)


print(f"Smoke test against {BASE}\n")

print("[auth]")
status, manager, _ = call("POST", "/api/auth/manager/login",
                          body={"email": "manager@tutandtam.ru", "password": "manager123"})
check("менеджер входит", status == 200 and manager.get("authenticated") is True, manager)
manager_token = manager.get("token")

status, guide, _ = call("POST", "/api/auth/guide/login",
                        body={"email": "guide@tutandtam.ru", "password": "guide123"})
check("гид входит", status == 200 and guide.get("authenticated") is True, guide)
guide_token = guide.get("token")

status, bad, _ = call("POST", "/api/auth/manager/login",
                      body={"email": "manager@tutandtam.ru", "password": "wrong"})
check("неверный пароль отклонён", status == 200 and bad.get("authenticated") is False, bad)

status, contract, _ = call("POST", "/api/auth/tourist/contract-check", body={"contractNumber": "CN-2026-001"})
check("договор найден, участники получены", status == 200 and contract.get("found") is True
      and len(contract.get("members", [])) >= 3, contract)
tourist_id = contract["members"][0]["touristId"]

status, missing, _ = call("POST", "/api/auth/tourist/contract-check", body={"contractNumber": "CN-0000"})
check("неизвестный договор -> found=false", status == 200 and missing.get("found") is False, missing)

status, tourist, _ = call("POST", "/api/auth/tourist/login",
                          body={"contractNumber": "CN-2026-001", "touristId": tourist_id})
check("турист входит по договору", status == 200 and tourist.get("authenticated") is True, tourist)
tourist_token = tourist.get("token")

print("[security]")
status, _, _ = call("GET", "/api/manager/dashboard")
check("аноним получает 401", status == 401, status)
status, _, _ = call("GET", "/api/manager/dashboard", token=guide_token)
check("гид на менеджерском API получает 403", status == 403, status)
status, _, _ = call("GET", "/api/tourists/me/tour", token=manager_token)
check("менеджер на туристском API получает 403", status == 403, status)
status, tour, _ = call("GET", "/api/tourists/me/tour", token=tourist_token)
check("турист видит свой тур", status == 200 and tour.get("tourName"), tour)
status, group, _ = call("GET", "/api/guides/me/group", token=guide_token)
check("гид видит свою группу", status == 200 and group.get("groupName"), group)

print("[manager]")
status, dashboard, _ = call("GET", "/api/manager/dashboard", token=manager_token)
check("дашборд отвечает", status == 200 and "activeTours" in dashboard, dashboard)

status, tours, _ = call("GET", "/api/manager/tours?page=0&size=5&sort=name,asc", token=manager_token)
check("список туров с пагинацией", status == 200 and tours.get("totalElements", 0) >= 3, tours)

status, filtered, _ = call("GET", "/api/manager/tours?q=" + urllib.parse.quote("Алтай"),
                           token=manager_token)
check("поиск по названию тура", status == 200 and filtered.get("totalElements", 0) >= 1, filtered)

status, _, _ = call("GET", "/api/manager/tours?page=-1", token=manager_token)
check("некорректная пагинация -> 400", status == 400, status)

created_tour = None
status, created_tour, _ = call("POST", "/api/manager/tours", token=manager_token, body={
    "name": "Smoke-тур", "description": "Проверка CRUD", "active": True,
    "direction": "Тест", "price": 1000.5,
    "startDate": "2027-01-10T00:00:00Z", "finishDate": "2027-01-15T00:00:00Z", "capacity": 5,
})
check("создание тура", status == 201 and created_tour.get("name") == "Smoke-тур", created_tour)

status, updated, _ = call("PUT", f"/api/manager/tours/{created_tour['id']}", token=manager_token, body={
    "name": "Smoke-тур (изменён)", "description": "Проверка CRUD", "active": True,
    "direction": "Тест", "price": 2000, "startDate": "2027-01-10T00:00:00Z",
    "finishDate": "2027-01-15T00:00:00Z", "capacity": 6,
})
check("изменение тура", status == 200 and updated.get("name", "").startswith("Smoke"), updated)

status, _, _ = call("PUT", f"/api/manager/tours/{created_tour['id']}", token=manager_token, body={
    "name": "", "active": True})
check("валидация полей -> 400 с fieldErrors", status == 400, status)

status, _, _ = call("DELETE", f"/api/manager/tours/{created_tour['id']}", token=manager_token)
check("удаление тура", status == 204, status)

tour_id = "00000000-0000-0000-0000-000000000101"
status, timeline, _ = call("GET", f"/api/manager/tours/{tour_id}/timeline", token=manager_token)
check("таймлайн тура со статусами", status == 200 and len(timeline.get("points", [])) >= 5, timeline)

colors = {point["colorStatus"] for point in timeline.get("points", [])}
check("статусы отдаются цветами", colors.issubset({"green", "red", "blue", "gray"}), colors)

print("[reports]")
status, xlsx, headers = call("GET", f"/api/manager/reports/tour/{tour_id}", token=manager_token, raw=True)
check("xlsx отчёт по туру", status == 200 and xlsx[:2] == b"PK", (status, headers))
check("MIME отчёта", "spreadsheetml" in headers.get("content-type", ""), headers)

status, xlsx2, headers2 = call(
    "GET", f"/api/manager/reports/period?from=2026-11-01&to=2027-01-01&tourIds={tour_id}",
    token=manager_token, raw=True)
check("xlsx отчёт за период", status == 200 and xlsx2[:2] == b"PK", (status, headers2))

status, _, _ = call("GET", "/api/manager/reports/period?from=2027-01-10&to=2027-01-01&tourIds=" + tour_id,
                    token=manager_token)
check("период from > to -> 400", status == 400, status)

print("[tourist / guide actions]")
status, _, _ = call("POST", "/api/tourists/me/support", token=tourist_token,
                    body={"message": "Smoke: нужен трансфер пораньше"})
check("обращение в поддержку принято", status == 202, status)

status, tickets, _ = call("GET", "/api/manager/support-tickets", token=manager_token)
check("менеджер видит обращения", status == 200 and tickets.get("totalElements", 0) >= 1, tickets)

status, _, _ = call("POST", "/api/tourists/me/feedback", token=tourist_token,
                    body={"tourId": tour_id, "rating": 9, "text": "x"})
check("оценка вне диапазона -> 400", status == 400, status)

status, broadcast, _ = call("POST", "/api/guides/me/broadcast", token=guide_token,
                            body={"message": "Smoke: сбор в 9:00"})
check("рассылка гида", status == 200 and broadcast.get("recipients", 0) >= 1, broadcast)

print(f"\nПроверок: {checks}, провалов: {len(failures)}")
if failures:
    print("Провалено: " + ", ".join(failures))
    sys.exit(1)
print("Все проверки пройдены")
