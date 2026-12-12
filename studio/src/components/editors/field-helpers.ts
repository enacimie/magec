import { html } from "lit";
import { renderSortable } from "../sortable";
import type { FieldRef } from "../../model/types";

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
 * Ordered form/detail field list. Unlike the old comma-separated input this
 * preserves embedded components and allows reordering (drag or move buttons).
 */
export function renderFieldList(
  fields: FieldRef[] | undefined,
  available: string[],
  onChange: (fields: FieldRef[]) => void,
) {
  const list = fields ?? [];
  const isField = (f: FieldRef): f is string => typeof f === "string";
  const labelOf = (f: FieldRef) =>
    isField(f)
      ? f
      : `component: ${f.component?.plugin ?? "?"}/${f.component?.component ?? "?"}`;
  const used = new Set(list.filter(isField));
  const candidates = available.filter((n) => !used.has(n));
  return html`
    <h2>Fields</h2>
    ${renderSortable<FieldRef>({
      id: "fields",
      items: list,
      labelOf: labelOf,
      onReorder: onChange,
      renderItem: (f, i) => html`
        <div class="field-ref">
          <span>${labelOf(f)}</span>
          <button
            class="ghost remove"
            aria-label=${`Remove field ${labelOf(f)}`}
            @click=${() => onChange(list.filter((_, j) => j !== i))}
          >
            Remove
          </button>
        </div>
      `,
    })}
    <label class="field">
      <span class="field-label">Add a field</span>
      <select
        @change=${(e: Event) => {
          const select = e.target as HTMLSelectElement;
          const value = select.value;
          select.value = "";
          if (value) onChange([...list, value]);
        }}
      >
        <option value="">— choose a field —</option>
        ${candidates.map(
          (n) => html`<option value=${n}>${n}</option>`,
        )}
      </select>
      <span class="hint">
        Fields come from the screen's entity; drag or use ↑/↓ to reorder.
        Embedded components (edited in the YAML) are preserved.
      </span>
    </label>
  `;
}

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
