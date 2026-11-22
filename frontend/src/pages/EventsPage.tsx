import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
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
import { useDebounced } from "../lib/useDebounced";
import type { EventItem, EventPayload } from "../types";

const eventTypes = [
  { value: 0, label: "Трансфер" },
  { value: 1, label: "Экскурсия" },
  { value: 2, label: "Питание" },
  { value: 3, label: "Проживание" },
  { value: 4, label: "Активность" },
];

interface FormState {
  name: string;
  datetime: string;
  duration: string;
  type: string;
}

const emptyForm: FormState = { name: "", datetime: "", duration: "60", type: "1" };

export function EventsPage() {
  const [search, setSearch] = useState("");
  const q = useDebounced(search);
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<EventItem | null>(null);
  const [form, setForm] = useState<FormState>(emptyForm);
  const [formError, setFormError] = useState<string | null>(null);
  const [deleting, setDeleting] = useState<EventItem | null>(null);
  const queryClient = useQueryClient();
  const toast = useToast();

  const query = useQuery({
    queryKey: ["events", q, page],
    queryFn: () => api.events({ q, page, size: 12, sort: "datetime,desc" }),
  });

  const invalidate = () => queryClient.invalidateQueries({ queryKey: ["events"] });

  const save = useMutation({
    mutationFn: async () => {
      if (!form.name.trim() || !form.datetime) throw new ApiError("Заполните название и дату", 400);
      const payload: EventPayload = {
        name: form.name.trim(),
        datetime: fromLocalInput(form.datetime) as string,
        duration: Number(form.duration),
        type: Number(form.type),
      };
      return editing ? api.updateEvent(editing.id, payload) : api.createEvent(payload);
    },
    onSuccess: () => {
      toast.push(editing ? "Мероприятие обновлено" : "Мероприятие создано");
      setCreating(false);
      setEditing(null);
      setFormError(null);
      invalidate();
    },
    onError: (error) => setFormError(error instanceof ApiError ? error.message : "Не удалось сохранить"),
  });

  const remove = useMutation({
    mutationFn: (id: string) => api.deleteEvent(id),
    onSuccess: () => {
      toast.push("Мероприятие удалено");
      setDeleting(null);
      invalidate();
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось удалить", "error"),
  });

  const openCreate = () => {
    setForm({ ...emptyForm, datetime: toLocalInput(new Date().toISOString()) });
    setFormError(null);
    setCreating(true);
  };

  const openEdit = (event: EventItem) => {
    setForm({
      name: event.name,
      datetime: toLocalInput(event.datetime),
      duration: String(event.duration),
      type: String(event.type),
    });
    setFormError(null);
    setEditing(event);
  };

  const closeModal = () => {
    setCreating(false);
    setEditing(null);
    setFormError(null);
  };

  const modalOpen = creating || editing !== null;

  return (
    <Card
      title="Каталог мероприятий"
      subtitle="Мероприятия переиспользуются в разных турах через бортовой журнал."
      actions={<Button onClick={openCreate}>Новое мероприятие</Button>}
    >
      <div className="toolbar">
        <TextInput
          className="input toolbar__search"
          placeholder="Поиск по названию…"
          value={search}
          onChange={(event) => {
            setSearch(event.target.value);
            setPage(0);
          }}
        />
      </div>

      <PageState
        loading={query.isLoading}
        error={query.error ? (query.error as Error).message : null}
        empty={!query.data || query.data.content.length === 0}
        emptyText="Мероприятий нет. Добавьте первое."
      >
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Мероприятие</th>
                <th>Тип</th>
                <th>Дата и время</th>
                <th>Длительность</th>
                <th style={{ textAlign: "right" }}>Действия</th>
              </tr>
            </thead>
            <tbody>
              {query.data?.content.map((event) => (
                <tr key={event.id}>
                  <td className="table__title">{event.name}</td>
                  <td>
                    <StatusBadge color="neutral" label={event.typeLabel} />
                  </td>
                  <td>{formatDateTime(event.datetime)}</td>
                  <td className="table__muted">
                    {event.duration >= 60 ? `${Math.round(event.duration / 60)} ч` : `${event.duration} мин`}
                  </td>
                  <td>
                    <div className="table__actions">
                      <Button variant="subtle" size="sm" onClick={() => openEdit(event)}>
                        Изменить
                      </Button>
                      <Button variant="ghost" size="sm" onClick={() => setDeleting(event)}>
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
          title={editing ? "Редактировать мероприятие" : "Новое мероприятие"}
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
          <Field label="Название">
            <TextInput
              value={form.name}
              onChange={(event) => setForm({ ...form, name: event.target.value })}
              placeholder="Треккинг к водопаду"
            />
          </Field>
          <div className="form-grid">
            <Field label="Дата и время">
              <TextInput
                type="datetime-local"
                value={form.datetime}
                onChange={(event) => setForm({ ...form, datetime: event.target.value })}
              />
            </Field>
            <Field label="Длительность, мин">
              <TextInput
                type="number"
                min={0}
                value={form.duration}
                onChange={(event) => setForm({ ...form, duration: event.target.value })}
              />
            </Field>
            <div className="form-grid--full">
              <Field label="Тип">
                <Select value={form.type} onChange={(event) => setForm({ ...form, type: event.target.value })}>
                  {eventTypes.map((type) => (
                    <option key={type.value} value={type.value}>
                      {type.label}
                    </option>
                  ))}
                </Select>
              </Field>
            </div>
          </div>
        </Modal>
      )}

      {deleting && (
        <ConfirmDialog
          title={`Удалить «${deleting.name}»?`}
          text="Мероприятие, добавленное в журнал тура, удалить нельзя — сначала уберите его из программы."
          busy={remove.isPending}
          onConfirm={() => remove.mutate(deleting.id)}
          onClose={() => setDeleting(null)}
        />
      )}
    </Card>
  );
}
