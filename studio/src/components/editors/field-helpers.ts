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
