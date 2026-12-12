import { describe, expect, it } from "vitest";
import { asActionList, setActionBranch } from "../src/model/actions";
import type { Action } from "../src/model/types";

const save: Action = { type: "save" };
const back: Action = { type: "back" };

describe("asActionList", () => {
  it("keeps arrays as-is", () => {
    expect(asActionList([save, back])).toEqual([save, back]);
  });

  it("wraps a single action (the DSL accepts both forms)", () => {
    expect(asActionList(save)).toEqual([save]);
  });

  it("returns an empty list for undefined", () => {
    expect(asActionList(undefined)).toEqual([]);
  });
});

describe("setActionBranch", () => {
  it("writes arrays when the branch has steps", () => {
    const a: Action = { type: "call", plugin: "tts", action: "speak" };
    setActionBranch(a, "onSuccess", [save]);
    expect(a.onSuccess).toEqual([save]);
  });

  it("removes the key when the branch is emptied", () => {
    const a: Action = { type: "call", onError: [back] };
    setActionBranch(a, "onError", []);
    expect("onError" in a).toBe(false);
  });
});
