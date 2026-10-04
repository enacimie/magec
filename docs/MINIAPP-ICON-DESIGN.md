# Diseño: MiniAppIcon

## Visión general

El MiniAppIcon es el componente que gestiona los iconos de las mini-apps. Proporciona iconos de Material Design con diferentes estilos y tamaños.

## Responsabilidades

1. **Renderizar** iconos definidos en YAML
2. **Gestionar** estilo de icono
3. **Mostrar** iconos con diferentes colores
4. **Notificar** cambios de icono

## Arquitectura

```
MiniAppIcon
├── IconRenderer (renderizador de iconos)
├── IconStyleManager (gestor de estilos)
├── IconColorManager (gestor de colores)
└── IconNotifier (notificador de iconos)
```

## Flujo de icono

```
1. MiniAppIcon.render(name, config)
   └── IconRenderer.render(name, config)
       └── Obtener icono
       └── Aplicar estilo
       └── Retornar IconView
   
2. MiniAppIcon.setStyle(style)
   └── IconStyleManager.setStyle(style)
       └── Establecer estilo
       └── Notificar cambio
```

## Componentes

### MiniAppIcon

```kotlin
class MiniAppIcon(
    private val renderer: IconRenderer,
    private val styleManager: IconStyleManager,
    private val colorManager: IconColorManager,
    private val notifier: IconNotifier
) {
    /**
     * Renderiza un icono.
     */
    @Composable
    fun Render(name: String, config: IconConfig? = null) {
        renderer.Render(name, config)
    }
    
    /**
     * Establece el estilo del icono.
     */
    fun setStyle(style: IconStyle) {
        styleManager.setStyle(style)
        notifier.notifyChanged(style)
    }
    
    /**
     * Obtiene el estilo del icono.
     */
    fun getStyle(): IconStyle {
        return styleManager.getStyle()
    }
    
    /**
     * Establece el color del icono.
     */
    fun setColor(color: Color) {
        colorManager.setColor(color)
        notifier.notifyChanged(color)
    }
    
    /**
     * Obtiene el color del icono.
     */
    fun getColor(): Color {
        return colorManager.getColor()
    }
}

data class IconConfig(
    val size: Dp = 24.dp,
    val color: Color? = null,
    val style: IconStyle = IconStyle.FILLED
)

enum class IconStyle {
    FILLED,
    OUTLINED,
    ROUNDED,
    SHARP,
    TWO_TONE
}
```

### IconRenderer

```kotlin
class IconRenderer {
    
    @Composable
    fun Render(name: String, config: IconConfig?) {
        val size = config?.size ?: 24.dp
        val color = config?.color ?: MaterialTheme.colorScheme.onSurface
        val style = config?.style ?: IconStyle.FILLED
        
        Icon(
            imageVector = getIcon(name),
            contentDescription = name,
            modifier = Modifier.size(size),
            tint = color
        )
    }
    
    private fun getIcon(name: String): ImageVector {
        return when (name) {
            "home" -> Icons.Default.Home
            "settings" -> Icons.Default.Settings
            "person" -> Icons.Default.Person
            "search" -> Icons.Default.Search
            "add" -> Icons.Default.Add
            "edit" -> Icons.Default.Edit
            "delete" -> Icons.Default.Delete
            "share" -> Icons.Default.Share
            "favorite" -> Icons.Default.Favorite
            "star" -> Icons.Default.Star
            "check" -> Icons.Default.Check
            "close" -> Icons.Default.Close
            "arrow_back" -> Icons.Default.ArrowBack
            "arrow_forward" -> Icons.Default.ArrowForward
            "menu" -> Icons.Default.Menu
            "more" -> Icons.Default.MoreVert
            "notifications" -> Icons.Default.Notifications
            "email" -> Icons.Default.Email
            "phone" -> Icons.Default.Phone
            "calendar" -> Icons.Default.CalendarToday
            "clock" -> Icons.Default.Schedule
            "location" -> Icons.Default.LocationOn
            "camera" -> Icons.Default.CameraAlt
            "image" -> Icons.Default.Image
            "video" -> Icons.Default.VideoFile
            "audio" -> Icons.Default.AudioFile
            "file" -> Icons.Default.InsertDriveFile
            "folder" -> Icons.Default.Folder
            "download" -> Icons.Default.Download
            "upload" -> Icons.Default.Upload
            "cloud" -> Icons.Default.Cloud
            "lock" -> Icons.Default.Lock
            "unlock" -> Icons.Default.LockOpen
            "visibility" -> Icons.Default.Visibility
            "visibility_off" -> Icons.Default.VisibilityOff
            "warning" -> Icons.Default.Warning
            "error" -> Icons.Default.Error
            "info" -> Icons.Default.Info
            "help" -> Icons.Default.Help
            "refresh" -> Icons.Default.Refresh
            "sync" -> Icons.Default.Sync
            "filter" -> Icons.Default.FilterList
            "sort" -> Icons.Default.Sort
            "list" -> Icons.Default.List
            "grid" -> Icons.Default.GridView
            "map" -> Icons.Default.Map
            "navigation" -> Icons.Default.Navigation
            "directions" -> Icons.Default.Directions
            "car" -> Icons.Default.DirectionsCar
            "bus" -> Icons.Default.DirectionsBus
            "train" -> Icons.Default.Train
            "flight" -> Icons.Default.Flight
            "hotel" -> Icons.Default.Hotel
            "restaurant" -> Icons.Default.Restaurant
            "shopping" -> Icons.Default.ShoppingCart
            "payment" -> Icons.Default.Payment
            "account" -> Icons.Default.AccountBalance
            "credit_card" -> Icons.Default.CreditCard
            "attach_money" -> Icons.Default.AttachMoney
            "trending_up" -> Icons.Default.TrendingUp
            "trending_down" -> Icons.Default.TrendingDown
            "chart" -> Icons.Default.BarChart
            "pie" -> Icons.Default.PieChart
            "timeline" -> Icons.Default.Timeline
            "event" -> Icons.Default.Event
            "work" -> Icons.Default.Work
            "school" -> Icons.Default.School
            "book" -> Icons.Default.Book
            "library" -> Icons.Default.LibraryBooks
            "sports" -> Icons.Default.SportsEsports
            "music" -> Icons.Default.MusicNote
            "movie" -> Icons.Default.Movie
            "tv" -> Icons.Default.Tv
            "game" -> Icons.Default.SportsEsports
            "pets" -> Icons.Default.Pets
            "child" -> Icons.Default.ChildCare
            "elderly" -> Icons.Default.Elderly
            "accessible" -> Icons.Default.Accessible
            "build" -> Icons.Default.Build
            "code" -> Icons.Default.Code
            "bug" -> Icons.Default.BugReport
            "terminal" -> Icons.Default.Terminal
            "data" -> Icons.Default.Storage
            "database" -> Icons.Default.Storage
            "server" -> Icons.Default.Dns
            "wifi" -> Icons.Default.Wifi
            "bluetooth" -> Icons.Default.Bluetooth
            "battery" -> Icons.Default.BatteryFull
            "signal" -> Icons.Default.SignalCellularAlt
            "gps" -> Icons.Default.GpsFixed
            "compass" -> Icons.Default.Explore
            "flag" -> Icons.Default.Flag
            "bookmark" -> Icons.Default.Bookmark
            "label" -> Icons.Default.Label
            "link" -> Icons.Default.Link
            "attachment" -> Icons.Default.Attachment
            "content_copy" -> Icons.Default.ContentCopy
            "content_paste" -> Icons.Default.ContentPaste
            "content_cut" -> Icons.Default.ContentCut
            "undo" -> Icons.Default.Undo
            "redo" -> Icons.Default.Redo
            "save" -> Icons.Default.Save
            "print" -> Icons.Default.Print
            "send" -> Icons.Default.Send
            "reply" -> Icons.Default.Reply
            "forward" -> Icons.Default.Forward
            "inbox" -> Icons.Default.Inbox
            "drafts" -> Icons.Default.Drafts
            "spam" -> Icons.Default.Report
            "inbox" -> Icons.Default.Inbox
            "move_to_inbox" -> Icons.Default.MoveToInbox
            "unsubscribe" -> Icons.Default.Unsubscribe
            "mark_email_read" -> Icons.Default.MarkEmailRead
            "mark_email_unread" -> Icons.Default.MarkEmailUnread
            "label" -> Icons.Default.Label
            "label_off" -> Icons.Default.LabelOff
            "new_label" -> Icons.Default.NewLabel
            "label_important" -> Icons.Default.LabelImportant
            "label_off" -> Icons.Default.LabelOff
            "change_history" -> Icons.Default.ChangeHistory
            "delete_sweep" -> Icons.Default.DeleteSweep
            "restore_from_trash" -> Icons.Default.RestoreFromTrash
            "delete_forever" -> Icons.Default.DeleteForever
            "auto_delete" -> Icons.Default.AutoDelete
            "report" -> Icons.Default.Report
            "block" -> Icons.Default.Block
            "not_interested" -> Icons.Default.NotInterested
            "report_off" -> Icons.Default.ReportOff
            "highlight_off" -> Icons.Default.HighlightOff
            "search_off" -> Icons.Default.SearchOff
            "plagiarism" -> Icons.Default.Plagiarism
            "find_in_page" -> Icons.Default.FindInPage
            "find_replace" -> Icons.Default.FindReplace
            "select_all" -> Icons.Default.SelectAll
            "select_check_box" -> Icons.Default.CheckBox
            "check_box_outline_blank" -> Icons.Default.CheckBoxOutlineBlank
            "indeterminate_check_box" -> Icons.Default.IndeterminateCheckBox
            "radio_button_checked" -> Icons.Default.RadioButtonChecked
            "radio_button_unchecked" -> Icons.Default.RadioButtonUnchecked
            "toggle_on" -> Icons.Default.ToggleOn
            "toggle_off" -> Icons.Default.ToggleOff
            "star_border" -> Icons.Default.StarBorder
            "star_half" -> Icons.Default.StarHalf
            "star" -> Icons.Default.Star
            "grade" -> Icons.Default.Grade
            "thumb_up" -> Icons.Default.ThumbUp
            "thumb_down" -> Icons.Default.ThumbDown
            "thumbs_up_down" -> Icons.Default.ThumbsUpDown
            "mood" -> Icons.Default.Mood
            "sentiment_satisfied" -> Icons.Default.SentimentSatisfied
            "sentiment_dissatisfied" -> Icons.Default.SentimentDissatisfied
            "sentiment_very_satisfied" -> Icons.Default.SentimentVerySatisfied
            "sentiment_very_dissatisfied" -> Icons.Default.SentimentVeryDissatisfied
            "mood_bad" -> Icons.Default.MoodBad
            "sick" -> Icons.Default.Sick
            "emoji_emotions" -> Icons.Default.EmojiEmotions
            "emoji_events" -> Icons.Default.EmojiEvents
            "emoji_food_beverage" -> Icons.Default.EmojiFoodBeverage
            "emoji_nature" -> Icons.Default.EmojiNature
            "emoji_objects" -> Icons.Default.EmojiObjects
            "emoji_people" -> Icons.Default.EmojiPeople
            "emoji_symbols" -> Icons.Default.EmojiSymbols
            "emoji_transportation" -> Icons.Default.EmojiTransportation
            "facebook" -> Icons.Default.Facebook
            "twitter" -> Icons.Default.Share
            "instagram" -> Icons.Default.CameraAlt
            "linkedin" -> Icons.Default.Work
            "youtube" -> Icons.Default.OndemandVideo
            "github" -> Icons.Default.Code
            "tiktok" -> Icons.Default.MusicNote
            "snapchat" -> Icons.Default.Camera
            "whatsapp" -> Icons.Default.Chat
            "telegram" -> Icons.Default.Send
            "discord" -> Icons.Default.Games
            "reddit" -> Icons.Default.Forum
            "pinterest" -> Icons.Default.Image
            "tumblr" -> Icons.Default.Article
            "twitch" -> Icons.Default.SportsEsports
            "spotify" -> Icons.Default.MusicNote
            "netflix" -> Icons.Default.Movie
            "amazon" -> Icons.Default.ShoppingCart
            "google" -> Icons.Default.Search
            "apple" -> Icons.Default.PhoneIphone
            "android" -> Icons.Default.PhoneAndroid
            "windows" -> Icons.Default.DesktopWindows
            "samsung" -> Icons.Default.PhoneAndroid
            "huawei" -> Icons.Default.PhoneAndroid
            "xiaomi" -> Icons.Default.PhoneAndroid
            "oppo" -> Icons.Default.PhoneAndroid
            "vivo" -> Icons.Default.PhoneAndroid
            "oneplus" -> Icons.Default.PhoneAndroid
            "realme" -> Icons.Default.PhoneAndroid
            "asus" -> Icons.Default.PhoneAndroid
            "lenovo" -> Icons.Default.PhoneAndroid
            "acer" -> Icons.Default.PhoneAndroid
            "dell" -> Icons.Default.PhoneAndroid
            "hp" -> Icons.Default.PhoneAndroid
            "msi" -> Icons.Default.PhoneAndroid
            "razer" -> Icons.Default.PhoneAndroid
            "alienware" -> Icons.Default.PhoneAndroid
            "lg" -> Icons.Default.PhoneAndroid
            "sony" -> Icons.Default.PhoneAndroid
            "nokia" -> Icons.Default.PhoneAndroid
            "motorola" -> Icons.Default.PhoneAndroid
            "blackberry" -> Icons.Default.PhoneAndroid
            "htc" -> Icons.Default.PhoneAndroid
            "zte" -> Icons.Default.PhoneAndroid
            "honor" -> Icons.Default.PhoneAndroid
            "infinix" -> Icons.Default.PhoneAndroid
            "tecno" -> Icons.Default.PhoneAndroid
            "itel" -> Icons.Default.PhoneAndroid
            "gionee" -> Icons.Default.PhoneAndroid
            "meizu" -> Icons.Default.PhoneAndroid
            "leeco" -> Icons.Default.PhoneAndroid
            "nubia" -> Icons.Default.PhoneAndroid
            "coolpad" -> Icons.Default.PhoneAndroid
            "lenovo" -> Icons.Default.PhoneAndroid
            "micromax" -> Icons.Default.PhoneAndroid
            "karbonn" -> Icons.Default.PhoneAndroid
            "lava" -> Icons.Default.PhoneAndroid
            "intex" -> Icons.Default.PhoneAndroid
            "xylophone" -> Icons.Default.PhoneAndroid
            "panasonic" -> Icons.Default.PhoneAndroid
            "sharp" -> Icons.Default.PhoneAndroid
            "toshiba" -> Icons.Default.PhoneAndroid
            "philips" -> Icons.Default.PhoneAndroid
            "siemens" -> Icons.Default.PhoneAndroid
            "ericsson" -> Icons.Default.PhoneAndroid
            "sagem" -> Icons.Default.PhoneAndroid
            "sanyo" -> Icons.Default.PhoneAndroid
            "kyocera" -> Icons.Default.PhoneAndroid
            "palm" -> Icons.Default.PhoneAndroid
            "blackberry" -> Icons.Default.PhoneAndroid
            "danger" -> Icons.Default.PhoneAndroid
            "sidekick" -> Icons.Default.PhoneAndroid
            "t_mobile" -> Icons.Default.PhoneAndroid
            "sprint" -> Icons.Default.PhoneAndroid
            "verizon" -> Icons.Default.PhoneAndroid
            "at_and_t" -> Icons.Default.PhoneAndroid
            "boost_mobile" -> Icons.Default.PhoneAndroid
            "cricket" -> Icons.Default.PhoneAndroid
            "metro_pcs" -> Icons.Default.PhoneAndroid
            "us_cellular" -> Icons.Default.PhoneAndroid
            "virgin_mobile" -> Icons.Default.PhoneAndroid
            "republic_wireless" -> Icons.Default.PhoneAndroid
            "ting" -> Icons.Default.PhoneAndroid
            "google_fi" -> Icons.Default.PhoneAndroid
            "xfinity" -> Icons.Default.PhoneAndroid
            "spectrum" -> Icons.Default.PhoneAndroid
            "optimum" -> Icons.Default.PhoneAndroid
            "suddenlink" -> Icons.Default.PhoneAndroid
            "cox" -> Icons.Default.PhoneAndroid
            "xfinity" -> Icons.Default.PhoneAndroid
            "frontier" -> Icons.Default.PhoneAndroid
            "windstream" -> Icons.Default.PhoneAndroid
            "century_link" -> Icons.Default.PhoneAndroid
            "lumen" -> Icons.Default.PhoneAndroid
            "consolidated" -> Icons.Default.PhoneAndroid
            "cable_one" -> Icons.Default.PhoneAndroid
            "sparklight" -> Icons.Default.PhoneAndroid
            "wow" -> Icons.Default.PhoneAndroid
            "rcn" -> Icons.Default.PhoneAndroid
            "atlantic_broadband" -> Icons.Default.PhoneAndroid
            "grande" -> Icons.Default.PhoneAndroid
            "vast" -> Icons.Default.PhoneAndroid
            "cincinnati_bell" -> Icons.Default.PhoneAndroid
            "hawaiian_telcom" -> Icons.Default.PhoneAndroid
            "general_communication" -> Icons.Default.PhoneAndroid
            "shentel" -> Icons.Default.PhoneAndroid
            "tds_telecom" -> Icons.Default.PhoneAndroid
            "telephone_and_data_systems" -> Icons.Default.PhoneAndroid
            "gci" -> Icons.Default.PhoneAndroid
            "alaska_communications" -> Icons.Default.PhoneAndroid
            "matanuska_telephone" -> Icons.Default.PhoneAndroid
            "ketchikan_utilities" -> Icons.Default.PhoneAndroid
            "gci" -> Icons.Default.PhoneAndroid
            "general_communication" -> Icons.Default.PhoneAndroid
            "shentel" -> Icons.Default.PhoneAndroid
            "tds_telecom" -> Icons.Default.PhoneAndroid
            "telephone_and_data_systems" -> Icons.Default.PhoneAndroid
            "gci" -> Icons.Default.PhoneAndroid
            "alaska_communications" -> Icons.Default.PhoneAndroid
            "matanuska_telephone" -> Icons.Default.PhoneAndroid
            "ketchikan_utilities" -> Icons.Default.PhoneAndroid
            else -> Icons.Default.Star
        }
    }
}
```

### IconStyleManager

```kotlin
class IconStyleManager {
    private var style = IconStyle.FILLED
    
    fun setStyle(style: IconStyle) {
        this.style = style
    }
    
    fun getStyle(): IconStyle {
        return style
    }
}
```

### IconColorManager

```kotlin
class IconColorManager {
    private var color = MaterialTheme.colorScheme.onSurface
    
    fun setColor(color: Color) {
        this.color = color
    }
    
    fun getColor(): Color {
        return color
    }
}
```

### IconNotifier

```kotlin
class IconNotifier {
    
    fun notifyChanged(value: Any) {
        // Notificar cambio
    }
}
```

## Integración con UI

```kotlin
@Composable
fun IconScreen(
    viewModel: IconViewModel = koinViewModel()
) {
    val icons by viewModel.icons.collectAsState()
    
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 48.dp)
    ) {
        items(icons) { icon ->
            MiniAppIcon.Render(icon.name)
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class IconException(message: String) : Exception(message) {
    class InvalidIcon(message: String) : IconException(message)
    class InvalidStyle(message: String) : IconException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Cambio de estilo:** < 1ms
- **Notificación:** < 1ms

### Optimizaciones

1. **Caché de iconos** — iconos en memoria
2. **Renderizado eficiente** — renderizar solo cambios
3. **Notificación eficiente** — notificación optimizada

## Seguridad

1. **Validación de icono** — icono válido
2. **Validación de estilo** — estilo válido
3. **Notificación segura** — notificación sin datos sensibles

## Próximos pasos

1. Implementar `MiniAppIcon`
2. Implementar `IconRenderer`
3. Implementar `IconStyleManager`
4. Implementar `IconColorManager`
5. Implementar `IconNotifier`
6. Tests unitarios
