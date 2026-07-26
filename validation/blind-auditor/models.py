from enum import Enum
from pydantic import BaseModel, Field


class ActionType(str, Enum):
    SWIPE_RIGHT = "SWIPE_RIGHT"
    SWIPE_LEFT = "SWIPE_LEFT"
    SWIPE_UP = "SWIPE_UP"
    SWIPE_DOWN = "SWIPE_DOWN"
    SCROLL_UP = "SCROLL_UP"
    SCROLL_DOWN = "SCROLL_DOWN"
    SCROLL_LEFT = "SCROLL_LEFT"
    SCROLL_RIGHT = "SCROLL_RIGHT"
    NEXT_READING_CONTROL = "NEXT_READING_CONTROL"
    PREV_READING_CONTROL = "PREV_READING_CONTROL"
    NEXT_HEADING = "NEXT_HEADING"
    PREV_HEADING = "PREV_HEADING"
    NEXT_CONTROL = "NEXT_CONTROL"
    PREV_CONTROL = "PREV_CONTROL"
    NEXT_LIST_ITEM = "NEXT_LIST_ITEM"
    PREV_LIST_ITEM = "PREV_LIST_ITEM"
    NEXT_LINK = "NEXT_LINK"
    PREV_LINK = "PREV_LINK"
    NEXT_FOCUSABLE = "NEXT_FOCUSABLE"
    PREV_FOCUSABLE = "PREV_FOCUSABLE"
    TEXT_NEXT = "TEXT_NEXT"
    TEXT_PREV = "TEXT_PREV"
    EXPLORE_TOUCH = "EXPLORE_TOUCH"
    DOUBLE_TAP = "DOUBLE_TAP"
    LONG_PRESS = "LONG_PRESS"
    READ_FROM_TOP = "READ_FROM_TOP"
    READ_FROM_NEXT = "READ_FROM_NEXT"
    PAUSE_SPEECH = "PAUSE_SPEECH"
    OPEN_TALKBACK_MENU = "OPEN_TALKBACK_MENU"
    TYPE_TEXT = "TYPE_TEXT"
    TYPE_TEXT_FAST = "TYPE_TEXT_FAST"
    WAIT = "WAIT"
    BACK = "BACK"
    HOME = "HOME"
    FAILED = "FAILED"


class ActionParams(BaseModel):
    text: str = Field(default="", description="Text to type if action is TYPE_TEXT")
    target: str = Field(default="", description="Target element text/id for DOUBLE_TAP")


class AgentResponse(BaseModel):
    thought_process: str = Field(
        ..., description="What the agent heard, its mental map, and plan"
    )
    action: ActionType = Field(..., description="The action to execute")
    action_params: ActionParams = Field(default_factory=ActionParams)
    wcag_bugs_found: list[str] = Field(
        default_factory=list,
        description="List of WCAG violations detected so far",
    )
    task_completed: bool = Field(
        default=False, description="Whether the audit goal has been achieved"
    )
    success: bool = Field(
        default=False, description="Whether a login step succeeded"
    )


class AuditMetric(BaseModel):
    steps_taken: int = 0
    elapsed_seconds: float = 0.0
    wcag_bugs: list[str] = Field(default_factory=list)
    actions_history: list[str] = Field(default_factory=list)
    task_completed: bool = Field(default=False)
    abort_reason: str = ""
