# Design: MiniAppLocalization

## Overview

The MiniAppLocalization component manages mini-app localization. It lets mini-apps define translations and use them according to the user's language.

## Responsibilities

1. **Load** translations from mini-apps
2. **Apply** translations per the language
3. **Manage** the language current
4. **Notify** language changes

## Architecture

```
MiniAppLocalization
├── TranslationLoader (translations loader)
├── TranslationProvider (translations proveedor)
├── LanguageManager (language manager)
└── TranslationNotifier (translation notifier)
```

## localization Flow

```
1. MiniAppLocalization.load(miniAppId)
   └── Read /data/miniapps/{miniAppId}/i18n/{lang}.json
   └── TranslationLoader.load(json)
   └── Return Map<String, String>
   
2. MiniAppLocalization.translate(key)
   └── TranslationProvider.get(key)
       └── Search in translations actuales
       └── Return value
   
3. MiniAppLocalization.setLanguage(lang)
   └── LanguageManager.set(lang)
       └── Recargar translations
       └── Notify to observadores
```

## Components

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
     * Loads the translations of the mini-app.
     */
    suspend fun load(miniAppId: String, language: String = _currentLanguage.value): Map<String, String> {
        return loader.load(miniAppId, language)
    }
    
    /**
     * Traduce a key.
     */
    fun translate(key: String): String {
        return provider.get(key)
    }
    
    /**
     * Sets the language current.
     */
    fun setLanguage(language: String) {
        manager.set(language)
        _currentLanguage.value = language
        notifier.notifyLanguageChanged(language)
    }
    
    /**
     * Returns the language current.
     */
    fun getCurrentLanguage(): String {
        return _currentLanguage.value
    }
    
    /**
     * Returns the languages available.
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
        // Notify language change
    }
}
```

## UI integration

```kotlin
@Composable
fun LocalizationScreen(
    viewModel: LocalizationViewModel = koinViewModel()
) {
    val currentLanguage by viewModel.currentLanguage.collectAsState()
    val availableLanguages by viewModel.availableLanguages.collectAsState()
    
    Column {
        Text(
            text = "Current language: $currentLanguage",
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

## Error handling

```kotlin
sealed class LocalizationException(message: String) : Exception(message) {
    class TranslationNotFound(message: String) : LocalizationException(message)
    class LanguageNotSupported(message: String) : LocalizationException(message)
    class LoadFailed(message: String) : LocalizationException(message)
}
```

## Performance

### Objetivos

- **Loads:** < 10ms
- **Translation:** < 1ms
- **language change:** < 50ms

### Optimizations

1. **translations cache** - translations in memory
2. **lazy loading** - load only when to needs
3. **StateFlow** - state reactive efficient

## Security

1. **language validation** - only languages soportados
2. **size limit** - translations < 100KB
3. **HTML escape** - avoid XSS

## Next steps

1. Implement `MiniAppLocalization`
2. Implement `TranslationLoader`
3. Implement `TranslationProvider`
4. Implement `LanguageManager`
5. Implement `TranslationNotifier`
6. Tests unitarios
