package com.magec.dsl.model

/**
 * Catálogo de nombres de icono del DSL → clase de Material Icons.
 *
 * Fuente única para el codegen (que emite `Icons.Default.<clase>`) y para el
 * validador (que rechaza nombres imposibles antes de llegar a kotlinc).
 *
 * Un nombre que no está aquí se capitaliza tal cual (`myIcon` →
 * `Icons.Default.MyIcon`): así se puede usar cualquier icono de
 * material-icons-extended sin listarlo. Lo que no se admite es un
 * `snake_case` desconocido (`arrow_up` → `Arrow_up`, que no existe) ni un
 * nombre que no sea identificador Kotlin.
 */
object IconCatalog {

    /** Nombre del DSL (lowercase/snake_case) → clase de Material. */
    val map: Map<String, String> = mapOf(
        "home" to "Home", "dashboard" to "Dashboard", "folder" to "Folder",
        "settings" to "Settings", "list" to "List", "checklist" to "Checklist",
        "chart" to "BarChart", "pie" to "PieChart", "receipt" to "Receipt",
        "add" to "Add", "edit" to "Edit", "delete" to "Delete", "check" to "Check",
        "close" to "Close", "search" to "Search", "menu" to "Menu",
        "person" to "Person", "group" to "Group", "email" to "Email",
        "phone" to "Phone", "calendar" to "DateRange", "clock" to "Schedule",
        "star" to "Star", "favorite" to "Favorite", "share" to "Share",
        "comment" to "Comment", "task" to "TaskAlt", "work" to "Work",
        "timeline" to "Timeline", "trending" to "TrendingUp", "event" to "Event",
        "assignment" to "Assignment", "business" to "Business", "category" to "Category",
        "library" to "LibraryBooks", "description" to "Description", "label" to "Label",
        "notifications" to "Notifications", "info" to "Info", "warning" to "Warning",
        "refresh" to "Refresh", "send" to "Send", "place" to "Place", "lock" to "Lock",
        "account" to "AccountCircle", "more" to "MoreVert", "play" to "PlayArrow",
        "shopping" to "ShoppingCart", "done" to "Done", "arrow_back" to "ArrowBack",
        "arrow_forward" to "ArrowForward", "schedule" to "Schedule", "inbox" to "Inbox",
    )

    /** Clase de Material para un nombre del DSL (o el nombre capitalizado). */
    fun className(name: String): String =
        map[name.lowercase()] ?: name.replaceFirstChar { it.uppercase() }

    /** Nombres documentados (para sugerencias del validador). */
    fun names(): List<String> = map.keys.sorted()
}
