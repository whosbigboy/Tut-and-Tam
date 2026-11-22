import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { api } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { Card, PageState, StatusBadge } from "../components/ui";
import { daysUntil, formatDateTime, formatDay, plural } from "../lib/format";

export function DashboardPage() {
  const { session } = useAuth();
  const query = useQuery({ queryKey: ["dashboard"], queryFn: api.dashboard });
  const data = query.data;

  return (
    <>
      <section className="hero">
        <p className="hero__kicker">Смена на связи</p>
        <h2>
          {greeting()}, {session?.fio?.split(" ")[0] || "коллега"}
        </h2>
        <p>
          {data
            ? `${data.activeTours} ${plural(data.activeTours, "активный тур", "активных тура", "активных туров")}, ` +
              `${data.currentGroups} ${plural(data.currentGroups, "группа", "группы", "групп")} на маршруте. ` +
              `Сегодня ${data.eventsToday} ${plural(data.eventsToday, "мероприятие", "мероприятия", "мероприятий")}.`
            : "Собираем сводку по экспедициям…"}
        </p>
        <div className="hero__actions">
          <Link className="btn btn--primary btn--md" to="/tours">
            Открыть экспедиции
          </Link>
          <Link className="btn btn--ghost btn--md" to="/reports">
            Сформировать отчёт
          </Link>
          <Link className="btn btn--ghost btn--md" to="/support">
            Поддержка{data && data.openSupportTickets > 0 ? ` · ${data.openSupportTickets}` : ""}
          </Link>
        </div>
      </section>

      <div className="stats">
        <Stat label="Активные туры" value={data ? String(data.activeTours) : "—"} hint="в продаже" />
        <Stat label="Группы на маршруте" value={data ? String(data.currentGroups) : "—"} hint="сейчас в поездке" />
        <Stat label="Туристы в базе" value={data ? String(data.tourists) : "—"} hint="всего контактов" />
        <Stat
          label="Средняя оценка"
          value={data ? data.averageRating.toFixed(2) : "—"}
          hint="по отзывам после туров"
        />
        <Stat
          label="Открытые обращения"
          value={data ? String(data.openSupportTickets) : "—"}
          hint="из бота поддержки"
        />
      </div>

      <div className="grid-2">
        <div>
          <Card
            title="Группы на маршруте"
            subtitle="Активные туры, по которым уже сформированы группы"
            actions={
              <Link className="btn btn--subtle btn--sm" to="/groups">
                Все группы
              </Link>
            }
          >
            <PageState
              loading={query.isLoading}
              error={query.error ? (query.error as Error).message : null}
              empty={!data || data.groups.length === 0}
              emptyText="Активных групп нет. Создайте группу и привяжите тур."
            >
              <div className="list">
                {data?.groups.map((group) => (
                  <div className="list__row" key={group.groupId}>
                    <span className="avatar" style={{ background: "#e3efe8" }}>
                      {group.groupName.slice(0, 1)}
                    </span>
                    <div className="list__main">
                      <p className="list__title">{group.groupName}</p>
                      <p className="list__meta">{group.tourName}</p>
                    </div>
                    <span className="list__value">{group.participants}</span>
                    <span className="list__meta">
                      {plural(group.participants, "турист", "туриста", "туристов")}
                    </span>
                  </div>
                ))}
              </div>
            </PageState>
          </Card>

          <Card title="Ближайшие мероприятия" subtitle="Программа туров на ближайшие дни">
            <PageState
              loading={query.isLoading}
              empty={!data || data.upcomingEvents.length === 0}
              emptyText="В ближайшее время мероприятий нет."
            >
              <div className="list">
                {data?.upcomingEvents.map((event) => (
                  <div className="list__row" key={event.journalId}>
                    <div style={{ minWidth: 62 }}>
                      <p className="list__value" style={{ fontSize: 15 }}>
                        {formatDay(event.startsAt)}
                      </p>
                      <p className="list__meta">
                        {event.startsAt
                          ? new Date(event.startsAt).toLocaleTimeString("ru-RU", {
                              hour: "2-digit",
                              minute: "2-digit",
                            })
                          : ""}
                      </p>
                    </div>
                    <div className="list__main">
                      <p className="list__title">{event.eventName}</p>
                      <p className="list__meta">{event.tourName}</p>
                    </div>
                    <StatusBadge color={event.colorStatus} label={eventLabel(event.colorStatus)} />
                  </div>
                ))}
              </div>
            </PageState>
          </Card>
        </div>

        <div>
          <Card
            title="Обращения в поддержку"
            subtitle="Сообщения туристов из Telegram-бота"
            actions={
              <Link className="btn btn--subtle btn--sm" to="/support">
                Все
              </Link>
            }
          >
            <PageState
              loading={query.isLoading}
              empty={!data || data.latestSupportTickets.length === 0}
              emptyText="Обращений нет — всё спокойно."
            >
              <div className="list">
                {data?.latestSupportTickets.map((ticket) => (
                  <div className="list__row" key={ticket.id}>
                    <div className="list__main">
                      <p className="list__title">{ticket.touristFio ?? "Турист"}</p>
                      <p className="list__meta">{ticket.message}</p>
                      <p className="list__meta">{formatDateTime(ticket.createdAt)}</p>
                    </div>
                    <StatusBadge
                      color={ticket.status === "NEW" ? "accent" : "gray"}
                      label={ticket.status === "NEW" ? "Новое" : "Закрыто"}
                    />
                  </div>
                ))}
              </div>
            </PageState>
          </Card>

          <Card title="Скоро выезд" subtitle="Туры, до старта которых осталось меньше двух недель">
            <UpcomingTours />
          </Card>
        </div>
      </div>
    </>
  );
}

function UpcomingTours() {
  const query = useQuery({
    queryKey: ["tours", "dashboard"],
    queryFn: () => api.tours({ active: true, size: 100, sort: "startDate,asc" }),
  });
  const tours = (query.data?.content ?? []).filter((tour) => {
    const days = daysUntil(tour.startDate);
    return days !== null && days >= 0 && days <= 14;
  });

  return (
    <PageState
      loading={query.isLoading}
      empty={tours.length === 0}
      emptyText="Ближайших выездов нет."
    >
      <div className="list">
        {tours.map((tour) => (
          <div className="list__row" key={tour.id}>
            <div className="list__main">
              <p className="list__title">{tour.name}</p>
              <p className="list__meta">
                {tour.direction ?? "Направление не указано"} · {formatDay(tour.startDate)}
              </p>
            </div>
            <span className="badge badge--accent">
              через {daysUntil(tour.startDate)} {plural(daysUntil(tour.startDate) ?? 0, "день", "дня", "дней")}
            </span>
          </div>
        ))}
      </div>
    </PageState>
  );
}

function Stat({ label, value, hint }: { label: string; value: string; hint: string }) {
  return (
    <div className="stat">
      <p className="stat__label">{label}</p>
      <p className="stat__value">{value}</p>
      <p className="stat__hint">{hint}</p>
    </div>
  );
}

function eventLabel(color: string): string {
  switch (color) {
    case "blue":
      return "Пройдено";
    case "red":
      return "Просрочено";
    case "gray":
      return "Отменено";
    default:
      return "В плане";
  }
}

function greeting(): string {
  const hour = new Date().getHours();
  if (hour < 5) return "Доброй ночи";
  if (hour < 12) return "Доброе утро";
  if (hour < 18) return "Добрый день";
  return "Добрый вечер";
}
