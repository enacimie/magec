package com.magec.dsl.model

/**
 * Catalog of DSL icon names -> Material Icons classes.
 *
 * Single source for the codegen (which emits `Icons.Default.<class>`) and for the
 * validator (which rejects impossible names before reaching kotlinc).
 *
 * A name not in here is capitalized as-is (`myIcon` ->
 * `Icons.Default.MyIcon`): this way any icon from
 * material-icons-extended can be used without listing it. What is not allowed is an
 * unknown `snake_case` (`arrow_up` -> `Arrow_up`, which does not exist) nor a
 * name that is not a Kotlin identifier.
 */
object IconCatalog {

    /** DSL name (lowercase/snake_case) -> Material class. */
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

    /** Material class for a DSL name (or the capitalized name). */
    fun className(name: String): String =
        map[name.lowercase()] ?: name.replaceFirstChar { it.uppercase() }

    /** Documented names (for validator suggestions). */
    fun names(): List<String> = map.keys.sorted()
}
