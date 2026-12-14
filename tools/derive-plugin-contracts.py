#!/usr/bin/env python3
"""Derive plugin action parameter/result contracts from the runtime sources.

The validator needs to know, for every action a `type: call` can target, which
parameter names the implementation reads and which result keys it can produce.
That table is not written by hand: it is extracted from the plugin sources so it
cannot drift, and `--check` fails when the committed file and the runtime disagree.
(`PluginContractValidationTest` additionally proves that every catalog action has
an entry, so no action can escape the check by being missing.)

Extraction handles the shapes the runtime actually uses:

  registry.registerAction("alarms.schedule") { input -> ... }   explicit block
  register(registry, "upper") { p -> ... }                      module-local helper
  registerAction("text.$action") { ... }                        loop registration
  input.params["k"] / params["k"] / ps["k"]                     direct map reads
  SoundParams.int(input.params, "intervalMs", ...)              reader helpers
  str("k") / optional("k") / required("k") / p.text()           wrapper readers
  private fun sourceOf(params) = params["source"] ?: ...        expression bodies

Outputs dsl/magec-dsl-model/src/main/resources/plugin-contracts.json.
"""
import json
import re
import sys
from pathlib import Path

REPO = Path(__file__).resolve().parents[1]
PLUGINS = REPO / "runtime" / "plugins"
RUNTIME_CORE = REPO / "runtime" / "magec-runtime-android" / "src" / "main" / "kotlin"

# Every shape a parameter name can be read through.
PARAM_RE = re.compile(
    # map reads: input.params["k"], local aliases ps/p/pm, and helper wrappers
    r'\w*[Pp]arams\["([^"]+)"\]'
    r'|\b(?:ps|pm|p)\["([^"]+)"\]'
    # reader helpers that take the map first: SoundParams.string(input.params, "note"),
    # stringParam(params, "time")
    r'|\b[A-Za-z0-9_]+\(\s*[\w.]*[Pp]arams\s*,\s*"([^"]+)"'
    # reader helpers, with or without a receiver: str("k"), p.string("k"), ...
    r'|\b(?:str|num|bool|int|long|double|float|string|optStr|optional|required|intParam|longParam|boolParam|get|getOrDefault)\(\s*"([^"]+)"'
)
RESULT_RE = re.compile(r'"([^"]+)"\s+to\b')
REGISTER_RE = re.compile(r'registerAction\(\s*"([A-Za-z0-9_-]+)\.([A-Za-z0-9_]+)"\s*\)')
WILDCARD_RE = re.compile(r'registerAction\(\s*"([A-Za-z0-9_-]+)\.\$[A-Za-z0-9_]+"\s*\)')
HELPER_RE = re.compile(r'register\(\s*registry,\s*"([A-Za-z0-9_]+)"\s*\)')
FUN_RE = re.compile(r'\bfun\s+([A-Za-z0-9_]+)\s*\(')


def params_in(text: str) -> set:
    """Every parameter name read in this snippet."""
    found = set()
    for tup in PARAM_RE.findall(text):
        for group in (tup if isinstance(tup, tuple) else (tup,)):
            if group:
                found.add(group)
    if re.search(r'\bp\.text\(\)', text):
        found.add("text")
    return found


def block_end(text: str, open_index: int) -> int:
    """Index just after the matching '}' of the block starting at open_index."""
    depth, i = 0, open_index
    in_str, esc = False, False
    while i < len(text):
        c = text[i]
        if in_str:
            if esc:
                esc = False
            elif c == '\\':
                esc = True
            elif c == '"':
                in_str = False
        else:
            if c == '"':
                in_str = True
            elif c == '{':
                depth += 1
            elif c == '}':
                depth -= 1
                if depth == 0:
                    return i + 1
        i += 1
    return len(text)


def fun_bodies(text: str) -> dict:
    """Name -> text of each function body (block or expression form)."""
    out = {}
    for m in FUN_RE.finditer(text):
        name = m.group(1)
        brace = text.find("{", m.end())
        eq = text.find("=", m.end())
        nl = text.find("\n", m.end())
        if 0 <= brace and (brace - m.end()) < 300 and (eq < 0 or brace < eq):
            out[name] = text[brace:block_end(text, brace)]
        elif 0 <= eq and eq < max(nl, 0) + 2:
            # expression body: read until the next top-level declaration
            end = len(text)
            for nxt in FUN_RE.finditer(text, m.end()):
                end = text.rfind("\n", 0, nxt.start())
                break
            out[name] = text[m.end():end if end > m.end() else m.end() + 400]
    return out


def add(dst: dict, plugin: str, action: str, params: set, results: set):
    entry = dst.setdefault(plugin, {}).setdefault(action, {"params": set(), "results": set()})
    entry["params"] |= params
    entry["results"] |= results


def sources():
    for mod in sorted(p for p in PLUGINS.iterdir() if p.is_dir()):
        root = mod / "src" / "main" / "kotlin"
        if root.exists():
            yield mod.name, sorted(root.rglob("*.kt"))
    yield "magec-runtime-android", sorted(RUNTIME_CORE.rglob("*.kt"))


def extract():
    contracts = {}
    wildcard = {}
    for _, files in sources():
        module_bodies = {}
        for f in files:
            module_bodies.update(fun_bodies(f.read_text()))
        for f in files:
            text = f.read_text()
            bodies = dict(module_bodies)

            def with_helpers(body: str) -> set:
                """Params of a block plus the params of helpers it calls."""
                found = params_in(body)
                for callee in set(re.findall(r'\b([A-Za-z][A-Za-z0-9_]*)\(', body)):
                    if callee in bodies and bodies[callee] is not body:
                        found |= params_in(bodies[callee])
                return found

            w = WILDCARD_RE.search(text)
            wildcard_module = w.group(1) if w else None

            for m in REGISTER_RE.finditer(text):
                plugin, action = m.group(1), m.group(2)
                brace = text.find("{", m.end() - 1)
                if brace < 0:
                    continue
                body = text[m.end():block_end(text, brace)]
                add(contracts, plugin, action,
                    with_helpers(body),
                    set(RESULT_RE.findall(body)) | set(re.findall(r'\.put\(\s*"([^"]+)"', body)))

            if wildcard_module:
                brace = text.find("{", w.end() - 1)
                body = text[w.end():block_end(text, brace)] if brace >= 0 else ""
                entry = wildcard.setdefault(wildcard_module, {"params": set(), "results": set()})
                entry["params"] |= with_helpers(body)
                entry["results"] |= set(RESULT_RE.findall(body))

                # helper-registered actions ("register(registry, \"upper\") { p -> ... }")
                for h in HELPER_RE.finditer(text):
                    hb = text.find("{", h.end() - 1)
                    if hb < 0:
                        continue
                    hbody = text[h.end():block_end(text, hb)]
                    add(contracts, wildcard_module, h.group(1),
                        with_helpers(hbody) | entry["params"],
                        set(RESULT_RE.findall(hbody)) | entry["results"])

    # Merge the wildcard vocabulary into actions that were only visible there.
    for plugin, w in wildcard.items():
        for act in contracts.get(plugin, {}):
            contracts[plugin][act]["params"] |= w["params"]
            contracts[plugin][act]["results"] |= w["results"]

    return {
        p: {a: {"params": sorted(k for k in v["params"] if k),
                "results": sorted(k for k in v["results"] if k)}
            for a, v in acts.items()}
        for p, acts in contracts.items()
    }


def main():
    out = extract()
    dest = REPO / "dsl" / "magec-dsl-model" / "src" / "main" / "resources" / "plugin-contracts.json"
    if "--check" in sys.argv:
        if not dest.exists():
            print("missing committed table; generate it first")
            return 1
        current = json.loads(dest.read_text())
        if current == out:
            print("plugin-contracts.json matches the runtime sources")
            return 0
        for plugin in sorted(set(out) | set(current)):
            for action in sorted(set(out.get(plugin, {})) | set(current.get(plugin, {}))):
                a, b = current.get(plugin, {}).get(action), out.get(plugin, {}).get(action)
                if a != b:
                    print(f"  DRIFT {plugin}.{action}\n    committed: {a}\n    runtime:   {b}")
        return 1

    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_text(json.dumps(out, indent=1, sort_keys=True) + "\n")
    print(f"{len(out)} plugins, {sum(len(v) for v in out.values())} actions -> "
          f"{dest.relative_to(REPO)}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
