/**
 * Announce a short status message through the app-level live region.
 *
 * Reordering can happen by drag, keyboard or the move buttons; screen-reader
 * users must hear the result regardless of the input method (WCAG 4.1.3).
 */
export function announce(message: string): void {
  window.dispatchEvent(new CustomEvent<string>("studio-announce", { detail: message }));
}
