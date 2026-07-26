import json
import logging

from openai import OpenAI
from pydantic import ValidationError

from config import AGENT_SYSTEM_PROMPT, LLMConfig
from models import AgentResponse

logger = logging.getLogger(__name__)


class LLMError(Exception):
    pass


class BlindAgentBrain:
    def __init__(self, config: LLMConfig | None = None) -> None:
        self.config = config or LLMConfig()
        if not self.config.api_key:
            raise LLMError(
                "No API key found. Set OPENAI_API_KEY environment variable "
                "or pass api_key in LLMConfig."
            )
        self.client = OpenAI(
            api_key=self.config.api_key,
            base_url=self.config.base_url,
            timeout=self.config.timeout,
        )
        self.conversation_history: list[dict[str, str]] = [
            {"role": "system", "content": AGENT_SYSTEM_PROMPT}
        ]

    def reset(self, goal: str) -> None:
        self.conversation_history = [
            {"role": "system", "content": AGENT_SYSTEM_PROMPT},
            {
                "role": "user",
                "content": (
                    f"Your audit goal: {goal}\n\n"
                    "Begin by issuing SWIPE_RIGHT a few times to explore the current screen. "
                    "If you don't see the chat input field within the first 3-5 elements, "
                    "switch to SWIPE_DOWN repeatedly (5-15 times) until you reach the message input area."
                ),
            },
        ]

    def reset_with_custom_system_prompt(self, system_prompt: str, context: str = "") -> None:
        self.conversation_history = [
            {"role": "system", "content": system_prompt},
        ]
        if context:
            self.conversation_history.append(
                {"role": "user", "content": context}
            )

    def think(self, tts_feedback: str) -> AgentResponse:
        self.conversation_history.append(
            {"role": "user", "content": f"TalkBack says: {tts_feedback}"}
        )

        raw_response = ""
        for attempt in range(1, self.config.max_retries + 1):
            try:
                raw_response = self._call_llm()
                parsed = self._parse_response(raw_response)
                self.conversation_history.append(
                    {"role": "assistant", "content": raw_response}
                )
                logger.info(
                    "LLM decision: %s | thought: %.80s...",
                    parsed.action.value,
                    parsed.thought_process,
                )
                return parsed
            except (ValidationError, json.JSONDecodeError, KeyError) as exc:
                logger.warning(
                    "LLM parse error (attempt %d/%d): %s",
                    attempt,
                    self.config.max_retries,
                    exc,
                )
                if attempt < self.config.max_retries:
                    self.conversation_history.append(
                        {
                            "role": "assistant",
                            "content": raw_response,
                        }
                    )
                    self.conversation_history.append(
                        {
                            "role": "user",
                            "content": (
                                "Your previous response was invalid JSON. "
                                "Respond ONLY with valid JSON matching the required schema. "
                                "No markdown, no code fences."
                            ),
                        }
                    )
                else:
                    logger.error("LLM failed all retry attempts")
                    raise LLMError(f"Failed to get valid LLM response after {self.config.max_retries} attempts") from exc

        raise LLMError("Unreachable: retry loop exited unexpectedly")

    def _call_llm(self) -> str:
        try:
            response = self.client.chat.completions.create(
                model=self.config.model,
                messages=self.conversation_history,
                temperature=self.config.temperature,
                response_format={"type": "json_object"},
            )
            content = response.choices[0].message.content
            if not content:
                raise LLMError("Empty response from LLM")
            return content.strip()
        except Exception as exc:
            if isinstance(exc, LLMError):
                raise
            raise LLMError(f"API call failed: {exc}") from exc

    def _parse_response(self, raw: str) -> AgentResponse:
        cleaned = raw.strip()
        if cleaned.startswith("```"):
            lines = cleaned.split("\n")
            cleaned = "\n".join(lines[1:-1] if lines[-1].strip() == "```" else lines[1:])
            cleaned = cleaned.strip()

        data = json.loads(cleaned)

        # Validar que sea un dict, no una lista u otro tipo
        if isinstance(data, list):
            if len(data) > 0 and isinstance(data[0], dict):
                data = data[0]
            else:
                raise ValueError(f"Expected dict, got empty or non-dict list")
        elif not isinstance(data, dict):
            raise ValueError(f"Expected dict, got {type(data).__name__}")

        # Normalizar action_params
        if "action_params" not in data:
            data["action_params"] = {}
        elif data["action_params"] is None:
            data["action_params"] = {}
        elif isinstance(data["action_params"], str):
            data["action_params"] = {"text": data["action_params"]}
        elif isinstance(data["action_params"], list):
            data["action_params"] = {}

        # Normalizar campos requeridos a valores por defecto
        if "thought_process" not in data:
            data["thought_process"] = ""
        if "action" not in data:
            data["action"] = "WAIT"
        if "wcag_bugs_found" not in data:
            data["wcag_bugs_found"] = []
        if "task_completed" not in data:
            data["task_completed"] = False

        return AgentResponse(**data)

    def get_conversation_history(self) -> list[dict[str, str]]:
        """Returns a copy of the full conversation history for logging."""
        return list(self.conversation_history)
    
    @property
    def system_prompt(self) -> str:
        """Returns the current system prompt."""
        if self.conversation_history and self.conversation_history[0]["role"] == "system":
            return self.conversation_history[0]["content"]
        return ""

    @property
    def message_count(self) -> int:
        return len(self.conversation_history)
