# Тут-И-Там — платформа туроператора

Учебный проект по дисциплине ПиАПС: веб-кабинет менеджера, Telegram-бот для туристов и гидов,
почтовый сервис и сервер на Spring Boot. Всё поднимается одной командой через Docker Compose.

**Что умеет система**

- ведёт реестр туров, групп, туристов и мероприятий с полноценным CRUD и поиском;
- показывает «карту приключений» — цепочку мероприятий тура с цветовыми статусами;
- ведёт бортовой журнал и автоматически напоминает туристам за 30 минут до мероприятия
  (в Telegram и на e-mail);
- после окончания тура сам приглашает группу оставить отзыв;
- уведомляет группы об изменениях в программе тура;
- собирает обращения в поддержку и отправляет их менеджеру на почту;
- формирует отчёты в настоящем `.xlsx`;
- даёт туристам и гидам Telegram-бота: авторизация по договору/паролю, группа, тур,
  связь с гидом, поддержка, отзывы и массовая рассылка.

---

## Скриншоты

| Вход | Главная |
|---|---|
| ![Вход](docs/screenshots/login.png) | ![Главная](docs/screenshots/dashboard.png) |

| Экспедиции | Карта приключений |
|---|---|
| ![Экспедиции](docs/screenshots/tours.png) | ![Карта приключений](docs/screenshots/timeline.png) |

| Бортовой журнал | Отчёт о миссии |
|---|---|
| ![Журнал](docs/screenshots/journal.png) | ![Отчёты](docs/screenshots/reports.png) |

| Кабинет гида | Кабинет туриста |
|---|---|
| ![Гид](docs/screenshots/guide.png) | ![Турист](docs/screenshots/tourist.png) |

## 1. Состав репозитория

| Каталог | Что внутри | Стек |
|---|---|---|
| `src/` | REST API, безопасность, отчёты, планировщик | Java 17, Spring Boot 4.1.2, JPA, Flyway |
| `frontend/` | веб-кабинет менеджера, гида и туриста | React 18, TypeScript, Vite, TanStack Query |
| `telegram-bot/` | бот для туристов и гидов + приёмник уведомлений | Python 3.12, aiogram 3, aiohttp |
| `mailer/` | почтовый микросервис | Python 3.12, stdlib |
| `scripts/` | smoke-тест API | Python 3 (stdlib) |
| `docker-compose.yml` | postgres, backend, frontend, bot, mailer | Docker |

## 2. Быстрый старт (Docker)

```bash
cp .env.example .env          # при необходимости поменяйте JWT_SECRET и BOT_TOKEN
docker compose up --build -d
docker compose ps
```

| Сервис | Адрес |
|---|---|
| Веб-кабинет | http://localhost:8080 |
| REST API | http://localhost:8082 |
| Swagger UI | http://localhost:8082/swagger-ui.html |
| Health-check | http://localhost:8082/actuator/health |
| Bot (health) | http://localhost:8081/health |
| PostgreSQL | `localhost:5433`, БД/пользователь `tutandtam` |

Демо-данные создаются автоматически при первом запуске (`SEED_DEMO_DATA=true`):

| Роль | Доступ |
|---|---|
| Менеджер | `manager@tutandtam.ru` / `manager123` |
| Гид | `guide@tutandtam.ru` / `guide123` |
| Турист | договор `CN-2026-001` (3 человека) или `CN-2026-002` |

Остановить: `docker compose down`. Удалить данные: `docker compose down -v`.

### Telegram-бот

1. Получите токен у [@BotFather](https://t.me/BotFather).
2. Впишите его в `.env`: `BOT_TOKEN=123456:AA...`, при желании задайте `BOT_SECRET`.
3. `docker compose up -d --build bot`.

Без токена бот не падает: он поднимает только HTTP-приёмник уведомлений и пишет сообщения в лог —
так стек можно демонстрировать без реального бота. Подробные сценарии — в разделе 7.

## 3. Архитектура

```text
                    ┌────────────────────────┐
   менеджер ───────▶│  frontend (nginx)      │
                    │  React + TS            │
                    └───────────┬────────────┘
                                │ /api (proxy)
                    ┌───────────▼────────────┐        ┌──────────────┐
   турист/гид ─────▶│  backend (Spring Boot) │───────▶│  PostgreSQL  │
      в Telegram    │  JWT, CRUD, XLSX,      │        │  (Flyway)    │
                    │  планировщик 30 мин    │        └──────────────┘
                    └───────┬───────────┬────┘
              HTTP notify   │           │ SMTP (через mailer)
                    ┌───────▼──────┐  ┌─▼─────────────┐
                    │  bot         │─▶│  mailer       │
                    │  aiogram 3   │  │  /send        │
                    └───────┬──────┘  └───────────────┘
                            │ Telegram Bot API
                            ▼
                        туристы и гиды
```

«Тонкие» клиенты: веб-кабинет, бот и почтовый сервис не хранят бизнес-данные — всё в сервере и БД.
Бот хранит только сессию `chat_id → JWT` в памяти процесса.

### Поток уведомлений

1. Планировщик (`ReminderScheduler`, раз в минуту) находит мероприятия, до которых ≤ 30 минут,
   собирает telegram-id и e-mail туристов групп этого тура и вызывает `NotificationGateway`.
2. `NotificationGateway` делает `POST {BOT_URL}/api/notify` с телом
   `{"kind", "text", "chatIds", "emails", "subject"}` и заголовком `X-Bot-Secret`.
3. Бот рассылает сообщения в Telegram; при наличии `emails` вызывает `mailer /send-bulk`
   (одно письмо каждому адресату группы).
4. Флаг `reminder_sent` в `tour_journal` защищает от повторной отправки.
5. Второй планировщик раз в 10 минут ищет туры с прошедшей `finish_date` и пустым
   `feedback_requested_at`, приглашает группу оставить отзыв и ставит флаг.

Если бот недоступен, уведомление пишется в лог и не ломает бизнес-операцию.

## 4. Соответствие техническому заданию

| Требование ТЗ | Реализация |
|---|---|
| Реестр текущих групп | `GET /api/manager/groups`, `groups/current`, CRUD + состав |
| Сбор контактов туристов в боте | авторизация по договору, меню, привязка `chat_id` |
| Информирование об изменениях программы | уведомление при `PUT /api/manager/tours/{id}` |
| Связь с гидом | `GET /api/tourists/me/guide-contact` → телефон и Telegram |
| Контроль программы тура | таймлайн с цветами green/red/blue/gray, словарь `JournalStatus` |
| Сбор обратной связи | `POST /api/tourists/me/feedback`, проверка «тур завершён», защита от дубля |
| Журнал поездки | CRUD `/api/manager/journal`, проверка дат и дублей |
| Отчётность за период | `/api/manager/reports/period` → `.xlsx` |
| Напоминание за 30 минут | `ReminderScheduler` → Telegram + письма всем туристам группы |
| Приглашение к отзыву после тура | `ReminderScheduler.sendFeedbackRequests` + флаг `feedback_requested_at` |
| Массовая рассылка гида | `POST /api/guides/me/broadcast` → бот |
| Авторизация менеджера/гида | email + BCrypt-пароль → JWT |
| Регистрация туриста по договору | `contract-check` → выбор участника → JWT |

## 5. API

Публичные: `/api/auth/**`, `/actuator/health`, Swagger. Остальное — JWT `Authorization: Bearer <token>`.

### Аутентификация

| Метод | Путь | Назначение |
|---|---|---|
| POST | `/api/auth/manager/login` | вход менеджера |
| POST | `/api/auth/guide/login` | вход гида |
| POST | `/api/auth/tourist/contract-check` | участники договора (до 8) |
| POST | `/api/auth/tourist/login` | вход выбранного туриста |
| GET | `/api/auth/tours` | публичный каталог активных туров |
| GET | `/api/auth/statuses` | словарь статусов журнала |

### Менеджер (`ROLE_MANAGER`)

| Метод | Путь |
|---|---|
| GET | `/api/manager/dashboard` |
| GET | `/api/manager/groups/current` |
| GET | `/api/manager/tours/{id}/timeline` |
| GET | `/api/manager/reports/tour/{id}` — `.xlsx` |
| GET | `/api/manager/reports/period?from=&to=&tourIds=` — `.xlsx` |
| GET/POST/PUT/DELETE | `/api/manager/tours`, `/tourists`, `/groups`, `/events`, `/journal` |
| GET/POST/PUT/DELETE | `/api/manager/groups/{groupId}/members` |
| GET | `/api/manager/guides` |
| GET | `/api/manager/support-tickets` |
| PATCH | `/api/manager/support-tickets/{id}/resolve` |

Списки поддерживают `q`, фильтры (`active`, `tourId`, `status`, `from`, `to`), `page`, `size`
и `sort=field,asc|desc` с белым списком полей. Формат страницы:
`{content, page, size, totalElements, totalPages, sort}`.

### Турист (`ROLE_TOURIST`, только «своё»)

`GET /api/tourists/me`, `/me/group`, `/me/tour`, `/me/guide-contact`, `/me/feedback`;
`POST /me/support` (202), `/me/feedback` (201), `/me/social-id` (204).

### Гид (`ROLE_GUIDE`)

`GET /api/guides/me/group`, `/me/tour`; `POST /me/broadcast`, `/me/social-id`.

Идентификатор пользователя берётся из JWT (`sub` = UUID), поэтому подставить чужой `socialId`
в URL нельзя — таких endpoint'ов больше нет.

## 6. Отчёты

Формируются Apache POI, отдаются как
`application/vnd.openxmlformats-officedocument.spreadsheetml.sheet` с именем файла.

- **По туру:** заголовок с названием, подзаголовок с датами и направлением,
  таблица «мероприятие / дата / статус» (статус подсвечен цветом).
- **За период:** заголовок со списком туров, подзаголовок с периодом,
  таблица «название тура / количество мероприятий / средняя оценка».

Период валидируется (`from ≤ to`), пустой список туров запрещён (`400`).

## 7. Telegram-бот

```text
/start
├── Посмотреть туры        — публичный каталог активных туров
└── Авторизация
    ├── Я турист           — номер договора → выбор себя → JWT + привязка chat_id
    │   └── меню: Моя группа · Мой тур · Связь с гидом ·
    │             Связь с менеджером · Обратная связь · Выйти
    └── Я гид              — почта + пароль → JWT + привязка chat_id
        └── меню: Моя группа · Мой тур · Массовая рассылка · Выйти
```

Детали:

- номер договора проверяется на сервере, в боте появляются кнопки участников (до 8);
- после входа бот вызывает `/me/social-id`, чтобы сервер знал, кому отправлять напоминания;
- поддержка: текст → `POST /me/support` → запись в БД + письмо менеджеру;
- отзыв: оценка 1–5 с валидацией, затем текст; сервер требует завершённый тур;
- рассылка гида уходит всем участникам его активной группы;
- `/logout` и кнопка «Выйти» очищают сессию.

Автоматические сообщения бот получает от сервера: напоминание за 30 минут (Telegram + e-mail),
приглашение оставить отзыв после окончания тура, изменения программы и рассылки гида.

## 8. Почтовый сервис

`POST /send {to, subject, text}` — одно письмо; `POST /send-bulk {recipients, subject, text}` —
пачка (напоминания группам). Если задан `SMTP_HOST`, письма уходят по SMTP, иначе dry-run:
они пишутся в лог и в `/data/outbox.log` (volume `outbox`). `GET /health` — статус.

`MAIL_TO_OVERRIDE` перенаправляет все письма на один адрес — удобно на защите проекта.

## 9. База данных

PostgreSQL 16, миграции Flyway (`V1__init_schema.sql`, `V2__tour_feedback_request.sql`),
в профиле `docker` включён `ddl-auto: validate`.

Таблицы: `contracts`, `member_list`, `tourists`, `guides`, `manager`, `tours`, `groups`,
`tourists_groups`, `events`, `tour_journal`, `feedback`, `support_tickets`.
Индексы — по связям (группа/турист, тур/журнал, статус обращений).

Демо-данные создаёт `DemoDataSeeder` (идемпотентно, только на пустой БД).

## 10. Разработка без Docker

```bash
# backend: H2 в памяти + H2-консоль
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# frontend: Vite с proxy /api → :8080
cd frontend && npm install && npm run dev

# bot
cd telegram-bot && python -m venv .venv && . .venv/Scripts/activate
pip install -r requirements.txt
set API_BASE_URL=http://localhost:8080 && python -m app.main
```

Переменные backend: `DB_URL`, `DB_USER`, `DB_PASSWORD`, `JWT_SECRET`, `JWT_EXPIRATION`,
`CORS_ALLOWED_ORIGINS`, `BOT_URL`, `BOT_SECRET`, `SEED_DEMO_DATA`, `FLYWAY_ENABLED`, `DDL_AUTO`.

## 11. Тесты

| Что | Команда | Результат |
|---|---|---|
| Backend (unit + `@SpringBootTest` + MockMvc) | `mvn test` | 33 теста |
| Frontend (Vitest + Testing Library) | `cd frontend && npm test` | 10 тестов |
| Сборка фронтенда | `cd frontend && npm run build` | OK |
| Бот (pytest, `httpx.MockTransport`) | `cd telegram-bot && pytest` | 9 тестов |
| Сквозной smoke API | `python scripts/smoke_backend.py http://localhost:8082` | 29 проверок |

Покрыто: вход всех ролей, 401/403/400/409, пагинация, поиск, CRUD туров, таймлайн и статусы,
XLSX и его MIME, период и его валидация, поддержка, запрет отзыва до конца тура,
уведомления (JSON-экранирование, e-mail группы, недоступный бот), напоминания и автозапрос отзыва,
сборка XLSX по структуре.

## 12. Безопасность

- JWT HS256, секрет из `JWT_SECRET` (проверяется длина ≥ 32 байт), срок 8 часов;
- BCrypt для паролей менеджера и гида;
- роли `MANAGER` / `GUIDE` / `TOURIST`, `@PreAuthorize` на контроллерах;
- турист и гид работают только с `/me`, подмена ID невозможна;
- CORS с явным списком origin (без `*`);
- H2-консоль закрыта вне профиля `dev`;
- ошибки валидации возвращаются с `fieldErrors`;
- секреты и пароли не хранятся в репозитории — только в `.env` / переменных окружения.

## 13. Известные ограничения

- сессия бота хранится в памяти: после рестарта нужна повторная авторизация (JWT живёт 8 ч);
- почтовый сервис не ставит письма в очередь и не повторяет отправку при ошибке SMTP;
- отчёт по туру не включает финансовые показатели — ТЗ их не описывает;
- для полноценного CI нужны Testcontainers/Playwright: они не включены, чтобы `mvn test`
  и `npm test` работали на машине без Docker-образов;
- макет Figma недоступен без авторизации, поэтому интерфейс собран по перечню экранов
  из `FRONTEND_FIGMA_BACKEND_PLAN.md` в собственной «экспедиционной» стилистике.

## 14. Аудит документации и исправленные расхождения

При сверке README и плана с кодом найдены и устранены расхождения:

| Было | Стало |
|---|---|
| README: Spring Boot 2.6.7 | фактически 4.1.2 (обновлён README) |
| JWT-subject — UUID, а endpoint'ы ждали `socialId` | переход на `/me`, subject = UUID |
| Нет CORS — фронтенд не мог войти | CORS с явным списком origin |
| Нет dashboard, фильтров и сортировки | `/dashboard`, `q`, фильтры, `sort` с whitelist |
| Статусы — «магические» числа | enum `JournalStatus` + `statusLabel`/`colorStatus` |
| Отчёты — CSV при требовании Excel | `.xlsx` через Apache POI |
| Поддержка и рассылка только в лог | обращение в БД + письмо, рассылка в Telegram |
| JWT есть, но ролей/проверок не было | `@PreAuthorize`, 401/403 в JSON |
| H2 + `ddl-auto: update` в любом профиле | Flyway + PostgreSQL в docker, validate |
| Нет демо-данных и Docker | сидер, Dockerfile'ы, compose, `.env.example` |
| Бот и почтовый сервис отсутствовали | `telegram-bot/` и `mailer/` с тестами |

Первичная версия README также утверждала, что «полного соответствия ТЗ нет» — этот раздел заменён
актуальным состоянием проекта.
