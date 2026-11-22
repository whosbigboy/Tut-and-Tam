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
  TextInput,
} from "../components/ui";
import { formatDate } from "../lib/format";
import { useDebounced } from "../lib/useDebounced";
import type { Tourist, TouristPayload } from "../types";

interface FormState {
  fio: string;
  phoneNumber: string;
  email: string;
  birthdate: string;
  medicalType: string;
  socialId: string;
}

const emptyForm: FormState = {
  fio: "",
  phoneNumber: "",
  email: "",
  birthdate: "",
  medicalType: "0",
  socialId: "",
};

const medicalLabels = ["Не указано", "Ограничения", "Требуется контроль", "Хроническое заболевание"];

export function TouristsPage() {
  const [search, setSearch] = useState("");
  const q = useDebounced(search);
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<Tourist | null>(null);
  const [form, setForm] = useState<FormState>(emptyForm);
  const [formError, setFormError] = useState<string | null>(null);
  const [deleting, setDeleting] = useState<Tourist | null>(null);
  const queryClient = useQueryClient();
  const toast = useToast();

  const query = useQuery({
    queryKey: ["tourists", q, page],
    queryFn: () => api.tourists({ q, page, size: 12, sort: "fio,asc" }),
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ["tourists"] });
    queryClient.invalidateQueries({ queryKey: ["dashboard"] });
  };

  const save = useMutation({
    mutationFn: async () => {
      if (!form.fio.trim()) throw new ApiError("Укажите ФИО", 400);
      const payload: TouristPayload = {
        fio: form.fio.trim(),
        phoneNumber: form.phoneNumber.trim() || null,
        email: form.email.trim() || null,
        birthdate: form.birthdate ? new Date(form.birthdate).toISOString() : null,
        medicalType: Number(form.medicalType),
        socialId: form.socialId.trim() || null,
      };
      return editing ? api.updateTourist(editing.id, payload) : api.createTourist(payload);
    },
    onSuccess: () => {
      toast.push(editing ? "Турист обновлён" : "Турист добавлен");
      setCreating(false);
      setEditing(null);
      setFormError(null);
      invalidate();
    },
    onError: (error) => setFormError(error instanceof ApiError ? error.message : "Не удалось сохранить"),
  });

  const remove = useMutation({
    mutationFn: (id: string) => api.deleteTourist(id),
    onSuccess: () => {
      toast.push("Турист удалён");
      setDeleting(null);
      invalidate();
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось удалить", "error"),
  });

  const openCreate = () => {
    setForm(emptyForm);
    setFormError(null);
    setCreating(true);
  };

  const openEdit = (tourist: Tourist) => {
    setForm({
      fio: tourist.fio,
      phoneNumber: tourist.phoneNumber ?? "",
      email: tourist.email ?? "",
      birthdate: tourist.birthdate ? tourist.birthdate.slice(0, 10) : "",
      medicalType: String(tourist.medicalType ?? 0),
      socialId: tourist.socialId ?? "",
    });
    setFormError(null);
    setEditing(tourist);
  };

  const closeModal = () => {
    setCreating(false);
    setEditing(null);
    setFormError(null);
  };

  const modalOpen = creating || editing !== null;

  return (
    <Card
      title="База туристов"
      subtitle="Контакты приходят из договоров. Telegram-id подставляется ботом при входе."
      actions={<Button onClick={openCreate}>Добавить туриста</Button>}
    >
      <div className="toolbar">
        <TextInput
          className="input toolbar__search"
          placeholder="Поиск по ФИО, почте или телефону…"
          value={search}
          onChange={(event) => {
            setSearch(event.target.value);
            setPage(0);
          }}
        />
        <div className="toolbar__spacer" />
        <span className="badge badge--neutral">{query.data ? `${query.data.totalElements} человек` : "…"}</span>
      </div>

      <PageState
        loading={query.isLoading}
        error={query.error ? (query.error as Error).message : null}
        empty={!query.data || query.data.content.length === 0}
        emptyText="Туристов не найдено."
      >
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Турист</th>
                <th>Контакты</th>
                <th>Дата рождения</th>
                <th>Telegram id</th>
                <th>Здоровье</th>
                <th style={{ textAlign: "right" }}>Действия</th>
              </tr>
            </thead>
            <tbody>
              {query.data?.content.map((tourist) => (
                <tr key={tourist.id}>
                  <td>
                    <div className="table__primary">
                      <span className="table__title">{tourist.fio}</span>
                      <span className="table__muted">в базе с {formatDate(tourist.createdAt)}</span>
                    </div>
                  </td>
                  <td>
                    <div className="table__primary">
                      <span>{tourist.phoneNumber ?? "—"}</span>
                      <span className="table__muted">{tourist.email ?? "—"}</span>
                    </div>
                  </td>
                  <td className="table__muted">{formatDate(tourist.birthdate)}</td>
                  <td className="table__muted">
                    {tourist.socialId ? (
                      <span className="badge badge--green">привязан</span>
                    ) : (
                      <span className="badge badge--gray">нет</span>
                    )}
                  </td>
                  <td className="table__muted">{medicalLabels[tourist.medicalType ?? 0] ?? "—"}</td>
                  <td>
                    <div className="table__actions">
                      <Button variant="subtle" size="sm" onClick={() => openEdit(tourist)}>
                        Изменить
                      </Button>
                      <Button variant="ghost" size="sm" onClick={() => setDeleting(tourist)}>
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
          title={editing ? "Редактировать туриста" : "Новый турист"}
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
              <Field label="ФИО">
                <TextInput
                  value={form.fio}
                  onChange={(event) => setForm({ ...form, fio: event.target.value })}
                  placeholder="Иванова Мария Сергеевна"
                />
              </Field>
            </div>
            <Field label="Телефон">
              <TextInput
                value={form.phoneNumber}
                onChange={(event) => setForm({ ...form, phoneNumber: event.target.value })}
                placeholder="9001112233"
                maxLength={11}
              />
            </Field>
            <Field label="Почта">
              <TextInput
                type="email"
                value={form.email}
                onChange={(event) => setForm({ ...form, email: event.target.value })}
              />
            </Field>
            <Field label="Дата рождения">
              <TextInput
                type="date"
                value={form.birthdate}
                onChange={(event) => setForm({ ...form, birthdate: event.target.value })}
              />
            </Field>
            <Field label="Уровень здоровья">
              <Select
                value={form.medicalType}
                onChange={(event) => setForm({ ...form, medicalType: event.target.value })}
              >
                {medicalLabels.map((label, index) => (
                  <option key={label} value={index}>
                    {label}
                  </option>
                ))}
              </Select>
            </Field>
            <div className="form-grid--full">
              <Field label="Telegram chat id" hint="Обычно заполняется ботом автоматически.">
                <TextInput
                  value={form.socialId}
                  onChange={(event) => setForm({ ...form, socialId: event.target.value })}
                  placeholder="например, 123456789"
                />
              </Field>
            </div>
          </div>
        </Modal>
      )}

      {deleting && (
        <ConfirmDialog
          title={`Удалить туриста «${deleting.fio}»?`}
          text="Если турист состоит в группе, удаление будет заблокировано."
          busy={remove.isPending}
          onConfirm={() => remove.mutate(deleting.id)}
          onClose={() => setDeleting(null)}
        />
      )}
    </Card>
  );
}
