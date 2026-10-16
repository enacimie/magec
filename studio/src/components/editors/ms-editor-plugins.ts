import { LitElement, html, css } from "lit";
import { customElement } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../../styles";
import { store, StoreController } from "../../model/store";
import { renderKeyValueList } from "./field-helpers";
import type { PluginRef } from "../../model/types";

/**
 * `plugins:` editor — declares factory plugins the app compiles in. Without it
 * the Studio could not use the plugin system (the flagship capability): the
 * spec was preserved on round-trip but not authorable.
 *
 * `id` is free text (the catalog lives in the DSL, not the schema); the CLI
 * rejects unknown ids with the full list.
 */
@customElement("ms-editor-plugins")
export class MsEditorPlugins extends LitElement {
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
        display: flex;
        justify-content: flex-end;
        margin-bottom: 8px;
      }
      .remove {
        color: var(--danger);
      }
    `,
  ];

  private storeCtrl = new StoreController(this);

  private set(plugins: PluginRef[]): void {
    store.update((d) => {
      d.plugins = plugins;
    });
  }

  private patch(i: number, fn: (p: PluginRef) => void): void {
    const next = (store.getSpec().plugins ?? []).map((p) => ({ ...p }));
    fn(next[i]);
    this.set(next);
  }

  render() {
    const plugins = store.getSpec().plugins ?? [];

    return html`
      <h1>Plugins</h1>
      <p class="subtitle">
        Factory plugins compiled into the app. Declaring one here (and using it
        in a screen or action) is what pulls its module into the build.
      </p>

      ${plugins.map(
        (p, i) => html`
          <div class="card">
            <div class="card-head">
              <button
                class="ghost remove"
                aria-label="Remove plugin"
                @click=${() => this.set(plugins.filter((_, j) => j !== i))}
              >
                Remove
              </button>
            </div>
            <div class="row">
              <label class="field">
                <span class="field-label">Plugin id</span>
                <input
                  .value=${p.id}
                  placeholder="tts"
                  @input=${(e: Event) =>
                    this.patch(i, (pl) => {
                      pl.id = (e.target as HTMLInputElement).value;
                    })}
                />
              </label>
              <label class="field">
                <span class="field-label">Version</span>
                <input
                  .value=${p.version}
                  @input=${(e: Event) =>
                    this.patch(i, (pl) => {
                      pl.version = (e.target as HTMLInputElement).value;
                    })}
                />
              </label>
              <label class="field">
                <span class="field-label">Source</span>
                <select
                  @change=${(e: Event) =>
                    this.patch(i, (pl) => {
                      pl.source = (e.target as HTMLSelectElement)
                        .value as PluginRef["source"];
                    })}
                >
                  ${["auto", "local", "maven", "git", "registry"].map(
                    (s) => html`<option value=${s} ?selected=${(p.source ?? "auto") === s}>${s}</option>`,
                  )}
                </select>
              </label>
            </div>
            ${renderKeyValueList(
              p.config,
              "Config",
              "One key=value per line (e.g. checkoutUrl=…). Values may be secret.NAME.",
              (v) => this.patch(i, (pl) => (pl.config = v)),
            )}
          </div>
        `,
      )}

      <button
        @click=${() => this.set([...plugins, { id: "", version: "0.3.0", source: "auto" }])}
      >
        + Add plugin
      </button>
      <p class="hint">
        Only <code>local</code>/<code>auto</code> sources are supported today;
        other sources fail validation.
      </p>
    `;
  }
}
