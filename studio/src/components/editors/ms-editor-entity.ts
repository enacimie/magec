import { LitElement, html, css, nothing } from "lit";
import { customElement, property } from "lit/decorators.js";
import { baseStyles, controlStyles } from "../../styles";
import { store, StoreController } from "../../model/store";
import { newField } from "../../model/defaults";
import { renameEntityInSpec, renameFieldInSpec } from "../../model/rename";
import { FIELD_TYPES, NUMERIC_FIELD_TYPES } from "../../model/vocabulary";
import type { Entity, Field, FieldType } from "../../model/types";

const TEXTUAL: FieldType[] = ["text", "longText"];

@customElement("ms-editor-entity")
export class MsEditorEntity extends LitElement {
  static styles = [
    baseStyles,
    controlStyles,
    css`
      .card {
        border: 1px solid var(--border);
        border-radius: var(--radius);
        padding: 16px;
        margin-bottom: 16px;
        background: var(--panel);
      }
      .card-head {
        display: grid;
        grid-template-columns: 1fr 1fr auto;
        gap: 12px;
        align-items: end;
        margin-bottom: 12px;
      }
      .req {
        display: flex;
        align-items: center;
        gap: 10px;
        min-height: 44px;
        color: var(--text-dim);
      }
      .req input {
        width: 22px;
        height: 22px;
        accent-color: var(--accent);
      }
      .remove {
        color: var(--danger);
      }
    `,
  ];

  private storeCtrl = new StoreController(this);

  @property() name = "";
  @property({ attribute: false }) entity!: Entity;

  private get entityNames(): string[] {
    return Object.keys(store.getSpec().entities ?? {});
  }

  private mutate(fn: (e: Entity) => void): void {
    store.update((d) => {
      const e = d.entities?.[this.name];
      if (e) fn(e);
    });
  }

  private renameEntity = (newName: string): void => {
    const old = this.name;
    if (!newName || newName === old) return;
    let renamed = false;
    store.update((d) => {
      renamed = renameEntityInSpec(d, old, newName);
    });
    if (renamed) store.select({ kind: "entity", name: newName });
  };

  private addField = (): void => {
    const existing = new Set(Object.keys(this.entity.fields));
    let fname = "field";
    let i = 2;
    while (existing.has(fname)) fname = `field${i++}`;
    this.mutate((e) => {
      e.fields[fname] = newField("text");
    });
  };

  private removeField = (fname: string): void => {
    this.mutate((e) => {
      delete e.fields[fname];
    });
  };

  private renameField = (oldName: string, newName: string): void => {
    if (!newName || newName === oldName) return;
    store.update((d) => {
      renameFieldInSpec(d, this.name, oldName, newName);
    });
  };

  private patchField(fname: string, patch: (f: Field) => void): void {
    this.mutate((e) => {
      const f = e.fields[fname];
      if (f) patch(f);
    });
  }

  private removeKey(f: Field, key: keyof Field): void {
    delete f[key];
  }

  private renderFieldCard(fname: string, f: Field) {
    const isEnum = f.type === "enum";
    const isRelation = f.type === "relation" || f.type === "relationList";
    const showMinMax = NUMERIC_FIELD_TYPES.includes(f.type) || TEXTUAL.includes(f.type);

    return html`
      <div class="card">
        <div class="card-head">
          <label class="field" style="margin:0">
            <span class="field-label">Field name</span>
            <input
              .value=${fname}
              @change=${(e: Event) =>
                this.renameField(fname, (e.target as HTMLInputElement).value)}
            />
          </label>
          <label class="field" style="margin:0">
            <span class="field-label">Type</span>
            <select
              @change=${(e: Event) =>
                this.patchField(fname, (field) => {
                  field.type = (e.target as HTMLSelectElement).value as FieldType;
                  if (field.type === "enum" && !field.values)
                    field.values = ["Option A", "Option B"];
                })}
            >
              ${FIELD_TYPES.map(
                (t) => html`<option value=${t} ?selected=${f.type === t}>${t}</option>`,
              )}
            </select>
          </label>
          <button
            class="ghost remove"
            aria-label=${`Remove field ${fname}`}
            @click=${() => this.removeField(fname)}
          >
            Remove
          </button>
        </div>

        <label class="field">
          <span class="field-label">Label</span>
          <input
            .value=${f.label ?? ""}
            @input=${(e: Event) =>
              this.patchField(fname, (field) => {
                field.label = (e.target as HTMLInputElement).value;
              })}
          />
        </label>

        <label class="req">
          <input
            type="checkbox"
            .checked=${f.required === true}
            @change=${(e: Event) =>
              this.patchField(fname, (field) => {
                const checked = (e.target as HTMLInputElement).checked;
                if (checked) {
                  field.required = true;
                  this.removeKey(field, "optional");
                } else {
                  this.removeKey(field, "required");
                }
              })}
          />
          Required
        </label>

        ${isEnum
          ? html`
              <label class="field">
                <span class="field-label">Enum values (comma separated)</span>
                <input
                  .value=${(f.values ?? []).join(", ")}
                  @change=${(e: Event) =>
                    this.patchField(fname, (field) => {
                      field.values = (e.target as HTMLInputElement).value
                        .split(",")
                        .map((s) => s.trim())
                        .filter(Boolean);
                    })}
                />
              </label>
            `
          : nothing}
        ${isRelation
          ? html`
              <label class="field">
                <span class="field-label">Relation to entity</span>
                <select
                  @change=${(e: Event) =>
                    this.patchField(fname, (field) => {
                      field.relationTo = (e.target as HTMLSelectElement).value;
                    })}
                >
                  <option value="">— select —</option>
                  ${this.entityNames.map(
                    (n) => html`
                      <option value=${n} ?selected=${f.relationTo === n}>
                        ${n}
                      </option>
                    `,
                  )}
                </select>
              </label>
            `
          : nothing}

        <label class="field">
          <span class="field-label">Computed expression (SEL)</span>
          <input
            .value=${f.computed ?? ""}
            placeholder="e.g. estimatedHours - spentHours"
            @input=${(e: Event) =>
              this.patchField(fname, (field) => {
                const v = (e.target as HTMLInputElement).value;
                if (v) field.computed = v;
                else this.removeKey(field, "computed");
              })}
          />
          <span class="hint">If set, the field becomes a read-only getter.</span>
        </label>

        ${showMinMax
          ? html`
              <div class="row">
                <label class="field">
                  <span class="field-label">Min</span>
                  <input
                    .value=${f.min != null ? String(f.min) : ""}
                    @input=${(e: Event) =>
                      this.patchField(fname, (field) => {
                        const v = (e.target as HTMLInputElement).value;
                        if (v === "") this.removeKey(field, "min");
                        else
                          field.min = NUMERIC_FIELD_TYPES.includes(field.type)
                            ? Number(v)
                            : v;
                      })}
                  />
                </label>
                <label class="field">
                  <span class="field-label">Max</span>
                  <input
                    .value=${f.max != null ? String(f.max) : ""}
                    @input=${(e: Event) =>
                      this.patchField(fname, (field) => {
                        const v = (e.target as HTMLInputElement).value;
                        if (v === "") this.removeKey(field, "max");
                        else
                          field.max = NUMERIC_FIELD_TYPES.includes(field.type)
                            ? Number(v)
                            : v;
                      })}
                  />
                </label>
              </div>
            `
          : nothing}

        ${NUMERIC_FIELD_TYPES.includes(f.type)
          ? html`
              <label class="field">
                <span class="field-label">Widget</span>
                <select
                  @change=${(e: Event) =>
                    this.patchField(fname, (field) => {
                      const v = (e.target as HTMLSelectElement).value;
                      if (v) field.widget = v;
                      else this.removeKey(field, "widget");
                    })}
                >
                  <option value="" ?selected=${!f.widget}>— text input —</option>
                  <option value="slider" ?selected=${f.widget === "slider"}>
                    slider (uses min/max)
                  </option>
                </select>
              </label>
            `
          : nothing}

        <label class="field">
          <span class="field-label">Default value</span>
          <input
            .value=${f.default != null ? String(f.default) : ""}
            placeholder=${f.type === "date" || f.type === "datetime"
              ? "now"
              : ""}
            @input=${(e: Event) =>
              this.patchField(fname, (field) => {
                const v = (e.target as HTMLInputElement).value;
                if (v === "") this.removeKey(field, "default");
                else if (field.type === "boolean") field.default = v === "true";
                else if (NUMERIC_FIELD_TYPES.includes(field.type)) field.default = Number(v);
                else field.default = v;
              })}
          />
        </label>
      </div>
    `;
  }

  render() {
    const fields = Object.entries(this.entity.fields);

    return html`
      <h1>Entity: ${this.name}</h1>
      <p class="subtitle">
        Each entity becomes a Room table with auto id, createdAt, updatedAt.
      </p>

      <div class="row">
        <label class="field">
          <span class="field-label">Entity name (key)</span>
          <input
            .value=${this.name}
            @change=${(e: Event) =>
              this.renameEntity((e.target as HTMLInputElement).value)}
          />
        </label>
        <label class="field">
          <span class="field-label">Singular label</span>
          <input
            .value=${this.entity.label ?? ""}
            @input=${(e: Event) =>
              this.mutate((ent) => {
                ent.label = (e.target as HTMLInputElement).value;
              })}
          />
        </label>
      </div>

      <label class="field">
        <span class="field-label">Plural label</span>
        <input
          .value=${this.entity.pluralLabel ?? ""}
          @input=${(e: Event) =>
            this.mutate((ent) => {
              ent.pluralLabel = (e.target as HTMLInputElement).value;
            })}
        />
      </label>

      <h2 style="margin:24px 0 12px">Fields</h2>
      ${fields.map(([fname, f]) => this.renderFieldCard(fname, f))}

      <button class="primary" @click=${this.addField}>+ Add field</button>
    `;
  }
}
