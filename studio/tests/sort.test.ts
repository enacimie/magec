import { describe, expect, it } from "vitest";
import { moveItem } from "../src/model/sort";

describe("moveItem", () => {
  it("moves an item down", () => {
    expect(moveItem(["a", "b", "c"], 0, 2)).toEqual(["b", "c", "a"]);
  });

  it("moves an item up", () => {
    expect(moveItem(["a", "b", "c"], 2, 0)).toEqual(["c", "a", "b"]);
  });

  it("moves between adjacent positions", () => {
    expect(moveItem([1, 2, 3, 4], 1, 2)).toEqual([1, 3, 2, 4]);
  });

  it("does not mutate the input", () => {
    const input = ["a", "b", "c"];
    const out = moveItem(input, 0, 1);
    expect(input).toEqual(["a", "b", "c"]);
    expect(out).not.toBe(input);
  });

  it("is a no-op for identical or out-of-range indices", () => {
    expect(moveItem(["a", "b"], 1, 1)).toEqual(["a", "b"]);
    expect(moveItem(["a", "b"], -1, 1)).toEqual(["a", "b"]);
    expect(moveItem(["a", "b"], 0, 5)).toEqual(["a", "b"]);
  });
});
