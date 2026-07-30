import { LitElement, html, css, nothing } from "lit";
import { customElement, property } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../../styles";
import { store, StoreController } from "../../model/store";
import { newAction } from "../../model/defaults";
import type {
  Action,
  ActionType,
  Screen,
  ScreenType,
  Widget,
} from "../../model/types";

const SCREEN_TYPES: ScreenType[] = [
  "list",
  "detail",
  "form",
  "dashboard",
  "settings",
  "login",
  "register",
  "custom",
  "web",
  "wizard",
];

const ACTION_TYPES: ActionType[] = [
  "navigate",
  "back",
  "save",
  "delete",
  "set",
  "call",
  "openUrl",
  "share",
  "logout",
  "refresh",
  "showSnackbar",
  "showDialog",
  "requestPermission",
  "startWorker",
  "submitForm",
];

@customElement("ms-editor-screen")
export class MsEditorScreen extends LitElement {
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
      h2 {
        margin: 24px 0 12px;
        font-size: 1.05rem;
      }
      .card-head {
        display: flex;
        justify-content: flex-end;
        margin-bottom: 8px;
      }
      .remove {
        color: var(--danger);
      }
      .list-row {
        display: grid;
        grid-template-columns: 1fr 1fr auto;
        gap: 12px;
        align-items: end;
        margin-bottom: 12px;
      }
    `,
  ];

  private storeCtrl = new StoreController(this);

  @property() name = "";
  @property({ attribute: false }) screen!: Screen;

  private get entityNames(): string[] {
    return Object.keys(store.getSpec().entities ?? {});
  }

  private get screenNames(): string[] {
    return Object.keys(store.getSpec().screens ?? {});
  }

  private entityFields(entity?: string): string[] {
    if (!entity) return [];
    return Object.keys(store.getSpec().entities?.[entity]?.fields ?? {});
  }

  private mutate(fn: (s: Screen) => void): void {
    store.update((d) => {
      const s = d.screens?.[this.name];
      if (s) fn(s);
    });
  }

  private renameScreen = (newName: string): void => {
    const old = this.name;
    if (!newName || newName === old) return;
    store.update((d) => {
      const screens = d.screens ?? {};
      if (screens[newName] || !screens[old]) return;
      const v = screens[old];
      delete screens[old];
      screens[newName] = v;
      const nav = d.navigation;
      if (nav) {
        if (nav.start === old) nav.start = newName;
        for (const t of nav.tabs ?? []) if (t.route === old) t.route = newName;
        const routes = nav.routes ?? {};
        if (routes[old]) {
          routes[newName] = routes[old];
          delete routes[old];
        }
        for (const r of Object.values(routes))
          if (r.screen === old) r.screen = newName;
      }
      for (const s of Object.values(screens)) {
        for (const a of s.actions ?? []) if (a.route === old) a.route = newName;
      }
    });
    store.select({ kind: "screen", name: newName });
  };

  private stringList(value: string[] | undefined, label: string, hint: string, onSet: (v: string[]) => void) {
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

  private renderActions(actions: Action[] | undefined, onSet: (a: Action[]) => void) {
    const list = actions ?? [];
    const patch = (i: number, fn: (a: Action) => void) => {
      const next = list.map((a) => ({ ...a }));
      fn(next[i]);
      onSet(next);
    };
    return html`
      ${list.map(
        (a, i) => html`
          <div class="card">
            <div class="card-head">
              <button
                class="ghost remove"
                aria-label="Remove action"
                @click=${() => onSet(list.filter((_, j) => j !== i))}
              >
                Remove
              </button>
            </div>
            <div class="list-row">
              <label class="field" style="margin:0">
                <span class="field-label">Type</span>
                <select
                  @change=${(e: Event) =>
                    patch(i, (act) => {
                      act.type = (e.target as HTMLSelectElement).value as ActionType;
                    })}
                >
                  ${ACTION_TYPES.map(
                    (t) => html`<option value=${t} ?selected=${a.type === t}>${t}</option>`,
                  )}
                </select>
              </label>
              <label class="field" style="margin:0">
                <span class="field-label">Label</span>
                <input
                  .value=${a.label ?? ""}
                  @input=${(e: Event) =>
                    patch(i, (act) => {
                      act.label = (e.target as HTMLInputElement).value;
                    })}
                />
              </label>
              <label class="field" style="margin:0">
                <span class="field-label">Icon</span>
                <input
                  .value=${a.icon ?? ""}
                  @input=${(e: Event) =>
                    patch(i, (act) => {
                      act.icon = (e.target as HTMLInputElement).value;
                    })}
                />
              </label>
            </div>
            ${a.type === "navigate"
              ? html`
                  <label class="field">
                    <span class="field-label">Route (screen)</span>
                    <select
                      @change=${(e: Event) =>
                        patch(i, (act) => {
                          act.route = (e.target as HTMLSelectElement).value;
                        })}
                    >
                      <option value="">— select —</option>
                      ${this.screenNames.map(
                        (n) => html`<option value=${n} ?selected=${a.route === n}>${n}</option>`,
                      )}
                    </select>
                  </label>
                `
              : nothing}
            ${a.type === "set"
              ? html`
                  <div class="row">
                    <label class="field">
                      <span class="field-label">Field</span>
                      <input
                        .value=${a.field ?? ""}
                        @input=${(e: Event) =>
                          patch(i, (act) => {
                            act.field = (e.target as HTMLInputElement).value;
                          })}
                      />
                    </label>
                    <label class="field">
                      <span class="field-label">Value</span>
                      <input
                        .value=${a.value ?? ""}
                        @input=${(e: Event) =>
                          patch(i, (act) => {
                            act.value = (e.target as HTMLInputElement).value;
                          })}
                      />
                    </label>
                  </div>
                `
              : nothing}
            ${a.type === "showSnackbar"
              ? html`
                  <label class="field">
                    <span class="field-label">Message</span>
                    <input
                      .value=${a.message ?? ""}
                      @input=${(e: Event) =>
                        patch(i, (act) => {
                          act.message = (e.target as HTMLInputElement).value;
                        })}
                    />
                  </label>
                `
              : nothing}
            <label class="field">
              <span class="field-label">Confirm message (optional)</span>
              <input
                .value=${a.confirm ?? ""}
                @input=${(e: Event) =>
                  patch(i, (act) => {
                    const v = (e.target as HTMLInputElement).value;
                    if (v) act.confirm = v;
                    else delete act.confirm;
                  })}
              />
            </label>
            <label class="field">
              <span class="field-label">Visible if (SEL, optional)</span>
              <input
                .value=${a.visibleIf ?? ""}
                @input=${(e: Event) =>
                  patch(i, (act) => {
                    const v = (e.target as HTMLInputElement).value;
                    if (v) act.visibleIf = v;
                    else delete act.visibleIf;
                  })}
              />
            </label>
          </div>
        `,
      )}
      <button @click=${() => onSet([...list, newAction("navigate")])}>
        + Add action
      </button>
    `;
  }

  private renderList(s: Screen) {
    return html`
      ${this.stringList(
        s.search,
        "Search fields",
        "Comma-separated field names.",
        (v) => this.mutate((sc) => (sc.search = v)),
      )}
      <label class="field">
        <span class="field-label">Sort</span>
        <input
          .value=${s.sort ?? ""}
          placeholder="dueDate asc"
          @input=${(e: Event) =>
            this.mutate((sc) => {
              const v = (e.target as HTMLInputElement).value;
              if (v) sc.sort = v;
              else delete sc.sort;
            })}
        />
      </label>

      <h2>List item</h2>
      <div class="row">
        <label class="field">
          <span class="field-label">Title field</span>
          <input
            .value=${s.items?.title ?? ""}
            @input=${(e: Event) =>
              this.mutate((sc) => {
                sc.items ??= { title: "" };
                sc.items.title = (e.target as HTMLInputElement).value;
              })}
          />
        </label>
        <label class="field">
          <span class="field-label">Subtitle field</span>
          <input
            .value=${s.items?.subtitle ?? ""}
            @input=${(e: Event) =>
              this.mutate((sc) => {
                sc.items ??= { title: "" };
                sc.items.subtitle = (e.target as HTMLInputElement).value;
              })}
          />
        </label>
      </div>

      <h2>Empty state</h2>
      <div class="row">
        <label class="field">
          <span class="field-label">Empty icon</span>
          <input
            .value=${s.empty?.icon ?? ""}
            @input=${(e: Event) =>
              this.mutate((sc) => {
                sc.empty ??= { icon: "folder", title: "" };
                sc.empty.icon = (e.target as HTMLInputElement).value;
              })}
          />
        </label>
        <label class="field">
          <span class="field-label">Empty title</span>
          <input
            .value=${s.empty?.title ?? ""}
            @input=${(e: Event) =>
              this.mutate((sc) => {
                sc.empty ??= { icon: "folder", title: "" };
                sc.empty.title = (e.target as HTMLInputElement).value;
              })}
          />
        </label>
      </div>

      <h2>Actions</h2>
      ${this.renderActions(s.actions, (a) => this.mutate((sc) => (sc.actions = a)))}
    `;
  }

  private renderFormOrDetail(s: Screen) {
    return html`
      ${this.stringList(
        s.fields,
        "Fields",
        "Comma-separated field names of the entity.",
        (v) => this.mutate((sc) => (sc.fields = v)),
      )}
      ${s.type === "form"
        ? html`
            <label class="field">
              <span class="field-label">Layout</span>
              <select
                @change=${(e: Event) =>
                  this.mutate((sc) => {
                    sc.layout = (e.target as HTMLSelectElement).value as "vertical";
                  })}
              >
                ${["vertical", "horizontal", "grid"].map(
                  (v) => html`<option value=${v} ?selected=${s.layout === v}>${v}</option>`,
                )}
              </select>
            </label>
            <h2>On save</h2>
            ${this.renderActions(s.onSave as Action[] | undefined, (a) =>
              this.mutate((sc) => (sc.onSave = a)),
            )}
            <h2>On delete</h2>
            ${this.renderActions(s.onDelete as Action[] | undefined, (a) =>
              this.mutate((sc) => (sc.onDelete = a)),
            )}
          `
        : html`
            <h2>Actions</h2>
            ${this.renderActions(s.actions, (a) =>
              this.mutate((sc) => (sc.actions = a)),
            )}
          `}
    `;
  }

  private renderDashboard(s: Screen) {
    const widgets = s.widgets ?? [];
    const patchW = (i: number, fn: (w: Widget) => void) => {
      const next = widgets.map((w) => ({ ...w }));
      fn(next[i]);
      this.mutate((sc) => (sc.widgets = next));
    };
    return html`
      <h2>Widgets</h2>
      ${widgets.map(
        (w, i) => html`
          <div class="card">
            <div class="card-head">
              <button
                class="ghost remove"
                aria-label="Remove widget"
                @click=${() =>
                  this.mutate(
                    (sc) => (sc.widgets = widgets.filter((_, j) => j !== i)),
                  )}
              >
                Remove
              </button>
            </div>
            <div class="list-row">
              <label class="field" style="margin:0">
                <span class="field-label">Type</span>
                <select
                  @change=${(e: Event) =>
                    patchW(i, (wg) => {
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
                    patchW(i, (wg) => {
                      wg.entity = (e.target as HTMLSelectElement).value;
                    })}
                >
                  <option value="">— select —</option>
                  ${this.entityNames.map(
                    (n) => html`<option value=${n} ?selected=${w.entity === n}>${n}</option>`,
                  )}
                </select>
              </label>
              <label class="field" style="margin:0">
                <span class="field-label">Label</span>
                <input
                  .value=${w.label ?? ""}
                  @input=${(e: Event) =>
                    patchW(i, (wg) => {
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
                        patchW(i, (wg) => {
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
                          patchW(i, (wg) => {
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
                          patchW(i, (wg) => {
                            wg.groupBy = (e.target as HTMLInputElement).value;
                          })}
                      />
                    </label>
                    <label class="field" style="margin:0">
                      <span class="field-label">Value</span>
                      <input
                        .value=${w.value ?? ""}
                        @input=${(e: Event) =>
                          patchW(i, (wg) => {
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
                          patchW(i, (wg) => {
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
                          patchW(i, (wg) => {
                            wg.sort = (e.target as HTMLInputElement).value;
                          })}
                      />
                    </label>
                  </div>
                `
              : nothing}
          </div>
        `,
      )}
      <button
        @click=${() =>
          this.mutate((sc) => {
            sc.widgets ??= [];
            sc.widgets.push({ type: "stat", label: "Total", expression: "count()" });
          })}
      >
        + Add widget
      </button>
    `;
  }

  private renderSettingsScreen(s: Screen) {
    const sections = s.sections ?? [];
    return html`
      <h2>Sections</h2>
      ${sections.map(
        (sec, i) => html`
          <div class="card">
            <div class="card-head">
              <button
                class="ghost remove"
                aria-label="Remove section"
                @click=${() =>
                  this.mutate(
                    (sc) => (sc.sections = sections.filter((_, j) => j !== i)),
                  )}
              >
                Remove
              </button>
            </div>
            <label class="field">
              <span class="field-label">Section title</span>
              <input
                .value=${sec.title}
                @input=${(e: Event) =>
                  this.mutate((sc) => {
                    (sc.sections ??= [])[i].title = (e.target as HTMLInputElement).value;
                  })}
              />
            </label>
            ${this.stringList(
              sec.fields,
              "Setting keys",
              "Comma-separated keys from Settings.",
              (v) =>
                this.mutate((sc) => {
                  (sc.sections ??= [])[i].fields = v;
                }),
            )}
          </div>
        `,
      )}
      <button
        @click=${() =>
          this.mutate((sc) => {
            sc.sections ??= [];
            sc.sections.push({ title: "Section", fields: [] });
          })}
      >
        + Add section
      </button>
    `;
  }

  render() {
    const s = this.screen;
    const needsEntity = ["list", "detail", "form"].includes(s.type);

    return html`
      <h1>Screen: ${this.name}</h1>
      <p class="subtitle">Configure the "${this.name}" screen.</p>

      <div class="list-row">
        <label class="field" style="margin:0">
          <span class="field-label">Screen name (key)</span>
          <input
            .value=${this.name}
            @change=${(e: Event) =>
              this.renameScreen((e.target as HTMLInputElement).value)}
          />
        </label>
        <label class="field" style="margin:0">
          <span class="field-label">Type</span>
          <select
            @change=${(e: Event) =>
              this.mutate((sc) => {
                sc.type = (e.target as HTMLSelectElement).value as ScreenType;
              })}
          >
            ${SCREEN_TYPES.map(
              (t) => html`<option value=${t} ?selected=${s.type === t}>${t}</option>`,
            )}
          </select>
        </label>
        <label class="field" style="margin:0">
          <span class="field-label">Label</span>
          <input
            .value=${s.label ?? ""}
            @input=${(e: Event) =>
              this.mutate((sc) => {
                sc.label = (e.target as HTMLInputElement).value;
              })}
          />
        </label>
      </div>

      ${needsEntity
        ? html`
            <label class="field">
              <span class="field-label">Entity</span>
              <select
                @change=${(e: Event) =>
                  this.mutate((sc) => {
                    sc.entity = (e.target as HTMLSelectElement).value;
                  })}
              >
                <option value="">— select —</option>
                ${this.entityNames.map(
                  (n) => html`<option value=${n} ?selected=${s.entity === n}>${n}</option>`,
                )}
              </select>
              ${s.entity
                ? html`<span class="hint"
                    >Fields: ${this.entityFields(s.entity).join(", ") || "—"}</span
                  >`
                : nothing}
            </label>
          `
        : nothing}
      ${s.type === "detail"
        ? html`
            <span class="hint"
              >For detail screens, "label" is the field used as the title.</span
            >
          `
        : nothing}

      ${s.type === "list"
        ? this.renderList(s)
        : s.type === "form" || s.type === "detail"
          ? this.renderFormOrDetail(s)
          : s.type === "dashboard"
            ? this.renderDashboard(s)
            : s.type === "settings"
              ? this.renderSettingsScreen(s)
              : html`<p class="hint">
                  This screen type uses minimal configuration. Edit its label and
                  entity above; advanced properties can be added in the YAML.
                </p>`}
    `;
  }
}
