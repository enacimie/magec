import { LitElement, html, css, nothing } from "lit";
import { customElement, property, query, state } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../styles";
import { store, StoreController } from "../model/store";
import { toYaml } from "../model/yaml";
import type { ValidationError } from "../model/validate";
import "./ms-preview";

type BuildState = "idle" | "building" | "success" | "error";

/** localStorage key for the optional server token (STUDIO_TOKEN env). */
const TOKEN_KEY = "magec.studioToken";

/** Headers including X-Studio-Token when the user has stored one. */
function authHeaders(extra?: Record<string, string>): Record<string, string> {
  const headers: Record<string, string> = { ...extra };
  const token = localStorage.getItem(TOKEN_KEY);
  if (token) headers["X-Studio-Token"] = token;
  return headers;
}

interface BuildStatus {
  id: string;
  status: "queued" | "running" | "success" | "error";
  log: string;
  error: string | null;
  has_apk: boolean;
}

@customElement("ms-right-panel")
export class MsRightPanel extends LitElement {
  static styles = [
    baseStyles,
    controlStyles,
    css`
      :host {
        display: flex;
        flex-direction: column;
        height: 100%;
      }
      section {
        border-bottom: 1px solid var(--border);
        padding: 12px 16px;
      }
      h2 {
        font-size: 0.72rem;
        text-transform: uppercase;
        letter-spacing: 0.06em;
        color: var(--text-faint);
        margin: 0 0 8px;
      }
      .errors {
        max-height: 26%;
        overflow: auto;
      }
      .err-item {
        font-size: 0.82rem;
        color: var(--danger);
        padding: 4px 0;
        border-bottom: 1px dashed var(--border);
      }
      .err-item .path {
        color: var(--warn);
        font-family: ui-monospace, monospace;
      }
      .ok {
        color: var(--ok);
        font-size: 0.85rem;
        margin: 0;
      }
      .build-row {
        display: flex;
        align-items: center;
        gap: 12px;
        flex-wrap: wrap;
      }
      .status {
        font-size: 0.82rem;
        font-weight: 600;
      }
      .status.building {
        color: var(--warn);
      }
      .status.success {
        color: var(--ok);
      }
      .status.error {
        color: var(--danger);
      }
      .log {
        margin-top: 10px;
        height: 150px;
        overflow: auto;
        background: var(--bg);
        border: 1px solid var(--border);
        border-radius: var(--radius-sm);
        padding: 10px;
        font-family: ui-monospace, "SF Mono", Menlo, Consolas, monospace;
        font-size: 0.72rem;
        line-height: 1.45;
        color: var(--text-dim);
        white-space: pre-wrap;
        word-break: break-word;
      }
      .download {
        color: var(--on-accent);
        background: var(--ok);
        text-decoration: none;
        font-weight: 600;
        padding: 10px 16px;
        border: none;
        border-radius: var(--radius-sm);
        min-height: 44px;
        display: inline-flex;
        align-items: center;
        cursor: pointer;
      }
      .yaml {
        flex: 1;
        display: flex;
        flex-direction: column;
        min-height: 0;
        border-bottom: none;
      }
      .yaml pre {
        flex: 1;
        margin: 0;
        overflow: auto;
        background: var(--bg);
        border: 1px solid var(--border);
        border-radius: var(--radius-sm);
        padding: 12px;
        font-family: ui-monospace, "SF Mono", Menlo, Consolas, monospace;
        font-size: 0.78rem;
        line-height: 1.5;
        color: var(--text-dim);
        white-space: pre;
      }
      .tabs {
        display: flex;
        gap: 4px;
        margin-bottom: 10px;
      }
      .tab {
        min-height: 44px;
        padding: 0 14px;
        background: transparent;
        border: 1px solid var(--border);
        color: var(--text-dim);
      }
      .tab[aria-selected="true"] {
        background: var(--panel-3);
        color: var(--accent);
        border-color: var(--accent);
      }
      .preview-wrap {
        flex: 1;
        overflow: auto;
        background: var(--bg);
        border: 1px solid var(--border);
        border-radius: var(--radius-sm);
      }
      .tabpanel {
        flex: 1;
        min-height: 0;
        display: flex;
        flex-direction: column;
      }
      .tabpanel[hidden] {
        display: none;
      }
    `,
  ];

  private storeCtrl = new StoreController(this);
  private pollTimer?: number;

  @property({ attribute: false }) validationErrors: ValidationError[] = [];

  @state() private buildState: BuildState = "idle";
  @state() private jobId = "";
  @state() private buildLog = "";
  @state() private buildError = "";
  @state() private tab: "preview" | "yaml" = "preview";

  private selectTab(tab: "preview" | "yaml", focus = false): void {
    this.tab = tab;
    if (focus) {
      this.updateComplete.then(() => {
        const el = this.shadowRoot?.querySelector<HTMLElement>(`#tab-${tab}`);
        el?.focus();
      });
    }
  }

  private onTabKey = (e: KeyboardEvent): void => {
    // WAI-ARIA tabs: roving tabindex + arrow/Home/End navigation.
    if (!["ArrowLeft", "ArrowRight", "Home", "End"].includes(e.key)) return;
    e.preventDefault();
    const next =
      e.key === "ArrowLeft" || e.key === "Home" ? "preview" : "yaml";
    this.selectTab(next, true);
  };

  @query(".log") private logEl?: HTMLElement;

  disconnectedCallback(): void {
    super.disconnectedCallback();
    this.stopPolling();
  }

  updated(): void {
    if (this.logEl) this.logEl.scrollTop = this.logEl.scrollHeight;
  }

  private stopPolling(): void {
    if (this.pollTimer !== undefined) {
      clearInterval(this.pollTimer);
      this.pollTimer = undefined;
    }
  }

  private postBuild = (): Promise<Response> =>
    fetch("/api/build", {
      method: "POST",
      headers: authHeaders({ "Content-Type": "application/json" }),
      body: JSON.stringify({ yaml: toYaml(store.getSpec()) }),
    });

  private startBuild = async (): Promise<void> => {
    this.stopPolling();
    this.buildState = "building";
    this.buildLog = "Submitting build...\n";
    this.buildError = "";
    try {
      let res = await this.postBuild();
      if (res.status === 401) {
        const token = prompt(
          "This Studio server requires an access token (STUDIO_TOKEN). Paste it:",
        );
        if (token && token.trim()) {
          localStorage.setItem(TOKEN_KEY, token.trim());
          res = await this.postBuild();
        }
      }
      if (!res.ok) {
        const detail = await res.text();
        throw new Error(`HTTP ${res.status}: ${detail}`);
      }
      const data = (await res.json()) as { job_id: string };
      this.jobId = data.job_id;
      this.pollTimer = window.setInterval(() => void this.poll(), 2000);
    } catch (err) {
      this.buildState = "error";
      this.buildError = (err as Error).message;
      this.buildLog += `\n${this.buildError}\n`;
    }
  };

  private failPoll(message: string): void {
    this.buildState = "error";
    this.buildError = message;
    this.buildLog += `\n${message}\n`;
    this.stopPolling();
  }

  private async poll(): Promise<void> {
    try {
      const res = await fetch(`/api/build/${this.jobId}`, {
        headers: authHeaders(),
      });
      if (res.status === 404) {
        // Job map is in-memory: a server restart (or retention prune) drops
        // the job. Polling forever would leave the UI stuck on "Building...".
        this.failPoll(
          "Build job no longer exists (server restarted?). Submit the build again.",
        );
        return;
      }
      if (res.status === 401) {
        this.failPoll(
          "Server rejected the access token (401). Click Build APK to enter a new one.",
        );
        return;
      }
      if (!res.ok) return;
      const st = (await res.json()) as BuildStatus;
      this.buildLog = st.log || this.buildLog;
      if (st.status === "success") {
        this.buildState = "success";
        this.stopPolling();
      } else if (st.status === "error") {
        this.buildState = "error";
        this.buildError = st.error ?? "build failed";
        this.stopPolling();
      }
    } catch {
      /* transient network error; keep polling */
    }
  }

  /** Downloads via fetch so the auth header is sent (a plain <a> cannot). */
  private downloadApk = async (): Promise<void> => {
    try {
      const res = await fetch(`/api/build/${this.jobId}/apk`, {
        headers: authHeaders(),
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}: ${await res.text()}`);
      const disposition = res.headers.get("Content-Disposition") ?? "";
      const match = /filename="?([^";]+)"?/.exec(disposition);
      const blob = await res.blob();
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = match?.[1] ?? "app-debug.apk";
      document.body.appendChild(a);
      a.click();
      a.remove();
      URL.revokeObjectURL(url);
    } catch (err) {
      this.buildError = `APK download failed: ${(err as Error).message}`;
    }
  };

  private renderBuild() {
    const label =
      this.buildState === "building"
        ? "Building..."
        : this.buildState === "success"
          ? "Build succeeded"
          : this.buildState === "error"
            ? "Build failed"
            : "";
    const invalid = this.validationErrors.length > 0;
    return html`
      <section aria-label="Build">
        <h2>Build APK</h2>
        <div class="build-row">
          <button
            class="primary"
            ?disabled=${this.buildState === "building" || invalid}
            aria-describedby=${invalid ? "build-hint" : nothing}
            @click=${this.startBuild}
          >
            ${this.buildState === "building" ? "Building..." : "Build APK"}
          </button>
          ${label
            ? html`<span class="status ${this.buildState}" role="status"
                >${label}${this.buildState === "error" && this.buildError
                  ? ` — ${this.buildError}`
                  : ""}</span
              >`
            : nothing}
          ${this.buildState === "success"
            ? html`<button class="download" @click=${this.downloadApk}>
                Download APK
              </button>`
            : nothing}
        </div>
        ${invalid
          ? html`<p id="build-hint" class="hint">
              Fix the validation errors before building.
            </p>`
          : nothing}
        ${this.buildState !== "idle"
          ? html`<pre
              class="log"
              tabindex="0"
              aria-label="Build log"
            >${this.buildLog}</pre
            >`
          : nothing}
      </section>
    `;
  }

  render() {
    const yamlText = toYaml(store.getSpec());
    const errors = this.validationErrors;

    return html`
      <section class="errors" aria-label="Validation" tabindex="0">
        <h2>Validation</h2>
        ${errors.length === 0
          ? html`<p class="ok">No errors. Spec conforms to appspec-v1.</p>`
          : errors.map(
              (e) => html`
                <div class="err-item">
                  <span class="path">${e.path}</span>: ${e.message}
                </div>
              `,
            )}
      </section>
      ${this.renderBuild()}
      <section class="yaml" aria-label="Preview and YAML">
        <div
          class="tabs"
          role="tablist"
          aria-label="Output view"
          @keydown=${this.onTabKey}
        >          <button
            id="tab-preview"
            class="tab"
            role="tab"
            aria-selected=${this.tab === "preview"}
            aria-controls="panel-preview"
            tabindex=${this.tab === "preview" ? 0 : -1}
            @click=${() => this.selectTab("preview")}
          >
            Preview
          </button>
          <button
            id="tab-yaml"
            class="tab"
            role="tab"
            aria-selected=${this.tab === "yaml"}
            aria-controls="panel-yaml"
            tabindex=${this.tab === "yaml" ? 0 : -1}
            @click=${() => this.selectTab("yaml")}
          >
            YAML
          </button>
        </div>
        <div
          id="panel-preview"
          class="tabpanel"
          role="tabpanel"
          aria-labelledby="tab-preview"
          ?hidden=${this.tab !== "preview"}
        >
          <div
            class="preview-wrap"
            role="region"
            aria-label="App preview"
            tabindex="0"
          ><ms-preview></ms-preview></div>
        </div>
        <div
          id="panel-yaml"
          class="tabpanel"
          role="tabpanel"
          aria-labelledby="tab-yaml"
          ?hidden=${this.tab !== "yaml"}
        >
          <pre tabindex="0" aria-label="Generated app.yaml content">${yamlText}</pre>
        </div>
      </section>
    `;
  }
}
