import { LitElement, html, css, nothing } from "lit";
import { customElement } from "lit/decorators.js";
import { baseStyles } from "../styles";
import { store, StoreController } from "../model/store";
import { normalizeHex } from "../model/color";
import type { Screen, Spec } from "../model/types";

@customElement("ms-preview")
export class MsPreview extends LitElement {
  static styles = [
    baseStyles,
    css`
      :host {
        display: flex;
        justify-content: center;
        padding: 16px;
      }
      .phone {
        width: 260px;
        height: 520px;
        border-radius: 32px;
        border: 8px solid #05070a;
        background: var(--panel);
        overflow: hidden;
        display: flex;
        flex-direction: column;
        box-shadow: 0 8px 30px rgba(0, 0, 0, 0.5);
      }
      .appbar {
        padding: 18px 16px 12px;
        color: #fff;
        font-weight: 700;
        font-size: 1.05rem;
      }
      .content {
        flex: 1;
        overflow: hidden;
        padding: 12px;
        display: flex;
        flex-direction: column;
        gap: 10px;
      }
      .search {
        background: var(--panel-3);
        border-radius: 20px;
        padding: 8px 14px;
        color: var(--text-faint);
        font-size: 0.78rem;
      }
      .item {
        background: var(--panel-2);
        border-radius: 10px;
        padding: 10px 12px;
      }
      .item .t {
        font-size: 0.85rem;
        font-weight: 600;
      }
      .item .s {
        font-size: 0.72rem;
        color: var(--text-faint);
        margin-top: 2px;
      }
      .stats {
        display: grid;
        grid-template-columns: 1fr 1fr;
        gap: 8px;
      }
      .stat {
        background: var(--panel-2);
        border-radius: 10px;
        padding: 10px;
      }
      .stat .n {
        font-size: 1.2rem;
        font-weight: 700;
      }
      .stat .l {
        font-size: 0.68rem;
        color: var(--text-faint);
      }
      .chart {
        flex: 1;
        min-height: 80px;
        border-radius: 10px;
        background: linear-gradient(
          180deg,
          var(--panel-2),
          var(--panel-3)
        );
        display: flex;
        align-items: flex-end;
        gap: 6px;
        padding: 10px;
      }
      .bar {
        flex: 1;
        border-radius: 4px 4px 0 0;
        opacity: 0.85;
      }
      .field {
        background: var(--panel-2);
        border-radius: 8px;
        padding: 10px 12px;
        font-size: 0.75rem;
        color: var(--text-faint);
      }
      .nav {
        display: flex;
        border-top: 1px solid var(--border);
        background: var(--panel);
      }
      .nav div {
        flex: 1;
        text-align: center;
        padding: 8px 2px;
        font-size: 0.6rem;
        color: var(--text-faint);
      }
      .nav div .dot {
        width: 18px;
        height: 18px;
        border-radius: 5px;
        margin: 0 auto 3px;
        background: var(--panel-3);
      }
      .nav div.active {
        color: var(--accent);
      }
      .nav div.active .dot {
        background: var(--accent);
      }
      .empty {
        color: var(--text-faint);
        font-size: 0.8rem;
        text-align: center;
        margin-top: 40px;
      }
    `,
  ];

  private storeCtrl = new StoreController(this);

  private startScreen(spec: Spec): { name: string; screen: Screen } | null {
    const start = spec.navigation?.start;
    const screens = spec.screens ?? {};
    if (start && screens[start]) return { name: start, screen: screens[start] };
    const first = Object.keys(screens)[0];
    return first ? { name: first, screen: screens[first] } : null;
  }

  private renderContent(screen: Screen, primary: string) {
    switch (screen.type) {
      case "list":
        return html`
          <div class="search">Search...</div>
          ${[0, 1, 2, 3].map(
            (i) => html`
              <div class="item">
                <div class="t">${screen.items?.title || "Title"} ${i + 1}</div>
                ${screen.items?.subtitle
                  ? html`<div class="s">${screen.items.subtitle}</div>`
                  : nothing}
              </div>
            `,
          )}
        `;
      case "dashboard":
        return html`
          <div class="stats">
            ${(screen.widgets ?? [])
              .filter((w) => w.type === "stat")
              .slice(0, 4)
              .map(
                (w) => html`
                  <div class="stat">
                    <div class="n" style="color:${primary}">0</div>
                    <div class="l">${w.label || "Stat"}</div>
                  </div>
                `,
              )}
          </div>
          <div class="chart">
            ${[40, 70, 55, 90, 60].map(
              (h) => html`<div class="bar" style="height:${h}%;background:${primary}"></div>`,
            )}
          </div>
        `;
      case "form":
        return html`
          ${(screen.fields ?? []).length
            ? (screen.fields ?? []).map(
                (f) => html`<div class="field">${typeof f === "string" ? f : "component"}</div>`,
              )
            : html`<div class="field">Field</div>
                <div class="field">Field</div>
                <div class="field">Field</div>`}
        `;
      case "detail":
        return html`
          ${(screen.fields ?? ["name", "description"]).map(
            (f) => html`
              <div class="item">
                <div class="s">${String(f)}</div>
                <div class="t">—</div>
              </div>
            `,
          )}
        `;
      case "settings":
        return html`
          ${(screen.sections ?? []).map(
            (sec) => html`
              <div class="s" style="color:var(--text-faint);font-size:0.7rem">
                ${sec.title}
              </div>
              ${sec.fields.map((f) => html`<div class="field">${f}</div>`)}
            `,
          )}
        `;
      default:
        return html`<div class="empty">${screen.type} screen</div>`;
    }
  }

  render() {
    const spec = store.getSpec();
    const primary = normalizeHex(spec.theme?.primary, "#1B5E20");
    const start = this.startScreen(spec);
    const tabs = spec.navigation?.tabs ?? [];
    const showNav = spec.navigation?.type !== "stack" && tabs.length > 0;

    return html`
      <div
        class="phone"
        role="img"
        aria-label=${`Preview of ${spec.app?.name || "app"}, screen ${
          start?.name || "none"
        }`}
      >
        <div class="appbar" style="background:${primary}">
          ${start?.screen.label || start?.name || spec.app?.name || "App"}
        </div>
        <div class="content">
          ${start
            ? this.renderContent(start.screen, primary)
            : html`<div class="empty">Add a screen to preview</div>`}
        </div>
        ${showNav
          ? html`
              <div class="nav">
                ${tabs.map(
                  (t) => html`
                    <div class=${t.route === start?.name ? "active" : ""}>
                      <div class="dot"></div>
                      ${t.label}
                    </div>
                  `,
                )}
              </div>
            `
          : nothing}
      </div>
    `;
  }
}
