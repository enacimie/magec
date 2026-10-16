import { LitElement, html, css } from "lit";
import { customElement } from "lit/decorators.js";
import { baseStyles } from "../styles";
import { store, StoreController } from "../model/store";
import "./editors/ms-editor-app";
import "./editors/ms-editor-theme";
import "./editors/ms-editor-backend";
import "./editors/ms-editor-plugins";
import "./editors/ms-editor-entity";
import "./editors/ms-editor-screen";
import "./editors/ms-editor-navigation";
import "./editors/ms-editor-settings";
import "./editors/ms-editor-rules";

@customElement("ms-inspector")
export class MsInspector extends LitElement {
  static styles = [
    baseStyles,
    css`
      :host {
        display: block;
        padding: 24px 28px;
        max-width: 820px;
      }
      h1 {
        font-size: 1.4rem;
        margin: 0 0 4px;
      }
      .subtitle {
        color: var(--text-faint);
        margin: 0 0 24px;
        font-size: 0.9rem;
      }
    `,
  ];

  private storeCtrl = new StoreController(this);

  render() {
    const sel = store.getSelection();
    const spec = store.getSpec();

    switch (sel.kind) {
      case "app":
        return html`<ms-editor-app></ms-editor-app>`;
      case "theme":
        return html`<ms-editor-theme></ms-editor-theme>`;
      case "backend":
        return html`<ms-editor-backend></ms-editor-backend>`;
      case "plugins":
        return html`<ms-editor-plugins></ms-editor-plugins>`;
      case "entity": {
        const entity = spec.entities?.[sel.name];
        if (!entity) return this.missing("Entity", sel.name);
        return html`<ms-editor-entity
          .name=${sel.name}
          .entity=${entity}
        ></ms-editor-entity>`;
      }
      case "screen": {
        const screen = spec.screens?.[sel.name];
        if (!screen) return this.missing("Screen", sel.name);
        return html`<ms-editor-screen
          .name=${sel.name}
          .screen=${screen}
        ></ms-editor-screen>`;
      }
      case "navigation":
        return html`<ms-editor-navigation></ms-editor-navigation>`;
      case "settings":
        return html`<ms-editor-settings></ms-editor-settings>`;
      case "rules":
        return html`<ms-editor-rules></ms-editor-rules>`;
      default:
        return html`<h1>Magec Studio</h1>
          <p class="subtitle">Select a section on the left to start editing.</p>`;
    }
  }

  private missing(kind: string, name: string) {
    return html`<h1>${kind} not found</h1>
      <p class="subtitle">"${name}" no longer exists in the spec.</p>`;
  }
}
