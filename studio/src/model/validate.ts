import Ajv2020 from "ajv/dist/2020";
import addFormats from "ajv-formats";
import type { ErrorObject } from "ajv";
import schema from "../schema/appspec-v1.json";
import type { Spec } from "./types";

const ajv = new Ajv2020({ allErrors: true, strict: false });
addFormats(ajv);
const validateFn = ajv.compile(schema);

export interface ValidationResult {
  valid: boolean;
  errors: ValidationError[];
}

export interface ValidationError {
  path: string;
  message: string;
}

export function validateSpec(spec: Spec): ValidationResult {
  const ok = validateFn(spec);
  if (ok) return { valid: true, errors: [] };
  const errors = (validateFn.errors ?? []).map(toValidationError);
  return { valid: false, errors };
}

function toValidationError(e: ErrorObject): ValidationError {
  const path = e.instancePath ? e.instancePath.replace(/^\//, "").replace(/\//g, ".") : "(root)";
  return { path, message: e.message ?? "invalid" };
}
