import yaml from "js-yaml";
import type { Spec } from "./types";

export function parseYaml(text: string): Spec {
  // JSON_SCHEMA keeps date-like scalars as strings; the default (core)
  // schema turns `2026-01-15` into a Date and round-trips it as
  // "2026-01-15T00:00:00.000Z" on dump.
  const data = yaml.load(text, { schema: yaml.JSON_SCHEMA });
  if (typeof data !== "object" || data === null || Array.isArray(data)) {
    throw new Error("app.yaml must contain a YAML mapping at the top level.");
  }
  return data as Spec;
}

export function toYaml(spec: Spec): string {
  return yaml.dump(spec, {
    lineWidth: -1,
    noRefs: true,
    sortKeys: false,
    quotingType: '"',
    forceQuotes: false,
  });
}
