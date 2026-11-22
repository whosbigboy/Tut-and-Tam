import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { api, ApiError } from "../api/client";
import { homePath, useAuth } from "../auth/AuthContext";
import { Button, Field, TextInput } from "../components/ui";
import type { ContractCheck, TouristIdentity } from "../types";

type Tab = "manager" | "guide" | "tourist";

const tabs: { id: Tab; label: string }[] = [
  { id: "manager", label: "Менеджер" },
  { id: "guide", label: "Гид" },
  { id: "tourist", label: "Турист" },
];

const demo: Record<Tab, { email: string; password: string }> = {
  manager: { email: "manager@tutandtam.ru", password: "manager123" },
  guide: { email: "guide@tutandtam.ru", password: "guide123" },
  tourist: { email: "", password: "" },
};

export function LoginPage() {
  const [tab, setTab] = useState<Tab>("manager");
  const [email, setEmail] = useState(demo.manager.email);
  const [password, setPassword] = useState(demo.manager.password);
  const [contract, setContract] = useState("CN-2026-001");
  const [members, setMembers] = useState<TouristIdentity[] | null>(null);
  const [checkedContract, setCheckedContract] = useState("");
  const [selected, setSelected] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const { login } = useAuth();
  const navigate = useNavigate();

  const switchTab = (next: Tab) => {
    setTab(next);
    setError(null);
    setMembers(null);
    setSelected(null);
    if (next !== "tourist") {
      setEmail(demo[next].email);
      setPassword(demo[next].password);
    }
  };

  const submitCredentials = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const response = tab === "manager"
        ? await api.loginManager(email.trim(), password)
        : await api.loginGuide(email.trim(), password);
      if (!response.authenticated) {
        setError(tab === "manager" ? "Неверная почта или пароль менеджера" : "Неверная почта или пароль гида");
        return;
      }
      const session = login(response);
      navigate(homePath(session.role), { replace: true });
    } catch (caught) {
      setError(caught instanceof ApiError ? caught.message : "Не удалось войти");
    } finally {
      setBusy(false);
    }
  };

  const checkContract = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setError(null);
    setSelected(null);
    try {
      const result: ContractCheck = await api.contractCheck(contract.trim());
      if (!result.found || result.members.length === 0) {
        setMembers(null);
        setError("Договор не найден. Проверьте номер и попробуйте снова.");
        return;
      }
      setMembers(result.members);
      setCheckedContract(contract.trim());
      if (result.members.length === 1) {
        setSelected(result.members[0].touristId);
      }
    } catch (caught) {
      setError(caught instanceof ApiError ? caught.message : "Не удалось проверить договор");
    } finally {
      setBusy(false);
    }
  };

  const submitTourist = async () => {
    if (!selected) {
      setError("Выберите, под чьим именем войти");
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const response = await api.loginTourist(checkedContract, selected);
      if (!response.authenticated) {
        setError("Не удалось войти по договору");
        return;
      }
      const session = login(response);
      navigate(homePath(session.role), { replace: true });
    } catch (caught) {
      setError(caught instanceof ApiError ? caught.message : "Не удалось войти");
    } finally {
      setBusy(false);
    }
  };

  const fillDemo = () => {
    if (tab === "tourist") {
      setContract("CN-2026-001");
      return;
    }
    setEmail(demo[tab].email);
    setPassword(demo[tab].password);
  };

  return (
    <div className="login">
      <aside className="login__aside">
        <div>
          <div className="login__brand">
            <svg viewBox="0 0 64 64" width="42" height="42" aria-hidden="true">
              <rect width="64" height="64" rx="14" fill="#f4ede1" opacity="0.14" />
              <path d="M10 44 L26 20 L36 34 L43 25 L54 44 Z" fill="#e9d8b6" />
              <circle cx="45" cy="18" r="5" fill="#e2703a" />
            </svg>
            <div>
              <p className="brand__name" style={{ color: "#f7efdf" }}>Тут-И-Там</p>
              <p className="brand__sub">туроператор</p>
            </div>
          </div>
          <h1 className="login__title">
            Экспедиции
            <br />
            под контролем
          </h1>
          <p className="login__lead">
            Реестр групп, карта приключений, бортовой журнал и отчёты о миссии — в одном кабинете.
            Туристы и гиды получают поддержку в Telegram-боте.
          </p>
          <div className="login__facts">
            <div>
              <p className="login__fact-value">30 мин</p>
              <p className="login__fact-label">до напоминания</p>
            </div>
            <div>
              <p className="login__fact-value">xlsx</p>
              <p className="login__fact-label">отчёты</p>
            </div>
            <div>
              <p className="login__fact-value">24/7</p>
              <p className="login__fact-label">связь с гидом</p>
            </div>
          </div>
        </div>
        <svg className="login__mountains" viewBox="0 0 600 180" preserveAspectRatio="none" aria-hidden="true">
          <path d="M0 180 L110 74 L180 132 L268 34 L360 140 L430 92 L520 180Z" fill="rgba(233,216,182,0.16)" />
          <path d="M0 180 L90 118 L170 152 L262 78 L350 160 L446 112 L600 180Z" fill="rgba(233,216,182,0.28)" />
          <circle cx="505" cy="44" r="17" fill="#e2703a" opacity="0.85" />
        </svg>
      </aside>

      <div className="login__form-wrap">
        <div className="login__card">
          <h1>Вход в кабинет</h1>
          <p className="muted">Выберите роль — интерфейс подстроится под ваши задачи.</p>

          <div className="login__tabs" role="tablist">
            {tabs.map((item) => (
              <button
                key={item.id}
                role="tab"
                aria-selected={tab === item.id}
                className={`login__tab ${tab === item.id ? "login__tab--active" : ""}`}
                onClick={() => switchTab(item.id)}
              >
                {item.label}
              </button>
            ))}
          </div>

          {error && <div className="login__error">{error}</div>}

          {tab !== "tourist" && (
            <form className="login__form" onSubmit={submitCredentials}>
              <Field label="Почта">
                <TextInput
                  type="email"
                  autoComplete="username"
                  value={email}
                  onChange={(event) => setEmail(event.target.value)}
                  placeholder="name@tutandtam.ru"
                  required
                />
              </Field>
              <Field label="Пароль">
                <TextInput
                  type="password"
                  autoComplete="current-password"
                  value={password}
                  onChange={(event) => setPassword(event.target.value)}
                  required
                />
              </Field>
              <Button type="submit" disabled={busy}>
                {busy ? "Входим…" : "Войти"}
              </Button>
            </form>
          )}

          {tab === "tourist" && (
            <div className="login__form">
              <form onSubmit={checkContract} className="login__form">
                <Field label="Номер договора" hint="Например, CN-2026-001 — номер из путевки.">
                  <TextInput
                    value={contract}
                    onChange={(event) => {
                      setContract(event.target.value);
                      setMembers(null);
                      setSelected(null);
                    }}
                    placeholder="CN-2026-001"
                    required
                  />
                </Field>
                <Button type="submit" variant="ghost" disabled={busy}>
                  Проверить договор
                </Button>
              </form>

              {members && members.length > 0 && (
                <div>
                  <p className="field__label" style={{ marginBottom: 8 }}>Кто вы в договоре?</p>
                  <div className="login__members">
                    {members.map((member) => (
                      <button
                        key={member.touristId}
                        className={`login__member ${selected === member.touristId ? "login__member--active" : ""}`}
                        onClick={() => setSelected(member.touristId)}
                      >
                        <span className="avatar" style={{ width: 30, height: 30, fontSize: 11 }}>
                          {member.fio.slice(0, 1)}
                        </span>
                        <span className="login__member-name">{member.fio}</span>
                      </button>
                    ))}
                  </div>
                  <div style={{ marginTop: 14 }}>
                    <Button onClick={submitTourist} disabled={busy || !selected}>
                      {busy ? "Входим…" : "Войти как турист"}
                    </Button>
                  </div>
                </div>
              )}
            </div>
          )}

          <div className="login__hint">
            Демо-доступ: менеджер <b>manager@tutandtam.ru</b> / <b>manager123</b>, гид{" "}
            <b>guide@tutandtam.ru</b> / <b>guide123</b>, турист по договору <b>CN-2026-001</b>.{" "}
            <button type="button" className="link-btn" onClick={fillDemo}>
              Заполнить
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
