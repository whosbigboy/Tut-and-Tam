import { describe, expect, it } from "vitest";
import { formatDate, formatDateTime, formatMoney, initials, plural, toLocalInput } from "./format";

describe("format", () => {
  it("форматирует дату в русском формате", () => {
    expect(formatDate("2026-05-01T10:00:00Z")).toMatch(/^0[12]\.05\.2026$/);
    expect(formatDate(null)).toBe("—");
    expect(formatDate("not-a-date")).toBe("—");
  });

  it("форматирует дату и время", () => {
    const value = formatDateTime("2026-05-01T10:00:00Z");
    expect(value).toContain("01.05.2026");
    expect(value).toMatch(/\d{2}:\d{2}$/);
  });

  it("форматирует деньги без копеек", () => {
    expect(formatMoney(78000)).toContain("78");
    expect(formatMoney(78000)).toContain("₽");
    expect(formatMoney(null)).toBe("—");
  });

  it("склоняет числительные", () => {
    expect(plural(1, "турист", "туриста", "туристов")).toBe("турист");
    expect(plural(3, "турист", "туриста", "туристов")).toBe("туриста");
    expect(plural(11, "турист", "туриста", "туристов")).toBe("туристов");
    expect(plural(21, "турист", "туриста", "туристов")).toBe("турист");
  });

  it("достаёт инициалы", () => {
    expect(initials("Иванова Мария Сергеевна")).toBe("ИМ");
    expect(initials(null)).toBe("—");
  });

  it("переводит ISO в значение datetime-local", () => {
    expect(toLocalInput("2026-05-01T10:00:00Z")).toMatch(/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}$/);
    expect(toLocalInput("")).toBe("");
  });
});
