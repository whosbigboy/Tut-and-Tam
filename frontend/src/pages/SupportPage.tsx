import { useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { api, ApiError } from "../api/client";
import { useToast } from "../components/Toast";
import { Button, Card, PageState, Pagination, Select, StatusBadge } from "../components/ui";
import { formatDateTime } from "../lib/format";

export function SupportPage() {
  const [status, setStatus] = useState("");
  const [page, setPage] = useState(0);
  const queryClient = useQueryClient();
  const toast = useToast();

  const query = useQuery({
    queryKey: ["support", status, page],
    queryFn: () => api.supportTickets(status || null, page, 10),
  });

  const resolve = useMutation({
    mutationFn: (id: string) => api.resolveTicket(id),
    onSuccess: () => {
      toast.push("Обращение закрыто");
      queryClient.invalidateQueries({ queryKey: ["support"] });
      queryClient.invalidateQueries({ queryKey: ["dashboard"] });
    },
    onError: (error) => toast.push(error instanceof ApiError ? error.message : "Не удалось закрыть", "error"),
  });

  return (
    <Card
      title="Обращения туристов"
      subtitle="Сообщения из кнопки «Связь с менеджером». Дублируются на почту менеджера."
    >
      <div className="toolbar">
        <Select
          value={status}
          onChange={(event) => {
            setStatus(event.target.value);
            setPage(0);
          }}
          style={{ maxWidth: 220 }}
        >
          <option value="">Все обращения</option>
          <option value="NEW">Открытые</option>
          <option value="RESOLVED">Закрытые</option>
        </Select>
        <div className="toolbar__spacer" />
        <span className="badge badge--neutral">
          {query.data ? `${query.data.totalElements} всего` : "…"}
        </span>
      </div>

      <PageState
        loading={query.isLoading}
        error={query.error ? (query.error as Error).message : null}
        empty={!query.data || query.data.content.length === 0}
        emptyText="Обращений нет — туристы не жалуются."
      >
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Турист</th>
                <th>Тур / группа</th>
                <th>Сообщение</th>
                <th>Получено</th>
                <th>Статус</th>
                <th style={{ textAlign: "right" }}>Действия</th>
              </tr>
            </thead>
            <tbody>
              {query.data?.content.map((ticket) => (
                <tr key={ticket.id}>
                  <td>
                    <div className="table__primary">
                      <span className="table__title">{ticket.touristFio ?? "Турист"}</span>
                      <span className="table__muted">{ticket.managerEmail ?? "менеджер не назначен"}</span>
                    </div>
                  </td>
                  <td className="table__muted">
                    {ticket.tourName ?? "—"}
                    <br />
                    {ticket.groupName ?? ""}
                  </td>
                  <td style={{ maxWidth: 360 }}>{ticket.message}</td>
                  <td className="table__muted">{formatDateTime(ticket.createdAt)}</td>
                  <td>
                    <StatusBadge
                      color={ticket.status === "NEW" ? "accent" : "gray"}
                      label={ticket.status === "NEW" ? "Новое" : "Закрыто"}
                    />
                  </td>
                  <td>
                    <div className="table__actions">
                      <Button
                        variant="subtle"
                        size="sm"
                        disabled={ticket.status === "RESOLVED" || resolve.isPending}
                        onClick={() => resolve.mutate(ticket.id)}
                      >
                        Закрыть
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
    </Card>
  );
}
