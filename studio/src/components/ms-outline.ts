import { LitElement, html, css, nothing } from "lit";
import { customElement } from "lit/decorators.js";
import { baseStyles } from "../styles";
import { store, StoreController } from "../model/store";
import type { Selection } from "../model/types";
import { newEntity, newScreen } from "../model/defaults";

@customElement("ms-outline")
export class MsOutline extends LitElement {
  static styles = [
    baseStyles,
    css`
      :host {
        display: block;
        padding: 12px;
      }
      .group-title {
        display: flex;
        align-items: center;
        justify-content: space-between;
        font-size: 0.72rem;
        text-transform: uppercase;
        letter-spacing: 0.06em;
        color: var(--text-faint);
        margin: 16px 8px 6px;
      }
      .group-title:first-child {
        margin-top: 0;
      }
      button {
        all: unset;
        box-sizing: border-box;
        display: flex;
        align-items: center;
        gap: 8px;
        width: 100%;
        min-height: 44px;
        padding: 0 10px;
        border-radius: var(--radius-sm);
        color: var(--text-dim);
        cursor: pointer;
      }
      button:hover {
        background: var(--panel-2);
        color: var(--text);
      }
      button[aria-current="page"] {
        background: var(--panel-3);
        color: var(--accent);
        font-weight: 600;
      }
      :focus-visible {
        outline: 3px solid var(--accent);
        outline-offset: -2px;
      }
      .add {
        all: unset;
        cursor: pointer;
        color: var(--text-faint);
        font-size: 1.2rem;
        line-height: 1;
        min-width: 44px;
        min-height: 44px;
        display: inline-flex;
        align-items: center;
        justify-content: center;
        border-radius: var(--radius-sm);
      }
      .add:hover {
        color: var(--accent);
        background: var(--panel-3);
      }
      .child {
        padding-left: 26px;
      }
    `,
  ];

  private storeCtrl = new StoreController(this);

  private isSelected(sel: Selection): boolean {
    const cur = store.getSelection();
    return JSON.stringify(cur) === JSON.stringify(sel);
  }

  private item(sel: Selection, label: string, child = false) {
    return html`
      <button
        class=${child ? "child" : ""}
        aria-current=${this.isSelected(sel) ? "page" : nothing}
        @click=${() => store.select(sel)}
      >
        ${label}
      </button>
    `;
  }

  private uniqueName(map: Record<string, unknown> | undefined, base: string): string {
    const existing = new Set(Object.keys(map ?? {}));
    let name = base;
    let i = 2;
    while (existing.has(name)) name = `${base}${i++}`;
    return name;
  }

  private addEntity = (): void => {
    const name = this.uniqueName(store.getSpec().entities, "Entity");
    store.update((d) => {
      d.entities ??= {};
      d.entities[name] = newEntity(name);
    });
    store.select({ kind: "entity", name });
  };

  private addScreen = (): void => {
    const name = this.uniqueName(store.getSpec().screens, "Screen");
    store.update((d) => {
      d.screens ??= {};
      d.screens[name] = newScreen("list");
    });
    store.select({ kind: "screen", name });
  };

  render() {
    const spec = store.getSpec();
    const entities = Object.keys(spec.entities ?? {});
    const screens = Object.keys(spec.screens ?? {});

    return html`
      <div class="group-title">General</div>
      ${this.item({ kind: "app" }, "App")}
      ${this.item({ kind: "theme" }, "Theme")}

      <div class="group-title">
        <span>Entities</span>
        <button
          class="add"
          aria-label="Add entity"
          @click=${this.addEntity}
        >+</button>
      </div>
      ${entities.map((n) => this.item({ kind: "entity", name: n }, n, true))}

      <div class="group-title">
        <span>Screens</span>
        <button
          class="add"
          aria-label="Add screen"
          @click=${this.addScreen}
        >+</button>
      </div>
      ${screens.map((n) => this.item({ kind: "screen", name: n }, n, true))}

      <div class="group-title">App config</div>
      ${this.item({ kind: "backend" }, "Backend")}
      ${this.item({ kind: "plugins" }, "Plugins")}
      ${this.item({ kind: "navigation" }, "Navigation")}
      ${this.item({ kind: "settings" }, "Settings")}
      ${this.item({ kind: "rules" }, "Rules")}
    `;
  }
}
