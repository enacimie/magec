import { describe, expect, it } from "vitest";
import { parseYaml, toYaml } from "../src/model/yaml";
import type { Spec } from "../src/model/types";

describe("yaml round-trip", () => {
  it("keeps date-like scalars as strings (JSON_SCHEMA)", () => {
    const text = [
      'schema: "1.0"',
      "app: {name: T, id: com.t.app, version: \"1.0.0\", versionCode: 1}",
      "entities:",
      "  Task:",
      "    label: Task",
      "    fields:",
      "      due: {type: date, default: \"2026-01-15\"}",
      "navigation: {start: Home, type: stack}",
      "screens:",
      "  Home: {type: list, entity: Task}",
      "",
    ].join("\n");

    const spec = parseYaml(text);
    expect((spec.entities!.Task.fields as any).due.default).toBe("2026-01-15");

    const out = toYaml(spec);
    expect(out).toContain("2026-01-15");
    // The core schema would have produced a Date and dumped a timestamp.
    expect(out).not.toContain("T00:00:00");
  });

  it("rejects a non-mapping top level", () => {
    expect(() => parseYaml("- a\n- b\n")).toThrow(/mapping/);
    expect(() => parseYaml("42")).toThrow(/mapping/);
  });

  it("preserves showChoose then/else branches", () => {
    const spec = {
      schema: "1.0",
      app: { name: "T", id: "com.t.app", version: "1.0.0", versionCode: 1 },
      entities: { Task: { label: "Task", fields: { title: { type: "text" } } } },
      screens: {
        D: {
          type: "detail",
          entity: "Task",
          actions: [
            {
              type: "showChoose",
              label: "Elegir",
              message: "¿?",
              options: ["Sí", "No"],
              then: [{ type: "back" }],
              else: [{ type: "showSnackbar", message: "cancelled" }],
            },
          ],
        },
      },
      navigation: { start: "D", type: "stack" },
    } as unknown as Spec;

    const round = parseYaml(toYaml(spec));
    const action = (round.screens as any).D.actions[0];
    expect(action.type).toBe("showChoose");
    expect(action.options).toEqual(["Sí", "No"]);
    expect(action.then[0].type).toBe("back");
    expect(action.else[0].message).toBe("cancelled");
  });
});
