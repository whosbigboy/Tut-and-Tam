import { NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { useState } from "react";
import { useAuth } from "../auth/AuthContext";
import { initials } from "../lib/format";

const managerNav = [
  { to: "/", label: "Главная", icon: "compass", end: true },
  { to: "/tours", label: "Экспедиции", icon: "mountain" },
  { to: "/journal", label: "Бортовой журнал", icon: "book" },
  { to: "/reports", label: "Отчёт о миссии", icon: "report" },
  { to: "/groups", label: "Группы", icon: "users" },
  { to: "/tourists", label: "Туристы", icon: "person" },
  { to: "/events", label: "Мероприятия", icon: "flag" },
  { to: "/support", label: "Поддержка", icon: "lifebuoy" },
];

const roleLabel: Record<string, string> = {
  MANAGER: "Менеджер",
  GUIDE: "Гид",
  TOURIST: "Турист",
};

const titles: Record<string, { title: string; crumb: string }> = {
  "/": { title: "Главная", crumb: "Штаб экспедиций" },
  "/tours": { title: "Экспедиции", crumb: "Реестр туров" },
  "/journal": { title: "Бортовой журнал", crumb: "Контроль программы" },
  "/reports": { title: "Отчёт о миссии", crumb: "Excel-выгрузки" },
  "/groups": { title: "Группы", crumb: "Реестр групп" },
  "/tourists": { title: "Туристы", crumb: "База туристов" },
  "/events": { title: "Мероприятия", crumb: "Каталог активностей" },
  "/support": { title: "Поддержка", crumb: "Обращения туристов" },
  "/my": { title: "Моя поездка", crumb: "Личный маршрут" },
};

function Icon({ name }: { name: string }) {
  const paths: Record<string, JSX.Element> = {
    compass: (
      <>
        <circle cx="12" cy="12" r="9" />
        <path d="m15.5 8.5-2 5-5 2 2-5z" />
      </>
    ),
    mountain: <path d="M3 19h18L14 6l-3.2 6L8.5 9z" />,
    book: (
      <>
        <path d="M4 5.5A2.5 2.5 0 0 1 6.5 3H20v15H6.5A2.5 2.5 0 0 0 4 20.5z" />
        <path d="M4 20.5V5.5" />
      </>
    ),
    report: (
      <>
        <path d="M6 3h9l4 4v14H6z" />
        <path d="M14 3v5h5M9 13h6M9 17h4" />
      </>
    ),
    users: (
      <>
        <circle cx="9" cy="8" r="3.2" />
        <path d="M3.5 20a5.5 5.5 0 0 1 11 0" />
        <path d="M16 6.2a3 3 0 0 1 0 5.6M17.5 14.5A5 5 0 0 1 21 19.5" />
      </>
    ),
    person: (
      <>
        <circle cx="12" cy="8" r="3.5" />
        <path d="M5 20a7 7 0 0 1 14 0" />
      </>
    ),
    flag: (
      <>
        <path d="M5 21V4M5 4h11l-1.6 4L16 12H5" />
      </>
    ),
    lifebuoy: (
      <>
        <circle cx="12" cy="12" r="9" />
        <circle cx="12" cy="12" r="3.6" />
        <path d="m5.6 5.6 3.8 3.8M14.6 14.6l3.8 3.8M18.4 5.6l-3.8 3.8M9.4 14.6l-3.8 3.8" />
      </>
    ),
    route: (
      <>
        <circle cx="6" cy="18" r="2.5" />
        <circle cx="18" cy="6" r="2.5" />
        <path d="M8.5 18H14a4 4 0 0 0 0-8H9a3 3 0 0 1 0-6h6" />
      </>
    ),
  };
  return (
    <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" strokeWidth="1.6"
      strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
      {paths[name] ?? paths.compass}
    </svg>
  );
}

export function Layout() {
  const { session, role, logout } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const [open, setOpen] = useState(false);

  const isManager = role === "MANAGER";
  const nav = isManager ? managerNav : [{ to: "/my", label: "Моя поездка", icon: "route", end: true }];
  const meta =
    titles[location.pathname] ??
    (location.pathname.startsWith("/tours/")
      ? { title: "Карта приключений", crumb: "Программа тура" }
      : { title: "Тут-И-Там", crumb: "Кабинет" });

  const handleLogout = () => {
    logout();
    navigate("/login", { replace: true });
  };

  return (
    <div className="app">
      <aside className={`sidebar ${open ? "sidebar--open" : ""}`}>
        <div className="brand">
          <span className="brand__mark">
            <svg viewBox="0 0 64 64" width="44" height="44" aria-hidden="true">
              <rect width="64" height="64" rx="14" fill="#f4ede1" opacity="0.12" />
              <path d="M10 44 L26 20 L36 34 L43 25 L54 44 Z" fill="#e9d8b6" />
              <circle cx="45" cy="18" r="5" fill="#e2703a" />
            </svg>
          </span>
          <div>
            <p className="brand__name">Тут-И-Там</p>
            <p className="brand__sub">туроператор</p>
          </div>
        </div>

        <nav className="nav" aria-label="Основная навигация">
          {nav.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              onClick={() => setOpen(false)}
              className={({ isActive }) => `nav__link ${isActive ? "nav__link--active" : ""}`}
            >
              <Icon name={item.icon} />
              {item.label}
            </NavLink>
          ))}
        </nav>

        <div className="sidebar__footer">
          <p className="sidebar__hint">Бот поддержки:</p>
          <p className="sidebar__bot">@tut_i_tam_bot</p>
          <p className="sidebar__copyright">ПиАПС · 2026</p>
        </div>
      </aside>

      <div className="main">
        <header className="topbar">
          <div className="topbar__left">
            <button className="icon-btn topbar__burger" onClick={() => setOpen((value) => !value)}
              aria-label="Меню">
              ☰
            </button>
            <div>
              <p className="topbar__crumb">{meta.crumb}</p>
              <h1 className="topbar__title">{meta.title}</h1>
            </div>
          </div>
          <div className="topbar__right">
            <div className="user-chip">
              <span className="avatar">{initials(session?.fio)}</span>
              <div>
                <p className="user-chip__name">{session?.fio || "Пользователь"}</p>
                <p className="user-chip__role">{role ? roleLabel[role] : ""}</p>
              </div>
            </div>
            <button className="btn btn--ghost btn--sm" onClick={handleLogout}>
              Выйти
            </button>
          </div>
        </header>

        <main className="content">
          <Outlet />
        </main>
      </div>
    </div>
  );
}
