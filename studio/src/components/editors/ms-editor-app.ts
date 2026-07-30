import { LitElement, html, css } from "lit";
import { customElement } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../../styles";
import { store, StoreController } from "../../model/store";

const PERMISSIONS = [
  "internet",
  "camera",
  "notifications",
  "biometrics",
  "location",
  "locationBackground",
  "storage",
  "bluetooth",
  "alarms",
] as const;

@customElement("ms-editor-app")
export class MsEditorApp extends LitElement {
  static styles = [
    baseStyles,
    controlStyles,
    css`
      fieldset {
        border: 1px solid var(--border);
        border-radius: var(--radius);
        padding: 16px;
        margin: 0 0 20px;
      }
      legend {
        font-weight: 600;
        color: var(--text-dim);
        padding: 0 8px;
      }
      .checks {
        display: grid;
        grid-template-columns: repeat(auto-fill, minmax(180px, 1fr));
        gap: 8px;
      }
      .check {
        display: flex;
        align-items: center;
        gap: 10px;
        min-height: 44px;
        color: var(--text-dim);
      }
      .check input {
        width: 22px;
        height: 22px;
        accent-color: var(--accent);
      }
    `,
  ];

  private storeCtrl = new StoreController(this);

  render() {
    const app = store.getSpec().app;
    const use = store.getSpec().use ?? [];

    return html`
      <h1>App</h1>
      <p class="subtitle">Identity and platform requirements.</p>

      <label class="field">
        <span class="field-label">App name</span>
        <input
          .value=${app.name ?? ""}
          @input=${(e: Event) =>
            store.update((d) => {
              d.app.name = (e.target as HTMLInputElement).value;
            })}
        />
      </label>

      <label class="field">
        <span class="field-label">Application ID</span>
        <input
          .value=${app.id ?? ""}
          placeholder="com.example.myapp"
          @input=${(e: Event) =>
            store.update((d) => {
              d.app.id = (e.target as HTMLInputElement).value;
            })}
        />
        <span class="hint">Reverse-domain notation, at least two segments.</span>
      </label>

      <div class="row">
        <label class="field">
          <span class="field-label">Version</span>
          <input
            .value=${app.version ?? ""}
            placeholder="1.0.0"
            @input=${(e: Event) =>
              store.update((d) => {
                d.app.version = (e.target as HTMLInputElement).value;
              })}
          />
        </label>
        <label class="field">
          <span class="field-label">Version code</span>
          <input
            type="number"
            min="1"
            .value=${String(app.versionCode ?? 1)}
            @input=${(e: Event) =>
              store.update((d) => {
                d.app.versionCode = Number((e.target as HTMLInputElement).value);
              })}
          />
        </label>
      </div>

      <div class="row">
        <label class="field">
          <span class="field-label">Min SDK</span>
          <input
            type="number"
            min="21"
            .value=${String(app.minSdk ?? 26)}
            @input=${(e: Event) =>
              store.update((d) => {
                d.app.minSdk = Number((e.target as HTMLInputElement).value);
              })}
          />
        </label>
        <label class="field">
          <span class="field-label">Target SDK</span>
          <select
            @change=${(e: Event) =>
              store.update((d) => {
                const v = (e.target as HTMLSelectElement).value;
                d.app.targetSdk = v === "latest" ? "latest" : Number(v);
              })}
          >
            <option value="latest" ?selected=${app.targetSdk === "latest"}>
              latest
            </option>
            ${[35, 34, 33, 32, 31].map(
              (n) => html`
                <option value=${n} ?selected=${app.targetSdk === n}>
                  ${n}
                </option>
              `,
            )}
          </select>
        </label>
      </div>

      <label class="field">
        <span class="field-label">Description</span>
        <input
          .value=${app.description ?? ""}
          @input=${(e: Event) =>
            store.update((d) => {
              d.app.description = (e.target as HTMLInputElement).value;
            })}
        />
      </label>

      <label class="field">
        <span class="field-label">Category</span>
        <input
          .value=${app.category ?? ""}
          placeholder="productivity"
          @input=${(e: Event) =>
            store.update((d) => {
              d.app.category = (e.target as HTMLInputElement).value;
            })}
        />
      </label>

      <fieldset>
        <legend>Permissions (use)</legend>
        <div class="checks">
          ${PERMISSIONS.map(
            (p) => html`
              <label class="check">
                <input
                  type="checkbox"
                  .checked=${use.includes(p)}
                  @change=${(e: Event) =>
                    store.update((d) => {
                      const checked = (e.target as HTMLInputElement).checked;
                      const set = new Set(d.use ?? []);
                      if (checked) set.add(p);
                      else set.delete(p);
                      d.use = [...set];
                    })}
                />
                ${p}
              </label>
            `,
          )}
        </div>
      </fieldset>
    `;
  }
}
