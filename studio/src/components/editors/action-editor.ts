import { html, nothing } from "lit";
import type { TemplateResult } from "lit";
import { newAction } from "../../model/defaults";
import { ACTION_TYPES, IF_OPERATORS } from "../../model/vocabulary";
import { renderSortable } from "../sortable";
import { renderKeyValueList } from "./field-helpers";
import { asActionList, setActionBranch } from "../../model/actions";
import type { Action, ActionType } from "../../model/types";

const MAX_DEPTH = 6;

type BranchKey = "then" | "else" | "onSuccess" | "onError";

/**
 * Editor de la lista de acciones de una pantalla, incluidos los árboles
 * anidados (`if` → then/else, `call` → onSuccess/onError, `showChoose`,
 * `requestPermission`). El DSL permite una acción suelta o un array en cada
 * rama; aquí se normaliza a array y se escribe de vuelta como array.
 */
export function renderActionsEditor(
  actions: Action[] | undefined,
  onSet: (a: Action[]) => void,
  screenNames: string[],
  listId = "actions",
  depth = 0,
): TemplateResult {
  const list = actions ?? [];
  const patch = (i: number, fn: (a: Action) => void) => {
    const next = list.map((a) => ({ ...a }));
    fn(next[i]);
    onSet(next);
  };

  const branch = (
    label: string,
    key: BranchKey,
    value: Action | Action[] | undefined,
    i: number,
  ): TemplateResult => {
    if (depth >= MAX_DEPTH) {
      return html`
        <div class="branch">
          <h3>${label}</h3>
          <p class="hint">
            Maximum nesting depth (${MAX_DEPTH}) reached; edit deeper levels in the YAML.
          </p>
        </div>
      `;
    }
    return html`
      <div class="branch">
        <h3>${label}</h3>
        ${renderActionsEditor(
          asActionList(value),
          (next) => patch(i, (act) => setActionBranch(act, key, next)),
          screenNames,
          `${listId}-${i}-${key}`,
          depth + 1,
        )}
      </div>
    `;
  };

  return html`
    ${renderSortable<Action>({
      id: listId,
      items: list,
      labelOf: (a, i) => a.label || `${a.type} ${i + 1}`,
      onReorder: onSet,
      renderItem: (a, i): TemplateResult => html`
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
                ${renderKeyValueList(
                  a.params,
                  "Params",
                  "One key=value per line; values accept SEL (=expr) and result templates.",
                  (v) => patch(i, (act) => (act.params = v)),
                )}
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
          <div class="row">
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
            <label class="field">
              <span class="field-label">Enabled if (SEL, optional)</span>
              <input
                .value=${a.enabledIf ?? ""}
                @input=${(e: Event) =>
                  patch(i, (act) => {
                    const v = (e.target as HTMLInputElement).value;
                    if (v) act.enabledIf = v;
                    else delete act.enabledIf;
                  })}
              />
            </label>
          </div>
          ${a.type === "call"
            ? html`
                ${branch("On success", "onSuccess", a.onSuccess, i)}
                ${branch("On error", "onError", a.onError, i)}
              `
            : nothing}
          ${a.type === "if"
            ? html`${branch("Then", "then", a.then, i)} ${branch("Else", "else", a.else, i)}`
            : nothing}
          ${a.type === "showChoose"
            ? html`
                ${branch("If option 1 (then)", "then", a.then, i)}
                ${branch("If option 2 (else)", "else", a.else, i)}
              `
            : nothing}
          ${a.type === "requestPermission"
            ? html`
                ${branch("If granted (onSuccess)", "onSuccess", a.onSuccess, i)}
                ${branch("If denied (onError)", "onError", a.onError, i)}
              `
            : nothing}
        </div>
      `,
    })}
    <button @click=${() => onSet([...list, newAction("navigate")])}>
      + Add action
    </button>
  `;
}
