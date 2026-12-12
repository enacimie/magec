import { LitElement, html, css, nothing } from "lit";
import { customElement } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../../styles";
import { store, StoreController } from "../../model/store";
import { defaultNavigation } from "../../model/defaults";
import { NAV_TYPES } from "../../model/vocabulary";
import { renderSortable } from "../sortable";
import type { NavType, Route, Tab } from "../../model/types";

@customElement("ms-editor-navigation")
export class MsEditorNavigation extends LitElement {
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
      }
      .remove {
        color: var(--danger);
      }
      .row3 {
        display: grid;
        grid-template-columns: 1fr 1fr 1fr auto;
        gap: 12px;
        align-items: end;
      }
    `,
  ];

  private storeCtrl = new StoreController(this);

  private get screenNames(): string[] {
    return Object.keys(store.getSpec().screens ?? {});
  }

  private mutate(fn: (nav: NonNullable<ReturnType<typeof store.getSpec>["navigation"]>) => void): void {
    store.update((d) => {
      d.navigation ??= defaultNavigation();
      fn(d.navigation);
    });
  }

  render() {
    const nav = store.getSpec().navigation ?? defaultNavigation();
    const tabs = nav.tabs ?? [];
    const routes = Object.entries(nav.routes ?? {});
    const showTabs = nav.type !== "stack";

    return html`
      <h1>Navigation</h1>
      <p class="subtitle">Entry point and navigation structure.</p>

      <div class="row">
        <label class="field">
          <span class="field-label">Start screen</span>
          <select
            @change=${(e: Event) =>
              this.mutate((n) => {
                n.start = (e.target as HTMLSelectElement).value;
              })}
          >
            <option value="">— select —</option>
            ${this.screenNames.map(
              (n) => html`<option value=${n} ?selected=${nav.start === n}>${n}</option>`,
            )}
          </select>
        </label>
        <label class="field">
          <span class="field-label">Type</span>
          <select
            @change=${(e: Event) =>
              this.mutate((n) => {
                n.type = (e.target as HTMLSelectElement).value as NavType;
              })}
          >
            ${NAV_TYPES.map(
              (t) => html`<option value=${t} ?selected=${nav.type === t}>${t}</option>`,
            )}
          </select>
        </label>
      </div>

      ${showTabs
        ? html`
            <h2>Tabs</h2>
            ${renderSortable<Tab>({
              id: "tabs",
              items: tabs,
              labelOf: (t, i) => t.label || `tab ${i + 1}`,
              onReorder: (next) =>
                this.mutate((n) => {
                  n.tabs = next;
                }),
              renderItem: (t, i) => html`
                <div class="card">
                  <div class="row3">
                    <label class="field" style="margin:0">
                      <span class="field-label">Label</span>
                      <input
                        .value=${t.label}
                        @input=${(e: Event) =>
                          this.mutate((n) => {
                            (n.tabs as Tab[])[i].label = (e.target as HTMLInputElement).value;
                          })}
                      />
                    </label>
                    <label class="field" style="margin:0">
                      <span class="field-label">Icon</span>
                      <input
                        .value=${t.icon}
                        @input=${(e: Event) =>
                          this.mutate((n) => {
                            (n.tabs as Tab[])[i].icon = (e.target as HTMLInputElement).value;
                          })}
                      />
                    </label>
                    <label class="field" style="margin:0">
                      <span class="field-label">Route (screen)</span>
                      <select
                        @change=${(e: Event) =>
                          this.mutate((n) => {
                            (n.tabs as Tab[])[i].route = (e.target as HTMLSelectElement).value;
                          })}
                      >
                        <option value="">— select —</option>
                        ${this.screenNames.map(
                          (n) => html`<option value=${n} ?selected=${t.route === n}>${n}</option>`,
                        )}
                      </select>
                    </label>
                    <button
                      class="ghost remove"
                      aria-label="Remove tab"
                      @click=${() =>
                        this.mutate((n) => {
                          n.tabs = (n.tabs ?? []).filter((_, j) => j !== i);
                        })}
                    >
                      Remove
                    </button>
                  </div>
                </div>
              `,
            })}
            <button
              @click=${() =>
                this.mutate((n) => {
                  n.tabs ??= [];
                  n.tabs.push({ label: "Tab", icon: "home", route: "" });
                })}
            >
              + Add tab
            </button>
          `
        : nothing}

      <h2>Routes (non-tab screens)</h2>
      ${routes.map(
        ([rname, r]) => html`
          <div class="card">
            <div class="card-head">
              <button
                class="ghost remove"
                aria-label="Remove route"
                @click=${() =>
                  this.mutate((n) => {
                    delete (n.routes ?? {})[rname];
                  })}
              >
                Remove
              </button>
            </div>
            <div class="row3">
              <label class="field" style="margin:0">
                <span class="field-label">Route name</span>
                <input .value=${rname} disabled />
              </label>
              <label class="field" style="margin:0">
                <span class="field-label">Screen</span>
                <select
                  @change=${(e: Event) =>
                    this.mutate((n) => {
                      (n.routes as Record<string, Route>)[rname].screen = (
                        e.target as HTMLSelectElement
                      ).value;
                    })}
                >
                  <option value="">— select —</option>
                  ${this.screenNames.map(
                    (n) => html`<option value=${n} ?selected=${r.screen === n}>${n}</option>`,
                  )}
                </select>
              </label>
              <label class="check" style="margin:0">
                <span class="field-label">Has id param</span>
                <input
                  type="checkbox"
                  style="width:22px;height:22px;accent-color:var(--accent)"
                  .checked=${r.params?.id === "string"}
                  @change=${(e: Event) =>
                    this.mutate((n) => {
                      const route = (n.routes as Record<string, Route>)[rname];
                      if ((e.target as HTMLInputElement).checked)
                        route.params = { id: "string" };
                      else delete route.params;
                    })}
                />
              </label>
              <span></span>
            </div>
          </div>
        `,
      )}
      <button
        @click=${() => {
          const existing = new Set(Object.keys(nav.routes ?? {}));
          let rname = "Route";
          let i = 2;
          while (existing.has(rname)) rname = `Route${i++}`;
          this.mutate((n) => {
            n.routes ??= {};
            n.routes[rname] = { screen: "" };
          });
        }}
      >
        + Add route
      </button>
      ${nothing}
    `;
  }
}
