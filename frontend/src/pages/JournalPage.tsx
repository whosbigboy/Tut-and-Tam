import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Link } from "react-router-dom";
import { api, ApiError } from "../api/client";
import { useToast } from "../components/Toast";
import {
  Button,
  Card,
  ConfirmDialog,
  Field,
  Modal,
  PageState,
  Pagination,
  Select,
  StatusBadge,
  TextInput,
} from "../components/ui";
import { formatDateTime, fromLocalInput, toLocalInput } from "../lib/format";
import type { JournalEntry, JournalPayload } from "../types";

interface FormState {
  tourId: string;
  eventId: string;
  status: string;
  startDate: string;
  finishDate: string;
}

const emptyForm: FormState = { tourId: "", eventId: "", status: "0", startDate: "", finishDate: "" };

const statuses = [
  { code: "0", label: "В плане" },
  { code: "1", label: "Пройдено" },
  { code: "2", label: "Просрочено" },
  { code: "3", label: "Отменено" },
];

export function JournalPage() {
  const [tourFilter, setTourFilter] = useState("");
  const [statusFilter, setStatusFilter] = useState("");
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<JournalEntry | null>(null);
  const [form, setForm] = useState<FormState>(emptyForm);
  const [formError, setFormError] = useState<string | null>(null);
  const [deleting, setDeleting] = useState<JournalEntry | null>(null);
  const queryClient = useQueryClient();
  const toast = useToast();

  const toursQuery = useQuery({
    queryKey: ["tours", "all"],
    queryFn: () => api.tours({ size: 100, sort: "name,asc" }),
  });
  const eventsQuery = useQuery({
    queryKey: ["events", "all"],
    queryFn: () => api.events({ size: 100, sort: "datetime,asc" }),
  });

  const query = useQuery({
    queryKey: ["journal", tourFilter, statusFilter, page],
    queryFn: () =>
      api.journal({
        tourId: tourFilter || undefined,
        status: statusFilter === "" ? null : Number(statusFilter),
        page,
        size: 12,
        sort: "startDate,desc",
      }),
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ["journal"] });
    queryClient.invalidateQueries({ queryKey: ["timeline"] });
    queryClient.invalidateQueries({ queryKey: ["dashboard"] });
  };

  const save = useMutation({
    mutationFn: async () => {
      if (!form.tourId || !form.eventId || !form.startDate) {
        throw new ApiError("Выберите тур, мероприятие и дату начала", 400);
      }
      const payload: JournalPayload = {
        tourId: form.tourId,
        eventId: form.eventId,
        status: Number(form.status),
        startDate: fromLocalInput(form.startDate) as string,
        finishDate: fromLocalInput(form.finishDate),
      };
      if (payload.finishDate && new Date(payload.finishDate) < new Date(payload.startDate)) {
        throw new ApiError("Дата окончания не может быть раньше начала", 400);
      }
      return editing ? api.updateJournal(editing.id, payload) : api.createJournal(payload);
    },
    onSuccess: () => {
      toast.push(editing ? "Запись журнала обновлена" : "Мероприятие добавлено в программу");
      setCreating(false);
      setEditing(null);
      setFormError(null);
      invalidate();
    },
    onError: (error) =>
      setFormError(error instanceof ApiError ? error.message : "Не удалось сохранить запись"),
  });

  const remove = useMutation({
    mutationFn: (id: string) => api.deleteJournal(id),
    onSuccess: () => {
      toast.push("Запись удалена");
      setDeleting(null);
      invalidate();
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось удалить", "error"),
  });

  const openCreate = () => {
    setForm({
      ...emptyForm,
      tourId: tourFilter,
      startDate: toLocalInput(new Date().toISOString()),
    });
    setFormError(null);
    setCreating(true);
  };

  const openEdit = (entry: JournalEntry) => {
    setForm({
      tourId: entry.tourId,
      eventId: entry.eventId,
      status: String(entry.status),
      startDate: toLocalInput(entry.startDate),
      finishDate: toLocalInput(entry.finishDate),
    });
    setFormError(null);
    setEditing(entry);
  };

  const closeModal = () => {
    setCreating(false);
    setEditing(null);
    setFormError(null);
  };

  const modalOpen = creating || editing !== null;

  return (
    <Card
      title="Бортовой журнал"
      subtitle="Связь тура с мероприятиями: даты, статусы, напоминания за 30 минут."
      actions={<Button onClick={openCreate}>Добавить в программу</Button>}
    >
      <div className="toolbar">
        <Select
          value={tourFilter}
          onChange={(event) => {
            setTourFilter(event.target.value);
            setPage(0);
          }}
          style={{ maxWidth: 300 }}
        >
          <option value="">Все туры</option>
          {toursQuery.data?.content.map((tour) => (
            <option key={tour.id} value={tour.id}>
              {tour.name}
            </option>
          ))}
        </Select>
        <Select
          value={statusFilter}
          onChange={(event) => {
            setStatusFilter(event.target.value);
            setPage(0);
          }}
          style={{ maxWidth: 190 }}
        >
          <option value="">Все статусы</option>
          {statuses.map((status) => (
            <option key={status.code} value={status.code}>
              {status.label}
            </option>
          ))}
        </Select>
        <div className="toolbar__spacer" />
        {tourFilter && (
          <Link className="btn btn--subtle btn--sm" to={`/tours/${tourFilter}`}>
            Карта приключений →
          </Link>
        )}
      </div>

      <PageState
        loading={query.isLoading}
        error={query.error ? (query.error as Error).message : null}
        empty={!query.data || query.data.content.length === 0}
        emptyText="Записей нет. Добавьте мероприятие в программу тура."
      >
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Мероприятие</th>
                <th>Тур</th>
                <th>Начало</th>
                <th>Окончание</th>
                <th>Статус</th>
                <th style={{ textAlign: "right" }}>Действия</th>
              </tr>
            </thead>
            <tbody>
              {query.data?.content.map((entry) => (
                <tr key={entry.id}>
                  <td>
                    <div className="table__primary">
                      <span className="table__title">{entry.eventName ?? "Мероприятие"}</span>
                      <span className="table__muted">{entry.eventDate ? formatDateTime(entry.eventDate) : ""}</span>
                    </div>
                  </td>
                  <td className="table__muted">{entry.tourName}</td>
                  <td>{formatDateTime(entry.startDate)}</td>
                  <td className="table__muted">{entry.finishDate ? formatDateTime(entry.finishDate) : "—"}</td>
                  <td>
                    <StatusBadge color={entry.colorStatus} label={entry.statusLabel} />
                  </td>
                  <td>
                    <div className="table__actions">
                      <Button variant="subtle" size="sm" onClick={() => openEdit(entry)}>
                        Изменить
                      </Button>
                      <Button variant="ghost" size="sm" onClick={() => setDeleting(entry)}>
                        Удалить
                      </Button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {query.data && (
          <Pagination
            page={query.data.page}
            totalPages={query.data.totalPages}
            totalElements={query.data.totalElements}
            onPage={setPage}
          />
        )}
      </PageState>

      {modalOpen && (
        <Modal
          title={editing ? "Изменить запись журнала" : "Новое мероприятие в программе"}
          subtitle="Время напоминания рассчитывается от даты начала"
          onClose={closeModal}
          footer={
            <>
              <Button variant="ghost" onClick={closeModal} disabled={save.isPending}>
                Отмена
              </Button>
              <Button onClick={() => save.mutate()} disabled={save.isPending}>
                {save.isPending ? "Сохраняем…" : "Сохранить"}
              </Button>
            </>
          }
        >
          {formError && <div className="login__error">{formError}</div>}
          <div className="form-grid">
            <div className="form-grid--full">
              <Field label="Тур">
                <Select value={form.tourId} onChange={(event) => setForm({ ...form, tourId: event.target.value })}>
                  <option value="">Выберите тур</option>
                  {toursQuery.data?.content.map((tour) => (
                    <option key={tour.id} value={tour.id}>
                      {tour.name}
                    </option>
                  ))}
                </Select>
              </Field>
            </div>
            <div className="form-grid--full">
              <Field label="Мероприятие" hint="Мероприятия создаются в разделе «Мероприятия».">
                <Select
                  value={form.eventId}
                  onChange={(changeEvent) => {
                    const selectedEvent = eventsQuery.data?.content.find(
                      (item) => item.id === changeEvent.target.value,
                    );
                    setForm({
                      ...form,
                      eventId: changeEvent.target.value,
                      startDate: selectedEvent ? toLocalInput(selectedEvent.datetime) : form.startDate,
                    });
                  }}
                >
                  <option value="">Выберите мероприятие</option>
                  {eventsQuery.data?.content.map((event) => (
                    <option key={event.id} value={event.id}>
                      {event.name} · {formatDateTime(event.datetime)}
                    </option>
                  ))}
                </Select>
              </Field>
            </div>
            <Field label="Начало">
              <TextInput
                type="datetime-local"
                value={form.startDate}
                onChange={(event) => setForm({ ...form, startDate: event.target.value })}
              />
            </Field>
            <Field label="Окончание" hint="Необязательно">
              <TextInput
                type="datetime-local"
                value={form.finishDate}
                onChange={(event) => setForm({ ...form, finishDate: event.target.value })}
              />
            </Field>
            <Field label="Статус">
              <Select value={form.status} onChange={(event) => setForm({ ...form, status: event.target.value })}>
                {statuses.map((status) => (
                  <option key={status.code} value={status.code}>
                    {status.label}
                  </option>
                ))}
              </Select>
            </Field>
          </div>
        </Modal>
      )}

      {deleting && (
        <ConfirmDialog
          title="Удалить запись журнала?"
          text={`Мероприятие «${deleting.eventName ?? ""}» будет удалено из программы тура.`}
          busy={remove.isPending}
          onConfirm={() => remove.mutate(deleting.id)}
          onClose={() => setDeleting(null)}
        />
      )}
    </Card>
  );
}
