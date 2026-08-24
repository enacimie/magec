"""
Sesión de auditoría de accesibilidad de una app NATIVA usando TalkBack real.

El agente recibe como input principal el texto que TalkBack anuncia (experiencia
real de usuario ciego). El árbol de accesibilidad NO se usa como input (sería un
atajo); solo se usa internamente para obtener coordenadas del elemento enfocado.

Adaptado para apps nativas CRUD (Magec):
  - Cerebro intercambiable: opencode (por defecto) o API OpenAI-compatible.
  - Sin detección de "respuesta de chatbot": el completion lo decide el agente
    según el objetivo CRUD, y el feedback de cada acción (snackbar, navegación,
    anuncio de estado) se captura en el siguiente paso vía _wait_for_feedback.
"""
import asyncio
import re
import logging
import time
from pathlib import Path

from audit_logger import AuditLogger
from config import AuditConfig, LLM_BACKEND, LLMConfig, OpencodeConfig
from models import ActionType, AuditMetric

logger = logging.getLogger(__name__)


def _make_brain(llm_config=None, opencode_config=None):
    """Instancia el cerebro según el backend configurado."""
    if LLM_BACKEND == "api":
        from blind_agent_brain import BlindAgentBrain
        return BlindAgentBrain(llm_config)
    from opencode_brain import OpencodeBrain
    return OpencodeBrain(opencode_config)


class AuditSession:
    def __init__(
        self,
        goal: str,
        app_label: str = "ad-hoc",
        llm_config: LLMConfig | None = None,
        opencode_config: OpencodeConfig | None = None,
        audit_config: AuditConfig | None = None,
        output_dir: Path | None = None,
        device_serial: str | None = None,
    ) -> None:
        from blind_auditor_client import BlindAuditorClient

        self.goal = goal
        self.app_label = app_label
        self.audit_config = audit_config or AuditConfig()
        self.output_dir = output_dir

        self.client = BlindAuditorClient(device_serial=device_serial)
        self.brain = _make_brain(llm_config, opencode_config)

        self.metrics = AuditMetric()
        self._start_time: float = 0.0
        self.audit_logger: AuditLogger | None = None
        self._recent_tts_feedbacks: list[str] = []

        if self.output_dir:
            self.audit_logger = AuditLogger(output_dir, app_label)

    async def run(self) -> AuditMetric:
        logger.info("=" * 60)
        logger.info("BLIND AUDITOR (Magec) - App: %s", self.app_label)
        logger.info("Goal: %s", self.goal)
        logger.info("LLM backend: %s", LLM_BACKEND)
        logger.info("Max steps: %d | Timeout: %.0fs",
                    self.audit_config.max_steps, self.audit_config.session_timeout)
        logger.info("=" * 60)

        if not self.client.connect():
            logger.error("No se pudo conectar al BlindAuditorService")
            self.metrics.abort_reason = "BlindAuditorService not reachable"
            return self.metrics

        if self.output_dir:
            self.audit_logger = AuditLogger(self.output_dir, self.app_label)

        self.brain.reset(self.goal)
        self._start_time = time.monotonic()

        try:
            await self._audit_loop()
        except KeyboardInterrupt:
            logger.info("Audit interrupted by user")
            self.metrics.abort_reason = "User interrupt (Ctrl+C)"
        except Exception as exc:
            logger.exception("Unexpected error during audit: %s", exc)
            self.metrics.abort_reason = f"Error: {exc}"
        finally:
            self.client.disconnect()
            self.metrics.elapsed_seconds = time.monotonic() - self._start_time
            if self.audit_logger:
                self.audit_logger.save_summary(
                    chat_name=self.app_label,
                    goal=self.goal,
                    total_steps=self.metrics.steps_taken,
                    total_time=self.metrics.elapsed_seconds,
                    completed=self.metrics.task_completed,
                    wcag_bugs=self.metrics.wcag_bugs,
                    abort_reason=self.metrics.abort_reason or "",
                )
            self._print_summary()

        return self.metrics

    async def _wait_for_feedback(
        self,
        silence_threshold: float = 2.0,
        max_wait: float = 8.0,
        poll_interval: float = 0.3,
    ) -> str:
        """Espera reactivamente a que TalkBack termine de hablar y devuelve la
        secuencia temporal de anuncios."""
        start_time = time.monotonic()
        last_event_time = start_time
        all_events: list[tuple[float, str]] = []

        while (time.monotonic() - start_time) < max_wait:
            events = self.client.get_events()
            if events:
                current_time = time.monotonic()
                for ev in events:
                    all_events.append((current_time - start_time, ev))
                last_event_time = current_time
            if (time.monotonic() - last_event_time) >= silence_threshold:
                break
            await asyncio.sleep(poll_interval)

        if not all_events:
            return "[silencio - TalkBack no anunció nada]"
        return self._format_temporal_sequence(all_events)

    def _format_temporal_sequence(self, events: list[tuple[float, str]]) -> str:
        announced: list[tuple[float, str]] = []
        for timestamp, ev in events:
            parts = ev.split('|')
            if len(parts) >= 4:
                event_type = parts[1]
                text = parts[3] if parts[3] else ""
                widget_class = parts[4] if len(parts) > 4 else ""
                widget_name = widget_class.rsplit('.', 1)[-1] if widget_class else "unknown"

                if text.startswith("[HINT] ") and len(text.strip()) <= 7:
                    desc = f'[unnamed {widget_name}, {event_type}]'
                elif text:
                    desc = f'"{text}" ({widget_name}, {event_type})'
                else:
                    desc = f'[unnamed {widget_name}, {event_type}]'

                # Echo suppression: raw accessibility events include
                # TYPE_WINDOW_CONTENT_CHANGED for every inner node even when
                # TalkBack announced a single merged utterance. Drop any event
                # whose spoken text is already covered by the previous one,
                # otherwise the LLM brain invents "label/value as separate
                # nodes" false positives on correctly-merged UI.
                last_text = ""
                if announced:
                    m_last = re.findall(r'"([^"]*)"', announced[-1][1])
                    last_text = m_last[-1] if m_last else ""
                cur_text = text.strip()
                if announced and last_text and (
                    cur_text in last_text or last_text in cur_text
                ):
                    continue
                if announced and abs(timestamp - announced[-1][0]) < 0.3:
                    announced[-1] = (announced[-1][0], f"{announced[-1][1]} | {desc}")
                else:
                    announced.append((timestamp, desc))

        if len(announced) == 1:
            return announced[0][1]
        return " → ".join([f"[{t:.1f}s] {d}" for t, d in announced])

    def _get_focused_coords(self) -> tuple[int, int] | None:
        """Coordenadas del elemento enfocado (la única forma válida de obtener
        coordenadas sin usar el árbol como atajo)."""
        try:
            result = self.client.get_focused()
            if result.startswith("ERR") or result == "OK no focused element":
                return None
            import re
            match = re.search(r'bounds=Rect\((\d+),\s*(\d+)\s*-\s*(\d+),\s*(\d+)\)', result)
            if match:
                l, t, r, b = map(int, match.groups())
                return ((l + r) // 2, (t + b) // 2)
        except Exception as e:
            logger.error("Error getting focused coords: %s", e)
        return None

    async def _audit_loop(self) -> None:
        action_history: list[str] = []
        feedback_history: list[str] = []
        wcag_accum: list[str] = []

        await asyncio.sleep(2.0)  # dar tiempo a que la app esté lista

        for step in range(1, self.audit_config.max_steps + 1):
            step_start = time.monotonic()
            elapsed = step_start - self._start_time
            if elapsed > self.audit_config.session_timeout:
                logger.warning("Session timeout reached (%.0fs)", elapsed)
                self.metrics.abort_reason = "Session timeout"
                break

            logger.info("--- Step %d/%d (elapsed: %.1fs) ---",
                        step, self.audit_config.max_steps, elapsed)

            tts_feedback = await self._wait_for_feedback(
                silence_threshold=1.2, max_wait=3.0, poll_interval=0.2
            )
            self._recent_tts_feedbacks = self._recent_tts_feedbacks[-5:] + [tts_feedback]
            logger.info("TTS: %s", tts_feedback[:400])

            context = (
                f"TALKBACK ANNOUNCED (what blind user hears):\n{tts_feedback}"
            )
            response = self.brain.think(context)

            logger.info("Thought: %s", response.thought_process)
            logger.info("Action: %s", response.action.value)
            logger.info("Target/text: %r / %r",
                        response.action_params.target, response.action_params.text)
            if response.wcag_bugs_found:
                logger.info("WCAG bugs: %s", response.wcag_bugs_found)

            if self.audit_logger:
                self.audit_logger.log_step(
                    step_number=step,
                    tts_feedback=tts_feedback,
                    accessibility_tree={},
                    llm_response=response.model_dump(),
                    action_executed=response.action.value,
                    action_params=response.action_params.model_dump(),
                    wcag_bugs=response.wcag_bugs_found,
                    step_start=step_start,
                    step_end=time.monotonic(),
                )

            action_history.append(response.action.value)
            feedback_history.append(tts_feedback)
            self.metrics.steps_taken = step
            self.metrics.actions_history = list(action_history)
            for bug in response.wcag_bugs_found:
                if bug not in wcag_accum:
                    wcag_accum.append(bug)
            self.metrics.wcag_bugs = list(wcag_accum)

            if response.task_completed:
                logger.info("Agent reports task COMPLETED")
                self.metrics.task_completed = True
                break

            if response.action == ActionType.FAILED:
                logger.warning("Agent issued FAILED - aborting")
                self.metrics.abort_reason = "Agent self-reported failure"
                break

            if self._circuit_breaker_tripped(feedback_history):
                logger.warning("Loop detectado: mismo elemento anunciado %dx seguidos",
                               self.audit_config.circuit_breaker_threshold)
                self.metrics.abort_reason = (
                    f"Navigation loop: same element focused "
                    f"{self.audit_config.circuit_breaker_threshold}x consecutively"
                )
                break

            self._execute_action(response)
            # El feedback de esta acción (snackbar, navegación, anuncio de estado)
            # se capturará en el _wait_for_feedback del siguiente paso.

    def _execute_action(self, response) -> None:
        action = response.action
        target = response.action_params.target
        text = response.action_params.text

        try:
            if action == ActionType.SWIPE_RIGHT:
                self.client.swipe_right()
            elif action == ActionType.SWIPE_LEFT:
                self.client.swipe_left()
            elif action == ActionType.SWIPE_UP:
                self.client.swipe_up()
            elif action == ActionType.SWIPE_DOWN:
                self.client.swipe_down()
            elif action == ActionType.SCROLL_UP:
                self.client.scroll_up()
            elif action == ActionType.SCROLL_DOWN:
                self.client.scroll_down()
            elif action == ActionType.SCROLL_LEFT:
                self.client.scroll_left()
            elif action == ActionType.SCROLL_RIGHT:
                self.client.scroll_right()
            elif action == ActionType.NEXT_READING_CONTROL:
                self.client.next_reading_control()
            elif action == ActionType.PREV_READING_CONTROL:
                self.client.prev_reading_control()
            elif action == ActionType.NEXT_HEADING:
                self.client.next_heading()
            elif action == ActionType.PREV_HEADING:
                self.client.prev_heading()
            elif action == ActionType.NEXT_CONTROL:
                self.client.next_control()
            elif action == ActionType.PREV_CONTROL:
                self.client.prev_control()
            elif action == ActionType.NEXT_LIST_ITEM:
                self.client.next_list_item()
            elif action == ActionType.PREV_LIST_ITEM:
                self.client.prev_list_item()
            elif action == ActionType.NEXT_LINK:
                self.client.next_link()
            elif action == ActionType.PREV_LINK:
                self.client.prev_link()
            elif action == ActionType.NEXT_FOCUSABLE:
                self.client.next_focusable()
            elif action == ActionType.PREV_FOCUSABLE:
                self.client.prev_focusable()
            elif action == ActionType.TEXT_NEXT:
                self.client.text_next(text or "WORD")
            elif action == ActionType.TEXT_PREV:
                self.client.text_prev(text or "WORD")
            elif action == ActionType.EXPLORE_TOUCH:
                self.client.explore_touch()
            elif action == ActionType.DOUBLE_TAP:
                if target:
                    if self._target_was_announced(target):
                        # ACTION_CLICK sobre el elemento enfocado (lo que TalkBack ejecuta al
                        # hacer doble-tap); más fiable que inyectar el gesto.
                        self.client.activate()
                        logger.info("Activate (ACTION_CLICK) en %s", target)
                    else:
                        logger.warning("Elemento '%s' no anunciado; no se activa", target)
                else:
                    self.client.activate()
            elif action == ActionType.LONG_PRESS:
                if target:
                    coords = self._find_element_coords(target)
                    if coords:
                        self.client.long_press(*coords)
                        logger.info("Long press en %s (x=%d,y=%d)", target, *coords)
                else:
                    logger.warning("LONG_PRESS sin target, ignorando")
            elif action == ActionType.READ_FROM_TOP:
                self.client.read_from_top()
            elif action == ActionType.READ_FROM_NEXT:
                self.client.read_from_next()
            elif action == ActionType.PAUSE_SPEECH:
                self.client.pause_speech()
            elif action == ActionType.OPEN_TALKBACK_MENU:
                self.client.open_talkback_menu()
            elif action == ActionType.TYPE_TEXT_FAST:
                if text:
                    self.client.type_text_fast(text)
                    logger.info("Typed (fast): %s", text)
                    time.sleep(0.7)
                else:
                    logger.warning("TYPE_TEXT_FAST sin texto")
            elif action == ActionType.TYPE_TEXT:
                if text:
                    self.client.type_text_fast(text)  # se prefiere fast
                    time.sleep(0.7)
                else:
                    logger.warning("TYPE_TEXT sin texto")
            elif action == ActionType.WAIT:
                time.sleep(1.5)
            elif action == ActionType.BACK:
                self.client.back()
            elif action == ActionType.HOME:
                self.client.home()
            else:
                logger.warning("Acción no soportada: %s", action)
        except Exception as e:
            logger.error("Error ejecutando %s: %s", action, e)

    def _target_was_announced(self, target: str) -> bool:
        """Anti-atajo: el target debe haber sido anunciado por TalkBack recientemente."""
        target_lower = target.lower()
        found = any(target_lower in fb.lower() for fb in self._recent_tts_feedbacks)
        if not found:
            logger.warning(
                "Target '%s' no encontrado en feedback reciente de TalkBack (posible atajo).",
                target,
            )
        return found

    def _find_element_coords(self, target: str) -> tuple[int, int] | None:
        """Valida que el target fue anunciado por TalkBack recientemente (anti-atajo)
        y devuelve las coordenadas del elemento enfocado."""
        if not self._target_was_announced(target):
            return None
        return self._get_focused_coords()

    def _circuit_breaker_tripped(self, recent_feedbacks: list[str]) -> bool:
        threshold = self.audit_config.circuit_breaker_threshold
        if len(recent_feedbacks) < threshold:
            return False
        return len(set(recent_feedbacks[-threshold:])) == 1

    def _print_summary(self) -> None:
        logger.info("=" * 60)
        logger.info("AUDIT SUMMARY")
        logger.info("=" * 60)
        logger.info("Goal: %s", self.goal)
        logger.info("App: %s", self.app_label)
        logger.info("Completed: %s", self.metrics.task_completed)
        logger.info("Steps: %d", self.metrics.steps_taken)
        logger.info("WCAG violations: %d", len(self.metrics.wcag_bugs))
        for bug in self.metrics.wcag_bugs:
            logger.info("  - %s", bug)
        logger.info("Abort: %s", self.metrics.abort_reason or "none")
        logger.info("=" * 60)
