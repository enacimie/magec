# Diseño: MiniAppLocalization

## Visión general

El MiniAppLocalization es el componente que gestiona la localización de las mini-apps. Permite que las mini-apps definan traducciones y las usen según el idioma del usuario.

## Responsabilidades

1. **Cargar** traducciones desde mini-apps
2. **Aplicar** traducciones según el idioma
3. **Gestionar** el idioma actual
4. **Notificar** cambios de idioma

## Arquitectura

```
MiniAppLocalization
├── TranslationLoader (cargador de traducciones)
├── TranslationProvider (proveedor de traducciones)
├── LanguageManager (gestor de idioma)
└── TranslationNotifier (notificador de traducciones)
```

## Flujo de localización

```
1. MiniAppLocalization.load(miniAppId)
   └── Leer /data/miniapps/{miniAppId}/i18n/{lang}.json
   └── TranslationLoader.load(json)
   └── Retornar Map<String, String>
   
2. MiniAppLocalization.translate(key)
   └── TranslationProvider.get(key)
       └── Buscar en traducciones actuales
       └── Retornar valor
   
3. MiniAppLocalization.setLanguage(lang)
   └── LanguageManager.set(lang)
       └── Recargar traducciones
       └── Notificar a observadores
```

## Componentes

### MiniAppLocalization

```kotlin
class MiniAppLocalization(
    private val context: Context,
    private val loader: TranslationLoader,
    private val provider: TranslationProvider,
    private val manager: LanguageManager,
    private val notifier: TranslationNotifier
) {
    private val _currentLanguage = MutableStateFlow("en")
    val currentLanguage: StateFlow<String> = _currentLanguage.asStateFlow()
    
    /**
     * Carga las traducciones de una mini-app.
     */
    suspend fun load(miniAppId: String, language: String = _currentLanguage.value): Map<String, String> {
        return loader.load(miniAppId, language)
    }
    
    /**
     * Traduce una clave.
     */
    fun translate(key: String): String {
        return provider.get(key)
    }
    
    /**
     * Establece el idioma actual.
     */
    fun setLanguage(language: String) {
        manager.set(language)
        _currentLanguage.value = language
        notifier.notifyLanguageChanged(language)
    }
    
    /**
     * Obtiene el idioma actual.
     */
    fun getCurrentLanguage(): String {
        return _currentLanguage.value
    }
    
    /**
     * Obtiene los idiomas disponibles.
     */
    fun getAvailableLanguages(): List<String> {
        return manager.getAvailableLanguages()
    }
}
```

### TranslationLoader

```kotlin
class TranslationLoader(
    private val context: Context
) {
    suspend fun load(miniAppId: String, language: String): Map<String, String> {
        val file = File(context.filesDir, "miniapps/$miniAppId/i18n/$language.json")
        
        if (!file.exists()) {
            return emptyMap()
        }
        
        val json = file.readText()
        return gson.fromJson(json, object : TypeToken<Map<String, String>>() {}.type) ?: emptyMap()
    }
}
```

### TranslationProvider

```kotlin
class TranslationProvider {
    private val translations = mutableMapOf<String, String>()
    
    fun get(key: String): String {
        return translations[key] ?: key
    }
    
    fun set(key: String, value: String) {
        translations[key] = value
    }
    
    fun load(newTranslations: Map<String, String>) {
        translations.clear()
        translations.putAll(newTranslations)
    }
    
    fun clear() {
        translations.clear()
    }
}
```

### LanguageManager

```kotlin
class LanguageManager(
    private val context: Context
) {
    private val prefs = context.getSharedPreferences("miniapp_language", Context.MODE_PRIVATE)
    
    fun get(): String {
        return prefs.getString("language", "en") ?: "en"
    }
    
    fun set(language: String) {
        prefs.edit().putString("language", language).apply()
    }
    
    fun getAvailableLanguages(): List<String> {
        return listOf("en", "es", "fr", "de")
    }
}
```

### TranslationNotifier

```kotlin
class TranslationNotifier {
    
    fun notifyLanguageChanged(language: String) {
        // Notificar cambio de idioma
    }
}
```

## Integración con UI

```kotlin
@Composable
fun LocalizationScreen(
    viewModel: LocalizationViewModel = koinViewModel()
) {
    val currentLanguage by viewModel.currentLanguage.collectAsState()
    val availableLanguages by viewModel.availableLanguages.collectAsState()
    
    Column {
        Text(
            text = "Idioma actual: $currentLanguage",
            style = MaterialTheme.typography.bodyMedium
        )
        
        availableLanguages.forEach { language ->
            Button(
                onClick = { viewModel.setLanguage(language) }
            ) {
                Text(language)
            }
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class LocalizationException(message: String) : Exception(message) {
    class TranslationNotFound(message: String) : LocalizationException(message)
    class LanguageNotSupported(message: String) : LocalizationException(message)
    class LoadFailed(message: String) : LocalizationException(message)
}
```

## Rendimiento

### Objetivos

- **Carga:** < 10ms
- **Traducción:** < 1ms
- **Cambio de idioma:** < 50ms

### Optimizaciones

1. **Caché de traducciones** — traducciones en memoria
2. **Lazy loading** — cargar solo cuando se necesita
3. **StateFlow** — estado reactivo eficiente

## Seguridad

1. **Validación de idioma** — solo idiomas soportados
2. **Límite de tamaño** — traducciones < 100KB
3. **Escape de HTML** — evitar XSS

## Próximos pasos

1. Implementar `MiniAppLocalization`
2. Implementar `TranslationLoader`
3. Implementar `TranslationProvider`
4. Implementar `LanguageManager`
5. Implementar `TranslationNotifier`
6. Tests unitarios
