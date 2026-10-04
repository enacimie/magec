# Diseño: MiniAppTheme

## Visión general

El MiniAppTheme es el componente que gestiona los temas de las mini-apps. Permite que cada mini-app defina su propio tema (colores, tipografía, etc.) manteniendo la consistencia con el tema general de la app.

## Responsabilidades

1. **Cargar** temas definidos en YAML
2. **Aplicar** temas a las pantallas de mini-apps
3. **Mantener** consistencia con el tema general
4. **Gestionar** cambios de tema en runtime

## Arquitectura

```
MiniAppTheme
├── ThemeParser (YAML → Theme)
├── ThemeProvider (proveedor de tema)
└── ThemeApplier (aplicador de tema)
```

## Flujo de tema

```
1. MiniAppTheme.load(miniAppId)
   └── Leer /data/miniapps/{miniAppId}/theme.yaml
   └── ThemeParser.parse(yaml)
   └── Retornar Theme
   
2. MiniAppTheme.apply(theme)
   └── ThemeApplier.apply(theme)
       └── Colores: primary, secondary, surface, etc.
       └── Tipografía: fontFamily, fontSize, etc.
       └── Formas: borderRadius, etc.
       └── Espaciado: spacing, etc.
```

## Componentes

### MiniAppTheme

```kotlin
class MiniAppTheme(
    private val context: Context,
    private val themeParser: ThemeParser
) {
    private val _currentTheme = MutableStateFlow<Theme?>(null)
    val currentTheme: StateFlow<Theme?> = _currentTheme.asStateFlow()
    
    /**
     * Carga el tema de una mini-app.
     */
    suspend fun load(miniAppId: String): Theme {
        val themeFile = File(context.filesDir, "miniapps/$miniAppId/theme.yaml")
        
        if (!themeFile.exists()) {
            // Usar tema por defecto
            return defaultTheme
        }
        
        val yaml = themeFile.readText()
        val theme = themeParser.parse(yaml)
        _currentTheme.value = theme
        
        return theme
    }
    
    /**
     * Aplica el tema actual.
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
     * Limpia el tema actual.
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
            // Configurar tipografía según fontFamily y fontSize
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

## Integración con MiniAppScreen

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
    
    // Aplicar tema de la mini-app
    themeManager.Apply(theme) {
        // Renderizar pantalla
        screen?.let { interpreter.Render(it) }
    }
}
```

## Ejemplo de theme.yaml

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

## Manejo de errores

```kotlin
sealed class ThemeException(message: String) : Exception(message) {
    class InvalidTheme(message: String) : ThemeException(message)
    class ThemeNotFound(message: String) : ThemeException(message)
}
```

## Rendimiento

### Objetivos

- **Carga de tema:** < 10ms
- **Aplicación de tema:** < 5ms

### Optimizaciones

1. **Caché de temas** — temas en memoria
2. **Lazy loading** — cargar solo cuando se necesita
3. **Reutilización** — compartir temas entre mini-apps

## Seguridad

1. **Validación de colores** — formato hex válido
2. **Límite de tamaño** — archivos YAML < 10KB
3. **Sandbox** — las mini-apps no pueden acceder a código nativo

## Próximos pasos

1. Implementar `MiniAppTheme`
2. Implementar `ThemeParser`
3. Integrar con `MiniAppScreen`
4. Tests unitarios
