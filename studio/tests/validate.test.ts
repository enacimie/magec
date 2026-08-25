import { describe, expect, it } from "vitest";
import { validateSpec } from "../src/model/validate";
import type { Spec } from "../src/model/types";

const base: Spec = {
  schema: "1.0",
  app: { name: "T", id: "com.t.app", version: "1.0.0", versionCode: 1, minSdk: 24, targetSdk: 35 },
  entities: { Task: { label: "Task", fields: { title: { type: "text" } } } },
  screens: { List: { type: "list", entity: "Task" } as any },
  navigation: { start: "List", type: "stack" },
};

describe("validateSpec", () => {
  it("accepts a minimal valid spec", () => {
    expect(validateSpec(base).valid).toBe(true);
  });

  it("reports schema violations with paths", () => {
    const bad: Spec = JSON.parse(JSON.stringify(base));
    (bad.entities!.Task.fields as any).title.type = "nope";
    const r = validateSpec(bad);
    expect(r.valid).toBe(false);
    expect(r.errors.some((e) => e.path.includes("title"))).toBe(true);
  });

  it("date defaults are format-checked", () => {
    const bad: Spec = JSON.parse(JSON.stringify(base));
    (bad.entities!.Task.fields as any).due = { type: "date", default: "31/12-2026" };
    expect(validateSpec(bad).valid).toBe(false);
    const good: Spec = JSON.parse(JSON.stringify(bad));
    (good.entities!.Task.fields as any).due.default = "2026-12-31";
    expect(validateSpec(good).valid).toBe(true);
  });
});
