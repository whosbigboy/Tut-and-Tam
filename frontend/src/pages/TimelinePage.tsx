import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link, useNavigate, useParams } from "react-router-dom";
import { api, ApiError } from "../api/client";
import { useToast } from "../components/Toast";
import { Button, Card, PageState, StatusBadge } from "../components/ui";
import { formatDate, formatDateTime, formatMoney, plural } from "../lib/format";

export function TimelinePage() {
  const { id = "" } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const toast = useToast();

  const tourQuery = useQuery({ queryKey: ["tour", id], queryFn: () => api.tour(id), enabled: Boolean(id) });
  const timelineQuery = useQuery({
    queryKey: ["timeline", id],
    queryFn: () => api.timeline(id),
    enabled: Boolean(id),
  });
  const journalQuery = useQuery({
    queryKey: ["journal", "tour", id],
    queryFn: () => api.journal({ tourId: id, size: 100, sort: "startDate,asc" }),
    enabled: Boolean(id),
  });

  const journalById = new Map((journalQuery.data?.content ?? []).map((entry) => [entry.id, entry]));

  const toggle = useMutation({
    mutationFn: async (point: { journalId: string; status: number }) => {
      const entry = journalById.get(point.journalId);
      if (!entry) throw new ApiError("Запись журнала не найдена", 404);
      return api.updateJournal(entry.id, {
        tourId: entry.tourId,
        eventId: entry.eventId,
        status: point.status,
        startDate: entry.startDate,
        finishDate: entry.finishDate,
      });
    },
    onSuccess: () => {
      toast.push("Статус мероприятия обновлён");
      queryClient.invalidateQueries({ queryKey: ["timeline", id] });
      queryClient.invalidateQueries({ queryKey: ["journal"] });
      queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось обновить", "error"),
  });

  const report = useMutation({
    mutationFn: () => api.tourReport(id),
    onSuccess: () => toast.push("Отчёт по туру скачан"),
    onError: (_error) => toast.push("Не удалось сформировать отчёт", "error"),
  });

  const tour = tourQuery.data;
  const timeline = timelineQuery.data;

  return (
    <>
      <Card
        title={tour ? tour.name : "Карта приключений"}
        subtitle={
          tour
            ? `${tour.direction ?? "Направление не указано"} · ${formatDate(tour.startDate)} — ${formatDate(
                tour.finishDate,
              )} · ${formatMoney(tour.price)}`
            : undefined
        }
        actions={
          <>
            <Link className="btn btn--subtle btn--sm" to="/tours">
              ← К реестру
            </Link>
            <Link className="btn btn--subtle btn--sm" to="/journal">
              Журнал
            </Link>
            <Button size="sm" onClick={() => report.mutate()} disabled={report.isPending}>
              Скачать отчёт
            </Button>
          </>
        }
      >
        <div className="toolbar" style={{ marginBottom: 6 }}>
          <span className="badge badge--green">в плане</span>
          <span className="badge badge--blue">пройдено</span>
          <span className="badge badge--red">просрочено</span>
          <span className="badge badge--gray">отменено</span>
          <div className="toolbar__spacer" />
          <span className="pagination__info">
            {timeline ? `${timeline.points.length} ${plural(timeline.points.length, "точка", "точки", "точек")} маршрута` : ""}
          </span>
        </div>

        <PageState
          loading={timelineQuery.isLoading}
          error={timelineQuery.error ? (timelineQuery.error as Error).message : null}
          empty={!timeline || timeline.points.length === 0}
          emptyText="Программа пуста. Добавьте мероприятия в бортовом журнале."
        >
          <div className="timeline">
            {timeline?.points.map((point, index) => {
              const entry = journalById.get(point.journalId);
              const done = point.colorStatus === "blue";
              return (
                <div className={`timeline__item timeline--${point.colorStatus}`} key={point.journalId}>
                  <span className="timeline__dot" />
                  {index < (timeline?.points.length ?? 0) - 1 && <span className="timeline__connector" />}
                  <div className="timeline__card">
                    <div className="timeline__meta">
                      <span className="pagination__info">Шаг {index + 1}</span>
                      <StatusBadge color={point.colorStatus} label={point.statusLabel} />
                    </div>
                    <p className="timeline__name">{point.eventName}</p>
                    <p className="timeline__date">{formatDateTime(point.eventDate)}</p>
                    {entry?.eventName && entry.finishDate && (
                      <p className="timeline__date">до {formatDateTime(entry.finishDate)}</p>
                    )}
                    <div className="timeline__actions">
                      <Button
                        variant="subtle"
                        size="sm"
                        disabled={toggle.isPending || !entry}
                        onClick={() => toggle.mutate({ journalId: point.journalId, status: done ? 0 : 1 })}
                      >
                        {done ? "Вернуть в план" : "Отметить пройденным"}
                      </Button>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        </PageState>
      </Card>

      <Card title="Программа тура" subtitle="Полный список мероприятий с датами и статусами">
        <PageState
          loading={journalQuery.isLoading}
          empty={!journalQuery.data || journalQuery.data.content.length === 0}
          emptyText="Пока нет ни одного мероприятия."
        >
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Мероприятие</th>
                  <th>Дата</th>
                  <th>Статус</th>
                  <th>Напоминание</th>
                </tr>
              </thead>
              <tbody>
                {journalQuery.data?.content.map((entry) => (
                  <tr key={entry.id}>
                    <td className="table__title">{entry.eventName}</td>
                    <td className="table__muted">{formatDateTime(entry.startDate)}</td>
                    <td>
                      <StatusBadge color={entry.colorStatus} label={entry.statusLabel} />
                    </td>
                    <td className="table__muted">{entry.reminderSent ? "отправлено" : "ожидает"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </PageState>
        <div className="actions-row">
          <Button variant="ghost" size="sm" onClick={() => navigate("/journal")}>
            Управлять журналом
          </Button>
        </div>
      </Card>
    </>
  );
}
