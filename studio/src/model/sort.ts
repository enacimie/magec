/**
 * Immutable list reordering shared by drag-and-drop and the keyboard/button
 * alternatives. Returning a fresh array keeps the store's immutable update
 * discipline (and Lit's change detection) intact.
 */
export function moveItem<T>(items: readonly T[], from: number, to: number): T[] {
  if (
    from === to ||
    from < 0 ||
    to < 0 ||
    from >= items.length ||
    to >= items.length
  ) {
    return [...items];
  }
  const next = [...items];
  const [item] = next.splice(from, 1);
  next.splice(to, 0, item);
  return next;
}
