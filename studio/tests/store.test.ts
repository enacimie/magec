import { afterEach, beforeEach, describe, expect, it } from "vitest";
import { configureDraftStorage, loadDraft, store } from "../src/model/store";
import { emptySpec } from "../src/model/defaults";

class MemStorage {
  private m = new Map<string, string>();
  getItem(k: string) { return this.m.get(k) ?? null; }
  setItem(k: string, v: string) { this.m.set(k, v); }
  removeItem(k: string) { this.m.delete(k); }
}

describe("store undo + autosave", () => {
  let mem: MemStorage;
  beforeEach(() => { mem = new MemStorage(); configureDraftStorage(mem); store.setSpec(emptySpec(), { dirty: false }); });
  afterEach(() => configureDraftStorage(null));

  it("undo restores previous states and reports exhaustion", () => {
    // setSpec itself is undoable (import/new), so baseline holds one entry.
    store.update((d) => { d.app.name = "A"; });
    store.update((d) => { d.app.name = "B"; });
    expect(store.undo()).toBe(true);
    expect(store.getSpec().app.name).toBe("A");
    // drain remaining history (baseline from setSpec)
    while (store.canUndo()) store.undo();
    expect(store.getSpec().app.name).toBe(emptySpec().app.name);
    expect(store.undo()).toBe(false);
  });

  it("autosaves debounced drafts loadable via loadDraft", async () => {
    store.update((d) => { d.app.name = "Persisted"; });
    await new Promise((r) => setTimeout(r, 400));
    const draft = loadDraft();
    expect(draft?.app.name).toBe("Persisted");
  });

  it("setSpec persists imported specs without any further edit", async () => {
    const imported = emptySpec();
    imported.app.name = "ImportedViaSetSpec";
    store.setSpec(imported);
    await new Promise((r) => setTimeout(r, 400));
    expect(loadDraft()?.app.name).toBe("ImportedViaSetSpec");
  });

  it("loadDraft rejects corrupt or foreign payloads", () => {
    mem.setItem("magec-studio-draft", "{not json");
    expect(loadDraft()).toBeNull();
    mem.setItem("magec-studio-draft", JSON.stringify({ schema: "9.9" }));
    expect(loadDraft()).toBeNull();
  });

  it("markClean clears the dirty flag after downloading the YAML", () => {
    store.update((d) => { d.app.name = "Saved"; });
    expect(store.isDirty()).toBe(true);
    store.markClean();
    expect(store.isDirty()).toBe(false);
  });
});
