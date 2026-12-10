import type { ActionType, FieldType, NavType, ScreenType, SettingType } from "./types";

/**
 * Editor vocabularies in one place, so they can be tested against the
 * published JSON schema (`tests/vocabulary.test.ts`). Each list must match the
 * schema enum exactly: an option the schema rejects makes the Studio produce a
 * spec the compiler refuses, and a missing option hides a real capability.
 */

/** `use:` permission tokens (mirrors the model's UseCatalog). */
export const PERMISSIONS = [
  "internet",
  "camera",
  "microphone",
  "notifications",
  "location",
  "locationBackground",
  "biometrics",
  "storage",
  "bluetooth",
  "alarms",
] as const;

export const ACTION_TYPES: ActionType[] = [
  "navigate",
  "back",
  "save",
  "delete",
  "set",
  "call",
  "openUrl",
  "share",
  "showSnackbar",
  "showDialog",
  "showChoose",
  "requestPermission",
  "if",
];

/** Operators accepted by `if.op` (mirrors ConditionEval.OPERATORS). */
export const IF_OPERATORS = [
  "eq",
  "neq",
  "gt",
  "gte",
  "lt",
  "lte",
  "contains",
  "startsWith",
  "endsWith",
  "matches",
  "isBlank",
  "isNotEmpty",
  "isNull",
  "isNotNull",
];

export const SCREEN_TYPES: ScreenType[] = [
  "list",
  "detail",
  "form",
  "dashboard",
  "settings",
  "web",
  "wizard",
  "plugin",
];

export const NAV_TYPES: NavType[] = ["bottomTabs", "drawer", "rail", "stack"];

export const FIELD_TYPES: FieldType[] = [
  "text",
  "longText",
  "int",
  "decimal",
  "currency",
  "boolean",
  "date",
  "datetime",
  "time",
  "email",
  "phone",
  "url",
  "enum",
  "image",
  "file",
  "relation",
  "relationList",
  "json",
  "password",
  "location",
];

export const SETTING_TYPES: SettingType[] = [
  "text",
  "int",
  "decimal",
  "currency",
  "boolean",
  "date",
  "time",
  "email",
  "phone",
  "url",
  "enum",
];

/** Numeric field types (min/max and the slider widget apply to these). */
export const NUMERIC_FIELD_TYPES: FieldType[] = ["int", "decimal", "currency"];
