import { describe, expect, it } from "vitest";
import { renameEntityInSpec, renameFieldInSpec, renameScreenInSpec } from "../src/model/rename";
import type { Spec } from "../src/model/types";

function baseSpec(): Spec {
  return {
    schema: "1.0",
    app: { name: "T", id: "com.t", version: "1.0", versionCode: 1 },
    entities: {
      Project: {
        label: "Project",
        fields: {
          name: { type: "text" },
          deadline: { type: "date", optional: true },
        },
      },
      Task: {
        label: "Task",
        fields: {
          title: { type: "text" },
          done: { type: "boolean" },
          project: { type: "relation", relationTo: "Project" },
          total: { type: "currency", computed: "sum(hours) * 20" },
          hours: { type: "int" },
        },
      },
    },
    screens: {
      TaskList: {
        type: "list",
        entity: "Task",
        sort: "title asc",
        search: ["title"],
        filter: [{ field: "done", type: "toggle" }],
        items: { title: "title", subtitle: "project" },
        summary: { doneCount: { label: "Done", expression: "count(tasks where done == true)" } },
        actions: [{ type: "navigate", route: "TaskDetail", icon: "add" }],
        widgets: [],
      } as any,
      TaskDetail: {
        type: "detail",
        entity: "Task",
        label: "title",
        fields: ["title", "done"],
        actions: [
          {
            type: "delete",
            visibleIf: "done == false",
            onSuccess: [{ type: "navigate", route: "TaskList" }],
          },
        ],
      } as any,
      Stats: {
        type: "dashboard",
        widgets: [
          { type: "chart", kind: "pie", entity: "Task", groupBy: "done", value: "hours" },
          { type: "stat", entity: "Project", expression: "count(projects)" },
        ],
      } as any,
    },
    navigation: {
      start: "TaskList",
      type: "bottomTabs",
      tabs: [{ label: "Tasks", icon: "list", route: "TaskList" }],
      routes: { TaskDetail: { screen: "TaskDetail", params: { id: "string" } } },
    },
    rules: {
      taskValid: "title != empty and project != empty",
      hasDeadline: "count(tasks where deadline != empty implies deadline >= today) > 0",
      projectActive: "count(projects where name != empty) > 0",
    },
  };
}

describe("renameFieldInSpec", () => {  it("renames the key and all unambiguous references", () => {
    const spec = baseSpec();
    expect(renameFieldInSpec(spec, "Task", "title", "heading")).toBe(true);

    expect(Object.keys(spec.entities!.Task.fields)).toContain("heading");
    expect(spec.entities!.Task.fields.heading).toBeDefined();
    expect(spec.entities!.Task.fields.title).toBeUndefined();

    const list = spec.screens!.TaskList as any;
    expect(list.sort).toBe("heading asc");
    expect(list.search).toEqual(["heading"]);
    expect(list.filter[0].field).toBe("done");
    expect(list.items.title).toBe("heading");
    expect(list.items.subtitle).toBe("project");

    const detail = spec.screens!.TaskDetail as any;
    expect(detail.fields).toEqual(["heading", "done"]);
    expect(detail.label).toBe("heading");
    expect(detail.actions[0].visibleIf).toBe("done == false");

    // unique field -> rules rewritten
    expect(spec.rules!.taskValid).toBe("heading != empty and project != empty");
  });

  it("does not rewrite ambiguous fields in rules", () => {
    const spec = baseSpec();
    (spec.entities!.Project.fields as any).title = { type: "text" };
    renameFieldInSpec(spec, "Task", "title", "heading");
    expect(spec.rules!.taskValid).toBe("title != empty and project != empty");
  });

  it("rewrites dashboard bindings for the bound entity only", () => {
    const spec = baseSpec();
    renameFieldInSpec(spec, "Task", "hours", "minutes");
    const widgets = (spec.screens!.Stats as any).widgets;
    expect(widgets[0].value).toBe("minutes");
    expect(widgets[0].groupBy).toBe("done");
    expect(widgets[1].expression).toBe("count(projects)");
  });

  it("rejects collisions and missing sources", () => {
    const spec = baseSpec();
    expect(renameFieldInSpec(spec, "Task", "nope", "x")).toBe(false);
    expect(renameFieldInSpec(spec, "Task", "done", "title")).toBe(false);
  });
});

describe("renameEntityInSpec", () => {
  it("renames keys, relations, screens, widgets and collection aliases", () => {
    const spec = baseSpec();
    expect(renameEntityInSpec(spec, "Project", "Initiative")).toBe(true);

    expect(spec.entities!.Initiative).toBeDefined();
    expect(spec.entities!.Task.fields.project.relationTo).toBe("Initiative");

    expect((spec.screens!.Stats as any).widgets[1].entity).toBe("Initiative");
    expect((spec.screens!.Stats as any).widgets[1].expression).toBe("count(initiatives)");

    expect(spec.rules!.projectActive).toBe("count(initiatives where name != empty) > 0");
    expect(spec.rules!.hasDeadline).toContain("tasks"); // other entity untouched
  });

  it("rejects collisions", () => {
    const spec = baseSpec();
    expect(renameEntityInSpec(spec, "Project", "Task")).toBe(false);
  });
});

describe("renameScreenInSpec", () => {
  it("renames nav references and cross-screen actions incl. nested", () => {
    const spec = baseSpec();
    expect(renameScreenInSpec(spec, "TaskList", "AllTasks")).toBe(true);

    expect(spec.screens!.AllTasks).toBeDefined();
    expect(spec.navigation!.start).toBe("AllTasks");
    expect(spec.navigation!.tabs![0].route).toBe("AllTasks");

    // navigate from TaskDetail's onSuccess chain
    const detail = spec.screens!.TaskDetail as any;
    expect(detail.actions[0].onSuccess[0].route).toBe("AllTasks");

    // forward action from the renamed screen itself
    const renamed = spec.screens!.AllTasks as any;
    expect(renamed.actions[0].route).toBe("TaskDetail");
  });

  it("updates routes inside onSave and single-action branches", () => {
    const spec = baseSpec();
    const list = spec.screens!.TaskList as any;
    list.onSave = [
      {
        type: "call",
        plugin: "x",
        action: "y",
        // The DSL accepts a single action here, not only an array.
        onSuccess: { type: "navigate", route: "TaskDetail" },
      },
    ];

    expect(renameScreenInSpec(spec, "TaskDetail", "TaskView")).toBe(true);
    expect(list.onSave[0].onSuccess.route).toBe("TaskView");
  });

  it("rejects collisions", () => {
    const spec = baseSpec();
    expect(renameScreenInSpec(spec, "TaskList", "TaskDetail")).toBe(false);
  });
});
