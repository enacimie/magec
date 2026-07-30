import type { ReactiveController, ReactiveControllerHost } from "lit";
import { emptySpec } from "./defaults";
import type { Selection, Spec } from "./types";

type Listener = () => void;

class StudioStore {
  private spec: Spec = emptySpec();
  private selection: Selection = { kind: "app" };
  private listeners = new Set<Listener>();
  private dirty = false;

  getSpec(): Spec {
    return this.spec;
  }

  getSelection(): Selection {
    return this.selection;
  }

  isDirty(): boolean {
    return this.dirty;
  }

  select(selection: Selection): void {
    this.selection = selection;
    this.emit();
  }

  /** Replace the whole spec (used on import / new). */
  setSpec(spec: Spec, opts: { dirty?: boolean } = {}): void {
    this.spec = spec;
    this.dirty = opts.dirty ?? true;
    this.selection = { kind: "app" };
    this.emit();
  }

  /**
   * Apply a mutation on a deep clone of the spec, then commit and notify.
   * Cloning keeps updates immutable so Lit re-renders reliably and undo
   * support can be added later.
   */
  update(mutator: (draft: Spec) => void): void {
    const draft: Spec = structuredClone(this.spec);
    mutator(draft);
    this.spec = draft;
    this.dirty = true;
    this.emit();
  }

  subscribe(fn: Listener): () => void {
    this.listeners.add(fn);
    return () => this.listeners.delete(fn);
  }

  private emit(): void {
    for (const fn of this.listeners) fn();
  }
}

export const store = new StudioStore();

/**
 * Lit reactive controller that re-renders the host whenever the store changes.
 */
export class StoreController implements ReactiveController {
  private unsubscribe?: () => void;

  constructor(private host: ReactiveControllerHost) {
    host.addController(this);
  }

  hostConnected(): void {
    this.unsubscribe = store.subscribe(() => this.host.requestUpdate());
  }

  hostDisconnected(): void {
    this.unsubscribe?.();
    this.unsubscribe = undefined;
  }
}
