# Guía de Usuario: Plugins de Fábrica

## ¿Qué son los plugins de fábrica?

Los plugins de fábrica son módulos compilados en el APK que aportan funcionalidad completa y lista para usar. Solo necesitas declararlos en `app.yaml` y obtienes toda la funcionalidad sin escribir código.

## Inicio rápido

### 1. Declarar plugins en app.yaml

```yaml
schema: "1.0"
app:
  name: "MyApp"
  id: "com.example.myapp"
  version: "1.0.0"
  versionCode: 1
  minSdk: 26
  targetSdk: "latest"

plugins:
  - id: "payments"
    version: "1.0.0"
    source: local
    config:
      stripeKey: "pk_test_..."
      currency: "USD"
  - id: "analytics"
    version: "1.0.0"
    source: local
    config:
      provider: "firebase"
```

### 2. Compilar la app

```bash
magec build
```

### 3. ¡Listo!

Las pantallas de los plugins están disponibles en la navegación y las acciones registradas en el PluginRegistry.

## Catálogo de plugins

### payments

**Funcionalidad:** Pagos con tarjeta, suscripciones, reembolsos.

**Pantallas:**
- `payments/checkout` — Pantalla de checkout
- `payments/history` — Historial de pagos

**Acciones:**
- `payments.checkout` — Procesar pago
- `payments.refund` — Reembolsar pago

**Configuración:**
```yaml
- id: "payments"
  version: "1.0.0"
  source: local
  config:
    stripeKey: "pk_test_..."      # Clave pública de Stripe
    currency: "USD"               # Moneda por defecto
    environment: "test"           # test | production
```

### analytics

**Funcionalidad:** Analítica de eventos, métricas de uso.

**Pantallas:**
- `analytics/dashboard` — Dashboard de métricas

**Acciones:**
- `analytics.track` — Registrar evento
- `analytics.screenView` — Registrar vista de pantalla

**Configuración:**
```yaml
- id: "analytics"
  version: "1.0.0"
  source: local
  config:
    provider: "firebase"          # firebase | mixpanel
    trackScreenViews: "true"
    trackEvents: "true"
```

### push

**Funcionalidad:** Notificaciones push, canales de notificación.

**Pantallas:**
- `push/settings` — Configuración de notificaciones

**Acciones:**
- `push.subscribe` — Suscribirse a topic
- `push.unsubscribe` — Desuscribirse de topic

**Configuración:**
```yaml
- id: "push"
  version: "1.0.0"
  source: local
  config:
    provider: "fcm"               # fcm | onesignal
    defaultChannel: "general"
```

### maps

**Funcionalidad:** Mapas interactivos, lugares cercanos, rutas.

**Pantallas:**
- `maps/map` — Mapa interactivo
- `maps/places` — Lugares cercanos

**Acciones:**
- `maps.search` — Buscar lugares
- `maps.directions` — Obtener rutas

**Configuración:**
```yaml
- id: "maps"
  version: "1.0.0"
  source: local
  config:
    provider: "google"            # google | mapbox
    apiKey: "secret:MAPS_API_KEY"
```

### chat

**Funcionalidad:** Chat en tiempo real, mensajes.

**Pantallas:**
- `chat/list` — Lista de chats
- `chat/room` — Pantalla de chat

**Acciones:**
- `chat.send` — Enviar mensaje
- `chat.join` — Unirse a sala
- `chat.leave` — Salir de sala

**Configuración:**
```yaml
- id: "chat"
  version: "1.0.0"
  source: local
  config:
    websocketUrl: "wss://..."
    reconnectInterval: "5000"
    maxReconnectAttempts: "10"
```

### social-auth

**Funcionalidad:** Login social (Google, Facebook, Apple).

**Pantallas:**
- `social-auth/login` — Pantalla de login social

**Acciones:**
- `socialAuth.login` — Login con proveedor
- `socialAuth.logout` — Logout

**Configuración:**
```yaml
- id: "social-auth"
  version: "1.0.0"
  source: local
  config:
    providers: "google,apple"     # google | facebook | apple
```

### file-storage

**Funcionalidad:** Subida/descarga de archivos, galería.

**Pantallas:**
- `file-storage/picker` — Selector de archivos

**Acciones:**
- `fileStorage.upload` — Subir archivo
- `fileStorage.download` — Descargar archivo
- `fileStorage.delete` — Eliminar archivo

**Configuración:**
```yaml
- id: "file-storage"
  version: "1.0.0"
  source: local
  config:
    provider: "s3"                # s3 | firebase
    bucket: "my-bucket"
    region: "us-east-1"
    maxFileSize: "10485760"       # 10MB
```

### sync

**Funcionalidad:** Sincronización offline, resolución de conflictos.

**Pantallas:**
- `sync/status` — Estado de sincronización

**Acciones:**
- `sync.now` — Sincronizar ahora
- `sync.push` — Enviar cambios pendientes
- `sync.pull` — Recibir cambios remotos

**Configuración:**
```yaml
- id: "sync"
  version: "1.0.0"
  source: local
  config:
    syncInterval: "300"           # segundos
    conflictResolution: "last-write-wins"
```

### i18n

**Funcionalidad:** Internacionalización, selector de idioma.

**Pantallas:**
- `i18n/settings` — Selector de idioma

**Acciones:**
- `i18n.setLanguage` — Cambiar idioma

**Configuración:**
```yaml
- id: "i18n"
  version: "1.0.0"
  source: local
  config:
    languages: "en,es,fr"
    defaultLanguage: "en"
```

### theme

**Funcionalidad:** Temas personalizables, modo oscuro.

**Pantallas:**
- `theme/settings` — Selector de tema

**Acciones:**
- `theme.set` — Establecer tema

**Configuración:**
```yaml
- id: "theme"
  version: "1.0.0"
  source: local
  config:
    dynamicColor: "true"
    defaultTheme: "system"        # light | dark | system
```

## Uso en runtime

### Obtener el PluginRegistry

```kotlin
val registry = KoinJavaComponent.getKoin().get<PluginRegistry>()
```

### Verificar si un plugin está activo

```kotlin
if (registry.isActive("payments")) {
    // El plugin de pagos está activo
}
```

### Activar/desactivar un plugin

```kotlin
// Desactivar un plugin
registry.disablePlugin("payments")

// Activar un plugin
registry.enablePlugin("analytics")
```

### Obtener pantallas de plugins activos

```kotlin
val screens = registry.activeScreens()
screens.forEach { screen ->
    println("Route: ${screen.route}, Label: ${screen.label}")
}
```

### Ejecutar una acción de plugin

```kotlin
scope.launch {
    val result = registry.dispatchAction(
        "payments.checkout",
        ActionInput(mapOf("amount" to 100, "currency" to "USD"))
    )
    when (result) {
        is ActionResult.Success -> {
            // Pago exitoso
        }
        is ActionResult.Error -> {
            // Error en el pago
        }
    }
}
```

## Mejores prácticas

1. **Declarar solo los plugins necesarios** — cada plugin añade tamaño al APK
2. **Configurar plugins correctamente** — revisar la documentación de cada plugin
3. **Verificar activación antes de usar** — usar `registry.isActive(pluginId)`
4. **Manejar errores de acciones** — las acciones pueden fallar
5. **Usar el tema de la app** — los plugins respetan el tema configurado

## Solución de problemas

### El plugin no aparece en la navegación

1. Verificar que el plugin está declarado en `app.yaml`
2. Verificar que `enabledByDefault` es `true` o que se activa en runtime
3. Verificar que el plugin tiene pantallas registradas

### La acción del plugin falla

1. Verificar que el plugin está activo: `registry.isActive(pluginId)`
2. Verificar que la acción está registrada: `registry.getAction(actionId)`
3. Verificar los parámetros de entrada

### El plugin no compila

1. Verificar que el plugin existe en el catálogo
2. Verificar que la versión es correcta
3. Verificar que la configuración es válida

## Ejemplo completo

Ver `docs/PLUGIN-EXAMPLE.yaml` para un ejemplo completo con todos los plugins.
