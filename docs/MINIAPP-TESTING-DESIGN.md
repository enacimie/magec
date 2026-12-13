# Testing Strategy: Mini-apps

## Overview

Testing strategy for the Magec mini-app system (Phase 2). Covers unit, integration and end-to-end tests.

## testing Niveles

```
┌─────────────────────────────────────────────────────────────────────┐
│                         E2E Tests                                   │
│  (full flow: download -> install -> use -> uninstall)              │
└─────────────────────────────────────────────────────────────────────┘
                                ▲
┌─────────────────────────────────────────────────────────────────────┐
│                     Integration Tests                                │
│  (MiniAppManager + MiniAppInterpreter + MiniAppRegistry)            │
└─────────────────────────────────────────────────────────────────────┘
                                ▲
┌─────────────────────────────────────────────────────────────────────┐
│                       Unit Tests                                     │
│  (each component in isolation)                                       │
└─────────────────────────────────────────────────────────────────────┘
```

## 1. Unit tests

### MiniAppManager

| Test | Description |
|------|-------------|
| `download_valid_miniapp` | Downloads a package valid |
| `download_invalid_url` | Handles URL invalid |
| `download_network_error` | Handles network error |
| `verify_valid_hash` | Checks hash correct |
| `verify_invalid_hash` | Rejects hash incorrect |
| `install_valid_package` | Installs package valid |
| `install_invalid_package` | Rejects package invalid |
| `uninstall_installed` | Uninstalls mini-app |
| `uninstall_not_installed` | Handles mini-app not installed |
| `update_installed` | Updates mini-app |
| `isInstalled_true` | Detects mini-app installed |
| `isInstalled_false` | Detects mini-app not installed |

### MiniAppInterpreter

| Test | Description |
|------|-------------|
| `load_valid_screen` | Load screen valid |
| `load_invalid_yaml` | Handles YAML invalid |
| `load_missing_screen` | Handle screen not found |
| `parse_list_screen` | Parse list screen |
| `parse_detail_screen` | Parse detail screen |
| `parse_form_screen` | Parse form screen |
| `render_list_screen` | Renders list screen |
| `render_detail_screen` | Renders detail screen |
| `getRoutes` | Returns routes mini-app |
| `clearCache` | Clears cache |

### MiniAppRegistry

| Test | Description |
|------|-------------|
| `register_miniapp` | Records mini-app |
| `unregister_miniapp` | Unregisters mini-app |
| `toggle_miniapp` | Activa/desactive mini-app |
| `get_miniapp` | Returns mini-app for ID |
| `getAll` | Returns all the mini-apps |
| `getActive` | Returns mini-apps active |
| `getRoutes` | Returns routes |
| `isInstalled_true` | Detects installation |
| `isInstalled_false` | Detects no installation |
| `persistence` | Persists between sessions |

### MiniAppVerifier

| Test | Description |
|------|-------------|
| `verify_hash_valid` | Checks hash valid |
| `verify_hash_invalid` | Rejects hash invalid |
| `verify_signature_valid` | Checks firma valid |
| `verify_signature_invalid` | Rejects firma invalid |
| `calculate_hash` | Computes hash SHA-256 |

### MiniAppParser

| Test | Description |
|------|-------------|
| `parse_manifest` | Parse manifest.json |
| `parse_screen_yaml` | Parse screen YAML |
| `parse_entities_yaml` | Parse entities YAML |
| `parse_theme_yaml` | Parse theme YAML |
| `invalid_manifest` | Rejects manifest invalid |

## 2. Integration tests

### installation Flow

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

### rendered Flow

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

### navigation Flow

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

### update Flow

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

### Flow complete

```
1. Download mini-app from store
2. Check integridad
3. Install mini-app
4. Navigate to screen mini-app
5. Interact with the screen
6. Uninstall mini-app
```

### performance Test

```
1. Measure download time (< 5s for 1MB)
2. Measure verification time (< 100ms)
3. Measure install time (< 500ms)
4. Measure render time (< 100ms)
```

### Test security

```
1. Try install package with an invalid hash → fails
2. Try install package with an invalid signature → fails
3. Try access to data from another mini-app → fails
4. Try run code not allowed → fails
```

## 4. Test fixtures

### Mini-app test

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

## 5. Tools

| Herramienta | Use |
|-------------|-----|
| JUnit 4 | Tests unitarios |
| MockK | Mocks |
| Turbine | Flows |
| Compose UI Test | UI Tests |
| Robolectric | Android Tests |
| MockWebServer | network Tests |

## 6. Coverage

| Component | Target |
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

## Next steps

1. Implement tests unitarios
2. Implement integration tests
3. Implement tests E2E
4. Configure CI/CD
5. Measure coverage
