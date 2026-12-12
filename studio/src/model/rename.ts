import type { FieldRef, Spec } from "./types";

/**
 * Reference-preserving renames. Renaming a key alone leaves dangling
 * references in SEL expressions, list/detail/filter/sort/search config,
 * widget bindings and cross-screen navigation actions. These helpers
 * update every reference or leave it untouched when ambiguous (the
 * schema validator then flags it loudly).
 */

function escapeRe(s: string): string {
  return s.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Replace whole-word tokens; plural occurrences keep their plural. */
function replaceToken(text: string, from: string, to: string): string {
  let out = text.replace(
    new RegExp(`\\b${escapeRe(from)}s\\b`, "g"),
    `${to}s`,
  );
  out = out.replace(new RegExp(`\\b${escapeRe(from)}\\b`, "g"), to);
  return out;
}

function allEntityFields(spec: Spec): Map<string, Set<string>> {
  const map = new Map<string, Set<string>>();
  for (const [name, ent] of Object.entries(spec.entities ?? {})) {
    map.set(name, new Set(Object.keys(ent.fields ?? {})));
  }
  return map;
}

/** Field name used in more than one entity -> rewriting expressions would be ambiguous. */
function fieldIsUnique(spec: Spec, field: string): boolean {
  return (
    Object.values(spec.entities ?? {}).filter((e) => field in (e.fields ?? {})).length === 1
  );
}

type ExprHost = { expression?: string };

function rewriteExpr(host: ExprHost | undefined, from: string, to: string): void {
  if (host?.expression && host.expression.includes(from)) {
    host.expression = replaceToken(host.expression, from, to);
  }
}

function forEachActionExpr(a: any, fn: (expr: string, owner: any) => string): void {
  if (!a || typeof a !== "object") return;
  if (typeof a.visibleIf === "string") a.visibleIf = fn(a.visibleIf, a);
  if (typeof a.enabledIf === "string") a.enabledIf = fn(a.enabledIf, a);
}

function walkActions(screen: any, fn: (a: any) => void): void {
  const visit = (list: any) => {
    // The DSL accepts a single action or an array in every branch.
    const actions = Array.isArray(list) ? list : list ? [list] : [];
    for (const a of actions) {
      if (!a || typeof a !== "object") continue;
      fn(a);
      visit(a.then);
      visit(a.else);
      visit(a.onSuccess);
      visit(a.onError);
    }
  };
  visit(screen.actions);
  visit(screen.onSave);
  visit(screen.onDelete);
}

// ------------------------------------------------------------------ field

export function renameFieldInSpec(
  spec: Spec,
  entityName: string,
  oldName: string,
  newName: string,
): boolean {
  const entity = spec.entities?.[entityName];
  if (!entity || !entity.fields || !(oldName in entity.fields)) return false;
  if (newName in entity.fields || !newName) return false;

  // Must be computed BEFORE the key moves, or the source entity no longer
  // holds oldName and uniqueness flips.
  const unique = fieldIsUnique(spec, oldName);

  const value = entity.fields[oldName];
  delete entity.fields[oldName];
  entity.fields[newName] = value;

  // Own computed fields.
  for (const f of Object.values(entity.fields)) {
    if (f.computed && f.computed.includes(oldName) && fieldIsUnique(spec, oldName)) {
      f.computed = replaceToken(f.computed, oldName, newName);
    }
  }

  for (const [, screen] of Object.entries(spec.screens ?? {})) {
    const s: any = screen;
    const boundToEntity = s.entity === entityName;

    if (boundToEntity) {
      // detail.label holds a field name used as the item title.
      if ((s as any).label === oldName) (s as any).label = newName;
      for (const k of ["title", "subtitle", "trailing", "image"] as const) {
        if ((s.items as any)?.[k] === oldName) s.items[k] = newName;
      }
      if (Array.isArray(s.fields)) {
        s.fields = s.fields.map((f: FieldRef) => (typeof f === "string" && f === oldName ? newName : f));
      }
      for (const flt of s.filter ?? []) if (flt.field === oldName) flt.field = newName;
      if (Array.isArray(s.search)) {
        s.search = s.search.map((f: string) => (f === oldName ? newName : f));
      }
      if (typeof s.sort === "string" && s.sort.startsWith(`${oldName} `)) {
        s.sort = replaceToken(s.sort, oldName, newName);
      }
      if (s.summary && typeof s.summary === "object") {
        for (const sum of Object.values<any>(s.summary)) rewriteExpr(sum, oldName, newName);
      }
    }

    walkActions(s, (a) =>
      forEachActionExpr(a, (expr) => {
        // visibleIf/enabledIf are evaluated against the bound entity.
        return boundToEntity ? replaceToken(expr, oldName, newName) : expr;
      }),
    );

    for (const w of s.widgets ?? []) {
      if (w.entity !== entityName) continue;
      if (w.groupBy === oldName) w.groupBy = newName;
      if (w.value === oldName) w.value = newName;
    }
  }

  // Rules: rewrite only when the field is unambiguous app-wide.
  if (unique && spec.rules) {
    for (const [k, expr] of Object.entries(spec.rules)) {
      if (expr.includes(oldName)) spec.rules[k] = replaceToken(expr, oldName, newName);
    }
  }
  return true;
}

// ----------------------------------------------------------------- entity

export function renameEntityInSpec(spec: Spec, oldName: string, newName: string): boolean {
  const entities = spec.entities ?? {};
  if (!entities[oldName] || newName in entities || !newName) return false;

  const value = entities[oldName];
  delete entities[oldName];
  entities[newName] = value;

  for (const ent of Object.values(entities)) {
    for (const f of Object.values(ent.fields)) {
      if (f.relationTo === oldName) f.relationTo = newName;
    }
  }

  for (const [, screen] of Object.entries(spec.screens ?? {})) {
    const s: any = screen;
    if (s.entity === oldName) s.entity = newName;
    for (const w of s.widgets ?? []) if (w.entity === oldName) w.entity = newName;
  }

  // Collection aliases inside rules and dashboard expressions.
  if (spec.rules) {
    for (const [k, expr] of Object.entries(spec.rules)) {
      spec.rules[k] = replaceToken(expr, oldName.toLowerCase(), newName.toLowerCase());
    }
  }
  for (const [, screen] of Object.entries(spec.screens ?? {})) {
    for (const w of (screen as any).widgets ?? []) {
      if (typeof w.expression === "string" && w.expression.includes(oldName.toLowerCase())) {
        w.expression = replaceToken(w.expression, oldName.toLowerCase(), newName.toLowerCase());
      }
    }
  }
  return true;
}

// ----------------------------------------------------------------- screen

export function renameScreenInSpec(spec: Spec, oldName: string, newName: string): boolean {
  const screens = spec.screens ?? {};
  if (!screens[oldName] || newName in screens || !newName) return false;

  const v = screens[oldName];
  delete screens[oldName];
  screens[newName] = v;

  const nav: any = spec.navigation;
  if (nav) {
    if (nav.start === oldName) nav.start = newName;
    for (const t of nav.tabs ?? []) if (t.route === oldName) t.route = newName;
    const routes = nav.routes ?? {};
    if (routes[oldName]) {
      routes[newName] = routes[oldName];
      delete routes[oldName];
    }
    for (const r of Object.values<any>(routes)) if (r.screen === oldName) r.screen = newName;
  }

  // Cross-screen navigate actions (including nested onSuccess/onError).
  for (const [, screen] of Object.entries(screens)) {
    walkActions(screen as any, (a) => {
      if (a.type === "navigate" && a.route === oldName) a.route = newName;
    });
  }
  return true;
}
