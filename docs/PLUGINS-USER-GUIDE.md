# User Guide: Factory Plugins

## What are factory plugins?

Factory plugins are modules compiled into the APK that bring complete, ready-to-use functionality. You only need to declare them in `app.yaml` and you get all the functionality without writing code.

## Quick start

### 1. Declare plugins in app.yaml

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

### 2. Compile the app

```bash
magec build
```

### 3. Done!

Plugin screens are available in the navigation and the actions are registered in the PluginRegistry.

## Plugin catalog

### payments

**Functionality:** Card payments, subscriptions, refunds.

**Screens:**
- `payments/checkout` - Checkout screen
- `payments/history` - Payment history

**Actions:**
- `payments.checkout` - Process payment
- `payments.refund` - Refund a payment

**Configuration:**
```yaml
- id: "payments"
  version: "1.0.0"
  source: local
  config:
    stripeKey: "pk_test_..."      # Stripe public key
    currency: "USD"               # Default currency
    environment: "test"           # test | production
```

### analytics

**Functionality:** Event analytics, usage metrics.

**Screens:**
- `analytics/dashboard` - Metrics dashboard

**Actions:**
- `analytics.track` - Track an event
- `analytics.screenView` - Track a screen view

**Configuration:**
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

**Functionality:** Push notifications, notification channels.

**Screens:**
- `push/settings` - Notification settings

**Actions:**
- `push.subscribe` - Subscribe to a topic
- `push.unsubscribe` - Unsubscribe from a topic

**Configuration:**
```yaml
- id: "push"
  version: "1.0.0"
  source: local
  config:
    provider: "fcm"               # fcm | onesignal
    defaultChannel: "general"
```

### maps

**Functionality:** Interactive maps, nearby places, routes.

**Screens:**
- `maps/map` - Interactive map
- `maps/places` - Nearby places

**Actions:**
- `maps.search` - Search places
- `maps.directions` - Get routes

**Configuration:**
```yaml
- id: "maps"
  version: "1.0.0"
  source: local
  config:
    provider: "google"            # google | mapbox
    apiKey: "secret:MAPS_API_KEY"
```

### chat

**Functionality:** Real-time chat, messages.

**Screens:**
- `chat/list` - Chat list
- `chat/room` - Chat screen

**Actions:**
- `chat.send` - Send a message
- `chat.join` - Join a room
- `chat.leave` - Leave a room

**Configuration:**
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

**Functionality:** Social login (Google, Facebook, Apple).

**Screens:**
- `social-auth/login` - Social login screen

**Actions:**
- `socialAuth.login` - Login with provider
- `socialAuth.logout` - Logout

**Configuration:**
```yaml
- id: "social-auth"
  version: "1.0.0"
  source: local
  config:
    providers: "google,apple"     # google | facebook | apple
```

### file-storage

**Functionality:** File upload/download, gallery.

**Screens:**
- `file-storage/picker` - File picker

**Actions:**
- `fileStorage.upload` - Upload a file
- `fileStorage.download` - Download a file
- `fileStorage.delete` - Delete a file

**Configuration:**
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

**Functionality:** Offline sync, conflict resolution.

**Screens:**
- `sync/status` - Sync status

**Actions:**
- `sync.now` - Sync now
- `sync.push` - Push pending changes
- `sync.pull` - Pull remote changes

**Configuration:**
```yaml
- id: "sync"
  version: "1.0.0"
  source: local
  config:
    syncInterval: "300"           # seconds
    conflictResolution: "last-write-wins"
```

### i18n

**Functionality:** Internationalization, language picker.

**Screens:**
- `i18n/settings` - Language picker

**Actions:**
- `i18n.setLanguage` - Change language

**Configuration:**
```yaml
- id: "i18n"
  version: "1.0.0"
  source: local
  config:
    languages: "en,es,fr"
    defaultLanguage: "en"
```

### theme

**Functionality:** Customizable themes, dark mode.

**Screens:**
- `theme/settings` - Theme picker

**Actions:**
- `theme.set` - Set the theme

**Configuration:**
```yaml
- id: "theme"
  version: "1.0.0"
  source: local
  config:
    dynamicColor: "true"
    defaultTheme: "system"        # light | dark | system
```

## Runtime usage

### Get the PluginRegistry

```kotlin
val registry = KoinJavaComponent.getKoin().get<PluginRegistry>()
```

### Check whether a plugin is active

```kotlin
if (registry.isActive("payments")) {
    // The payments plugin is active
}
```

### Enable/disable a plugin

```kotlin
// Disable a plugin
registry.disablePlugin("payments")

// Enable a plugin
registry.enablePlugin("analytics")
```

### Get the screens of active plugins

```kotlin
val screens = registry.activeScreens()
screens.forEach { screen ->
    println("Route: ${screen.route}, Label: ${screen.label}")
}
```

### Run a plugin action

```kotlin
scope.launch {
    val result = registry.dispatchAction(
        "payments.checkout",
        ActionInput(mapOf("amount" to 100, "currency" to "USD"))
    )
    when (result) {
        is ActionResult.Success -> {
            // Payment succeeded
        }
        is ActionResult.Error -> {
            // Payment error
        }
    }
}
```

## Best practices

1. **Declare only the needed plugins** - each plugin adds APK size
2. **Configure plugins correctly** - read each plugin's documentation
3. **Verify activation before use** - use `registry.isActive(pluginId)`
4. **Handle action errors** - actions can fail
5. **Use the app theme** - plugins honor the configured theme

## Troubleshooting

### The plugin does not appear in the navigation

1. Check that the plugin is declared in `app.yaml`
2. Check that `enabledByDefault` is `true` or that it is enabled at runtime
3. Check that the plugin has registered screens

### The plugin action fails

1. Check that the plugin is active: `registry.isActive(pluginId)`
2. Check that the action is registered: `registry.getAction(actionId)`
3. Check the input parameters

### The plugin does not compile

1. Check that the plugin exists in the catalog
2. Check that the version is correct
3. Check that the configuration is valid

## Full example

See `docs/PLUGIN-EXAMPLE.yaml` for a full example with all plugins.
