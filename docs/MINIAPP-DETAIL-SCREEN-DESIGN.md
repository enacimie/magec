# Design: MiniAppDetailScreen

## Overview

The MiniAppDetailScreen manages the detail screens for mini-apps. It provides details entities rendered with fields customizable.

## Responsibilities

1. **Render** detail screens defined in YAML
2. **Show** the entity fields
3. **Manage** detail actions
4. **Handle** navigation relacionada

## Architecture

```
MiniAppDetailScreen
├── DetailRenderer (detail renderer)
├── FieldRenderer (field renderer)
├── ActionManager (manager actions)
└── NavigationManager (navigation manager)
```

## detail Flow

```
1. MiniAppDetailScreen.render(screen, entityId)
   └── DetailRenderer.render(screen, entityId)
       └── Get entity
       └── Render fields
       └── Apply actions
       └── Return DetailView
   
2. MiniAppDetailScreen.executeAction(action)
   └── ActionManager.execute(action)
       └── Navigate
       └── Edit
       └── Delete
       └── Sharing
```

## Components

### MiniAppDetailScreen

```kotlin
class MiniAppDetailScreen(
    private val renderer: DetailRenderer,
    private val fieldRenderer: FieldRenderer,
    private val actionManager: ActionManager,
    private val navigationManager: NavigationManager
) {
    /**
     * Renders a detail screen.
     */
    @Composable
    fun Render(screen: Screen, entityId: String) {
        renderer.Render(screen, entityId)
    }
    
    /**
     * Runs an action.
     */
    suspend fun executeAction(action: Action) {
        actionManager.execute(action)
    }
    
    /**
     * Navega to an entity relacionada.
     */
    fun navigateTo(entityId: String) {
        navigationManager.navigateTo(entityId)
    }
}
```

### DetailRenderer

```kotlin
class DetailRenderer {
    
    @Composable
    fun Render(screen: Screen, entityId: String) {
        val entity = remember(entityId) { getEntity(screen.entity, entityId) }
        
        LazyColumn {
            item {
                // Header
                DetailHeader(
                    title = entity?.get(screen.label) ?: "",
                    subtitle = entity?.get(screen.subtitle)
                )
            }
            
            items(screen.fields) { field ->
                DetailField(
                    label = field,
                    value = entity?.get(field) ?: ""
                )
            }
            
            item {
                // Actions
                DetailActions(actions = screen.actions)
            }
        }
    }
    
    private fun getEntity(entityName: String?, entityId: String): Map<String, Any>? {
        // Get storage entity
        return null
    }
}

@Composable
private fun DetailHeader(title: String, subtitle: String?) {
    Column(
        modifier = Modifier.padding(16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium
        )
        
        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

@Composable
private fun DetailField(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.width(120.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge
        )
    }
}

@Composable
private fun DetailActions(actions: List<Action>) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        actions.forEach { action ->
            Button(
                onClick = { /* Run action */ }
            ) {
                Text(action.label ?: "")
            }
        }
    }
}
```

### FieldRenderer

```kotlin
class FieldRenderer {
    
    @Composable
    fun Render(field: String, value: Any?) {
        when (value) {
            is String -> Text(value)
            is Number -> Text(value.toString())
            is Boolean -> Checkbox(checked = value, onCheckedChange = null)
            is LocalDate -> Text(value.format(DateTimeFormatter.ISO_DATE))
            is LocalDateTime -> Text(value.format(DateTimeFormatter.ISO_DATE_TIME))
            else -> Text(value?.toString() ?: "")
        }
    }
}
```

### ActionManager

```kotlin
class ActionManager(
    private val navController: NavController
) {
    suspend fun execute(action: Action) {
        when (action.type) {
            ActionType.NAVIGATE -> navController.navigate(action.route ?: "")
            ActionType.BACK -> navController.popBackStack()
            ActionType.SAVE -> { /* Save */ }
            ActionType.DELETE -> { /* Delete */ }
            ActionType.SHARE -> { /* Sharing */ }
            ActionType.OPEN_URL -> { /* Open URL */ }
        }
    }
}
```

### NavigationManager

```kotlin
class NavigationManager(
    private val navController: NavController
) {
    fun navigateTo(entityId: String) {
        navController.navigate("detail/$entityId")
    }
    
    fun goBack() {
        navController.popBackStack()
    }
}
```

## UI integration

```kotlin
@Composable
fun DetailScreen(
    viewModel: DetailViewModel = koinViewModel()
) {
    val entity by viewModel.entity.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    
    if (isLoading) {
        LoadingScreen()
    } else {
        entity?.let {
            MiniAppDetailScreen.Render(screen, it)
        }
    }
}
```

## Error handling

```kotlin
sealed class DetailException(message: String) : Exception(message) {
    class RenderFailed(message: String) : DetailException(message)
    class EntityNotFound(message: String) : DetailException(message)
    class ActionFailed(message: String) : DetailException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 50ms
- **entity loads:** < 100ms
- **Action execution:** < 10ms

### Optimizations

1. **entities cache** - entities in memory
2. **lazy loading** - load only fields visibles
3. **incremental rendering** - render only changes

## Security

1. **Validation data** - data valid
2. **HTML escape** - avoid XSS
3. **Authorization** - check read permissions

## Next steps

1. Implement `MiniAppDetailScreen`
2. Implement `DetailRenderer`
3. Implement `FieldRenderer`
4. Implement `ActionManager`
5. Implement `NavigationManager`
6. Tests unitarios
