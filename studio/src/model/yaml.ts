import yaml from "js-yaml";
import type { Spec } from "./types";

export function parseYaml(text: string): Spec {
  const data = yaml.load(text);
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
