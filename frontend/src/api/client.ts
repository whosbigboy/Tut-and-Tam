import type {
  BroadcastResult,
  ContractCheck,
  Dashboard,
  EventItem,
  EventPayload,
  Group,
  GroupInfo,
  GroupMember,
  GroupPayload,
  GuideContact,
  GuideOption,
  JournalEntry,
  JournalPayload,
  LoginResponse,
  Page,
  Session,
  SupportTicket,
  Timeline,
  Tour,
  TourInfo,
  Tourist,
  TouristPayload,
  TourPayload,
} from "../types";

const BASE = (import.meta.env.VITE_API_BASE_URL ?? "").replace(/\/$/, "");
const STORAGE_KEY = "tutandtam.session";

export class ApiError extends Error {
  status: number;
  fieldErrors: Record<string, string> | null;

  constructor(message: string, status: number, fieldErrors: Record<string, string> | null = null) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

export const sessionStore = {
  read(): Session | null {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      return raw ? (JSON.parse(raw) as Session) : null;
    } catch {
      return null;
    }
  },
  write(session: Session) {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
  },
  clear() {
    localStorage.removeItem(STORAGE_KEY);
  },
};

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  headers.set("Accept", "application/json");
  if (init.body) {
    headers.set("Content-Type", "application/json");
  }
  const session = sessionStore.read();
  if (session) {
    headers.set("Authorization", `Bearer ${session.token}`);
  }

  let response: Response;
  try {
    response = await fetch(`${BASE}${path}`, { ...init, headers });
  } catch {
    throw new ApiError("Сервер недоступен. Проверьте соединение.", 0);
  }

  if (response.status === 401) {
    sessionStore.clear();
    window.dispatchEvent(new Event("auth:expired"));
    throw new ApiError("Сессия истекла, войдите заново", 401);
  }

  if (!response.ok) {
    let message = `Ошибка ${response.status}`;
    let fieldErrors: Record<string, string> | null = null;
    try {
      const problem = await response.json();
      message = problem.message ?? message;
      fieldErrors = problem.fieldErrors ?? null;
    } catch {
      /* тело не JSON — оставляем общий текст */
    }
    throw new ApiError(message, response.status, fieldErrors);
  }

  if (response.status === 204 || response.status === 202) {
    return undefined as T;
  }
  const raw = await response.text();
  return (raw ? JSON.parse(raw) : undefined) as T;
}

function query(params: Record<string, string | number | boolean | null | undefined>): string {
  const search = new URLSearchParams();
  Object.entries(params).forEach(([key, value]) => {
    if (value !== null && value !== undefined && value !== "") {
      search.set(key, String(value));
    }
  });
  const result = search.toString();
  return result ? `?${result}` : "";
}

async function download(path: string, fallbackName: string): Promise<void> {
  const session = sessionStore.read();
  const response = await fetch(`${BASE}${path}`, {
    headers: session ? { Authorization: `Bearer ${session.token}` } : {},
  });
  if (!response.ok) {
    throw new ApiError("Не удалось сформировать отчёт", response.status);
  }
  const blob = await response.blob();
  const disposition = response.headers.get("Content-Disposition") ?? "";
  const match = /filename="?([^";]+)"?/.exec(disposition);
  const url = URL.createObjectURL(blob);
  const anchor = document.createElement("a");
  anchor.href = url;
  anchor.download = match?.[1] ?? fallbackName;
  document.body.appendChild(anchor);
  anchor.click();
  anchor.remove();
  URL.revokeObjectURL(url);
}

export const api = {
  // auth
  loginManager: (email: string, password: string) =>
    request<LoginResponse>("/api/auth/manager/login", {
      method: "POST",
      body: JSON.stringify({ email, password }),
    }),
  loginGuide: (email: string, password: string) =>
    request<LoginResponse>("/api/auth/guide/login", {
      method: "POST",
      body: JSON.stringify({ email, password }),
    }),
  contractCheck: (contractNumber: string) =>
    request<ContractCheck>("/api/auth/tourist/contract-check", {
      method: "POST",
      body: JSON.stringify({ contractNumber }),
    }),
  loginTourist: (contractNumber: string, touristId: string) =>
    request<LoginResponse>("/api/auth/tourist/login", {
      method: "POST",
      body: JSON.stringify({ contractNumber, touristId }),
    }),
  publicTours: () =>
    request<{ tourId: string; name: string; direction: string | null; price: number | null }[]>(
      "/api/auth/tours",
    ),

  // dashboard
  dashboard: () => request<Dashboard>("/api/manager/dashboard"),

  // tours
  tours: (params: { q?: string; active?: boolean | null; page?: number; size?: number; sort?: string }) =>
    request<Page<Tour>>(`/api/manager/tours${query(params)}`),
  tour: (id: string) => request<Tour>(`/api/manager/tours/${id}`),
  createTour: (payload: TourPayload) =>
    request<Tour>("/api/manager/tours", { method: "POST", body: JSON.stringify(payload) }),
  updateTour: (id: string, payload: TourPayload) =>
    request<Tour>(`/api/manager/tours/${id}`, { method: "PUT", body: JSON.stringify(payload) }),
  deleteTour: (id: string) => request<void>(`/api/manager/tours/${id}`, { method: "DELETE" }),
  timeline: (tourId: string) => request<Timeline>(`/api/manager/tours/${tourId}/timeline`),

  // tourists
  tourists: (params: { q?: string; page?: number; size?: number; sort?: string }) =>
    request<Page<Tourist>>(`/api/manager/tourists${query(params)}`),
  createTourist: (payload: TouristPayload) =>
    request<Tourist>("/api/manager/tourists", { method: "POST", body: JSON.stringify(payload) }),
  updateTourist: (id: string, payload: TouristPayload) =>
    request<Tourist>(`/api/manager/tourists/${id}`, { method: "PUT", body: JSON.stringify(payload) }),
  deleteTourist: (id: string) => request<void>(`/api/manager/tourists/${id}`, { method: "DELETE" }),

  // groups
  groups: (params: { q?: string; tourId?: string; page?: number; size?: number; sort?: string }) =>
    request<Page<Group>>(`/api/manager/groups${query(params)}`),
  createGroup: (payload: GroupPayload) =>
    request<Group>("/api/manager/groups", { method: "POST", body: JSON.stringify(payload) }),
  updateGroup: (id: string, payload: GroupPayload) =>
    request<Group>(`/api/manager/groups/${id}`, { method: "PUT", body: JSON.stringify(payload) }),
  deleteGroup: (id: string) => request<void>(`/api/manager/groups/${id}`, { method: "DELETE" }),
  guides: () => request<GuideOption[]>("/api/manager/guides"),

  // members
  members: (groupId: string, page = 0, size = 50) =>
    request<Page<GroupMember>>(`/api/manager/groups/${groupId}/members${query({ page, size })}`),
  addMember: (groupId: string, touristId: string, numberOfParticipants = 1) =>
    request<GroupMember>(`/api/manager/groups/${groupId}/members`, {
      method: "POST",
      body: JSON.stringify({ touristId, numberOfParticipants }),
    }),
  removeMember: (groupId: string, memberId: string) =>
    request<void>(`/api/manager/groups/${groupId}/members/${memberId}`, { method: "DELETE" }),

  // events
  events: (params: { q?: string; page?: number; size?: number; sort?: string }) =>
    request<Page<EventItem>>(`/api/manager/events${query(params)}`),
  createEvent: (payload: EventPayload) =>
    request<EventItem>("/api/manager/events", { method: "POST", body: JSON.stringify(payload) }),
  updateEvent: (id: string, payload: EventPayload) =>
    request<EventItem>(`/api/manager/events/${id}`, { method: "PUT", body: JSON.stringify(payload) }),
  deleteEvent: (id: string) => request<void>(`/api/manager/events/${id}`, { method: "DELETE" }),

  // journal
  journal: (params: { tourId?: string; status?: number | null; page?: number; size?: number; sort?: string }) =>
    request<Page<JournalEntry>>(`/api/manager/journal${query(params)}`),
  createJournal: (payload: JournalPayload) =>
    request<JournalEntry>("/api/manager/journal", { method: "POST", body: JSON.stringify(payload) }),
  updateJournal: (id: string, payload: JournalPayload) =>
    request<JournalEntry>(`/api/manager/journal/${id}`, { method: "PUT", body: JSON.stringify(payload) }),
  deleteJournal: (id: string) => request<void>(`/api/manager/journal/${id}`, { method: "DELETE" }),

  // reports
  tourReport: (tourId: string) => download(`/api/manager/reports/tour/${tourId}`, "tour-report.xlsx"),
  periodReport: (from: string, to: string, tourIds: string[]) =>
    download(
      `/api/manager/reports/period${query({ from, to, tourIds: tourIds.join(",") })}`,
      "period-report.xlsx",
    ),

  // support
  supportTickets: (status: string | null, page = 0, size = 20) =>
    request<Page<SupportTicket>>(`/api/manager/support-tickets${query({ status, page, size })}`),
  resolveTicket: (id: string) =>
    request<SupportTicket>(`/api/manager/support-tickets/${id}/resolve`, { method: "PATCH" }),

  // guide
  guideGroup: () => request<GroupInfo>("/api/guides/me/group"),
  guideTour: () => request<TourInfo>("/api/guides/me/tour"),
  broadcast: (message: string) =>
    request<BroadcastResult>("/api/guides/me/broadcast", { method: "POST", body: JSON.stringify({ message }) }),

  // tourist
  myGroup: () => request<GroupInfo>("/api/tourists/me/group"),
  myTour: () => request<TourInfo>("/api/tourists/me/tour"),
  guideContact: () => request<GuideContact>("/api/tourists/me/guide-contact"),
  sendSupport: (message: string) =>
    request<void>("/api/tourists/me/support", { method: "POST", body: JSON.stringify({ message }) }),
  sendFeedback: (tourId: string, rating: number, text: string) =>
    request<{ id: string }>("/api/tourists/me/feedback", {
      method: "POST",
      body: JSON.stringify({ tourId, rating, text }),
    }),
};

export const currentUser = () => sessionStore.read();
