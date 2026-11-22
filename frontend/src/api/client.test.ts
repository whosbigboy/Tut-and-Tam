import { beforeEach, describe, expect, it } from "vitest";
import { ApiError, sessionStore } from "./client";

describe("sessionStore", () => {
  beforeEach(() => {
    localStorage.clear();
  });

  it("сохраняет и читает сессию", () => {
    sessionStore.write({ token: "abc", role: "MANAGER", userId: "u1", fio: "Анна" });
    const session = sessionStore.read();
    expect(session?.token).toBe("abc");
    expect(session?.role).toBe("MANAGER");
  });

  it("очищает сессию", () => {
    sessionStore.write({ token: "abc", role: "GUIDE", userId: "u1", fio: "Игорь" });
    sessionStore.clear();
    expect(sessionStore.read()).toBeNull();
  });

  it("не падает на битом json", () => {
    localStorage.setItem("tutandtam.session", "{broken");
    expect(sessionStore.read()).toBeNull();
  });
});

describe("ApiError", () => {
  it("хранит статус и ошибки полей", () => {
    const error = new ApiError("Проверьте поля", 400, { name: "must not be blank" });
    expect(error).toBeInstanceOf(Error);
    expect(error.status).toBe(400);
    expect(error.fieldErrors?.name).toBeDefined();
  });
});
