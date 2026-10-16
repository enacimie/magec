import { html } from "lit";

/**
 * Comma-separated string-list field (search fields, form fields, setting
 * keys…). Parses on `change` (blur/Enter), not on every keystroke, so typing
 * a comma never re-renders the list mid-edit.
 */
export function renderStringList(
  value: string[] | undefined,
  label: string,
  hint: string,
  onSet: (v: string[]) => void,
) {
  return html`
    <label class="field">
      <span class="field-label">${label}</span>
      <input
        .value=${(value ?? []).join(", ")}
        @change=${(e: Event) =>
          onSet(
            (e.target as HTMLInputElement).value
              .split(",")
              .map((s) => s.trim())
              .filter(Boolean),
          )}
      />
      <span class="hint">${hint}</span>
    </label>
  `;
}

/**
 * `key=value` pairs, one per line (plugin params, route params…). Parses on
 * `change` so typing a newline never re-renders mid-edit.
 */
export function renderKeyValueList(
  value: Record<string, string> | undefined,
  label: string,
  hint: string,
  onSet: (v: Record<string, string>) => void,
) {
  const text = Object.entries(value ?? {})
    .map(([k, v]) => `${k}=${v}`)
    .join("\n");
  return html`
    <label class="field">
      <span class="field-label">${label}</span>
      <textarea
        rows="3"
        .value=${text}
        @change=${(e: Event) => {
          const out: Record<string, string> = {};
          for (const line of (e.target as HTMLTextAreaElement).value.split("\n")) {
            const t = line.trim();
            if (!t) continue;
            const eq = t.indexOf("=");
            if (eq < 0) continue;
            out[t.slice(0, eq).trim()] = t.slice(eq + 1).trim();
          }
          onSet(out);
        }}
      ></textarea>
      <span class="hint">${hint}</span>
    </label>
  `;
}
