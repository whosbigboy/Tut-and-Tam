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
  TextInput,
} from "../components/ui";
import { formatDate, formatMoney, fromLocalInput, toLocalInput } from "../lib/format";
import { useDebounced } from "../lib/useDebounced";
import type { Tour, TourPayload } from "../types";

interface FormState {
  name: string;
  direction: string;
  description: string;
  price: string;
  capacity: string;
  startDate: string;
  finishDate: string;
  active: boolean;
}

const emptyForm: FormState = {
  name: "",
  direction: "",
  description: "",
  price: "",
  capacity: "",
  startDate: "",
  finishDate: "",
  active: true,
};

function toForm(tour: Tour): FormState {
  return {
    name: tour.name,
    direction: tour.direction ?? "",
    description: tour.description ?? "",
    price: tour.price === null || tour.price === undefined ? "" : String(tour.price),
    capacity: tour.capacity === null || tour.capacity === undefined ? "" : String(tour.capacity),
    startDate: toLocalInput(tour.startDate),
    finishDate: toLocalInput(tour.finishDate),
    active: Boolean(tour.active),
  };
}

function toPayload(form: FormState): TourPayload {
  return {
    name: form.name.trim(),
    direction: form.direction.trim() || null,
    description: form.description.trim() || null,
    price: form.price === "" ? null : Number(form.price),
    capacity: form.capacity === "" ? null : Number(form.capacity),
    startDate: fromLocalInput(form.startDate),
    finishDate: fromLocalInput(form.finishDate),
    active: form.active,
  };
}

export function ToursPage() {
  const [search, setSearch] = useState("");
  const q = useDebounced(search);
  const [activeFilter, setActiveFilter] = useState<string>("");
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<Tour | null>(null);
  const [creating, setCreating] = useState(false);
  const [form, setForm] = useState<FormState>(emptyForm);
  const [formError, setFormError] = useState<string | null>(null);
  const [deleting, setDeleting] = useState<Tour | null>(null);
  const queryClient = useQueryClient();
  const toast = useToast();

  const query = useQuery({
    queryKey: ["tours", q, activeFilter, page],
    queryFn: () =>
      api.tours({
        q,
        active: activeFilter === "" ? null : activeFilter === "true",
        page,
        size: 10,
        sort: "startDate,desc",
      }),
  });

  const invalidate = () => queryClient.invalidateQueries({ queryKey: ["tours"] });

  const save = useMutation({
    mutationFn: async () => {
      const payload = toPayload(form);
      if (!payload.name) throw new ApiError("Укажите название тура", 400);
      if (payload.startDate && payload.finishDate && new Date(payload.finishDate) < new Date(payload.startDate)) {
        throw new ApiError("Дата окончания не может быть раньше даты начала", 400);
      }
      return editing ? api.updateTour(editing.id, payload) : api.createTour(payload);
    },
    onSuccess: () => {
      toast.push(editing ? "Тур обновлён, туристы получат уведомление" : "Тур создан");
      setCreating(false);
      setEditing(null);
      setFormError(null);
      invalidate();
    },
    onError: (error) => {
      if (error instanceof ApiError) {
        setFormError(error.message);
      } else {
        setFormError("Не удалось сохранить тур");
      }
    },
  });

  const remove = useMutation({
    mutationFn: (id: string) => api.deleteTour(id),
    onSuccess: () => {
      toast.push("Тур удалён");
      setDeleting(null);
      invalidate();
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось удалить тур", "error"),
  });

  const report = useMutation({
    mutationFn: (id: string) => api.tourReport(id),
    onSuccess: () => toast.push("Отчёт скачан"),
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Ошибка отчёта", "error"),
  });

  const openCreate = () => {
    setForm(emptyForm);
    setFormError(null);
    setCreating(true);
  };

  const openEdit = (tour: Tour) => {
    setForm(toForm(tour));
    setFormError(null);
    setEditing(tour);
  };

  const closeModal = () => {
    setCreating(false);
    setEditing(null);
    setFormError(null);
  };

  const modalOpen = creating || editing !== null;

  return (
    <Card
      title="Реестр экспедиций"
      subtitle="Создавайте туры, задавайте даты и стоимость, следите за группами и программой."
      actions={
        <Button onClick={openCreate}>Новый тур</Button>
      }
    >
      <div className="toolbar">
        <TextInput
          className="input toolbar__search"
          placeholder="Поиск по названию или направлению…"
          value={search}
          onChange={(event) => {
            setSearch(event.target.value);
            setPage(0);
          }}
        />
        <Select
          value={activeFilter}
          onChange={(event) => {
            setActiveFilter(event.target.value);
            setPage(0);
          }}
          style={{ maxWidth: 190 }}
        >
          <option value="">Все туры</option>
          <option value="true">Только активные</option>
          <option value="false">Архив</option>
        </Select>
        <div className="toolbar__spacer" />
        <span className="badge badge--neutral">
          {query.data ? `${query.data.totalElements} туров` : "…"}
        </span>
      </div>

      <PageState
        loading={query.isLoading}
        error={query.error ? (query.error as Error).message : null}
        empty={!query.data || query.data.content.length === 0}
        emptyText="Туров не найдено. Создайте первый тур."
      >
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Тур</th>
                <th>Направление</th>
                <th>Даты</th>
                <th>Цена</th>
                <th>Группы</th>
                <th>Статус</th>
                <th style={{ textAlign: "right" }}>Действия</th>
              </tr>
            </thead>
            <tbody>
              {query.data?.content.map((tour) => (
                <tr key={tour.id}>
                  <td>
                    <div className="table__primary">
                      <Link className="table__title" to={`/tours/${tour.id}`}>
                        {tour.name}
                      </Link>
                      <span className="table__muted">{tour.description ?? "Без описания"}</span>
                    </div>
                  </td>
                  <td>{tour.direction ?? "—"}</td>
                  <td className="table__muted nowrap">
                    {formatDate(tour.startDate)} — {formatDate(tour.finishDate)}
                  </td>
                  <td className="nowrap">{formatMoney(tour.price)}</td>
                  <td>{tour.groups}</td>
                  <td>
                    <span className={`badge ${tour.active ? "badge--green" : "badge--gray"}`}>
                      {tour.active ? "Активен" : "Архив"}
                    </span>
                  </td>
                  <td>
                    <div className="table__actions">
                      <Link className="btn btn--subtle btn--sm" to={`/tours/${tour.id}`}>
                        Программа
                      </Link>
                      <Button variant="subtle" size="sm" onClick={() => openEdit(tour)}>
                        Изменить
                      </Button>
                      <Button variant="subtle" size="sm" onClick={() => report.mutate(tour.id)}>
                        Отчёт
                      </Button>
                      <Button variant="ghost" size="sm" onClick={() => setDeleting(tour)}>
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
          title={editing ? "Редактировать тур" : "Новый тур"}
          subtitle={editing ? "Изменения программы уйдут туристам в Telegram" : "Заполните параметры экспедиции"}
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
              <Field label="Название">
                <TextInput
                  value={form.name}
                  onChange={(event) => setForm({ ...form, name: event.target.value })}
                  placeholder="Алтай: тропа к Белухе"
                />
              </Field>
            </div>
            <Field label="Направление">
              <TextInput
                value={form.direction}
                onChange={(event) => setForm({ ...form, direction: event.target.value })}
                placeholder="Горный Алтай"
              />
            </Field>
            <Field label="Цена, ₽">
              <TextInput
                type="number"
                min={0}
                value={form.price}
                onChange={(event) => setForm({ ...form, price: event.target.value })}
              />
            </Field>
            <Field label="Начало">
              <TextInput
                type="datetime-local"
                value={form.startDate}
                onChange={(event) => setForm({ ...form, startDate: event.target.value })}
              />
            </Field>
            <Field label="Окончание">
              <TextInput
                type="datetime-local"
                value={form.finishDate}
                onChange={(event) => setForm({ ...form, finishDate: event.target.value })}
              />
            </Field>
            <Field label="Мест в группе">
              <TextInput
                type="number"
                min={0}
                value={form.capacity}
                onChange={(event) => setForm({ ...form, capacity: event.target.value })}
              />
            </Field>
            <label className="checkbox">
              <input
                type="checkbox"
                checked={form.active}
                onChange={(event) => setForm({ ...form, active: event.target.checked })}
              />
              Тур активен
            </label>
            <div className="form-grid--full">
              <Field label="Описание">
                <textarea
                  className="input"
                  value={form.description}
                  onChange={(event) => setForm({ ...form, description: event.target.value })}
                  placeholder="Коротко о программе и особенностях"
                />
              </Field>
            </div>
          </div>
        </Modal>
      )}

      {deleting && (
        <ConfirmDialog
          title={`Удалить тур «${deleting.name}»?`}
          text="Удаление возможно только если у тура нет групп и записей журнала. Действие необратимо."
          busy={remove.isPending}
          onConfirm={() => remove.mutate(deleting.id)}
          onClose={() => setDeleting(null)}
        />
      )}
    </Card>
  );
}
