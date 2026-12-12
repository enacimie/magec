import { LitElement, html, css, nothing } from "lit";
import { customElement, query, state } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../styles";
import { store, StoreController, loadDraft } from "../model/store";
import { parseYaml, toYaml } from "../model/yaml";
import { validateSpec } from "../model/validate";
import { emptySpec } from "../model/defaults";
import "./ms-outline";
import "./ms-inspector";
import "./ms-right-panel";
import "./ms-guide";

@customElement("ms-app")
export class MsApp extends LitElement {
  static styles = [
    baseStyles,
    controlStyles,
    css`
      :host {
        display: flex;
        flex-direction: column;
        height: 100vh;
        background: var(--bg);
      }
      header {
        display: flex;
        align-items: center;
        gap: 12px;
        padding: 10px 16px;
        background: var(--panel);
        border-bottom: 1px solid var(--border);
        flex-wrap: wrap;
      }
      .brand {
        font-weight: 700;
        font-size: 1.05rem;
        margin-right: 8px;
      }
      .brand span {
        color: var(--accent);
      }
      .spacer {
        flex: 1;
      }
      .badge {
        display: inline-flex;
        align-items: center;
        gap: 6px;
        padding: 6px 12px;
        border-radius: 999px;
        font-size: 0.82rem;
        font-weight: 600;
        border: 1px solid;
      }
      .badge.ok {
        color: var(--ok);
        border-color: var(--ok);
      }
      .badge.err {
        color: var(--danger);
        border-color: var(--danger);
      }
      .layout {
        display: grid;
        grid-template-columns: 250px 1fr 380px;
        flex: 1;
        min-height: 0;
      }
      .layout.no-right {
        grid-template-columns: 250px 1fr;
      }
      nav,
      main,
      aside {
        min-height: 0;
        overflow: auto;
      }
      nav {
        background: var(--panel);
        border-right: 1px solid var(--border);
      }
      aside {
        background: var(--panel);
        border-left: 1px solid var(--border);
      }
      .visually-hidden {
        position: absolute;
        width: 1px;
        height: 1px;
        overflow: hidden;
        clip: rect(0 0 0 0);
        white-space: nowrap;
      }
    `,
  ];

  private storeCtrl = new StoreController(this);

  @state() private status = "";
  @state() private panelOpen = true;
  @state() private guideOpen = false;
  @query("#file-input") private fileInput!: HTMLInputElement;

  private onKeydown = (e: KeyboardEvent): void => {
    // Only hijack Ctrl/Cmd+Z outside native text-field undo.
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "z" && !e.shiftKey) {
      const el = document.activeElement;
      const typing = el instanceof HTMLInputElement || el instanceof HTMLTextAreaElement || (el as HTMLElement | null)?.isContentEditable === true;
      if (!typing) {
        e.preventDefault();
        if (store.undo()) this.announce("Undo applied.");
      }
    }
  };

  private onBeforeUnload = (e: BeforeUnloadEvent): void => {
    if (store.isDirty()) e.preventDefault();
  };

  private onAnnounce = (e: Event): void => {
    const message = (e as CustomEvent<string>).detail;
    if (message) this.announce(message);
  };

  connectedCallback(): void {
    super.connectedCallback();
    const draft = loadDraft();
    if (draft) {
      store.setSpec(draft, { dirty: true });
      queueMicrotask(() => this.announce("Unsaved draft restored from your last session."));
    }
    document.addEventListener("keydown", this.onKeydown);
    window.addEventListener("beforeunload", this.onBeforeUnload);
    window.addEventListener("studio-announce", this.onAnnounce);
  }

  disconnectedCallback(): void {
    document.removeEventListener("keydown", this.onKeydown);
    window.removeEventListener("beforeunload", this.onBeforeUnload);
    window.removeEventListener("studio-announce", this.onAnnounce);
    super.disconnectedCallback();
  }

  private announce(message: string): void {
    this.status = message;
  }

  private confirmReplace(action: string): boolean {
    if (!store.isDirty()) return true;
    return window.confirm(
      `Discard unsaved changes and ${action}? Download the YAML first if you want to keep them.`,
    );
  }

  private handleImport = async (e: Event): Promise<void> => {
    const input = e.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;
    if (!this.confirmReplace(`import ${file.name}`)) {
      input.value = "";
      return;
    }
    try {
      const text = await file.text();
      const spec = parseYaml(text);
      store.setSpec(spec);
      this.announce(`Imported ${file.name}.`);
    } catch (err) {
      this.announce(`Import failed: ${(err as Error).message}`);
    } finally {
      input.value = "";
    }
  };

  private handleNew = (): void => {
    if (!this.confirmReplace("start a new app spec")) return;
    store.setSpec(emptySpec());
    this.announce("Started a new app spec.");
  };

  private handleDownload = (): void => {
    const text = toYaml(store.getSpec());
    const blob = new Blob([text], { type: "text/yaml" });
    const url = URL.createObjectURL(blob);
    const a = document.createElement("a");
    a.href = url;
    a.download = "app.yaml";
    a.click();
    URL.revokeObjectURL(url);
    store.markClean();
    this.announce("Downloaded app.yaml.");
  };

  private handleCopy = async (): Promise<void> => {
    try {
      await navigator.clipboard.writeText(toYaml(store.getSpec()));
      this.announce("YAML copied to clipboard.");
    } catch {
      this.announce("Could not copy to clipboard.");
    }
  };

  render() {
    const result = validateSpec(store.getSpec());

    return html`
      <header ?inert=${this.guideOpen}>
        <a class="visually-hidden" href="#inspector">Skip to editor</a>
        <div class="brand">Magec <span>Studio</span></div>
        <span
          class="badge ${result.valid ? "ok" : "err"}"
          role="status"
          aria-label="${result.valid
            ? "Spec is valid"
            : `${result.errors.length} validation errors`}"}
        >
          ${result.valid ? "Valid" : `${result.errors.length} error(s)`}
        </span>
        <div class="spacer"></div>
        <button class="ghost" @click=${this.handleNew}>New</button>
        <button class="ghost" @click=${() => this.fileInput.click()}>
          Import YAML
        </button>
        <button class="ghost" @click=${this.handleCopy}>Copy YAML</button>
        <button class="primary" @click=${this.handleDownload}>Download</button>
        <button
          class="ghost"
          aria-haspopup="dialog"
          @click=${() => (this.guideOpen = true)}
        >
          ? Guide
        </button>
        <button
          class="ghost"
          aria-pressed=${this.panelOpen}
          @click=${() => (this.panelOpen = !this.panelOpen)}
        >
          ${this.panelOpen ? "Hide panel" : "Show panel"}
        </button>
        <input
          id="file-input"
          type="file"
          accept=".yaml,.yml,.json"
          hidden
          @change=${this.handleImport}
        />
      </header>

      <div class="layout ${this.panelOpen ? "" : "no-right"}" ?inert=${this.guideOpen}>
        <nav aria-label="App structure">
          <ms-outline></ms-outline>
        </nav>
        <main id="inspector" aria-label="Editor">
          <ms-inspector></ms-inspector>
        </main>
        ${this.panelOpen
          ? html`<aside aria-label="YAML and preview">
              <ms-right-panel .validationErrors=${result.errors}></ms-right-panel>
            </aside>`
          : nothing}
      </div>

      <div class="visually-hidden" role="status" aria-live="polite">
        ${this.status}
      </div>

      <ms-guide
        .open=${this.guideOpen}
        @guide-close=${() => (this.guideOpen = false)}
      ></ms-guide>
    `;
  }
}
