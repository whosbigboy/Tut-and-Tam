import { useState } from "react";
import { useMutation, useQuery } from "@tanstack/react-query";
import { api, ApiError } from "../api/client";
import { useToast } from "../components/Toast";
import { Button, Card, Field, PageState, Select, TextInput } from "../components/ui";
import { formatDate, todayIso } from "../lib/format";

function firstDayOfMonth(): string {
  const now = new Date();
  return new Date(now.getFullYear(), now.getMonth(), 1).toISOString().slice(0, 10);
}

export function ReportsPage() {
  const toast = useToast();
  const toursQuery = useQuery({
    queryKey: ["tours", "reports"],
    queryFn: () => api.tours({ size: 100, sort: "name,asc" }),
  });
  const [tourId, setTourId] = useState("");
  const [from, setFrom] = useState(firstDayOfMonth());
  const [to, setTo] = useState(todayIso());
  const [selected, setSelected] = useState<string[]>([]);
  const [error, setError] = useState<string | null>(null);

  const tours = toursQuery.data?.content ?? [];

  const tourReport = useMutation({
    mutationFn: async () => {
      if (!tourId) throw new ApiError("Выберите тур", 400);
      return api.tourReport(tourId);
    },
    onSuccess: () => toast.push("Отчёт по туру скачан"),
    onError: (caught) => setError(caught instanceof ApiError ? caught.message : "Ошибка формирования отчёта"),
  });

  const periodReport = useMutation({
    mutationFn: async () => {
      if (selected.length === 0) throw new ApiError("Выберите хотя бы один тур", 400);
      if (from > to) throw new ApiError("Начало периода не может быть позже конца", 400);
      return api.periodReport(from, to, selected);
    },
    onSuccess: () => toast.push("Отчёт за период скачан"),
    onError: (caught) => setError(caught instanceof ApiError ? caught.message : "Ошибка формирования отчёта"),
  });

  const toggleTour = (id: string) => {
    setSelected((current) =>
      current.includes(id) ? current.filter((item) => item !== id) : [...current, id],
    );
  };

  return (
    <PageState loading={toursQuery.isLoading} error={toursQuery.error ? (toursQuery.error as Error).message : null}>
      {error && (
        <div className="login__error" style={{ marginBottom: 16 }}>
          {error}
        </div>
      )}
      <div className="grid-2">
        <Card
          title="Отчёт по туру"
          subtitle="Excel-файл: название тура, даты, мероприятия, дата и статус каждого."
        >
          <div className="form-grid">
            <div className="form-grid--full">
              <Field label="Тур">
                <Select value={tourId} onChange={(event) => setTourId(event.target.value)}>
                  <option value="">Выберите тур</option>
                  {tours.map((tour) => (
                    <option key={tour.id} value={tour.id}>
                      {tour.name} · {formatDate(tour.startDate)}
                    </option>
                  ))}
                </Select>
              </Field>
            </div>
          </div>
          <div className="actions-row">
            <Button
              onClick={() => {
                setError(null);
                tourReport.mutate();
              }}
              disabled={tourReport.isPending || !tourId}
            >
              {tourReport.isPending ? "Формируем…" : "Скачать .xlsx"}
            </Button>
          </div>
        </Card>

        <Card
          title="Отчёт по турам за период"
          subtitle="Столбцы: название тура, количество мероприятий, средняя оценка."
        >
          <div className="form-grid">
            <Field label="Период с">
              <TextInput type="date" value={from} onChange={(event) => setFrom(event.target.value)} />
            </Field>
            <Field label="по">
              <TextInput type="date" value={to} onChange={(event) => setTo(event.target.value)} />
            </Field>
          </div>

          <p className="field__label" style={{ margin: "16px 0 8px" }}>
            Туры ({selected.length} выбрано)
          </p>
          <div className="list" style={{ maxHeight: 230, overflowY: "auto" }}>
            {tours.map((tour) => (
              <label key={tour.id} className="list__row" style={{ cursor: "pointer" }}>
                <input
                  type="checkbox"
                  checked={selected.includes(tour.id)}
                  onChange={() => toggleTour(tour.id)}
                  style={{ accentColor: "#1d6b56", width: 16, height: 16 }}
                />
                <div className="list__main">
                  <p className="list__title">{tour.name}</p>
                  <p className="list__meta">
                    {formatDate(tour.startDate)} — {formatDate(tour.finishDate)} · {tour.events} мероприятий
                  </p>
                </div>
              </label>
            ))}
            {tours.length === 0 && <p className="empty-inline">Туров нет</p>}
          </div>

          <div className="actions-row">
            <Button
              onClick={() => {
                setError(null);
                periodReport.mutate();
              }}
              disabled={periodReport.isPending || selected.length === 0}
            >
              {periodReport.isPending ? "Формируем…" : "Скачать .xlsx"}
            </Button>
            <Button variant="ghost" onClick={() => setSelected([])} disabled={selected.length === 0}>
              Снять выбор
            </Button>
          </div>
        </Card>
      </div>

      <Card title="Что внутри" subtitle="Формат согласован с заказчиком: настоящий xlsx, открывается в Excel и LibreOffice.">
        <div className="grid-2">
          <div>
            <p className="section-title__kicker" style={{ marginBottom: 6 }}>Отчёт по туру</p>
            <ul className="muted" style={{ paddingLeft: 18, margin: 0, lineHeight: 1.9 }}>
              <li>крупный заголовок с названием тура;</li>
              <li>подзаголовок с датами проведения и направлением;</li>
              <li>таблица: мероприятие, дата, статус (цветом).</li>
            </ul>
          </div>
          <div>
            <p className="section-title__kicker" style={{ marginBottom: 6 }}>Отчёт за период</p>
            <ul className="muted" style={{ paddingLeft: 18, margin: 0, lineHeight: 1.9 }}>
              <li>заголовок со списком туров;</li>
              <li>подзаголовок с выбранным периодом;</li>
              <li>таблица: тур, количество мероприятий, оценка.</li>
            </ul>
          </div>
        </div>
      </Card>
    </PageState>
  );
}
