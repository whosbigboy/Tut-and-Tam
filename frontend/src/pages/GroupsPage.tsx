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
import { formatDate, initials } from "../lib/format";
import { useDebounced } from "../lib/useDebounced";
import type { Group, GroupPayload } from "../types";

interface FormState {
  name: string;
  tourId: string;
  guideId: string;
  managerId: string;
  creationDatetime: string;
}

const emptyForm: FormState = { name: "", tourId: "", guideId: "", managerId: "", creationDatetime: "" };

export function GroupsPage() {
  const [search, setSearch] = useState("");
  const q = useDebounced(search);
  const [tourFilter, setTourFilter] = useState("");
  const [page, setPage] = useState(0);
  const [creating, setCreating] = useState(false);
  const [editing, setEditing] = useState<Group | null>(null);
  const [form, setForm] = useState<FormState>(emptyForm);
  const [formError, setFormError] = useState<string | null>(null);
  const [deleting, setDeleting] = useState<Group | null>(null);
  const [membersOf, setMembersOf] = useState<Group | null>(null);
  const [memberToAdd, setMemberToAdd] = useState("");
  const queryClient = useQueryClient();
  const toast = useToast();

  const toursQuery = useQuery({
    queryKey: ["tours", "all"],
    queryFn: () => api.tours({ size: 100, sort: "name,asc" }),
  });
  const guidesQuery = useQuery({ queryKey: ["guides"], queryFn: api.guides });

  const query = useQuery({
    queryKey: ["groups", q, tourFilter, page],
    queryFn: () =>
      api.groups({ q, tourId: tourFilter || undefined, page, size: 10, sort: "creationDatetime,desc" }),
  });

  const membersQuery = useQuery({
    queryKey: ["members", membersOf?.id],
    queryFn: () => api.members(membersOf!.id),
    enabled: Boolean(membersOf),
  });
  const touristsQuery = useQuery({
    queryKey: ["tourists", "for-group"],
    queryFn: () => api.tourists({ size: 100, sort: "fio,asc" }),
    enabled: Boolean(membersOf),
  });

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ["groups"] });
    queryClient.invalidateQueries({ queryKey: ["members"] });
    queryClient.invalidateQueries({ queryKey: ["dashboard"] });
  };

  const save = useMutation({
    mutationFn: async () => {
      if (!form.name.trim()) throw new ApiError("Укажите название группы", 400);
      const payload: GroupPayload = {
        name: form.name.trim(),
        tourId: form.tourId || null,
        guideId: form.guideId || null,
        managerId: form.managerId || null,
        creationDatetime: null,
      };
      return editing ? api.updateGroup(editing.id, payload) : api.createGroup(payload);
    },
    onSuccess: () => {
      toast.push(editing ? "Группа обновлена" : "Группа создана");
      setCreating(false);
      setEditing(null);
      setFormError(null);
      invalidate();
    },
    onError: (error) => setFormError(error instanceof ApiError ? error.message : "Не удалось сохранить группу"),
  });

  const remove = useMutation({
    mutationFn: (id: string) => api.deleteGroup(id),
    onSuccess: () => {
      toast.push("Группа удалена");
      setDeleting(null);
      invalidate();
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось удалить", "error"),
  });

  const addMember = useMutation({
    mutationFn: () => api.addMember(membersOf!.id, memberToAdd),
    onSuccess: () => {
      toast.push("Турист добавлен в группу");
      setMemberToAdd("");
      invalidate();
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось добавить", "error"),
  });

  const removeMember = useMutation({
    mutationFn: (memberId: string) => api.removeMember(membersOf!.id, memberId),
    onSuccess: () => {
      toast.push("Турист исключён из группы");
      invalidate();
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось удалить", "error"),
  });

  const openCreate = () => {
    setForm({ ...emptyForm, tourId: tourFilter });
    setFormError(null);
    setCreating(true);
  };

  const openEdit = (group: Group) => {
    setForm({
      name: group.name,
      tourId: group.tourId ?? "",
      guideId: group.guideId ?? "",
      managerId: group.managerId ?? "",
      creationDatetime: "",
    });
    setFormError(null);
    setEditing(group);
  };

  const closeModal = () => {
    setCreating(false);
    setEditing(null);
    setFormError(null);
  };

  const modalOpen = creating || editing !== null;
  const currentMemberIds = new Set((membersQuery.data?.content ?? []).map((member) => member.touristId));

  return (
    <Card
      title="Реестр групп"
      subtitle="Группа связывает тур, гида и туристов. Состав редактируется отдельно."
      actions={<Button onClick={openCreate}>Новая группа</Button>}
    >
      <div className="toolbar">
        <TextInput
          className="input toolbar__search"
          placeholder="Поиск по названию группы…"
          value={search}
          onChange={(event) => {
            setSearch(event.target.value);
            setPage(0);
          }}
        />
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
      </div>

      <PageState
        loading={query.isLoading}
        error={query.error ? (query.error as Error).message : null}
        empty={!query.data || query.data.content.length === 0}
        emptyText="Групп нет. Создайте группу и привяжите тур."
      >
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Группа</th>
                <th>Тур</th>
                <th>Гид</th>
                <th>Создана</th>
                <th>Туристов</th>
                <th style={{ textAlign: "right" }}>Действия</th>
              </tr>
            </thead>
            <tbody>
              {query.data?.content.map((group) => (
                <tr key={group.id}>
                  <td className="table__title">{group.name}</td>
                  <td>{group.tourId ? <Link to={`/tours/${group.tourId}`}>{group.tourName}</Link> : "—"}</td>
                  <td className="table__muted">{group.guideName ?? "не назначен"}</td>
                  <td className="table__muted">{formatDate(group.creationDatetime)}</td>
                  <td>{group.participants}</td>
                  <td>
                    <div className="table__actions">
                      <Button
                        variant="subtle"
                        size="sm"
                        onClick={() => {
                          setMembersOf(group);
                          setMemberToAdd("");
                        }}
                      >
                        Состав
                      </Button>
                      <Button variant="subtle" size="sm" onClick={() => openEdit(group)}>
                        Изменить
                      </Button>
                      <Button variant="ghost" size="sm" onClick={() => setDeleting(group)}>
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
          title={editing ? "Редактировать группу" : "Новая группа"}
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
          <Field label="Название группы">
            <TextInput
              value={form.name}
              onChange={(event) => setForm({ ...form, name: event.target.value })}
              placeholder="Группа «Кедр»"
            />
          </Field>
          <Field label="Тур">
            <Select value={form.tourId} onChange={(event) => setForm({ ...form, tourId: event.target.value })}>
              <option value="">Без тура</option>
              {toursQuery.data?.content.map((tour) => (
                <option key={tour.id} value={tour.id}>
                  {tour.name}
                </option>
              ))}
            </Select>
          </Field>
          <Field label="Гид">
            <Select value={form.guideId} onChange={(event) => setForm({ ...form, guideId: event.target.value })}>
              <option value="">Не назначен</option>
              {guidesQuery.data?.map((guide) => (
                <option key={guide.id} value={guide.id}>
                  {guide.fio}
                </option>
              ))}
            </Select>
          </Field>
        </Modal>
      )}

      {membersOf && (
        <Modal
          title={`Состав · ${membersOf.name}`}
          subtitle={membersOf.tourName ?? "Тур не привязан"}
          onClose={() => setMembersOf(null)}
          wide
        >
          <div className="toolbar">
            <Select
              className="input"
              value={memberToAdd}
              onChange={(event) => setMemberToAdd(event.target.value)}
              style={{ flex: 1 }}
            >
              <option value="">Выберите туриста</option>
              {touristsQuery.data?.content
                .filter((tourist) => !currentMemberIds.has(tourist.id))
                .map((tourist) => (
                  <option key={tourist.id} value={tourist.id}>
                    {tourist.fio}
                  </option>
                ))}
            </Select>
            <Button
              onClick={() => addMember.mutate()}
              disabled={!memberToAdd || addMember.isPending}
            >
              Добавить
            </Button>
          </div>

          <PageState
            loading={membersQuery.isLoading}
            empty={!membersQuery.data || membersQuery.data.content.length === 0}
            emptyText="В группе пока нет туристов."
          >
            <div className="list">
              {membersQuery.data?.content.map((member) => (
                <div className="list__row" key={member.id}>
                  <span className="avatar" style={{ width: 32, height: 32, fontSize: 11 }}>
                    {initials(member.touristFio)}
                  </span>
                  <div className="list__main">
                    <p className="list__title">{member.touristFio ?? "Турист"}</p>
                    <p className="list__meta">
                      {member.numberOfParticipants} чел. в бронировании
                    </p>
                  </div>
                  <Button
                    variant="ghost"
                    size="sm"
                    onClick={() => removeMember.mutate(member.id)}
                    disabled={removeMember.isPending}
                  >
                    Убрать
                  </Button>
                </div>
              ))}
            </div>
          </PageState>
        </Modal>
      )}

      {deleting && (
        <ConfirmDialog
          title={`Удалить группу «${deleting.name}»?`}
          text="Удалить можно только пустую группу — сначала исключите всех туристов."
          busy={remove.isPending}
          onConfirm={() => remove.mutate(deleting.id)}
          onClose={() => setDeleting(null)}
        />
      )}
    </Card>
  );
}
