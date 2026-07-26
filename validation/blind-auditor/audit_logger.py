"""
Structured audit logger for research data.
Captures every step, accessibility tree, LLM interaction, and metrics.
"""

import json
import logging
from datetime import datetime
from pathlib import Path
from typing import Any

logger = logging.getLogger(__name__)


class AuditLogger:
    def __init__(self, output_dir: Path, session_name: str) -> None:
        self.output_dir = output_dir
        self.output_dir.mkdir(parents=True, exist_ok=True)
        
        timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
        self.session_name = f"{session_name}_{timestamp}"
        self.session_dir = self.output_dir / self.session_name
        self.session_dir.mkdir(exist_ok=True)
        
        self.steps_file = self.session_dir / "steps.jsonl"
        self.conversation_file = self.session_dir / "conversation.jsonl"
        self.summary_file = self.session_dir / "summary.json"
        
        self.session_start = datetime.now()
        
        logger.info(f"Initialized audit logger: {self.session_dir}")
    
    def log_step(
        self,
        step_number: int,
        tts_feedback: str,
        accessibility_tree: dict[str, Any],
        llm_response: dict[str, Any],
        action_executed: str,
        action_params: dict[str, Any],
        wcag_bugs: list[str],
        step_start: float,
        step_end: float
    ) -> None:
        step_log = {
            "step": step_number,
            "timestamp": datetime.now().isoformat(),
            "elapsed_seconds": step_end - step_start,
            "tts_feedback": tts_feedback,
            "accessibility_tree": accessibility_tree,
            "llm_response": llm_response,
            "action": {
                "type": action_executed,
                "params": action_params
            },
            "wcag_bugs_found": wcag_bugs
        }
        
        with open(self.steps_file, 'a') as f:
            f.write(json.dumps(step_log, ensure_ascii=False) + '\n')
        
        logger.debug(f"Logged step {step_number}")
    
    def log_conversation(
        self,
        system_prompt: str,
        conversation_history: list[dict[str, str]],
        response: dict[str, Any]
    ) -> None:
        """Logs the complete conversation history and response for research."""
        conversation_entry = {
            "timestamp": datetime.now().isoformat(),
            "system_prompt": system_prompt,
            "conversation_history": conversation_history,
            "response": response
        }
        
        with open(self.conversation_file, 'a') as f:
            f.write(json.dumps(conversation_entry, ensure_ascii=False) + '\n')
    
    def save_summary(
        self,
        chat_name: str,
        goal: str,
        total_steps: int,
        total_time: float,
        completed: bool,
        wcag_bugs: list[str],
        abort_reason: str = ""
    ) -> None:
        session_end = datetime.now()
        
        summary = {
            "session_name": self.session_name,
            "chat_name": chat_name,
            "goal": goal,
            "started_at": self.session_start.isoformat(),
            "ended_at": session_end.isoformat(),
            "total_duration_seconds": (session_end - self.session_start).total_seconds(),
            "total_steps": total_steps,
            "completed": completed,
            "wcag_violations": {
                "count": len(wcag_bugs),
                "violations": wcag_bugs
            },
            "abort_reason": abort_reason,
            "files": {
                "steps": str(self.steps_file),
                "conversation": str(self.conversation_file),
                "summary": str(self.summary_file)
            }
        }
        
        with open(self.summary_file, 'w') as f:
            json.dump(summary, f, indent=2, ensure_ascii=False)
        
        logger.info(f"Saved summary to {self.summary_file}")
