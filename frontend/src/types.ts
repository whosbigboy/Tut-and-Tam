export type Role = "MANAGER" | "GUIDE" | "TOURIST";

export interface Session {
  token: string;
  role: Role;
  userId: string;
  fio: string;
}

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  sort: string;
}

export interface LoginResponse {
  authenticated: boolean;
  userId: string | null;
  fio: string | null;
  role: Role | null;
  token: string | null;
}

export interface TouristIdentity {
  touristId: string;
  fio: string;
}

export interface ContractCheck {
  found: boolean;
  members: TouristIdentity[];
}

export interface Tour {
  id: string;
  name: string;
  description: string | null;
  active: boolean;
  direction: string | null;
  price: number | null;
  startDate: string | null;
  finishDate: string | null;
  capacity: number | null;
  groups: number;
  events: number;
}

export interface TourPayload {
  name: string;
  description: string | null;
  active: boolean;
  direction: string | null;
  price: number | null;
  startDate: string | null;
  finishDate: string | null;
  capacity: number | null;
}

export interface Tourist {
  id: string;
  fio: string;
  birthdate: string | null;
  phoneNumber: string | null;
  email: string | null;
  createdAt: string | null;
  socialId: string | null;
  medicalType: number | null;
}

export interface TouristPayload {
  fio: string;
  birthdate: string | null;
  phoneNumber: string | null;
  email: string | null;
  socialId: string | null;
  medicalType: number | null;
  createdAt?: string | null;
}

export interface Group {
  id: string;
  name: string;
  creationDatetime: string | null;
  managerId: string | null;
  guideId: string | null;
  guideName: string | null;
  tourId: string | null;
  tourName: string | null;
  participants: number;
}

export interface GroupPayload {
  name: string;
  creationDatetime: string | null;
  managerId: string | null;
  guideId: string | null;
  tourId: string | null;
}

export interface GuideOption {
  id: string;
  fio: string;
  email: string;
  socialId: string | null;
}

export interface GroupMember {
  id: string;
  touristId: string;
  touristFio: string | null;
  groupId: string;
  numberOfParticipants: number;
}

export interface EventItem {
  id: string;
  name: string;
  datetime: string;
  duration: number;
  type: number;
  typeLabel: string;
}

export interface EventPayload {
  name: string;
  datetime: string;
  duration: number;
  type: number;
}

export interface JournalEntry {
  id: string;
  tourId: string;
  tourName: string | null;
  eventId: string;
  eventName: string | null;
  eventDate: string | null;
  status: number;
  statusLabel: string;
  colorStatus: "green" | "red" | "blue" | "gray";
  startDate: string;
  finishDate: string | null;
  reminderSent: boolean | null;
}

export interface JournalPayload {
  tourId: string;
  eventId: string;
  status: number;
  startDate: string;
  finishDate: string | null;
}

export interface TimelinePoint {
  journalId: string;
  eventId: string;
  eventName: string;
  eventDate: string | null;
  statusLabel: string;
  colorStatus: "green" | "red" | "blue" | "gray";
}

export interface Timeline {
  tourId: string;
  tourName: string;
  startDate: string | null;
  finishDate: string | null;
  points: TimelinePoint[];
}

export interface CurrentGroup {
  groupId: string;
  groupName: string;
  tourId: string | null;
  tourName: string | null;
  participants: number;
}

export interface SupportTicket {
  id: string;
  touristId: string;
  touristFio: string | null;
  groupId: string | null;
  groupName: string | null;
  tourId: string | null;
  tourName: string | null;
  managerId: string | null;
  managerEmail: string | null;
  message: string;
  status: "NEW" | "RESOLVED";
  createdAt: string;
  resolvedAt: string | null;
}

export interface Dashboard {
  activeTours: number;
  currentGroups: number;
  tourists: number;
  eventsToday: number;
  averageRating: number;
  openSupportTickets: number;
  upcomingEvents: {
    journalId: string;
    tourId: string;
    tourName: string | null;
    eventName: string | null;
    startsAt: string | null;
    colorStatus: string;
  }[];
  latestSupportTickets: SupportTicket[];
  groups: CurrentGroup[];
}

export interface GroupInfo {
  groupId: string;
  groupName: string;
  participants: number;
  tourId: string | null;
  tourName: string | null;
  members: TouristIdentity[];
}

export interface TourEventStatus {
  eventName: string;
  eventDate: string | null;
  status: number;
  statusLabel: string;
  colorStatus: "green" | "red" | "blue" | "gray";
}

export interface TourInfo {
  tourId: string;
  tourName: string;
  description: string | null;
  direction: string | null;
  active: boolean;
  startDate: string | null;
  finishDate: string | null;
  nextEvent: TourEventStatus | null;
  progressPercent: number;
  events: TourEventStatus[];
}

export interface GuideContact {
  guideId: string;
  guideFio: string;
  guidePhone: string | null;
  guideSocialId: string | null;
}

export interface BroadcastResult {
  recipients: number;
  deliveredTo: { chatId: string | null; fio: string }[];
  status: string;
}
