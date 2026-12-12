import { html } from "lit";
import { renderStringList } from "./field-helpers";
import { renderSortable } from "../sortable";
import type { SettingsSection } from "../../model/types";

/**
 * Settings-screen section list editor. Extracted from `ms-editor-screen`.
 * `onChange` receives the whole new list so the caller commits it through its
 * own mutation (undo-friendly).
 */
export function renderSectionsEditor(
  sections: SettingsSection[],
  onChange: (sections: SettingsSection[]) => void,
) {
  const patch = (i: number, fn: (s: SettingsSection) => void) => {
    const next = sections.map((s) => ({ ...s }));
    fn(next[i]);
    onChange(next);
  };
  return html`
    <h2>Sections</h2>
    ${renderSortable<SettingsSection>({
      id: "sections",
      items: sections,
      labelOf: (sec, i) => sec.title || `section ${i + 1}`,
      onReorder: onChange,
      renderItem: (sec, i) => html`
        <div class="card">
          <div class="card-head">
            <button
              class="ghost remove"
              aria-label="Remove section"
              @click=${() => onChange(sections.filter((_, j) => j !== i))}
            >
              Remove
            </button>
          </div>
          <label class="field">
            <span class="field-label">Section title</span>
            <input
              .value=${sec.title}
              @input=${(e: Event) =>
                patch(i, (s) => {
                  s.title = (e.target as HTMLInputElement).value;
                })}
            />
          </label>
          ${renderStringList(
            sec.fields,
            "Setting keys",
            "Comma-separated keys from Settings.",
            (v) => patch(i, (s) => (s.fields = v)),
          )}
        </div>
      `,
    })}
    <button
      @click=${() => onChange([...sections, { title: "Section", fields: [] }])}
    >
      + Add section
    </button>
  `;
}
