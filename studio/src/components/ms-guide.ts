import { LitElement, html, css, nothing } from "lit";
import { customElement, property, state, query } from "lit/decorators.js";
import { unsafeHTML } from "lit/directives/unsafe-html.js";
import { marked } from "marked";
import { baseStyles } from "../styles";
import guideMd from "../../../docs/studio.md?raw";

interface TocItem {
  id: string;
  text: string;
  level: number;
}

function slug(text: string): string {
  return text
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "");
}

marked.setOptions({ gfm: true, breaks: false, async: false });
// `guideMd` is `docs/studio.md` inlined at build time (`?raw`): trusted, static
// content, never user input. `unsafeHTML` is therefore safe here — but if the
// guide ever becomes dynamic (fetched/edited at runtime), sanitize the HTML
// (e.g. DOMPurify) before rendering.
const GUIDE_HTML = marked.parse(guideMd) as string;

@customElement("ms-guide")
export class MsGuide extends LitElement {
  static styles = [
    baseStyles,
    css`
      :host {
        --display: "Iowan Old Style", "Palatino Linotype", "Book Antiqua",
          Georgia, serif;
      }
      .overlay {
        position: fixed;
        inset: 0;
        z-index: 100;
        display: flex;
        align-items: center;
        justify-content: center;
        background: rgba(5, 7, 10, 0.72);
        opacity: 0;
        visibility: hidden;
        transition:
          opacity 0.22s ease,
          visibility 0.22s;
      }
      .overlay.open {
        opacity: 1;
        visibility: visible;
      }
      .panel {
        width: min(980px, 94vw);
        height: min(760px, 90vh);
        background: var(--panel);
        border: 1px solid var(--border-strong);
        border-radius: 16px;
        display: flex;
        flex-direction: column;
        overflow: hidden;
        box-shadow: 0 24px 70px rgba(0, 0, 0, 0.6);
        transform: translateY(18px) scale(0.985);
        transition: transform 0.26s cubic-bezier(0.2, 0.8, 0.2, 1);
      }
      .overlay.open .panel {
        transform: translateY(0) scale(1);
      }

      .head {
        position: relative;
        padding: 26px 32px 20px;
        border-bottom: 1px solid var(--border);
        overflow: hidden;
      }
      .head::before {
        content: "";
        position: absolute;
        inset: -60% -10% auto;
        height: 220%;
        background:
          radial-gradient(
            620px 220px at 12% 0%,
            rgba(124, 196, 255, 0.16),
            transparent 60%
          ),
          radial-gradient(
            520px 200px at 88% 12%,
            rgba(132, 230, 172, 0.1),
            transparent 60%
          );
        pointer-events: none;
      }
      .eyebrow {
        position: relative;
        font-size: 0.7rem;
        letter-spacing: 0.18em;
        text-transform: uppercase;
        color: var(--accent);
        font-weight: 700;
        margin-bottom: 6px;
      }
      .title {
        position: relative;
        font-family: var(--display);
        font-size: 2rem;
        line-height: 1.1;
        margin: 0;
        color: var(--text);
      }
      .subtitle {
        position: relative;
        margin: 6px 0 0;
        color: var(--text-dim);
        font-size: 0.9rem;
      }
      .close {
        position: absolute;
        top: 18px;
        right: 18px;
        z-index: 2;
        width: 44px;
        height: 44px;
        border-radius: 10px;
        border: 1px solid var(--border-strong);
        background: var(--panel-2);
        color: var(--text-dim);
        font-size: 1.15rem;
        cursor: pointer;
        display: grid;
        place-items: center;
        transition:
          background 0.15s,
          color 0.15s,
          transform 0.15s;
      }
      .close:hover {
        background: var(--panel-3);
        color: var(--text);
        transform: rotate(90deg);
      }

      .body {
        flex: 1;
        display: grid;
        grid-template-columns: 230px 1fr;
        min-height: 0;
      }
      .toc {
        border-right: 1px solid var(--border);
        overflow-y: auto;
        padding: 18px 10px;
      }
      .toc h2 {
        font-size: 0.68rem;
        text-transform: uppercase;
        letter-spacing: 0.12em;
        color: var(--text-faint);
        margin: 0 0 10px 10px;
      }
      .toc a {
        display: block;
        padding: 7px 10px;
        border-left: 2px solid transparent;
        color: var(--text-dim);
        text-decoration: none;
        font-size: 0.84rem;
        border-radius: 0 8px 8px 0;
        transition:
          color 0.15s,
          background 0.15s,
          border-color 0.15s,
          transform 0.15s;
      }
      .toc a.l3 {
        padding-left: 24px;
        font-size: 0.78rem;
        color: var(--text-faint);
      }
      .toc a:hover {
        color: var(--text);
        background: var(--panel-2);
        transform: translateX(2px);
      }
      .toc a.active {
        color: var(--accent);
        border-left-color: var(--accent);
        background: rgba(124, 196, 255, 0.08);
        font-weight: 600;
      }

      .content {
        overflow-y: auto;
        padding: 30px 38px 80px;
        scroll-behavior: smooth;
      }

      /* ---- rendered markdown typography ---- */
      .md {
        color: var(--text-dim);
        font-size: 0.95rem;
        line-height: 1.65;
        max-width: 68ch;
      }
      .md h1 {
        font-family: var(--display);
        font-size: 1.9rem;
        color: var(--text);
        margin: 0 0 14px;
        line-height: 1.15;
      }
      .md h2 {
        font-family: var(--display);
        font-size: 1.35rem;
        color: var(--text);
        margin: 2.4em 0 0.6em;
        padding-bottom: 6px;
        border-bottom: 1px solid var(--border);
        scroll-margin-top: 16px;
      }
      .md h3 {
        font-size: 1.05rem;
        font-weight: 700;
        color: var(--text);
        margin: 1.8em 0 0.5em;
        scroll-margin-top: 16px;
      }
      .md p {
        margin: 0.9em 0;
      }
      .md strong {
        color: var(--text);
        font-weight: 700;
      }
      .md a {
        color: var(--accent);
        text-decoration: none;
        border-bottom: 1px solid rgba(124, 196, 255, 0.4);
        transition: border-color 0.15s;
      }
      .md a:hover {
        border-bottom-color: var(--accent);
      }
      .md ul,
      .md ol {
        padding-left: 1.4em;
        margin: 0.9em 0;
      }
      .md li {
        margin: 0.35em 0;
      }
      .md li::marker {
        color: var(--accent);
      }
      .md blockquote {
        margin: 1.2em 0;
        padding: 12px 18px;
        border-left: 3px solid var(--accent);
        background: rgba(124, 196, 255, 0.07);
        border-radius: 0 10px 10px 0;
        color: var(--text-dim);
      }
      .md blockquote p {
        margin: 0.3em 0;
      }
      .md code {
        font-family: ui-monospace, "SF Mono", Menlo, Consolas, monospace;
        font-size: 0.85em;
        background: var(--panel-3);
        color: var(--accent-strong);
        padding: 2px 6px;
        border-radius: 5px;
      }
      .md pre {
        position: relative;
        background: var(--bg);
        border: 1px solid var(--border);
        border-radius: 10px;
        padding: 16px 18px;
        overflow-x: auto;
        margin: 1.2em 0;
      }
      .md pre code {
        background: none;
        color: var(--text-dim);
        padding: 0;
        font-size: 0.84rem;
        line-height: 1.55;
      }
      .copy {
        position: absolute;
        top: 8px;
        right: 8px;
        width: 44px;
        height: 44px;
        border-radius: 8px;
        border: 1px solid var(--border-strong);
        background: var(--panel-2);
        color: var(--text-faint);
        font-size: 0.8rem;
        cursor: pointer;
        opacity: 0;
        transition:
          opacity 0.15s,
          color 0.15s,
          background 0.15s;
      }
      .md pre:hover .copy,
      .copy:focus-visible {
        opacity: 1;
      }
      .copy:hover {
        color: var(--accent);
        background: var(--panel-3);
      }
      .copy.done {
        color: var(--ok);
        opacity: 1;
      }
      .md table {
        width: 100%;
        border-collapse: collapse;
        margin: 1.2em 0;
        font-size: 0.87rem;
      }
      .md th {
        text-align: left;
        color: var(--text);
        background: var(--panel-2);
        padding: 9px 12px;
        border: 1px solid var(--border);
      }
      .md td {
        padding: 8px 12px;
        border: 1px solid var(--border);
        vertical-align: top;
      }
      .md tbody tr {
        transition: background 0.12s;
      }
      .md tbody tr:nth-child(even) {
        background: rgba(255, 255, 255, 0.02);
      }
      .md tbody tr:hover {
        background: rgba(124, 196, 255, 0.05);
      }
      .md hr {
        border: none;
        border-top: 1px solid var(--border);
        margin: 2.2em 0;
      }

      @media (max-width: 720px) {
        .body {
          grid-template-columns: 1fr;
        }
        .toc {
          display: none;
        }
        .content {
          padding: 24px 20px 60px;
        }
      }
    `,
  ];

  @property({ type: Boolean }) open = false;

  @state() private toc: TocItem[] = [];
  @state() private activeId = "";

  @query(".content") private contentEl!: HTMLElement;

  private processed = false;
  private lastFocused: HTMLElement | null = null;
  private headings: HTMLElement[] = [];

  private static readonly FOCUSABLE =
    'a[href], button:not([disabled]), input:not([disabled]), select, ' +
    'textarea:not([disabled]), [tabindex]:not([tabindex="-1"])';

  private onKey = (e: KeyboardEvent): void => {
    if (e.key === "Escape") {
      this.close();
      return;
    }
    if (e.key === "Tab") this.trapTab(e);
  };

  private trapTab(e: KeyboardEvent): void {
    const focusables = Array.from(
      this.shadowRoot?.querySelectorAll<HTMLElement>(MsGuide.FOCUSABLE) ?? []
    ).filter((el) => el.checkVisibility?.() ?? true);
    if (focusables.length === 0) return;
    const active = this.shadowRoot?.activeElement;
    const idx = focusables.indexOf(active as HTMLElement);
    const first = focusables[0];
    const last = focusables[focusables.length - 1];
    if (e.shiftKey && idx <= 0) {
      e.preventDefault();
      last.focus();
    } else if (!e.shiftKey && (idx === -1 || idx === focusables.length - 1)) {
      e.preventDefault();
      first.focus();
    }
  }

  close(): void {
    this.open = false;
    this.dispatchEvent(new CustomEvent("guide-close"));
  }

  updated(changed: Map<string, unknown>): void {
    if (!changed.has("open")) return;
    if (this.open) {
      this.lastFocused = document.activeElement as HTMLElement;
      document.addEventListener("keydown", this.onKey);
      this.updateComplete.then(() => {
        this.postProcess();
        (this.shadowRoot?.querySelector(".close") as HTMLElement)?.focus();
      });
    } else {
      document.removeEventListener("keydown", this.onKey);
      this.lastFocused?.focus();
    }
  }

  disconnectedCallback(): void {
    super.disconnectedCallback();
    document.removeEventListener("keydown", this.onKey);
  }

  private postProcess(): void {
    const root = this.shadowRoot;
    if (!root) return;
    const md = root.querySelector(".md");
    if (!md) return;

    if (!this.processed) {
      // Assign ids + build TOC.
      const items: TocItem[] = [];
      md.querySelectorAll("h2, h3").forEach((h) => {
        const el = h as HTMLElement;
        const id = slug(el.textContent ?? "");
        el.id = id;
        items.push({
          id,
          text: (el.textContent ?? "").trim(),
          level: el.tagName === "H2" ? 2 : 3,
        });
      });
      this.toc = items;

      // Neutralize in-doc relative links; open external in a new tab.
      md.querySelectorAll("a").forEach((a) => {
        const href = a.getAttribute("href") ?? "";
        if (href.startsWith("http")) {
          a.target = "_blank";
          a.rel = "noopener";
        } else {
          a.addEventListener("click", (e) => e.preventDefault());
        }
      });

      // Add copy buttons to code blocks.
      md.querySelectorAll("pre").forEach((pre) => {
        const btn = document.createElement("button");
        btn.className = "copy";
        btn.textContent = "⧉";
        btn.setAttribute("aria-label", "Copy code");
        btn.addEventListener("click", async () => {
          const code = pre.querySelector("code")?.textContent ?? "";
          try {
            await navigator.clipboard?.writeText(code);
            btn.textContent = "✓";
            btn.setAttribute("aria-label", "Copied to clipboard");
            btn.classList.add("done");
          } catch {
            btn.setAttribute("aria-label", "Copy failed");
          }
          setTimeout(() => {
            btn.textContent = "⧉";
            btn.setAttribute("aria-label", "Copy code");
            btn.classList.remove("done");
          }, 1400);
        });
        (pre as HTMLElement).appendChild(btn);
      });

      this.headings = Array.from(md.querySelectorAll("h2, h3")) as HTMLElement[];
      this.contentEl.addEventListener("scroll", this.onScroll, { passive: true });
      this.processed = true;
    }

    this.onScroll();
  }

  private onScroll = (): void => {
    if (!this.contentEl) return;
    const top = this.contentEl.getBoundingClientRect().top;
    let current = this.headings.length ? this.headings[0].id : "";
    for (const h of this.headings) {
      if (h.getBoundingClientRect().top - top <= 90) current = h.id;
    }
    if (current !== this.activeId) this.activeId = current;
  };

  private jump(id: string): void {
    const el = this.shadowRoot?.getElementById(id);
    el?.scrollIntoView({ behavior: "smooth", block: "start" });
    this.activeId = id;
  }

  render() {
    return html`
      <div
        class="overlay ${this.open ? "open" : ""}"
        role="dialog"
        aria-modal="true"
        aria-label="Guía de usuario de Magec Studio"
        aria-hidden=${this.open ? nothing : "true"}
        ?inert=${!this.open}
      >
        <div class="panel">
          <header class="head">
            <div class="eyebrow">Documentación · Magec</div>
            <h1 class="title">Guía de Usuario</h1>
            <p class="subtitle">
              Diseña tu app Android paso a paso, sin escribir código.
            </p>
            <button class="close" aria-label="Cerrar guía" @click=${this.close}>
              ✕
            </button>
          </header>

          <div class="body">
            <nav class="toc" aria-label="Índice de la guía">
              <h2>Índice</h2>
              ${this.toc.map(
                (t) => html`
                  <a
                    href="#${t.id}"
                    class="l${t.level} ${this.activeId === t.id ? "active" : ""}"
                    @click=${(e: Event) => {
                      e.preventDefault();
                      this.jump(t.id);
                    }}
                    >${t.text}</a
                  >
                `,
              )}
            </nav>
            <div class="content">
              <div class="md">${unsafeHTML(GUIDE_HTML)}</div>
            </div>
          </div>
        </div>
      </div>
    `;
  }
}
