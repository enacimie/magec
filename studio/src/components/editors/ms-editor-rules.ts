import { LitElement, html, css } from "lit";
import { customElement } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../../styles";
import { store, StoreController } from "../../model/store";

@customElement("ms-editor-rules")
export class MsEditorRules extends LitElement {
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
        grid-template-columns: 1fr auto;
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

  private mutate(fn: (rules: Record<string, string>) => void): void {
    store.update((d) => {
      d.rules ??= {};
      fn(d.rules);
    });
  }

  render() {
    const rules = Object.entries(store.getSpec().rules ?? {});

    return html`
      <h1>Rules</h1>
      <p class="subtitle">
        Named SEL expressions for validation and derived state.
      </p>

      ${rules.map(
        ([name, expr]) => html`
          <div class="card">
            <div class="card-head">
              <label class="field" style="margin:0">
                <span class="field-label">Rule name</span>
                <input
                  .value=${name}
                  @change=${(e: Event) => {
                    const nn = (e.target as HTMLInputElement).value;
                    if (!nn || nn === name) return;
                    this.mutate((map) => {
                      if (map[nn]) return;
                      map[nn] = map[name];
                      delete map[name];
                    });
                  }}
                />
              </label>
              <button
                class="ghost remove"
                aria-label="Remove rule"
                @click=${() =>
                  this.mutate((map) => {
                    delete map[name];
                  })}
              >
                Remove
              </button>
            </div>
            <label class="field">
              <span class="field-label">Expression (SEL)</span>
              <textarea
                .value=${expr}
                @input=${(e: Event) =>
                  this.mutate((map) => {
                    map[name] = (e.target as HTMLTextAreaElement).value;
                  })}
              ></textarea>
              <span class="hint">
                e.g. title != empty and project != empty
              </span>
            </label>
          </div>
        `,
      )}

      <button
        class="primary"
        @click=${() => {
          const existing = new Set(Object.keys(store.getSpec().rules ?? {}));
          let name = "rule";
          let i = 2;
          while (existing.has(name)) name = `rule${i++}`;
          this.mutate((map) => {
            map[name] = "";
          });
        }}
      >
        + Add rule
      </button>
    `;
  }
}
