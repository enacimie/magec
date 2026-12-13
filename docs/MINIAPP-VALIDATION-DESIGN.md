# Design: MiniAppValidation

## Overview

The MiniAppValidation component manages mini-app validation. It verifies that mini-apps meet the security, structure and compatibility requirements before installing them.

## Responsibilities

1. **Validate** structure of mini-apps
2. **Check** seguridad of mini-apps
3. **Check** compatibility with the app
4. **Manage** validation errors

## Architecture

```
MiniAppValidation
├── StructureValidator (validator structure)
├── SecurityValidator (validator security)
├── CompatibilityValidator (validator compatibility)
└── ErrorManager (error handling)
```

## Validation flow

```
1. MiniAppValidation.validate(miniApp)
   └── StructureValidator.validate(miniApp)
       └── Check manifest.json
       └── Check screens/
       └── Check entities.yaml
       └── Check theme.yaml
       └── Return ValidationResult
   
2. SecurityValidator.validate(miniApp)
   └── Check hash
   └── Check firma
   └── Check permissions
   └── Return ValidationResult
   
3. CompatibilityValidator.validate(miniApp)
   └── Check minAppVersion
   └── Check targetAppVersion
   └── Check dependencias
   └── Return ValidationResult
   
4. ErrorManager.handle(errors)
   └── Show errors from the user
   └── Sugerir soluciones
```

## Components

### MiniAppValidation

```kotlin
class MiniAppValidation(
    private val structureValidator: StructureValidator,
    private val securityValidator: SecurityValidator,
    private val compatibilityValidator: CompatibilityValidator
) {
    /**
     * Validates a mini-app complete.
     */
    fun validate(miniApp: MiniApp): ValidationResult {
        val errors = mutableListOf<ValidationError>()
        
        // Validate structure
        val structureResult = structureValidator.validate(miniApp)
        errors.addAll(structureResult.errors)
        
        // Validate seguridad
        val securityResult = securityValidator.validate(miniApp)
        errors.addAll(securityResult.errors)
        
        // Validate compatibility
        val compatibilityResult = compatibilityValidator.validate(miniApp)
        errors.addAll(compatibilityResult.errors)
        
        return ValidationResult(
            isValid = errors.isEmpty(),
            errors = errors
        )
    }
    
    /**
     * Validates only the structure.
     */
    fun validateStructure(miniApp: MiniApp): ValidationResult {
        return structureValidator.validate(miniApp)
    }
    
    /**
     * Validates only security.
     */
    fun validateSecurity(miniApp: MiniApp): ValidationResult {
        return securityValidator.validate(miniApp)
    }
    
    /**
     * Validates only the compatibility.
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
        
        // Check manifest.json
        if (!miniApp.hasManifest()) {
            errors.add(ValidationError(
                code = "MISSING_MANIFEST",
                message = "Mini-app missing manifest.json"
            ))
        }
        
        // Check screens/
        if (!miniApp.hasScreens()) {
            errors.add(ValidationError(
                code = "MISSING_SCREENS",
                message = "Mini-app missing screens directory"
            ))
        }
        
        // Check entities.yaml
        if (!miniApp.hasEntities()) {
            errors.add(ValidationError(
                code = "MISSING_ENTITIES",
                message = "Mini-app missing entities.yaml"
            ))
        }
        
        // Check theme.yaml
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
        
        // Check hash
        if (!miniApp.hasValidHash()) {
            errors.add(ValidationError(
                code = "INVALID_HASH",
                message = "Mini-app hash verification failed"
            ))
        }
        
        // Check firma
        if (!miniApp.hasValidSignature()) {
            errors.add(ValidationError(
                code = "INVALID_SIGNATURE",
                message = "Mini-app signature verification failed"
            ))
        }
        
        // Check permissions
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
        
        // Check minimum version
        if (!miniApp.meetsMinVersion()) {
            errors.add(ValidationError(
                code = "VERSION_TOO_OLD",
                message = "Mini-app requires newer app version"
            ))
        }
        
        // Check version target
        if (!miniApp.meetsTargetVersion()) {
            errors.add(ValidationError(
                code = "VERSION_MISMATCH",
                message = "Mini-app version mismatch"
            ))
        }
        
        // Check dependencias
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

## Integration with MiniAppManager

```kotlin
class MiniAppManager(
    private val validation: MiniAppValidation
) {
    suspend fun install(miniAppId: String): MiniApp {
        // 1. Download package
        val packagePath = download(miniAppId)
        
        // 2. Check integridad
        val manifest = getManifest(miniAppId)
        if (!verifier.verify(packagePath, manifest.hash, manifest.signature)) {
            throw MiniAppException("Verification failed for $miniAppId")
        }
        
        // 3. Validate mini-app
        val validationResult = validation.validate(manifest)
        if (!validationResult.isValid) {
            throw MiniAppException("Validation failed: ${validationResult.errors.joinToString()}")
        }
        
        // 4. Install
        installPackage(packagePath, miniAppId)
        
        // 5. Record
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

## Error handling

```kotlin
sealed class ValidationException(message: String) : Exception(message) {
    class InvalidStructure(message: String) : ValidationException(message)
    class InvalidSecurity(message: String) : ValidationException(message)
    class IncompatibleVersion(message: String) : ValidationException(message)
}
```

## Performance

### Objetivos

- **Structure validation:** < 10ms
- **Security validation:** < 50ms
- **Compatibility validation:** < 5ms

### Optimizations

1. **incremental validation** - validate only changes
2. **validation cache** - cache results
3. **asynchronous validation** - do not block the UI

## Security

1. **strict validation** - schema fixed
2. **hash verification** - SHA-256
3. **signature verification** - ECDSA
4. **Limit permissions** - only permissions declarados

## Next steps

1. Implement `MiniAppValidation`
2. Implement `StructureValidator`
3. Implement `SecurityValidator`
4. Implement `CompatibilityValidator`
5. Integrate with `MiniAppManager`
6. Tests unitarios
