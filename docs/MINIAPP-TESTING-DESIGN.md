# Testing Strategy: Mini-apps

## Visión general

Estrategia de testing para el sistema de mini-apps de Magec (Fase 2). Cubre tests unitarios, de integración y end-to-end.

## Niveles de testing

```
┌─────────────────────────────────────────────────────────────────────┐
│                         E2E Tests                                   │
│  (flujo completo: descarga → instalación → uso → desinstalación)    │
└─────────────────────────────────────────────────────────────────────┘
                                ▲
┌─────────────────────────────────────────────────────────────────────┐
│                     Integration Tests                                │
│  (MiniAppManager + MiniAppInterpreter + MiniAppRegistry)            │
└─────────────────────────────────────────────────────────────────────┘
                                ▲
┌─────────────────────────────────────────────────────────────────────┐
│                       Unit Tests                                     │
│  (cada componente en aislamiento)                                   │
└─────────────────────────────────────────────────────────────────────┘
```

## 1. Unit tests

### MiniAppManager

| Test | Descripción |
|------|-------------|
| `download_valid_miniapp` | Descarga un paquete válido |
| `download_invalid_url` | Maneja URL inválida |
| `download_network_error` | Maneja error de red |
| `verify_valid_hash` | Verifica hash correcto |
| `verify_invalid_hash` | Rechaza hash incorrecto |
| `install_valid_package` | Instala paquete válido |
| `install_invalid_package` | Rechaza paquete inválido |
| `uninstall_installed` | Desinstala mini-app |
| `uninstall_not_installed` | Maneja mini-app no instalada |
| `update_installed` | Actualiza mini-app |
| `isInstalled_true` | Detecta mini-app instalada |
| `isInstalled_false` | Detecta mini-app no instalada |

### MiniAppInterpreter

| Test | Descripción |
|------|-------------|
| `load_valid_screen` | Carga pantalla válida |
| `load_invalid_yaml` | Maneja YAML inválido |
| `load_missing_screen` | Maneja pantalla no encontrada |
| `parse_list_screen` | Parsea pantalla de lista |
| `parse_detail_screen` | Parsea pantalla de detalle |
| `parse_form_screen` | Parsea pantalla de formulario |
| `render_list_screen` | Renderiza pantalla de lista |
| `render_detail_screen` | Renderiza pantalla de detalle |
| `getRoutes` | Obtiene rutas de mini-app |
| `clearCache` | Limpia caché |

### MiniAppRegistry

| Test | Descripción |
|------|-------------|
| `register_miniapp` | Registra mini-app |
| `unregister_miniapp` | Desregistra mini-app |
| `toggle_miniapp` | Activa/desactiva mini-app |
| `get_miniapp` | Obtiene mini-app por ID |
| `getAll` | Obtiene todas las mini-apps |
| `getActive` | Obtiene mini-apps activas |
| `getRoutes` | Obtiene rutas |
| `isInstalled_true` | Detecta instalación |
| `isInstalled_false` | Detecta no instalación |
| `persistence` | Persiste entre sesiones |

### MiniAppVerifier

| Test | Descripción |
|------|-------------|
| `verify_hash_valid` | Verifica hash válido |
| `verify_hash_invalid` | Rechaza hash inválido |
| `verify_signature_valid` | Verifica firma válida |
| `verify_signature_invalid` | Rechaza firma inválida |
| `calculate_hash` | Calcula hash SHA-256 |

### MiniAppParser

| Test | Descripción |
|------|-------------|
| `parse_manifest` | Parsea manifest.json |
| `parse_screen_yaml` | Parsea pantalla YAML |
| `parse_entities_yaml` | Parsea entidades YAML |
| `parse_theme_yaml` | Parsea tema YAML |
| `invalid_manifest` | Rechaza manifest inválido |

## 2. Integration tests

### Flujo de instalación

```kotlin
@Test
fun `install miniapp end to end`() = runTest {
    // Given
    val manager = MiniAppManager(context, httpClient, verifier, registry, cache)
    
    // When
    val miniApp = manager.install("com.example.miniapp")
    
    // Then
    assertTrue(manager.isInstalled("com.example.miniapp"))
    assertEquals("1.0.0", miniApp.version)
    assertTrue(File(context.filesDir, "miniapps/installed/com.example.miniapp").exists())
}
```

### Flujo de renderizado

```kotlin
@Test
fun `render miniapp screen end to end`() = runTest {
    // Given
    val interpreter = MiniAppInterpreter(context, parser, renderer, cache)
    
    // When
    val screen = interpreter.load("com.example.miniapp", "home")
    
    // Then
    assertEquals(ScreenType.LIST, screen.type)
    assertEquals("Task", screen.entity)
}
```

### Flujo de navegación

```kotlin
@Test
fun `navigate miniapp screens`() = runTest {
    // Given
    val registry = MiniAppRegistry(context, storage)
    registry.register(MiniApp(id = "com.example.miniapp", isEnabled = true))
    
    // When
    val routes = registry.getRoutes()
    
    // Then
    assertTrue(routes.any { it.route == "com.example.miniapp/home" })
}
```

### Flujo de actualización

```kotlin
@Test
fun `update miniapp end to end`() = runTest {
    // Given
    manager.install("com.example.miniapp")
    
    // When
    val updated = manager.update("com.example.miniapp")
    
    // Then
    assertEquals("1.1.0", updated.version)
}
```

## 3. E2E tests

### Flujo completo

```
1. Descargar mini-app desde el store
2. Verificar integridad
3. Instalar mini-app
4. Navegar a pantalla de mini-app
5. Interactuar con la pantalla
6. Desinstalar mini-app
```

### Test de rendimiento

```
1. Medir tiempo de descarga (< 5s para 1MB)
2. Medir tiempo de verificación (< 100ms)
3. Medir tiempo de instalación (< 500ms)
4. Medir tiempo de renderizado (< 100ms)
```

### Test de seguridad

```
1. Intentar instalar paquete con hash inválido → falla
2. Intentar instalar paquete con firma inválida → falla
3. Intentar acceder a datos de otra mini-app → falla
4. Intentar ejecutar código no permitido → falla
```

## 4. Test fixtures

### Mini-app de prueba

```
test-miniapp/
├── manifest.json
├── screens/
│   ├── home.yaml
│   ├── detail.yaml
│   └── form.yaml
├── entities.yaml
└── theme.yaml
```

### manifest.json

```json
{
  "id": "com.example.test",
  "name": "Test Mini App",
  "version": "1.0.0",
  "description": "A test mini app",
  "icon": "assets/icon.png",
  "permissions": ["internet"],
  "screens": ["home", "detail", "form"],
  "entities": ["Task"]
}
```

## 5. Herramientas

| Herramienta | Uso |
|-------------|-----|
| JUnit 4 | Tests unitarios |
| MockK | Mocks |
| Turbine | Flows |
| Compose UI Test | Tests de UI |
| Robolectric | Tests de Android |
| MockWebServer | Tests de red |

## 6. Cobertura

| Componente | Objetivo |
|------------|----------|
| MiniAppManager | 90% |
| MiniAppInterpreter | 85% |
| MiniAppRegistry | 90% |
| MiniAppVerifier | 95% |
| MiniAppParser | 90% |
| UI Components | 70% |

## 7. CI/CD

```yaml
# .github/workflows/test.yml
name: Test
on: [push, pull_request]
jobs:
  test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: Run unit tests
        run: ./gradlew :runtime:test
      - name: Run integration tests
        run: ./gradlew :runtime:integrationTest
      - name: Upload coverage
        uses: codecov/codecov-action@v4
```

## Próximos pasos

1. Implementar tests unitarios
2. Implementar tests de integración
3. Implementar tests E2E
4. Configurar CI/CD
5. Medir cobertura
