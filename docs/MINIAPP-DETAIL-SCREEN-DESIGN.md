# Diseño: MiniAppDetailScreen

## Visión general

El MiniAppDetailScreen es el componente que gestiona las pantallas de detalle de las mini-apps. Proporciona renderizado de detalles de entidades con campos personalizables.

## Responsabilidades

1. **Renderizar** pantallas de detalle definidas en YAML
2. **Mostrar** campos de la entidad
3. **Gestionar** acciones de detalle
4. **Manejar** navegación relacionada

## Arquitectura

```
MiniAppDetailScreen
├── DetailRenderer (renderizador de detalles)
├── FieldRenderer (renderizador de campos)
├── ActionManager (gestor de acciones)
└── NavigationManager (gestor de navegación)
```

## Flujo de detalle

```
1. MiniAppDetailScreen.render(screen, entityId)
   └── DetailRenderer.render(screen, entityId)
       └── Obtener entidad
       └── Renderizar campos
       └── Aplicar acciones
       └── Retornar DetailView
   
2. MiniAppDetailScreen.executeAction(action)
   └── ActionManager.execute(action)
       └── Navegar
       └── Editar
       └── Eliminar
       └── Compartir
```

## Componentes

### MiniAppDetailScreen

```kotlin
class MiniAppDetailScreen(
    private val renderer: DetailRenderer,
    private val fieldRenderer: FieldRenderer,
    private val actionManager: ActionManager,
    private val navigationManager: NavigationManager
) {
    /**
     * Renderiza una pantalla de detalle.
     */
    @Composable
    fun Render(screen: Screen, entityId: String) {
        renderer.Render(screen, entityId)
    }
    
    /**
     * Ejecuta una acción.
     */
    suspend fun executeAction(action: Action) {
        actionManager.execute(action)
    }
    
    /**
     * Navega a una entidad relacionada.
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
                // Acciones
                DetailActions(actions = screen.actions)
            }
        }
    }
    
    private fun getEntity(entityName: String?, entityId: String): Map<String, Any>? {
        // Obtener entidad del almacenamiento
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
                onClick = { /* Ejecutar acción */ }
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
            ActionType.SAVE -> { /* Guardar */ }
            ActionType.DELETE -> { /* Eliminar */ }
            ActionType.SHARE -> { /* Compartir */ }
            ActionType.OPEN_URL -> { /* Abrir URL */ }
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

## Integración con UI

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

## Manejo de errores

```kotlin
sealed class DetailException(message: String) : Exception(message) {
    class RenderFailed(message: String) : DetailException(message)
    class EntityNotFound(message: String) : DetailException(message)
    class ActionFailed(message: String) : DetailException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 50ms
- **Carga de entidad:** < 100ms
- **Ejecución de acción:** < 10ms

### Optimizaciones

1. **Caché de entidades** — entidades en memoria
2. **Lazy loading** — cargar solo campos visibles
3. **Renderizado incremental** — renderizar solo cambios

## Seguridad

1. **Validación de datos** — datos válidos
2. **Escape de HTML** — evitar XSS
3. **Autorización** — verificar permisos de lectura

## Próximos pasos

1. Implementar `MiniAppDetailScreen`
2. Implementar `DetailRenderer`
3. Implementar `FieldRenderer`
4. Implementar `ActionManager`
5. Implementar `NavigationManager`
6. Tests unitarios
