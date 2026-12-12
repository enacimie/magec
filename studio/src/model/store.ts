import type { ReactiveController, ReactiveControllerHost } from "lit";
import { emptySpec } from "./defaults";
import type { Selection, Spec } from "./types";

type Listener = () => void;

const DRAFT_KEY = "magec-studio-draft";
const MAX_HISTORY = 50;

interface DraftStorage {
  getItem(k: string): string | null;
  setItem(k: string, v: string): void;
  removeItem(k: string): void;
}

let storage: DraftStorage | undefined = (
  globalThis as { localStorage?: DraftStorage }
).localStorage;

/** Test seam: override/null the backing store. */
export function configureDraftStorage(s: DraftStorage | null): void {
  storage = s ?? undefined;
}

export function loadDraft(): Spec | null {
  try {
    const raw = storage?.getItem(DRAFT_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as Spec;
    return parsed?.schema === "1.0" && parsed.entities ? parsed : null;
  } catch {
    return null;
  }
}

class StudioStore {
  private spec: Spec = emptySpec();
  private selection: Selection = { kind: "app" };
  private listeners = new Set<Listener>();
  private dirty = false;
  private history: Spec[] = [];
  private saveTimer: ReturnType<typeof setTimeout> | null = null;

  getSpec(): Spec {
    return this.spec;
  }

  getSelection(): Selection {
    return this.selection;
  }

  isDirty(): boolean {
    return this.dirty;
  }

  /** Mark the current spec as saved (e.g. after downloading app.yaml). */
  markClean(): void {
    this.dirty = false;
  }

  select(selection: Selection): void {
    this.selection = selection;
    this.emit();
  }

  /** Replace the whole spec (used on import / new). */
  setSpec(spec: Spec, opts: { dirty?: boolean } = {}): void {
    this.pushHistory();
    this.spec = spec;
    this.dirty = opts.dirty ?? true;
    this.selection = { kind: "app" };
    this.emit();
    // Imported/restored specs must survive a tab close too, not just edits.
    this.schedulePersist();
  }

  /**
   * Apply a mutation on a deep clone of the spec, then commit and notify.
   * Cloning keeps updates immutable so Lit re-renders reliably and undo
   * support can be added later.
   */
  canUndo(): boolean {
    return this.history.length > 0;
  }

  /** Restore the most recent previous state; false when history is empty. */
  undo(): boolean {
    const prev = this.history.pop();
    if (!prev) return false;
    this.spec = prev;
    this.dirty = true;
    this.selection = { kind: "app" };
    this.emit();
    this.schedulePersist();
    return true;
  }

  private pushHistory(): void {
    this.history.push(structuredClone(this.spec));
    if (this.history.length > MAX_HISTORY) this.history.shift();
  }

  private schedulePersist(): void {
    if (!storage) return;
    if (this.saveTimer) clearTimeout(this.saveTimer);
    this.saveTimer = setTimeout(() => {
      try {
        storage!.setItem(DRAFT_KEY, JSON.stringify(this.spec));
      } catch {
        // Quota/private-mode failures must never break editing.
      }
    }, 300);
  }

  update(mutator: (draft: Spec) => void): void {
    this.pushHistory();
    const draft: Spec = structuredClone(this.spec);
    mutator(draft);
    this.spec = draft;
    this.dirty = true;
    this.emit();
    this.schedulePersist();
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
