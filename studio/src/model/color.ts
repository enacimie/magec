/**
 * Hex color normalization for the Studio.
 *
 * The schema requires `^#[0-9a-fA-F]{6}$` for theme colors, but the editor
 * stores whatever the user types so typing works. Every place that injects a
 * color into a `style` attribute must therefore sanitize first: an unvalidated
 * value like `red;background-image:url(...)` would otherwise reach the DOM.
 *
 * Accepts `#RGB`/`#RRGGBB` (with or without the leading `#`) and returns an
 * uppercase `#RRGGBB`; anything else falls back.
 */
const HEX_RE = /^#?([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/;

export function normalizeHex(value: string | undefined, fallback: string): string {
  const raw = (value ?? "").trim();
  if (!HEX_RE.test(raw)) return fallback;
  const digits = raw.replace(/^#/, "");
  const full =
    digits.length === 3
      ? digits
          .split("")
          .map((c) => c + c)
          .join("")
      : digits;
  return `#${full.toUpperCase()}`;
}

/** True when the value matches the schema pattern `^#[0-9a-fA-F]{6}$`. */
export function isValidHex(value: string | undefined): boolean {
  return /^#[0-9a-fA-F]{6}$/.test((value ?? "").trim());
}
