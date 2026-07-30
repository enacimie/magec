import { LitElement, html, css } from "lit";
import { customElement } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../../styles";
import { store, StoreController } from "../../model/store";
import { newSetting } from "../../model/defaults";
import type { Setting, SettingType } from "../../model/types";

const SETTING_TYPES: SettingType[] = [
  "text",
  "int",
  "decimal",
  "currency",
  "boolean",
  "date",
  "time",
  "email",
  "phone",
  "url",
  "enum",
];

@customElement("ms-editor-settings")
export class MsEditorSettings extends LitElement {
  static styles = [
    baseStyles,
    controlStyles,
    css`
      .card {
        border: 1px solid var(--border);
        border-radius: var(--radius);
        padding: 16px;
        margin-bottom: 16px;
        background: var(--panel);
      }
      .card-head {
        display: grid;
        grid-template-columns: 1fr 1fr auto;
        gap: 12px;
        align-items: end;
        margin-bottom: 12px;
      }
      .remove {
        color: var(--danger);
      }
    `,
  ];

  private storeCtrl = new StoreController(this);

  private mutate(fn: (settings: Record<string, Setting>) => void): void {
    store.update((d) => {
      d.settings ??= {};
      fn(d.settings);
    });
  }

  render() {
    const settings = Object.entries(store.getSpec().settings ?? {});

    return html`
      <h1>Settings</h1>
      <p class="subtitle">User-configurable preferences, editable on a settings screen.</p>

      ${settings.map(
        ([key, s]) => html`
          <div class="card">
            <div class="card-head">
              <label class="field" style="margin:0">
                <span class="field-label">Key</span>
                <input
                  .value=${key}
                  @change=${(e: Event) => {
                    const nk = (e.target as HTMLInputElement).value;
                    if (!nk || nk === key) return;
                    this.mutate((map) => {
                      if (map[nk]) return;
                      map[nk] = map[key];
                      delete map[key];
                    });
                  }}
                />
              </label>
              <label class="field" style="margin:0">
                <span class="field-label">Type</span>
                <select
                  @change=${(e: Event) =>
                    this.mutate((map) => {
                      map[key].type = (e.target as HTMLSelectElement).value as SettingType;
                      if (map[key].type === "enum" && !map[key].values)
                        map[key].values = ["A", "B"];
                    })}
                >
                  ${SETTING_TYPES.map(
                    (t) => html`<option value=${t} ?selected=${s.type === t}>${t}</option>`,
                  )}
                </select>
              </label>
              <button
                class="ghost remove"
                aria-label="Remove setting"
                @click=${() =>
                  this.mutate((map) => {
                    delete map[key];
                  })}
              >
                Remove
              </button>
            </div>

            <label class="field">
              <span class="field-label">Label</span>
              <input
                .value=${s.label ?? ""}
                @input=${(e: Event) =>
                  this.mutate((map) => {
                    map[key].label = (e.target as HTMLInputElement).value;
                  })}
              />
            </label>

            ${s.type === "enum"
              ? html`
                  <label class="field">
                    <span class="field-label">Values (comma separated)</span>
                    <input
                      .value=${(s.values ?? []).join(", ")}
                      @change=${(e: Event) =>
                        this.mutate((map) => {
                          map[key].values = (e.target as HTMLInputElement).value
                            .split(",")
                            .map((v) => v.trim())
                            .filter(Boolean);
                        })}
                    />
                  </label>
                `
              : html`
                  <label class="field">
                    <span class="field-label">Default</span>
                    <input
                      .value=${s.default != null ? String(s.default) : ""}
                      @input=${(e: Event) =>
                        this.mutate((map) => {
                          const v = (e.target as HTMLInputElement).value;
                          if (v === "") delete map[key].default;
                          else if (map[key].type === "boolean")
                            map[key].default = v === "true";
                          else if (["int", "decimal", "currency"].includes(map[key].type))
                            map[key].default = Number(v);
                          else map[key].default = v;
                        })}
                    />
                  </label>
                `}
          </div>
        `,
      )}

      <button
        class="primary"
        @click=${() => {
          const existing = new Set(Object.keys(store.getSpec().settings ?? {}));
          let key = "setting";
          let i = 2;
          while (existing.has(key)) key = `setting${i++}`;
          this.mutate((map) => {
            map[key] = newSetting();
          });
        }}
      >
        + Add setting
      </button>
    `;
  }
}
