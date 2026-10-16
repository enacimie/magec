import { LitElement, html, css } from "lit";
import { customElement } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../../styles";
import { store, StoreController } from "../../model/store";
import { defaultTheme } from "../../model/defaults";
import { isValidHex, normalizeHex } from "../../model/color";

/** Schema-valid fallbacks, mirroring `defaultTheme()` (whose fields are optional). */
const THEME_FALLBACKS = {
  primary: "#1B5E20",
  secondary: "#0D47A1",
  surface: "#FFFFFF",
} as const;

@customElement("ms-editor-theme")
export class MsEditorTheme extends LitElement {
  static styles = [
    baseStyles,
    controlStyles,
    css`
      .color-field {
        display: grid;
        grid-template-columns: 60px 1fr;
        gap: 12px;
        align-items: center;
        margin-bottom: 16px;
      }
      .swatches {
        display: flex;
        gap: 12px;
        margin-top: 8px;
      }
      .swatch {
        flex: 1;
        height: 64px;
        border-radius: var(--radius);
        border: 1px solid var(--border-strong);
        display: flex;
        align-items: flex-end;
        padding: 8px;
        font-size: 0.75rem;
        font-weight: 600;
      }
    `,
  ];

  private storeCtrl = new StoreController(this);

  render() {
    const theme = store.getSpec().theme ?? defaultTheme();

    const colorField = (
      key: "primary" | "secondary" | "surface",
      label: string,
    ) => html`
      <div class="color-field">
        <input
          type="color"
          .value=${normalizeHex(theme[key], THEME_FALLBACKS[key])}
          aria-label=${`${label} color picker`}
          @input=${(e: Event) =>
            store.update((d) => {
              d.theme ??= defaultTheme();
              (d.theme[key] as string) = (e.target as HTMLInputElement).value;
            })}
        />
        <label class="field" style="margin:0">
          <span class="field-label">${label}</span>
          <input
            .value=${(theme[key] as string) ?? ""}
            placeholder="#RRGGBB"
            aria-invalid=${isValidHex(theme[key]) ? "false" : "true"}
            @input=${(e: Event) =>
              store.update((d) => {
                d.theme ??= defaultTheme();
                (d.theme[key] as string) = (e.target as HTMLInputElement).value;
              })}
            @change=${(e: Event) =>
              store.update((d) => {
                d.theme ??= defaultTheme();
                // Correct garbage on blur so the stored spec stays schema-valid.
                (d.theme[key] as string) = normalizeHex(
                  (e.target as HTMLInputElement).value,
                  THEME_FALLBACKS[key],
                );
              })}
          />
        </label>
      </div>
    `;

    return html`
      <h1>Theme</h1>
      <p class="subtitle">
        Colors are auto-adjusted by MagecTheme to guarantee AAA contrast.
      </p>

      ${colorField("primary", "Primary")}
      ${colorField("secondary", "Secondary")}
      ${colorField("surface", "Surface")}

      <div class="row">
        <label class="field">
          <span class="field-label">Dark mode</span>
          <select
            @change=${(e: Event) =>
              store.update((d) => {
                d.theme ??= defaultTheme();
                d.theme.darkMode = (e.target as HTMLSelectElement)
                  .value as "system";
              })}
          >
            ${["system", "always", "never"].map(
              (v) => html`
                <option value=${v} ?selected=${theme.darkMode === v}>${v}</option>
              `,
            )}
          </select>
        </label>
        <label class="field">
          <span class="field-label">Rounding</span>
          <select
            @change=${(e: Event) =>
              store.update((d) => {
                d.theme ??= defaultTheme();
                d.theme.rounding = (e.target as HTMLSelectElement)
                  .value as "medium";
              })}
          >
            ${["none", "small", "medium", "large"].map(
              (v) => html`
                <option value=${v} ?selected=${theme.rounding === v}>${v}</option>
              `,
            )}
          </select>
        </label>
      </div>

      <div class="swatches" aria-hidden="true">
        <div
          class="swatch"
          style="background:${normalizeHex(theme.primary, THEME_FALLBACKS.primary)};color:#fff"
        >
          Primary
        </div>
        <div
          class="swatch"
          style="background:${normalizeHex(theme.secondary, THEME_FALLBACKS.secondary)};color:#fff"
        >
          Secondary
        </div>
        <div
          class="swatch"
          style="background:${normalizeHex(theme.surface, THEME_FALLBACKS.surface)};color:#111"
        >
          Surface
        </div>
      </div>
    `;
  }
}
