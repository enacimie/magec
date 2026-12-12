import { html } from "lit";
import { announce } from "../model/a11y";
import { moveItem } from "../model/sort";

interface ActiveDrag {
  list: string;
  from: number;
}

let activeDrag: ActiveDrag | null = null;

/**
 * Structural drag-and-drop for a list of spec items (tabs, actions, widgets,
 * sections, form fields).
 *
 * Drag-and-drop alone would exclude keyboard and touch users, so every row
 * also exposes "move up"/"move down" buttons (WCAG 2.1.1 and 2.5.7) and the
 * move is announced through the app live region (WCAG 4.1.3).
 *
 * The renderer is a plain function (not a custom element) so the item
 * templates stay inside the caller's shadow root and keep its styles.
 */
export function renderSortable<T>(opts: {
  id: string;
  items: readonly T[];
  labelOf: (item: T, index: number) => string;
  renderItem: (item: T, index: number) => unknown;
  onReorder: (items: T[]) => void;
}) {
  const move = (from: number, to: number, event: Event) => {
    if (to < 0 || to >= opts.items.length || from === to) return;
    const label = opts.labelOf(opts.items[from], from);
    opts.onReorder(moveItem(opts.items, from, to));
    announce(
      `Moved ${label} to position ${to + 1} of ${opts.items.length}.`,
    );
    const root = (event.currentTarget as HTMLElement | null)?.getRootNode();
    if (!root || !(root instanceof ShadowRoot || root instanceof Document)) return;
    requestAnimationFrame(() => {
      const handles = root.querySelectorAll<HTMLElement>(
        `.sortable[data-sortable="${opts.id}"] .sortable-handle`,
      );
      handles[to]?.focus();
    });
  };

  return html`
    <div class="sortable" data-sortable=${opts.id}>
      ${opts.items.map((item, i) => {
        const label = opts.labelOf(item, i);
        return html`
          <div
            class="sortable-row"
            @dragover=${(e: DragEvent) => {
              e.preventDefault();
              if (e.dataTransfer) e.dataTransfer.dropEffect = "move";
            }}
            @drop=${(e: DragEvent) => {
              e.preventDefault();
              const from =
                activeDrag?.list === opts.id
                  ? activeDrag.from
                  : Number(e.dataTransfer?.getData("text/plain"));
              activeDrag = null;
              if (Number.isInteger(from) && from >= 0) move(from, i, e);
            }}
          >
            <div class="sortable-tools">
              <button
                class="sortable-handle"
                draggable="true"
                aria-label=${`Drag to reorder ${label}`}
                title="Drag to reorder"
                @dragstart=${(e: DragEvent) => {
                  activeDrag = { list: opts.id, from: i };
                  e.dataTransfer?.setData("text/plain", String(i));
                  if (e.dataTransfer) e.dataTransfer.effectAllowed = "move";
                  (e.currentTarget as HTMLElement).classList.add("dragging");
                }}
                @dragend=${(e: DragEvent) => {
                  activeDrag = null;
                  (e.currentTarget as HTMLElement).classList.remove("dragging");
                }}
              >
                ⠿
              </button>
              <button
                class="sortable-move"
                ?disabled=${i === 0}
                aria-label=${`Move ${label} up`}
                @click=${(e: Event) => move(i, i - 1, e)}
              >
                ↑
              </button>
              <button
                class="sortable-move"
                ?disabled=${i === opts.items.length - 1}
                aria-label=${`Move ${label} down`}
                @click=${(e: Event) => move(i, i + 1, e)}
              >
                ↓
              </button>
            </div>
            <div class="sortable-body">${opts.renderItem(item, i)}</div>
          </div>
        `;
      })}
    </div>
  `;
}
