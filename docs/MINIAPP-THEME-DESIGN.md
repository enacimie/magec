# Design: MiniAppTheme

## Overview

The MiniAppTheme component manages mini-app themes. It lets each mini-app define its own theme (colors, typography, etc.) while staying consistent with the app's overall theme.

## Responsibilities

1. **Load** themes defined in YAML
2. **Apply** themes to the screens of mini-apps
3. **Maintain** consistencia with theme general
4. **Manage** changes theme at runtime

## Architecture

```
MiniAppTheme
├── ThemeParser (YAML → Theme)
├── ThemeProvider (proveedor theme)
└── ThemeApplier (aplicador theme)
```

## Flow theme

```
1. MiniAppTheme.load(miniAppId)
   └── Read /data/miniapps/{miniAppId}/theme.yaml
   └── ThemeParser.parse(yaml)
   └── Return Theme
   
2. MiniAppTheme.apply(theme)
   └── ThemeApplier.apply(theme)
       └── Colors: primary, secondary, surface, etc.
       └── Typography: fontFamily, fontSize, etc.
       └── Shapes: borderRadius, etc.
       └── Espaciado: spacing, etc.
```

## Components

### MiniAppTheme

```kotlin
class MiniAppTheme(
    private val context: Context,
    private val themeParser: ThemeParser
) {
    private val _currentTheme = MutableStateFlow<Theme?>(null)
    val currentTheme: StateFlow<Theme?> = _currentTheme.asStateFlow()
    
    /**
     * Loads theme of the mini-app.
     */
    suspend fun load(miniAppId: String): Theme {
        val themeFile = File(context.filesDir, "miniapps/$miniAppId/theme.yaml")
        
        if (!themeFile.exists()) {
            // Use theme for defecto
            return defaultTheme
        }
        
        val yaml = themeFile.readText()
        val theme = themeParser.parse(yaml)
        _currentTheme.value = theme
        
        return theme
    }
    
    /**
     * Applies theme current.
     */
    @Composable
    fun Apply(theme: Theme? = null, content: @Composable () -> Unit) {
        val effectiveTheme = theme ?: _currentTheme.value ?: defaultTheme
        
        MaterialTheme(
            colorScheme = effectiveTheme.toColorScheme(),
            typography = effectiveTheme.toTypography(),
            shapes = effectiveTheme.toShapes(),
            content = content
        )
    }
    
    /**
     * Clears theme current.
     */
    fun clear() {
        _currentTheme.value = null
    }
    
    companion object {
        val defaultTheme = Theme(
            primary = "#2563EB",
            secondary = "#7C3AED",
            surface = "#FFFFFF",
            background = "#FFFFFF",
            onPrimary = "#FFFFFF",
            onSecondary = "#FFFFFF",
            onSurface = "#000000",
            onBackground = "#000000",
            fontFamily = "System",
            fontSize = 16,
            borderRadius = 8,
            spacing = 16
        )
    }
}
```

### ThemeParser

```kotlin
class ThemeParser {
    private val yaml = Yaml()
    
    fun parse(yamlString: String): Theme {
        val data = yaml.load<Map<String, Any>>(yamlString)
        
        return Theme(
            primary = data["primary"] as? String ?: "#2563EB",
            secondary = data["secondary"] as? String ?: "#7C3AED",
            surface = data["surface"] as? String ?: "#FFFFFF",
            background = data["background"] as? String ?: "#FFFFFF",
            onPrimary = data["onPrimary"] as? String ?: "#FFFFFF",
            onSecondary = data["onSecondary"] as? String ?: "#FFFFFF",
            onSurface = data["onSurface"] as? String ?: "#000000",
            onBackground = data["onBackground"] as? String ?: "#000000",
            fontFamily = data["fontFamily"] as? String ?: "System",
            fontSize = (data["fontSize"] as? Number)?.toInt() ?: 16,
            borderRadius = (data["borderRadius"] as? Number)?.toInt() ?: 8,
            spacing = (data["spacing"] as? Number)?.toInt() ?: 16
        )
    }
}
```

### Theme

```kotlin
data class Theme(
    val primary: String,
    val secondary: String,
    val surface: String,
    val background: String,
    val onPrimary: String,
    val onSecondary: String,
    val onSurface: String,
    val onBackground: String,
    val fontFamily: String,
    val fontSize: Int,
    val borderRadius: Int,
    val spacing: Int
) {
    fun toColorScheme(): ColorScheme {
        return lightColorScheme(
            primary = Color(primary),
            secondary = Color(secondary),
            surface = Color(surface),
            background = Color(background),
            onPrimary = Color(onPrimary),
            onSecondary = Color(onSecondary),
            onSurface = Color(onSurface),
            onBackground = Color(onBackground)
        )
    }
    
    fun toTypography(): Typography {
        return Typography(
            // Configure typography per fontFamily and fontSize
        )
    }
    
    fun toShapes(): Shapes {
        return Shapes(
            small = RoundedCornerShape(borderRadius.dp),
            medium = RoundedCornerShape(borderRadius.dp),
            large = RoundedCornerShape(borderRadius.dp)
        )
    }
}
```

## Integration with MiniAppScreen

```kotlin
@Composable
fun MiniAppScreen(
    route: String,
    navController: NavController
) {
    val interpreter = remember { getMiniAppInterpreter() }
    val themeManager = remember { getMiniAppTheme() }
    
    var screen by remember { mutableStateOf<Screen?>(null) }
    var theme by remember { mutableStateOf<Theme?>(null) }
    
    LaunchedEffect(route) {
        val (miniAppId, screenId) = parseRoute(route)
        screen = interpreter.load(miniAppId, screenId)
        theme = themeManager.load(miniAppId)
    }
    
    // Apply theme of the mini-app
    themeManager.Apply(theme) {
        // Render screen
        screen?.let { interpreter.Render(it) }
    }
}
```

## theme Example.yaml

```yaml
primary: "#2563EB"
secondary: "#7C3AED"
surface: "#FFFFFF"
background: "#FFFFFF"
onPrimary: "#FFFFFF"
onSecondary: "#FFFFFF"
onSurface: "#000000"
onBackground: "#000000"
fontFamily: "System"
fontSize: 16
borderRadius: 8
spacing: 16
```

## Error handling

```kotlin
sealed class ThemeException(message: String) : Exception(message) {
    class InvalidTheme(message: String) : ThemeException(message)
    class ThemeNotFound(message: String) : ThemeException(message)
}
```

## Performance

### Objetivos

- **Loads theme:** < 10ms
- **Theme apply:** < 5ms

### Optimizations

1. **themes cache** - themes in memory
2. **lazy loading** - load only when to needs
3. **Reuse** - share themes between mini-apps

## Security

1. **colors validation** - hex format valid
2. **size limit** - files YAML < 10KB
3. **Sandbox** - mini-apps cannot access native code

## Next steps

1. Implement `MiniAppTheme`
2. Implement `ThemeParser`
3. Integrate with `MiniAppScreen`
4. Tests unitarios
