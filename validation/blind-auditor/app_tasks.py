"""
Perfiles de apps nativas a auditar y sus tareas CRUD.

Sustituye a chat_profiles.py (que era para chatbots web). Cada perfil describe
una app Android nativa (paquete + actividad principal) y una serie de tareas
CRUD que el agente ciego debe intentar completar con TalkBack.

Las apps generadas por Magec usan applicationId = <app.id> del app.yaml y una
MainActivity en <app.id>.generated.MainActivity.
"""
from dataclasses import dataclass, field


@dataclass
class AppProfile:
    name: str
    package: str
    activity: str
    entity: str
    # Tareas CRUD en lenguaje natural (instrucciones para el agente ciego).
    create_task: str = ""
    read_task: str = ""
    update_task: str = ""
    delete_task: str = ""
    navigate_task: str = ""

    def all_tasks(self) -> list[tuple[str, str]]:
        """Retorna (tipo, descripción) para cada tarea no vacía."""
        out = []
        if self.create_task:
            out.append(("create", self.create_task))
        if self.read_task:
            out.append(("read", self.read_task))
        if self.update_task:
            out.append(("update", self.update_task))
        if self.delete_task:
            out.append(("delete", self.delete_task))
        if self.navigate_task:
            out.append(("navigate", self.navigate_task))
        return out

    def combined_goal(self) -> str:
        """Objetivo único que encadena todas las tareas CRUD."""
        steps = [desc for _, desc in self.all_tasks()]
        return (
            f"You are auditing the native Android app '{self.name}'. "
            f"Complete the following tasks in order, using only TalkBack gestures. "
            f"After each task, confirm via TalkBack that it succeeded before moving on. "
            f"Set task_completed=true only when ALL tasks are done.\n\n"
            + "\n".join(f"{i+1}. {s}" for i, s in enumerate(steps))
        )


PROFILES: dict[str, AppProfile] = {
    # ── Apps generadas por Magec ─────────────────────────────────────────────
    # NOTA: en TaskFlow, Task.project es una relación REQUERIDA, así que crear una tarea
    # exige que exista al menos un Project. La tarea de creación incluye crearlo primero.
    "taskflow": AppProfile(
        name="TaskFlow",
        package="com.example.taskflow",
        activity="com.example.taskflow.generated.MainActivity",
        entity="task",
        create_task=(
            "Every task must belong to a Project, so create one first. BE EFFICIENT: go DIRECTLY "
            "to the tab you need with the bottom navigation; do NOT explore the Dashboard or other "
            "screens. After typing in a field, press BACK once to dismiss the keyboard before "
            "navigating to the next control or to 'Save' (the Save button is at the BOTTOM of the "
            "form; use SCROLL_DOWN if it is not announced). "
            "(1) Activate the 'Projects' tab, activate 'Add new item', type the project name "
            "'Proyecto Auditoría' with TYPE_TEXT_FAST, dismiss the keyboard (BACK), then activate 'Save'. "
            "(2) Activate the 'Tasks' tab, activate 'Add new item', type the title "
            "'Auditoría de accesibilidad' with TYPE_TEXT_FAST, then open the 'Project' dropdown and "
            "DOUBLE_TAP the option 'Proyecto Auditoría' (it is a dropdown, not a text field), dismiss the "
            "keyboard (BACK), then activate 'Save'. "
            "Confirm via TalkBack that the new task appears in the list, then set task_completed=true."
        ),
        read_task=(
            "Go to the task list and navigate through the tasks with SWIPE_RIGHT/SCROLL_DOWN. "
            "Confirm you can hear each task's title announced by TalkBack."
        ),
        update_task=(
            "Open the detail of a task (activate it in the list), then activate the action "
            "that marks it as Done (or 'Edit' to change a field and save)."
        ),
        delete_task=(
            "Open a task's detail and activate 'Delete'. Confirm the confirmation dialog if "
            "TalkBack announces one."
        ),
        navigate_task=(
            "Use the bottom navigation tabs to move between 'Dashboard' and 'Tasks', then "
            "return. Confirm TalkBack announces each tab and the screen change."
        ),
    ),
    # Superficie de capacidad: la pestaña 'Voz' monta la pantalla del plugin
    # tts (plugin screen). La tarea comprueba que TalkBack anuncia sus
    # controles y que se puede volver; no depende de que haya motor TTS.
    "toolcheck": AppProfile(
        name="Toolcheck",
        package="com.magec.toolcheck",
        activity="com.magec.toolcheck.generated.MainActivity",
        entity="tarea",
        navigate_task=(
            "Starting from the task list, use the navigation rail to open the 'Voz' tab "
            "(a text-to-speech plugin screen). Explore its controls with TalkBack and confirm "
            "the text field and the speak/stop buttons are announced, then return to 'Tareas'."
        ),
    ),
    "expenses": AppProfile(
        name="Expenses",
        package="com.example.expenses",
        activity="com.example.expenses.generated.MainActivity",
        entity="expense",
        create_task=(
            "Create a new expense: activate the Add button, fill the required field "
            "'Amount' with TYPE_TEXT_FAST (a number), pick a 'Category' from its dropdown, "
            "and activate 'Save'. Confirm via TalkBack that the new expense appears in the list."
        ),
        read_task="Navigate the list of expenses and confirm each item is announced by TalkBack.",
        update_task="Open an expense detail and edit a field, then save.",
        delete_task="Open an expense detail, activate 'Delete' and confirm.",
        navigate_task="Move between the app's tabs/sections and return.",
    ),
    "booking": AppProfile(
        name="Booking",
        package="com.example.booking",
        activity="com.example.booking.generated.MainActivity",
        entity="booking",
        create_task="Create a new booking: activate Add, fill the fields, and Save.",
        read_task="Navigate the list of bookings and confirm each is announced.",
        delete_task="Open a booking and delete it, confirming the dialog.",
    ),
    "inventory": AppProfile(
        name="Inventory",
        package="com.example.inventory",
        activity="com.example.inventory.generated.MainActivity",
        entity="item",
        create_task="Create a new inventory item: activate Add, fill the fields, and Save.",
        read_task="Navigate the list of items and confirm each is announced.",
        delete_task="Open an item and delete it, confirming the dialog.",
    ),
    # ── Baseline (app convencional equivalente, para comparar) ───────────────
    # Ajusta paquete/actividad a la app baseline real que se instale en el dispositivo.
    "baseline-tasks": AppProfile(
        name="BaselineTasks",
        package="org.tasks",                 # ejemplo: app "Tasks" de F-Droid
        activity="com.todoroo.astrid.activity.MainActivity",
        entity="task",
        create_task="Create a new task: activate the Add button, type a title 'Prueba baseline', and save.",
        read_task="Navigate the task list and confirm each task is announced.",
        update_task="Open a task and edit it (e.g. mark complete), then save.",
        delete_task="Delete a task and confirm.",
    ),
}


def get_profile(name: str) -> AppProfile:
    key = name.lower()
    if key not in PROFILES:
        raise ValueError(
            f"Unknown app profile '{name}'. Available: {', '.join(sorted(PROFILES))}"
        )
    return PROFILES[key]


def list_profiles() -> list[str]:
    return sorted(PROFILES)
