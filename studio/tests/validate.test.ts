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

  it("accepts HH:MM time defaults and date-only datetime defaults", () => {
    const spec: Spec = JSON.parse(JSON.stringify(base));
    const fields = spec.entities!.Task.fields as any;
    fields.alarm = { type: "time", default: "08:30" };
    fields.start = { type: "datetime", default: "2030-01-05" };
    spec.settings = {
      alarm: { type: "time", default: "08:30" },
    };
    const r = validateSpec(spec);
    expect(r.valid, JSON.stringify(r.errors)).toBe(true);

    (fields.alarm as any).default = "8:30";
    expect(validateSpec(spec).valid).toBe(false);
  });

  it("accepts the shapes the backend/plugins editors produce", () => {
    const spec: Spec = JSON.parse(JSON.stringify(base));
    spec.data = { backend: "rest", baseUrl: "https://api.example.com", auth: "apiKey", apiKeyName: "X-Key", apiKeyIn: "header", apiKey: "secret.API_KEY" };
    spec.secrets = ["API_KEY"];
    spec.plugins = [{ id: "tts", version: "0.3.0", source: "auto", config: {} }];
    spec.screens.List = { type: "plugin", plugin: "sensors", screen: "live", params: { rate: "100" } } as any;
    const r = validateSpec(spec);
    expect(r.valid, JSON.stringify(r.errors)).toBe(true);
  });

  it("rejects bearer auth and rail navigation (not implemented)", () => {
    const spec: Spec = JSON.parse(JSON.stringify(base));
    spec.data = { auth: "bearer" as any };
    spec.navigation = { start: "List", type: "rail" as any };
    const r = validateSpec(spec);
    expect(r.valid).toBe(false);
  });
});
