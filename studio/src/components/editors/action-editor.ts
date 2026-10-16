import { html, nothing } from "lit";
import { newAction } from "../../model/defaults";
import type { Action, ActionType } from "../../model/types";

const ACTION_TYPES: ActionType[] = [
  "navigate",
  "back",
  "save",
  "delete",
  "set",
  "call",
  "openUrl",
  "share",
  "showSnackbar",
  "showDialog",
  "showChoose",
  "requestPermission",
  "if",
];

/** Operators accepted by `if.op` (mirrors ConditionEval.OPERATORS). */
const IF_OPERATORS = [
  "eq",
  "neq",
  "gt",
  "gte",
  "lt",
  "lte",
  "contains",
  "startsWith",
  "endsWith",
  "matches",
  "isBlank",
  "isNotEmpty",
  "isNull",
  "isNotNull",
];

/**
 * Editor de la lista de acciones de una pantalla (extraído de
 * ms-editor-screen para reducir su tamaño; sin comportamiento nuevo).
 */
export function renderActionsEditor(
  actions: Action[] | undefined,
  onSet: (a: Action[]) => void,
  screenNames: string[],
) {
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
                      ${screenNames.map(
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
            ${a.type === "showSnackbar" || a.type === "showDialog" || a.type === "showChoose"
              ? html`
                  ${a.type === "showDialog" || a.type === "showChoose"
                    ? html`
                        <label class="field">
                          <span class="field-label">Title (optional)</span>
                          <input
                            .value=${a.title ?? ""}
                            @input=${(e: Event) =>
                              patch(i, (act) => {
                                const v = (e.target as HTMLInputElement).value;
                                if (v) act.title = v;
                                else delete act.title;
                              })}
                          />
                        </label>
                      `
                    : nothing}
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
            ${a.type === "showChoose"
              ? html`
                  <div class="row">
                    <label class="field">
                      <span class="field-label">Option 1 (runs then)</span>
                      <input
                        .value=${a.options?.[0] ?? ""}
                        @input=${(e: Event) =>
                          patch(i, (act) => {
                            const opts = [...(act.options ?? ["", ""])];
                            opts[0] = (e.target as HTMLInputElement).value;
                            act.options = opts;
                          })}
                      />
                    </label>
                    <label class="field">
                      <span class="field-label">Option 2 (runs else)</span>
                      <input
                        .value=${a.options?.[1] ?? ""}
                        @input=${(e: Event) =>
                          patch(i, (act) => {
                            const opts = [...(act.options ?? ["", ""])];
                            opts[1] = (e.target as HTMLInputElement).value;
                            act.options = opts;
                          })}
                      />
                    </label>
                  </div>
                `
              : nothing}
            ${a.type === "call"
              ? html`
                  <div class="row">
                    <label class="field">
                      <span class="field-label">Plugin</span>
                      <input
                        .value=${a.plugin ?? ""}
                        @input=${(e: Event) =>
                          patch(i, (act) => {
                            act.plugin = (e.target as HTMLInputElement).value;
                          })}
                      />
                    </label>
                    <label class="field">
                      <span class="field-label">Action</span>
                      <input
                        .value=${a.action ?? ""}
                        @input=${(e: Event) =>
                          patch(i, (act) => {
                            act.action = (e.target as HTMLInputElement).value;
                          })}
                      />
                    </label>
                  </div>
                `
              : nothing}
            ${a.type === "requestPermission"
              ? html`
                  <label class="field">
                    <span class="field-label">Permission</span>
                    <input
                      .value=${a.permission ?? ""}
                      placeholder="camera"
                      @input=${(e: Event) =>
                        patch(i, (act) => {
                          act.permission = (e.target as HTMLInputElement).value;
                        })}
                    />
                  </label>
                `
              : nothing}
            ${a.type === "if"
              ? html`
                  <div class="row">
                    <label class="field">
                      <span class="field-label">Left</span>
                      <input
                        .value=${a.left ?? ""}
                        @input=${(e: Event) =>
                          patch(i, (act) => {
                            act.left = (e.target as HTMLInputElement).value;
                          })}
                      />
                    </label>
                    <label class="field">
                      <span class="field-label">Operator</span>
                      <select
                        @change=${(e: Event) =>
                          patch(i, (act) => {
                            act.op = (e.target as HTMLSelectElement).value;
                          })}
                      >
                        ${IF_OPERATORS.map(
                          (op) => html`<option value=${op} ?selected=${a.op === op}>${op}</option>`,
                        )}
                      </select>
                    </label>
                    <label class="field">
                      <span class="field-label">Right (optional)</span>
                      <input
                        .value=${a.right ?? ""}
                        @input=${(e: Event) =>
                          patch(i, (act) => {
                            const v = (e.target as HTMLInputElement).value;
                            if (v) act.right = v;
                            else delete act.right;
                          })}
                      />
                    </label>
                  </div>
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

