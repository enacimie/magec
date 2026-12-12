import { html, nothing } from "lit";
import { renderSortable } from "../sortable";
import type { Widget } from "../../model/types";

/**
 * Dashboard widget list editor (stat/chart/list). Extracted from
 * `ms-editor-screen` to keep that file focused. `onChange` receives the whole
 * new list so the caller commits it through its own mutation (undo-friendly).
 */
export function renderWidgetsEditor(
  widgets: Widget[],
  entityNames: string[],
  onChange: (widgets: Widget[]) => void,
) {
  const patch = (i: number, fn: (w: Widget) => void) => {
    const next = widgets.map((w) => ({ ...w }));
    fn(next[i]);
    onChange(next);
  };
  return html`
    <h2>Widgets</h2>
    ${renderSortable<Widget>({
      id: "widgets",
      items: widgets,
      labelOf: (w, i) => w.label || `${w.type} widget ${i + 1}`,
      onReorder: onChange,
      renderItem: (w, i) => html`
        <div class="card">
          <div class="card-head">
            <button
              class="ghost remove"
              aria-label="Remove widget"
              @click=${() => onChange(widgets.filter((_, j) => j !== i))}
            >
              Remove
            </button>
          </div>
          <div class="list-row">
            <label class="field" style="margin:0">
              <span class="field-label">Type</span>
              <select
                @change=${(e: Event) =>
                  patch(i, (wg) => {
                    wg.type = (e.target as HTMLSelectElement).value as Widget["type"];
                  })}
              >
                ${["stat", "chart", "list"].map(
                  (t) => html`<option value=${t} ?selected=${w.type === t}>${t}</option>`,
                )}
              </select>
            </label>
            <label class="field" style="margin:0">
              <span class="field-label">Entity</span>
              <select
                @change=${(e: Event) =>
                  patch(i, (wg) => {
                    wg.entity = (e.target as HTMLSelectElement).value;
                  })}
              >
                <option value="">— select —</option>
                ${entityNames.map(
                  (n) => html`<option value=${n} ?selected=${w.entity === n}>${n}</option>`,
                )}
              </select>
            </label>
            <label class="field" style="margin:0">
              <span class="field-label">Label</span>
              <input
                .value=${w.label ?? ""}
                @input=${(e: Event) =>
                  patch(i, (wg) => {
                    wg.label = (e.target as HTMLInputElement).value;
                  })}
              />
            </label>
          </div>
          ${w.type === "stat"
            ? html`
                <label class="field">
                  <span class="field-label">Expression (SEL)</span>
                  <input
                    .value=${w.expression ?? ""}
                    placeholder="count(tasks)"
                    @input=${(e: Event) =>
                      patch(i, (wg) => {
                        wg.expression = (e.target as HTMLInputElement).value;
                      })}
                  />
                </label>
              `
            : nothing}
          ${w.type === "chart"
            ? html`
                <div class="list-row">
                  <label class="field" style="margin:0">
                    <span class="field-label">Kind</span>
                    <select
                      @change=${(e: Event) =>
                        patch(i, (wg) => {
                          wg.kind = (e.target as HTMLSelectElement)
                            .value as Widget["kind"];
                        })}
                    >
                      ${["pie", "bar", "line"].map(
                        (k) => html`<option value=${k} ?selected=${w.kind === k}>${k}</option>`,
                      )}
                    </select>
                  </label>
                  <label class="field" style="margin:0">
                    <span class="field-label">Group by</span>
                    <input
                      .value=${w.groupBy ?? ""}
                      @input=${(e: Event) =>
                        patch(i, (wg) => {
                          wg.groupBy = (e.target as HTMLInputElement).value;
                        })}
                    />
                  </label>
                  <label class="field" style="margin:0">
                    <span class="field-label">Value</span>
                    <input
                      .value=${w.value ?? ""}
                      @input=${(e: Event) =>
                        patch(i, (wg) => {
                          wg.value = (e.target as HTMLInputElement).value;
                        })}
                    />
                  </label>
                </div>
              `
            : nothing}
          ${w.type === "list"
            ? html`
                <div class="row">
                  <label class="field">
                    <span class="field-label">Limit</span>
                    <input
                      type="number"
                      .value=${w.limit != null ? String(w.limit) : ""}
                      @input=${(e: Event) =>
                        patch(i, (wg) => {
                          const v = (e.target as HTMLInputElement).value;
                          wg.limit = v === "" ? undefined : Number(v);
                        })}
                    />
                  </label>
                  <label class="field">
                    <span class="field-label">Sort</span>
                    <input
                      .value=${w.sort ?? ""}
                      @input=${(e: Event) =>
                        patch(i, (wg) => {
                          wg.sort = (e.target as HTMLInputElement).value;
                        })}
                    />
                  </label>
                </div>
              `
            : nothing}
        </div>
      `,
    })}
    <button
      @click=${() =>
        onChange([...widgets, { type: "stat", label: "Total", expression: "count()" }])}
    >
      + Add widget
    </button>
  `;
}
