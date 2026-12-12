import type { Action } from "./types";

/**
 * The DSL accepts either a single action or an array in every branch
 * (`onSuccess`, `onError`, `then`, `else`). The editor always works with an
 * array and writes arrays back, which is equally valid and keeps the UI
 * uniform.
 */
export function asActionList(value: Action | Action[] | undefined): Action[] {
  if (!value) return [];
  return Array.isArray(value) ? value : [value];
}

/** Set a branch, removing the key when the user deletes every step. */
export function setActionBranch(
  action: Action,
  key: "then" | "else" | "onSuccess" | "onError",
  actions: Action[],
): void {
  if (actions.length > 0) action[key] = actions;
  else delete action[key];
}
