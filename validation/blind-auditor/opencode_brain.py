"""
Cerebro del agente que usa opencode como LLM (llamada directa al CLI).

Estrategia: en vez de llamar a una API remota (OpenAI-compatible), se invoca
`opencode run` en modo no interactivo. Cada `think()` reconstruye el contexto
completo (system prompt + historial de anuncios de TalkBack) y pide al modelo
que responda ÚNICAMENTE con el objeto JSON de decisión (sin usar herramientas).

Mantiene la misma interfaz que BlindAgentBrain (reset / think /
reset_with_custom_system_prompt) para que AuditSession pueda usar cualquiera
de los dos cerebros de forma intercambiable.
"""
import json
import logging
import subprocess
import time

from pydantic import ValidationError

from config import AGENT_SYSTEM_PROMPT, OpencodeConfig
from models import AgentResponse

logger = logging.getLogger(__name__)


class OpencodeError(Exception):
    pass


class OpencodeBrain:
    def __init__(self, config: OpencodeConfig | None = None) -> None:
        self.config = config or OpencodeConfig()
        self.conversation_history: list[dict[str, str]] = [
            {"role": "system", "content": AGENT_SYSTEM_PROMPT}
        ]

    # ── API pública (idéntica a BlindAgentBrain) ─────────────────────────────
    def reset(self, goal: str) -> None:
        self.conversation_history = [
            {"role": "system", "content": AGENT_SYSTEM_PROMPT},
            {
                "role": "user",
                "content": (
                    f"Your audit goal: {goal}\n\n"
                    "Begin by issuing SWIPE_RIGHT a few times to explore the current "
                    "screen and build a mental map of the app."
                ),
            },
        ]

    def reset_with_custom_system_prompt(self, system_prompt: str, context: str = "") -> None:
        self.conversation_history = [{"role": "system", "content": system_prompt}]
        if context:
            self.conversation_history.append({"role": "user", "content": context})

    def think(self, tts_feedback: str) -> AgentResponse:
        self.conversation_history.append(
            {"role": "user", "content": f"TalkBack says: {tts_feedback}"}
        )

        raw_response = ""
        for attempt in range(1, self.config.max_retries + 1):
            try:
                raw_response = self._call_opencode()
                parsed = self._parse_response(raw_response)
                self.conversation_history.append(
                    {"role": "assistant", "content": json.dumps(parsed.model_dump())}
                )
                logger.info(
                    "opencode decision: %s | thought: %.80s...",
                    parsed.action.value,
                    parsed.thought_process,
                )
                return parsed
            except (ValidationError, ValueError, KeyError, json.JSONDecodeError) as exc:
                logger.warning(
                    "opencode parse error (attempt %d/%d): %s",
                    attempt, self.config.max_retries, exc,
                )
                # Reintento: pedir de nuevo solo el JSON válido.
                self.conversation_history.append(
                    {
                        "role": "user",
                        "content": (
                            "Your previous response was invalid. Respond ONLY with a "
                            "single valid JSON object matching the required schema. "
                            "No markdown, no tools, no explanation."
                        ),
                    }
                )
                if attempt == self.config.max_retries:
                    raise OpencodeError(
                        f"Failed to get a valid response after {self.config.max_retries} attempts"
                    ) from exc

        raise OpencodeError("Unreachable: retry loop exited unexpectedly")

    def get_conversation_history(self) -> list[dict[str, str]]:
        return list(self.conversation_history)

    @property
    def system_prompt(self) -> str:
        if self.conversation_history and self.conversation_history[0]["role"] == "system":
            return self.conversation_history[0]["content"]
        return ""

    @property
    def message_count(self) -> int:
        return len(self.conversation_history)

    # ── Llamada a opencode ───────────────────────────────────────────────────
    def _build_prompt(self) -> str:
        parts = [self.system_prompt, ""]
        for msg in self.conversation_history[1:]:
            label = "USER" if msg["role"] == "user" else "ASSISTANT"
            parts.append(f"[{label}] {msg['content']}")
        parts.append(
            "\nYou are acting as a pure decision function. Do NOT use any tools "
            "(no bash, no file edits, no web). Respond ONLY with a single JSON object "
            "matching the schema. No markdown fences, no commentary."
        )
        return "\n".join(parts)

    def _call_opencode(self) -> str:
        last_err: Exception | None = None
        for attempt in range(4):
            try:
                return self._call_opencode_once()
            except OpencodeError as exc:
                msg = str(exc).lower()
                transient = any(k in msg for k in ("rate-limited", "unavailable", "empty response"))
                if not transient or attempt == 3:
                    raise
                wait = [10, 30, 60][attempt]
                logging.warning("opencode upstream saturado; reintento %d/3 en %ds", attempt + 1, wait)
                time.sleep(wait)
        raise last_err  # pragma: no cover

    def _call_opencode_once(self) -> str:
        cmd = ["opencode", "run", "--format", "default"]
        if self.config.model:
            cmd += ["-m", self.config.model]
        if self.config.agent:
            cmd += ["--agent", self.config.agent]
        cmd.append(self._build_prompt())

        try:
            result = subprocess.run(
                cmd,
                capture_output=True,
                text=True,
                timeout=self.config.timeout,
                cwd=self.config.cwd or None,
            )
        except subprocess.TimeoutExpired as exc:
            raise OpencodeError(f"opencode timed out after {self.config.timeout}s") from exc
        except FileNotFoundError as exc:
            raise OpencodeError(
                "opencode CLI not found in PATH. Install it or set it up first."
            ) from exc

        output = result.stdout or ""
        if not output.strip():
            stderr_tail = (result.stderr or "")[-500:]
            raise OpencodeError(
                f"Empty response from opencode (exit {result.returncode}). stderr: {stderr_tail}"
            )
        return output

    # ── Parseo robusto del JSON de decisión ──────────────────────────────────
    def _parse_response(self, raw: str) -> AgentResponse:
        data = self._extract_json(raw)
        data = self._normalize(data)
        return AgentResponse(**data)

    def _extract_json(self, text: str) -> dict:
        """Extrae el primer objeto JSON válido (preferiblemente con 'action')."""
        text = text.strip()
        candidates: list[str] = []
        for i, ch in enumerate(text):
            if ch != "{":
                continue
            depth = 0
            for j in range(i, len(text)):
                if text[j] == "{":
                    depth += 1
                elif text[j] == "}":
                    depth -= 1
                    if depth == 0:
                        candidates.append(text[i : j + 1])
                        break

        # Priorizar candidatos que parezcan una decisión del agente.
        for cand in candidates:
            try:
                data = json.loads(cand)
            except json.JSONDecodeError:
                continue
            if isinstance(data, dict) and "action" in data:
                return data
        for cand in candidates:
            try:
                data = json.loads(cand)
            except json.JSONDecodeError:
                continue
            if isinstance(data, dict):
                return data
        raise ValueError("No JSON object found in opencode output")

    def _normalize(self, data: dict) -> dict:
        if "action_params" not in data or data["action_params"] is None:
            data["action_params"] = {}
        elif isinstance(data["action_params"], str):
            data["action_params"] = {"text": data["action_params"]}
        elif isinstance(data["action_params"], list):
            data["action_params"] = {}

        data.setdefault("thought_process", "")
        data.setdefault("action", "WAIT")
        data.setdefault("wcag_bugs_found", [])
        data.setdefault("task_completed", False)
        data.setdefault("success", False)
        return data
