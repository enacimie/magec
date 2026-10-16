import { LitElement, html, css, nothing } from "lit";
import { customElement, property } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../../styles";
import { store, StoreController } from "../../model/store";
import { newAction } from "../../model/defaults";
import { renderActionsEditor } from "./action-editor";
import { renderStringList, renderKeyValueList } from "./field-helpers";
import { renderWidgetsEditor } from "./widget-editor";
import { renderSectionsEditor } from "./section-editor";
import { renameScreenInSpec } from "../../model/rename";
import type { Action, Screen, ScreenType } from "../../model/types";

const SCREEN_TYPES: ScreenType[] = [
  "list",
  "detail",
  "form",
  "dashboard",
  "settings",
  "web",
  "wizard",
  "plugin",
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
    let renamed = false;
    store.update((d) => {
      renamed = renameScreenInSpec(d, old, newName);
    });
    if (renamed) store.select({ kind: "screen", name: newName });
  };

  private renderActions(actions: Action[] | undefined, onSet: (a: Action[]) => void) {
    return renderActionsEditor(actions, onSet, this.screenNames);
  }

  private renderList(s: Screen) {
    return html`
      ${renderStringList(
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
      ${renderStringList(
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

  private renderPlugin(s: Screen) {
    return html`
      <div class="row">
        <label class="field">
          <span class="field-label">Plugin</span>
          <input
            .value=${s.plugin ?? ""}
            placeholder="sensors"
            @input=${(e: Event) =>
              this.mutate((sc) => {
                sc.plugin = (e.target as HTMLInputElement).value;
              })}
          />
        </label>
        <label class="field">
          <span class="field-label">Plugin screen</span>
          <input
            .value=${s.screen ?? ""}
            placeholder="live"
            @input=${(e: Event) =>
              this.mutate((sc) => {
                sc.screen = (e.target as HTMLInputElement).value;
              })}
          />
        </label>
      </div>
      ${renderKeyValueList(
        s.params,
        "Params",
        "One key=value per line, passed to the plugin screen.",
        (v) => this.mutate((sc) => (sc.params = v)),
      )}
      <p class="hint">
        Event subscriptions (<code>events:</code>) are edited in the YAML.
      </p>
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
            ? renderWidgetsEditor(s.widgets ?? [], this.entityNames, (w) =>
                this.mutate((sc) => (sc.widgets = w)),
              )
            : s.type === "settings"
              ? renderSectionsEditor(s.sections ?? [], (sec) =>
                  this.mutate((sc) => (sc.sections = sec)),
                )
              : s.type === "plugin"
                ? this.renderPlugin(s)
                : html`<p class="hint">
                    This screen type uses minimal configuration. Edit its label and
                    entity above; advanced properties can be added in the YAML.
                  </p>`}
    `;
  }
}
