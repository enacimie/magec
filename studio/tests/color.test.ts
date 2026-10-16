import { describe, expect, it } from "vitest";
import { isValidHex, normalizeHex } from "../src/model/color";

describe("normalizeHex", () => {
  it("passes through a six-digit hex", () => {
    expect(normalizeHex("#1b5e20", "#000000")).toBe("#1B5E20");
  });

  it("expands three-digit shorthand and adds the hash", () => {
    expect(normalizeHex("#abc", "#000000")).toBe("#AABBCC");
    expect(normalizeHex("abc", "#000000")).toBe("#AABBCC");
  });

  it("falls back on anything that is not a color", () => {
    expect(normalizeHex("red;background-image:url(x)", "#1B5E20")).toBe("#1B5E20");
    expect(normalizeHex("#12345", "#1B5E20")).toBe("#1B5E20");
    expect(normalizeHex(undefined, "#1B5E20")).toBe("#1B5E20");
    expect(normalizeHex("  ", "#1B5E20")).toBe("#1B5E20");
  });

  it("isValidHex mirrors the schema pattern (six digits with hash)", () => {
    expect(isValidHex("#1B5E20")).toBe(true);
    expect(isValidHex("#abc")).toBe(false);
    expect(isValidHex("1B5E20")).toBe(false);
    expect(isValidHex("#1B5E2")).toBe(false);
    expect(isValidHex("green")).toBe(false);
  });
});
