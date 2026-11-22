import { useState } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { api, ApiError } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { useToast } from "../components/Toast";
import { Button, Card, Field, PageState, StatusBadge } from "../components/ui";
import { formatDate, formatDateTime, initials, plural } from "../lib/format";
import type { TourInfo } from "../types";

export function MyTripPage() {
  const { role, session } = useAuth();
  const isGuide = role === "GUIDE";

  const tourQuery = useQuery({
    queryKey: ["my-tour", role],
    queryFn: () => (isGuide ? api.guideTour() : api.myTour()),
  });
  const groupQuery = useQuery({
    queryKey: ["my-group", role],
    queryFn: () => (isGuide ? api.guideGroup() : api.myGroup()),
  });
  const contactQuery = useQuery({
    queryKey: ["my-guide-contact"],
    queryFn: api.guideContact,
    enabled: !isGuide,
    retry: false,
  });

  return (
    <>
      <section className="hero">
        <p className="hero__kicker">{isGuide ? "Гид на маршруте" : "Ваша поездка"}</p>
        <h2>
          {tourQuery.data?.tourName ?? "Загружаем маршрут…"}
        </h2>
        <p>
          {tourQuery.data
            ? `${tourQuery.data.direction ?? "Направление уточняется"} · ${formatDate(
                tourQuery.data.startDate,
              )} — ${formatDate(tourQuery.data.finishDate)}`
            : "Подтягиваем программу из штаба экспедиций."}
        </p>
        {tourQuery.data && (
          <div className="progress" style={{ maxWidth: 360 }}>
            <div className="progress__bar" style={{ width: `${tourQuery.data.progressPercent}%` }} />
          </div>
        )}
        {tourQuery.data && (
          <p style={{ marginTop: 8 }}>Пройдено {tourQuery.data.progressPercent}% программы</p>
        )}
      </section>

      <div className="grid-2">
        <div>
          <Card
            title="Программа"
            subtitle="Статусы обновляет гид и менеджер; напоминания приходят в Telegram за 30 минут."
          >
            <PageState
              loading={tourQuery.isLoading}
              error={tourQuery.error ? (tourQuery.error as Error).message : null}
              empty={!tourQuery.data || tourQuery.data.events.length === 0}
              emptyText="Программа пока не опубликована."
            >
              <div>
                {tourQuery.data?.nextEvent && (
                  <div className="contact-card" style={{ marginBottom: 14 }}>
                    <span className="contact-card__avatar">→</span>
                    <div>
                      <p className="field__label">Следующее мероприятие</p>
                      <p style={{ fontWeight: 600 }}>{tourQuery.data.nextEvent.eventName}</p>
                      <p className="muted">{formatDateTime(tourQuery.data.nextEvent.eventDate)}</p>
                    </div>
                  </div>
                )}
                {tourQuery.data?.events.map((event, index) => (
                  <div className="trip-event" key={`${event.eventName}-${index}`}>
                    <div className="trip-event__time">
                      {event.eventDate
                        ? new Date(event.eventDate).toLocaleTimeString("ru-RU", {
                            hour: "2-digit",
                            minute: "2-digit",
                          })
                        : "—"}
                    </div>
                    <div className="trip-event__main">
                      <p className="trip-event__name">{event.eventName}</p>
                      <p className="list__meta">{formatDate(event.eventDate)}</p>
                    </div>
                    <StatusBadge color={event.colorStatus} label={event.statusLabel} />
                  </div>
                ))}
              </div>
            </PageState>
          </Card>

          {isGuide ? <BroadcastCard /> : <FeedbackCard tour={tourQuery.data} />}
        </div>

        <div>
          <Card title="Моя группа" subtitle="Состав группы и количество участников">
            <PageState
              loading={groupQuery.isLoading}
              error={groupQuery.error ? (groupQuery.error as Error).message : null}
              empty={!groupQuery.data}
              emptyText="Группа не назначена."
            >
              {groupQuery.data && (
                <>
                  <p className="section-title__kicker">{groupQuery.data.groupName}</p>
                  <p className="stat__value" style={{ fontSize: 26 }}>
                    {groupQuery.data.participants}{" "}
                    {plural(groupQuery.data.participants, "турист", "туриста", "туристов")}
                  </p>
                  <div className="list" style={{ marginTop: 10 }}>
                    {groupQuery.data.members.map((member) => (
                      <div className="list__row" key={member.touristId}>
                        <span className="avatar" style={{ width: 32, height: 32, fontSize: 11 }}>
                          {initials(member.fio)}
                        </span>
                        <p className="list__title">{member.fio}</p>
                      </div>
                    ))}
                  </div>
                </>
              )}
            </PageState>
          </Card>

          {!isGuide && (
            <Card title="Связь с гидом" subtitle="Телефон и Telegram гида вашей группы">
              {contactQuery.isLoading && <p className="muted">Загружаем…</p>}
              {contactQuery.isError && <p className="muted">Гид пока не назначен.</p>}
              {contactQuery.data && (
                <div className="contact-card">
                  <span className="contact-card__avatar">{initials(contactQuery.data.guideFio)}</span>
                  <div>
                    <p style={{ fontWeight: 600 }}>{contactQuery.data.guideFio}</p>
                    <p className="muted">{contactQuery.data.guidePhone ?? "телефон не указан"}</p>
                    <p className="muted">
                      {contactQuery.data.guideSocialId
                        ? `Telegram id: ${contactQuery.data.guideSocialId}`
                        : "Telegram ещё не привязан"}
                    </p>
                  </div>
                </div>
              )}
              <SupportCard />
            </Card>
          )}

          {isGuide && (
            <Card title="Подсказка" subtitle="Как проходит смена">
              <ul className="muted" style={{ paddingLeft: 18, margin: 0, lineHeight: 1.9 }}>
                <li>Статусы мероприятий отмечайте сразу после проведения.</li>
                <li>Рассылка уходит всем туристам группы через бота.</li>
                <li>Поддержка туристов приходит менеджеру на почту и в кабинет.</li>
              </ul>
            </Card>
          )}
        </div>
      </div>

      <p className="pagination__info" style={{ marginTop: 16 }}>
        Вы вошли как {session?.fio}. Все действия доступны и в Telegram-боте.
      </p>
    </>
  );
}

function BroadcastCard() {
  const [message, setMessage] = useState("");
  const toast = useToast();
  const mutation = useMutation({
    mutationFn: () => api.broadcast(message.trim()),
    onSuccess: (result) => {
      toast.push(`Сообщение отправлено ${result.recipients} туристам`);
      setMessage("");
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось отправить", "error"),
  });

  return (
    <Card title="Массовая рассылка" subtitle="Уйдёт всем туристам группы с подписью гида">
      <Field label="Текст сообщения">
        <textarea
          className="input"
          value={message}
          onChange={(event) => setMessage(event.target.value)}
          placeholder="Завтра сбор в 8:30 у ресепшена, возьмите тёплые вещи."
        />
      </Field>
      <div className="actions-row">
        <Button onClick={() => mutation.mutate()} disabled={mutation.isPending || message.trim().length === 0}>
          {mutation.isPending ? "Отправляем…" : "Отправить группе"}
        </Button>
      </div>
    </Card>
  );
}

function SupportCard() {
  const [message, setMessage] = useState("");
  const toast = useToast();
  const mutation = useMutation({
    mutationFn: () => api.sendSupport(message.trim()),
    onSuccess: () => {
      toast.push("Обращение отправлено менеджеру");
      setMessage("");
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось отправить", "error"),
  });

  return (
    <div style={{ marginTop: 16 }}>
      <Field label="Написать менеджеру">
        <textarea
          className="input"
          value={message}
          onChange={(event) => setMessage(event.target.value)}
          placeholder="Опишите проблему: трансфер, проживание, самочувствие…"
        />
      </Field>
      <div className="actions-row">
        <Button variant="ghost" onClick={() => mutation.mutate()} disabled={mutation.isPending || !message.trim()}>
          {mutation.isPending ? "Отправляем…" : "Отправить в поддержку"}
        </Button>
      </div>
    </div>
  );
}

function FeedbackCard({ tour }: { tour: TourInfo | undefined }) {
  const [rating, setRating] = useState("5");
  const [text, setText] = useState("");
  const toast = useToast();
  const finished = tour?.finishDate ? new Date(tour.finishDate) < new Date() : !tour?.active;

  const mutation = useMutation({
    mutationFn: () => api.sendFeedback(tour!.tourId, Number(rating), text.trim()),
    onSuccess: () => {
      toast.push("Спасибо за отзыв!");
      setText("");
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось отправить отзыв", "error"),
  });

  if (!tour) return null;

  return (
    <Card
      title="Обратная связь"
      subtitle={finished ? "Тур завершён — поделитесь впечатлениями" : `Отзыв станет доступен после ${formatDate(tour.finishDate)}`}
    >
      <div className="form-grid">
        <Field label="Оценка">
          <select
            className="input input--select"
            value={rating}
            onChange={(event) => setRating(event.target.value)}
            disabled={!finished}
          >
            {[5, 4, 3, 2, 1].map((value) => (
              <option key={value} value={value}>
                {value} — {value === 5 ? "восторг" : value >= 4 ? "хорошо" : value === 3 ? "нормально" : "плохо"}
              </option>
            ))}
          </select>
        </Field>
      </div>
      <Field label="Отзыв">
        <textarea
          className="input"
          value={text}
          onChange={(event) => setText(event.target.value)}
          placeholder="Что понравилось, что улучшить"
          disabled={!finished}
        />
      </Field>
      <div className="actions-row">
        <Button
          onClick={() => mutation.mutate()}
          disabled={!finished || mutation.isPending || text.trim().length === 0}
        >
          {mutation.isPending ? "Отправляем…" : "Отправить отзыв"}
        </Button>
      </div>
    </Card>
  );
}
