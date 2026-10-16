import { LitElement, html, css } from "lit";
import { customElement } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../../styles";
import { store, StoreController } from "../../model/store";
import { renderStringList } from "./field-helpers";

/**
 * `data:` (REST backend) + `secrets:` editor. Without it the Studio could not
 * configure the backend the CLI supports (`backend: rest`) nor the build-time
 * secrets plugins and `data.apiKey` reference.
 */
@customElement("ms-editor-backend")
export class MsEditorBackend extends LitElement {
  static styles = [baseStyles, controlStyles, css``];

  private storeCtrl = new StoreController(this);

  private patch(fn: (data: NonNullable<ReturnType<typeof store.getSpec>["data"]>) => void): void {
    store.update((d) => {
      d.data ??= {};
      fn(d.data);
    });
  }

  render() {
    const spec = store.getSpec();
    const data = spec.data ?? {};
    const auth = data.auth ?? "none";
    const backend = data.backend ?? "none";

    return html`
      <h1>Backend</h1>
      <p class="subtitle">
        REST backend and build-time secrets. Secrets are injected into the APK
        at build time from <code>.env.local</code>; they are extractable.
      </p>

      <div class="row">
        <label class="field">
          <span class="field-label">Backend</span>
          <select
            @change=${(e: Event) =>
              this.patch((d) => {
                d.backend = (e.target as HTMLSelectElement).value as "none" | "rest";
              })}
          >
            ${["none", "rest"].map(
              (v) => html`<option value=${v} ?selected=${backend === v}>${v}</option>`,
            )}
          </select>
        </label>
        <label class="field">
          <span class="field-label">Base URL</span>
          <input
            .value=${data.baseUrl ?? ""}
            placeholder="https://api.example.com"
            @input=${(e: Event) =>
              this.patch((d) => {
                const v = (e.target as HTMLInputElement).value;
                if (v) d.baseUrl = v;
                else delete d.baseUrl;
              })}
          />
        </label>
      </div>

      <div class="row">
        <label class="field">
          <span class="field-label">Auth</span>
          <select
            @change=${(e: Event) =>
              this.patch((d) => {
                d.auth = (e.target as HTMLSelectElement).value as "none" | "apiKey";
              })}
          >
            ${["none", "apiKey"].map(
              (v) => html`<option value=${v} ?selected=${auth === v}>${v}</option>`,
            )}
          </select>
          <span class="hint">Bearer requires a login flow (not implemented yet).</span>
        </label>
        ${auth === "apiKey"
          ? html`
              <label class="field">
                <span class="field-label">API key header/param name</span>
                <input
                  .value=${data.apiKeyName ?? ""}
                  placeholder="Authorization"
                  @input=${(e: Event) =>
                    this.patch((d) => {
                      const v = (e.target as HTMLInputElement).value;
                      if (v) d.apiKeyName = v;
                      else delete d.apiKeyName;
                    })}
                />
              </label>
              <label class="field">
                <span class="field-label">API key location</span>
                <select
                  @change=${(e: Event) =>
                    this.patch((d) => {
                      d.apiKeyIn = (e.target as HTMLSelectElement).value as "header" | "query";
                    })}
                >
                  ${["header", "query"].map(
                    (v) => html`<option value=${v} ?selected=${(data.apiKeyIn ?? "header") === v}>${v}</option>`,
                  )}
                </select>
              </label>
            `
          : ""}
      </div>

      ${auth === "apiKey"
        ? html`
            <label class="field">
              <span class="field-label">API key (secret reference)</span>
              <input
                .value=${data.apiKey ?? ""}
                placeholder="secret.API_KEY"
                @input=${(e: Event) =>
                  this.patch((d) => {
                    const v = (e.target as HTMLInputElement).value;
                    if (v) d.apiKey = v;
                    else delete d.apiKey;
                  })}
              />
              <span class="hint">Add the name under Secrets below and to .env.local.</span>
            </label>
          `
        : ""}

      <h2 style="margin:24px 0 12px">Secrets</h2>
      ${renderStringList(
        spec.secrets,
        "Secret names",
        "Comma-separated. Resolved at build from .env.local (uppercase, A-Z0-9_).",
        (v) =>
          store.update((d) => {
            d.secrets = v;
          }),
      )}
      ${backend === "rest"
        ? ""
        : html`<p class="hint">
            Set <code>backend: rest</code> above to use entities with a remote
            REST backend; the default (none) stores everything on-device.
          </p>`}
    `;
  }
}
