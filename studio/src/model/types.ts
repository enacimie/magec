export type FieldType =
  | "text"
  | "longText"
  | "int"
  | "decimal"
  | "currency"
  | "boolean"
  | "date"
  | "datetime"
  | "time"
  | "email"
  | "phone"
  | "url"
  | "enum"
  | "image"
  | "file"
  | "relation"
  | "relationList"
  | "json"
  | "password"
  | "location";

export type ScreenType =
  | "list"
  | "detail"
  | "form"
  | "settings"
  | "dashboard"
  | "web"
  | "wizard"
  | "plugin";

export type ActionType =
  | "navigate"
  | "back"
  | "save"
  | "delete"
  | "call"
  | "set"
  | "openUrl"
  | "share"
  | "showSnackbar"
  | "showDialog"
  | "showChoose"
  | "requestPermission"
  | "if";

export type NavType = "bottomTabs" | "drawer" | "rail" | "stack";

export type SettingType =
  | "text"
  | "int"
  | "decimal"
  | "currency"
  | "boolean"
  | "date"
  | "time"
  | "email"
  | "phone"
  | "url"
  | "enum";

export interface Field {
  type: FieldType;
  required?: boolean;
  optional?: boolean;
  label?: string;
  default?: unknown;
  min?: number | string;
  max?: number | string;
  values?: string[];
  relationTo?: string;
  computed?: string;
  /** UI hint; `"slider"` renders a numeric field as a Slider (min/max). */
  widget?: string;
}

export interface Entity {
  label?: string;
  pluralLabel?: string;
  fields: Record<string, Field>;
}

export interface Action {
  type: ActionType;
  label?: string;
  icon?: string;
  route?: string;
  field?: string;
  value?: string;
  confirm?: string;
  message?: string;
  title?: string;
  url?: string;
  data?: string;
  validate?: boolean;
  visibleIf?: string;
  enabledIf?: string;
  /** `call`: plugin + action invoked. */
  plugin?: string;
  action?: string;
  params?: Record<string, string>;
  /** `requestPermission`: short name or literal manifest permission. */
  permission?: string;
  /** `showChoose`: exactly two ordered option labels (first = `then`). */
  options?: string[];
  /** `showChoose`: whether tapping outside dismisses without choosing. */
  cancelable?: boolean;
  /** `navigate` to a plugin screen: field receiving the returned value. */
  resultField?: string;
  /** `if`: left operand (`=SEL`, `${result.x}`, literal). */
  left?: string;
  /** `if`: operator (`eq`, `neq`, `gt`, `contains`, …). */
  op?: string;
  /** `if`: right operand (optional for `isBlank`/`isNull`). */
  right?: string;
  /** `if`/`showChoose`: actions when the condition holds / first option chosen. */
  then?: Action | Action[];
  /** `if`/`showChoose`: actions otherwise / second option chosen. */
  else?: Action | Action[];
  onSuccess?: Action | Action[];
  onError?: Action | Action[];
}

export interface ListFilter {
  field: string;
  type: "chips" | "dateRange" | "select" | "toggle";
}

export interface SummaryItem {
  label?: string;
  expression: string;
}

export interface ListItems {
  title: string;
  subtitle?: string;
  trailing?: string;
  image?: string;
}

export interface EmptyState {
  icon: string;
  title: string;
  message?: string;
}

export interface Widget {
  type: "chart" | "stat" | "list";
  kind?: "pie" | "bar" | "line";
  entity?: string;
  groupBy?: string;
  value?: string;
  label?: string;
  expression?: string;
  limit?: number;
  sort?: string;
}

export interface SettingsSection {
  title: string;
  fields: string[];
}

export interface ComponentRef {
  plugin?: string;
  component?: string;
  props?: Record<string, string>;
}

/** Un campo del formulario o un componente embebido (`- component: ...`). */
export type FieldRef = string | { component: ComponentRef };

export interface Screen {
  type: ScreenType;
  entity?: string;
  label?: string;
  sort?: string;
  search?: string[];
  filter?: ListFilter[];
  summary?: Record<string, SummaryItem>;
  items?: ListItems;
  empty?: EmptyState;
  fields?: FieldRef[];
  layout?: "vertical" | "horizontal" | "grid";
  actions?: Action[];
  onSave?: Action[];
  onDelete?: Action[];
  sections?: SettingsSection[];
  widgets?: Widget[];
  /** `type: plugin`: host plugin id and screen id, plus static params. */
  plugin?: string;
  screen?: string;
  params?: Record<string, string>;
  /** Streaming event subscriptions (edited in the YAML). */
  events?: unknown[];
}

export interface Tab {
  label: string;
  icon: string;
  route: string;
}

export interface Route {
  screen: string;
  params?: Record<string, string>;
  deepLinks?: string[];
}

export interface Navigation {
  start: string;
  type: NavType;
  tabs?: Tab[];
  routes?: Record<string, Route>;
}

export interface Theme {
  primary: string;
  secondary: string;
  surface?: string;
  darkMode?: "system" | "always" | "never";
  rounding?: "none" | "small" | "medium" | "large";
}

export interface AppInfo {
  name: string;
  id: string;
  version: string;
  versionCode: number;
  minSdk: number;
  targetSdk: number | "latest";
  description?: string;
  category?: string;
}

export interface Setting {
  type: SettingType;
  default?: unknown;
  label?: string;
  values?: string[];
  min?: number | string;
  max?: number | string;
}

export interface Spec {
  schema: string;
  app: AppInfo;
  theme?: Theme;
  use?: string[];
  data?: DataConfig;
  secrets?: string[];
  entities?: Record<string, Entity>;
  screens?: Record<string, Screen>;
  navigation?: Navigation;
  rules?: Record<string, string>;
  plugins?: PluginRef[];
  settings?: Record<string, Setting>;
  [key: string]: unknown;
}

/** `data:` — REST backend configuration. */
export interface DataConfig {
  backend?: "none" | "rest";
  baseUrl?: string;
  /** `bearer` is rejected by the validator (no login flow yet). */
  auth?: "none" | "apiKey";
  apiKeyName?: string;
  apiKeyIn?: "header" | "query";
  /** Secret reference (`secret.NAME`). */
  apiKey?: string;
}

/** `plugins:` — a factory plugin declaration. */
export interface PluginRef {
  id: string;
  version: string;
  source?: "auto" | "maven" | "git" | "local" | "registry";
  config?: Record<string, string>;
}

export type Selection =
  | { kind: "app" }
  | { kind: "theme" }
  | { kind: "backend" }
  | { kind: "plugins" }
  | { kind: "entities" }
  | { kind: "entity"; name: string }
  | { kind: "screens" }
  | { kind: "screen"; name: string }
  | { kind: "navigation" }
  | { kind: "settings" }
  | { kind: "rules" };
