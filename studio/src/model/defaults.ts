import type {
  Action,
  Entity,
  Field,
  FieldType,
  Navigation,
  Screen,
  ScreenType,
  Setting,
  Spec,
  Theme,
} from "./types";

export function emptySpec(): Spec {
  return {
    schema: "1.0",
    app: {
      name: "My App",
      id: "com.example.myapp",
      version: "1.0.0",
      versionCode: 1,
      minSdk: 26,
      targetSdk: "latest",
      description: "",
      category: "productivity",
    },
    theme: defaultTheme(),
    use: ["internet"],
    entities: {},
    screens: {},
    navigation: { start: "", type: "bottomTabs", tabs: [], routes: {} },
    rules: {},
    settings: {},
  };
}

export function defaultTheme(): Theme {
  return {
    primary: "#1B5E20",
    secondary: "#0D47A1",
    surface: "#FFFFFF",
    darkMode: "system",
    rounding: "medium",
  };
}

export function newEntity(name: string): Entity {
  return {
    label: name,
    pluralLabel: `${name}s`,
    fields: {
      name: { type: "text", required: true, label: "Name" },
    },
  };
}

export function newField(type: FieldType = "text"): Field {
  const base: Field = { type, label: "New field" };
  if (type === "enum") base.values = ["Option A", "Option B"];
  return base;
}

export function newScreen(type: ScreenType = "list"): Screen {
  const base: Screen = { type, label: "New screen" };
  if (type === "list") {
    base.items = { title: "name" };
    base.empty = { icon: "folder", title: "Nothing yet", message: "" };
    base.actions = [];
  } else if (type === "form") {
    base.fields = [];
    base.layout = "vertical";
    base.onSave = [
      { type: "save", validate: true },
      { type: "back" },
    ];
  } else if (type === "detail") {
    base.fields = [];
    base.actions = [];
  } else if (type === "dashboard") {
    base.widgets = [];
  } else if (type === "settings") {
    base.sections = [];
  } else if (type === "plugin") {
    base.plugin = "";
    base.screen = "";
  }
  return base;
}

export function newAction(type: Action["type"] = "navigate"): Action {
  const base: Action = { type };
  if (type === "navigate") {
    base.label = "Open";
    base.icon = "arrow_forward";
    base.route = "";
  } else if (type === "save") {
    base.validate = true;
  } else if (type === "delete") {
    base.label = "Delete";
    base.icon = "delete";
    base.confirm = "Delete this item?";
  } else if (type === "showSnackbar") {
    base.message = "Done";
  } else if (type === "showDialog") {
    base.title = "";
    base.message = "Notice";
  } else if (type === "showChoose") {
    base.label = "Choose";
    base.message = "Are you sure?";
    base.options = ["Yes", "No"];
    base.then = [];
    base.else = [];
  } else if (type === "call") {
    base.label = "Run";
    base.plugin = "";
    base.action = "";
    base.params = {};
  } else if (type === "requestPermission") {
    base.label = "Allow";
    base.permission = "";
  } else if (type === "if") {
    base.left = "";
    base.op = "eq";
    base.right = "";
    base.then = [];
    base.else = [];
  }
  return base;
}

export function newSetting(): Setting {
  return { type: "text", label: "New setting", default: "" };
}

export function defaultNavigation(): Navigation {
  return { start: "", type: "bottomTabs", tabs: [], routes: {} };
}
