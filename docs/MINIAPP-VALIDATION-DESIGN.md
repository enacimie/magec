# Diseño: MiniAppValidation

## Visión general

El MiniAppValidation es el componente que gestiona la validación de las mini-apps. Verifica que las mini-apps cumplan con los requisitos de seguridad, estructura y compatibilidad antes de instalarlas.

## Responsabilidades

1. **Validar** estructura de mini-apps
2. **Verificar** seguridad de mini-apps
3. **Comprobar** compatibilidad con la app
4. **Gestionar** errores de validación

## Arquitectura

```
MiniAppValidation
├── StructureValidator (validador de estructura)
├── SecurityValidator (validador de seguridad)
├── CompatibilityValidator (validador de compatibilidad)
└── ErrorManager (manejo de errores)
```

## Flujo de validación

```
1. MiniAppValidation.validate(miniApp)
   └── StructureValidator.validate(miniApp)
       └── Verificar manifest.json
       └── Verificar screens/
       └── Verificar entities.yaml
       └── Verificar theme.yaml
       └── Retornar ValidationResult
   
2. SecurityValidator.validate(miniApp)
   └── Verificar hash
   └── Verificar firma
   └── Verificar permisos
   └── Retornar ValidationResult
   
3. CompatibilityValidator.validate(miniApp)
   └── Verificar minAppVersion
   └── Verificar targetAppVersion
   └── Verificar dependencias
   └── Retornar ValidationResult
   
4. ErrorManager.handle(errors)
   └── Mostrar errores al usuario
   └── Sugerir soluciones
```

## Componentes

### MiniAppValidation

```kotlin
class MiniAppValidation(
    private val structureValidator: StructureValidator,
    private val securityValidator: SecurityValidator,
    private val compatibilityValidator: CompatibilityValidator
) {
    /**
     * Valida una mini-app completa.
     */
    fun validate(miniApp: MiniApp): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        // Validar estructura
        val structureResult = structureValidator.validate(miniApp)
        errors.addAll(structureResult.errors)
        
        // Validar seguridad
        val securityResult = securityValidator.validate(miniApp)
        errors.addAll(securityResult.errors)
        
        // Validar compatibilidad
        val compatibilityResult = compatibilityValidator.validate(miniApp)
        errors.addAll(compatibilityResult.errors)
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }
    
    /**
     * Valida solo la estructura.
     */
    fun validateStructure(miniApp: MiniApp): ValidationResult {
        return structureValidator.validate(miniApp)
    }
    
    /**
     * Valida solo la seguridad.
     */
    fun validateSecurity(miniApp: MiniApp): ValidationResult {
        return securityValidator.validate(miniApp)
    }
    
    /**
     * Valida solo la compatibilidad.
     */
    fun validateCompatibility(miniApp: MiniApp): ValidationResult {
        return compatibilityValidator.validate(miniApp)
    }
}
```

### StructureValidator

```kotlin
class StructureValidator {
    
    fun validate(miniApp: MiniApp): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        // Verificar manifest.json
        if (!miniApp.hasManifest()) {
            errors.add(ValidationError(
                code = "MISSING_MANIFEST",
                message = "Mini-app missing manifest.json"
            ))
        }
        
        // Verificar screens/
        if (!miniApp.hasScreens()) {
            errors.add(ValidationError(
                code = "MISSING_SCREENS",
                message = "Mini-app missing screens directory"
            ))
        }
        
        // Verificar entities.yaml
        if (!miniApp.hasEntities()) {
            errors.add(ValidationError(
                code = "MISSING_ENTITIES",
                message = "Mini-app missing entities.yaml"
            ))
        }
        
        // Verificar theme.yaml
        if (!miniApp.hasTheme()) {
            errors.add(ValidationError(
                code = "MISSING_THEME",
                message = "Mini-app missing theme.yaml"
            ))
        }
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }
}
```

### SecurityValidator

```kotlin
class SecurityValidator {
    
    fun validate(miniApp: MiniApp): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        // Verificar hash
        if (!miniApp.hasValidHash()) {
            errors.add(ValidationError(
                code = "INVALID_HASH",
                message = "Mini-app hash verification failed"
            ))
        }
        
        // Verificar firma
        if (!miniApp.hasValidSignature()) {
            errors.add(ValidationError(
                code = "INVALID_SIGNATURE",
                message = "Mini-app signature verification failed"
            ))
        }
        
        // Verificar permisos
        if (!miniApp.hasValidPermissions()) {
            errors.add(ValidationError(
                code = "INVALID_PERMISSIONS",
                message = "Mini-app has invalid permissions"
            ))
        }
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }
}
```

### CompatibilityValidator

```kotlin
class CompatibilityValidator {
    
    fun validate(miniApp: MiniApp): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        // Verificar versión mínima
        if (!miniApp.meetsMinVersion()) {
            errors.add(ValidationError(
                code = "VERSION_TOO_OLD",
                message = "Mini-app requires newer app version"
            ))
        }
        
        // Verificar versión objetivo
        if (!miniApp.meetsTargetVersion()) {
            errors.add(ValidationError(
                code = "VERSION_MISMATCH",
                message = "Mini-app version mismatch"
            ))
        }
        
        // Verificar dependencias
        if (!miniApp.hasValidDependencies()) {
            errors.add(ValidationError(
                code = "INVALID_DEPENDENCIES",
                message = "Mini-app has invalid dependencies"
            ))
        }
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }
}
```

### ValidationResult

```kotlin
data class ValidationResult(
    val isValid: Boolean,
    val errors: List<ValidationError>
)

data class ValidationError(
    val code: String,
    val message: String,
    val severity: ErrorSeverity = ErrorSeverity.ERROR
)

enum class ErrorSeverity {
    WARNING,
    ERROR,
    CRITICAL
}
```

## Integración con MiniAppManager

```kotlin
class MiniAppManager(
    private val validation: MiniAppValidation
) {
    suspend fun install(miniAppId: String): MiniApp {
        // 1. Descargar paquete
        val packagePath = download(miniAppId)
        
        // 2. Verificar integridad
        val manifest = getManifest(miniAppId)
        if (!verifier.verify(packagePath, manifest.hash, manifest.signature)) {
            throw MiniAppException("Verification failed for $miniAppId")
        }
        
        // 3. Validar mini-app
        val validationResult = validation.validate(manifest)
        if (!validationResult.isValid) {
            throw MiniAppException("Validation failed: ${validationResult.errors.joinToString()}")
        }
        
        // 4. Instalar
        installPackage(packagePath, miniAppId)
        
        // 5. Registrar
        val miniApp = MiniApp(
            id = manifest.id,
            name = manifest.name,
            version = manifest.version,
            description = manifest.description,
            icon = manifest.icon,
            isEnabled = true
        )
        registry.register(miniApp)
        
        return miniApp
    }
}
```

## Manejo de errores

```kotlin
sealed class ValidationException(message: String) : Exception(message) {
    class InvalidStructure(message: String) : ValidationException(message)
    class InvalidSecurity(message: String) : ValidationException(message)
    class IncompatibleVersion(message: String) : ValidationException(message)
}
```

## Rendimiento

### Objetivos

- **Validación de estructura:** < 10ms
- **Validación de seguridad:** < 50ms
- **Validación de compatibilidad:** < 5ms

### Optimizaciones

1. **Validación incremental** — validar solo cambios
2. **Caché de validación** — cachear resultados
3. **Validación asíncrona** — no bloquear UI

## Seguridad

1. **Validación estricta** — esquema fijo
2. **Verificación de hash** — SHA-256
3. **Verificación de firma** — ECDSA
4. **Límite de permisos** — solo permisos declarados

## Próximos pasos

1. Implementar `MiniAppValidation`
2. Implementar `StructureValidator`
3. Implementar `SecurityValidator`
4. Implementar `CompatibilityValidator`
5. Integrar con `MiniAppManager`
6. Tests unitarios
