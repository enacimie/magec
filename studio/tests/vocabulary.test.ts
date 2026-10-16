import { describe, expect, it } from "vitest";
import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { dirname, resolve } from "node:path";
import {
  ACTION_TYPES,
  FIELD_TYPES,
  NAV_TYPES,
  PERMISSIONS,
  SCREEN_TYPES,
  SETTING_TYPES,
} from "../src/model/vocabulary";

/**
 * The Studio's dropdown vocabularies must match the published JSON schema
 * (which ajv validates against in `validate.ts`). An option the schema rejects
 * makes the Studio emit a spec the compiler refuses; a missing option hides a
 * real capability. Order is irrelevant, membership is not.
 */
const here = dirname(fileURLToPath(import.meta.url));
const schema = JSON.parse(
  readFileSync(resolve(here, "../src/schema/appspec-v1.json"), "utf8"),
);

const sameSet = (a: readonly string[], b: readonly string[]) =>
  expect([...a].sort()).toEqual([...b].sort());

describe("studio vocabularies match the schema", () => {
  it("use tokens", () => {
    sameSet(PERMISSIONS, schema.properties.use.items.enum);
  });

  it("action types", () => {
    sameSet(ACTION_TYPES, schema.$defs.action.properties.type.enum);
  });

  it("screen types", () => {
    sameSet(SCREEN_TYPES, schema.$defs.screen.properties.type.enum);
  });

  it("navigation types", () => {
    sameSet(NAV_TYPES, schema.properties.navigation.properties.type.enum);
  });

  it("field types", () => {
    sameSet(FIELD_TYPES, schema.$defs.field.properties.type.enum);
  });

  it("setting types", () => {
    sameSet(SETTING_TYPES, schema.$defs.setting.properties.type.enum);
  });
});
