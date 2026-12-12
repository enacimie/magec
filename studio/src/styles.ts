import { css } from "lit";

/**
 * Shared design tokens + base styles for Magec Studio.
 * Accessibility targets: WCAG AAA contrast (7:1), visible focus,
 * touch targets >= 44px, reduced-motion support.
 */
export const baseStyles = css`
  :host {
    --bg: #0f1115;
    --panel: #161a22;
    --panel-2: #1d232f;
    --panel-3: #242c3a;
    --border: #2c3546;
    --border-strong: #3d4a61;
    --text: #f3f6fb;
    --text-dim: #b9c3d6;
    --text-faint: #b3bac8;
    --accent: #7cc4ff;
    --accent-strong: #a9d8ff;
    --on-accent: #04121f;
    --ok: #84e6ac;
    --warn: #ffd479;
    --danger: #ffa2a2;
    --radius: 10px;
    --radius-sm: 6px;

    font-family:
      system-ui, -apple-system, "Segoe UI", Roboto, Ubuntu, sans-serif;
    color: var(--text);
    box-sizing: border-box;
  }

  *,
  *::before,
  *::after {
    box-sizing: border-box;
  }

  :host([hidden]) {
    display: none !important;
  }

  @media (prefers-reduced-motion: reduce) {
    *,
    *::before,
    *::after {
      animation-duration: 0.001ms !important;
      transition-duration: 0.001ms !important;
    }
  }
`;

export const controlStyles = css`
  button,
  .btn {
    font: inherit;
    color: var(--text);
    background: var(--panel-3);
    border: 1px solid var(--border-strong);
    border-radius: var(--radius-sm);
    min-height: 44px;
    padding: 0 16px;
    cursor: pointer;
    display: inline-flex;
    align-items: center;
    gap: 8px;
    transition:
      background 0.12s ease,
      border-color 0.12s ease;
  }
  button:hover,
  .btn:hover {
    background: var(--border);
  }
  button.primary {
    background: var(--accent);
    color: var(--on-accent);
    border-color: var(--accent);
    font-weight: 600;
  }
  button.primary:hover {
    background: var(--accent-strong);
  }
  button.danger {
    color: var(--danger);
    border-color: var(--danger);
    background: transparent;
  }
  button.ghost {
    background: transparent;
    border-color: transparent;
  }
  button.ghost:hover {
    background: var(--panel-3);
  }
  button:disabled {
    opacity: 0.45;
    cursor: not-allowed;
  }

  input,
  select,
  textarea {
    font: inherit;
    color: var(--text);
    background: var(--bg);
    border: 1px solid var(--border-strong);
    border-radius: var(--radius-sm);
    min-height: 44px;
    padding: 8px 12px;
    width: 100%;
  }
  textarea {
    min-height: 88px;
    resize: vertical;
    font-family: ui-monospace, "SF Mono", Menlo, Consolas, monospace;
  }
  input[type="color"] {
    padding: 4px;
    height: 44px;
  }

  :focus-visible {
    outline: 3px solid var(--accent);
    outline-offset: 2px;
  }

  .sortable-row {
    margin-bottom: 16px;
  }
  .sortable-tools {
    display: flex;
    gap: 4px;
    margin-bottom: 4px;
  }
  .sortable-handle,
  .sortable-move {
    min-width: 44px;
    min-height: 44px;
    padding: 0;
    display: inline-flex;
    align-items: center;
    justify-content: center;
    font-size: 1rem;
  }
  .sortable-handle {
    cursor: grab;
  }
  .sortable-handle.dragging {
    opacity: 0.5;
  }
  .sortable-body .card {
    margin-bottom: 0;
  }
  .field-ref {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 8px;
    min-height: 44px;
    padding: 4px 8px 4px 12px;
    border: 1px solid var(--border);
    border-radius: var(--radius-sm);
    background: var(--bg);
  }
  .field-ref > span {
    overflow-wrap: anywhere;
  }
  .branch {
    margin-top: 12px;
    padding-left: 12px;
    border-left: 2px solid var(--border-strong);
  }
  .branch h3 {
    font-size: 0.9rem;
    color: var(--text-dim);
    margin: 8px 0;
  }

  label {
    display: block;
    font-size: 0.85rem;
    font-weight: 600;
    color: var(--text-dim);
    margin-bottom: 6px;
  }

  .hint {
    font-size: 0.78rem;
    color: var(--text-faint);
    margin-top: 4px;
  }

  .field {
    display: block;
    margin-bottom: 16px;
    cursor: default;
  }
  .field-label {
    display: block;
    font-size: 0.85rem;
    font-weight: 600;
    color: var(--text-dim);
    margin-bottom: 6px;
  }
  .row {
    display: grid;
    grid-template-columns: 1fr 1fr;
    gap: 16px;
  }
  .stack {
    display: flex;
    flex-direction: column;
    gap: 4px;
  }
`;
