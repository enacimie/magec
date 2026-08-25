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

let cacheKey = "";
let cacheResult: ValidationResult = { valid: true, errors: [] };

export function validateSpec(spec: Spec): ValidationResult {
  // Memoized: ajv walk + error mapping ran on every keystroke via render();
  // identical specs now return the cached result.
  const key = JSON.stringify(spec);
  if (key === cacheKey) return cacheResult;
  const ok = validateFn(spec);
  cacheResult = ok
    ? { valid: true, errors: [] }
    : { valid: false, errors: (validateFn.errors ?? []).map(toValidationError) };
  cacheKey = key;
  return cacheResult;
}

function toValidationError(e: ErrorObject): ValidationError {
  const path = e.instancePath ? e.instancePath.replace(/^\//, "").replace(/\//g, ".") : "(root)";
  return { path, message: e.message ?? "invalid" };
}
