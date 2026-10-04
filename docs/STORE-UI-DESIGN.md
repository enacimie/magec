# Diseño: Interfaz de Usuario del Store

## Visión general

La interfaz de usuario del store permite a los usuarios descubrir, explorar e instalar mini-apps. Es una experiencia similar a una app store pero integrada dentro de la app Magec.

## Pantallas

### 1. StoreScreen (catálogo)

```
StoreScreen
├── AppBar
│   ├── Title: "Mini Apps"
│   └── Actions: [Buscar, Categorías]
├── SearchBar
│   └── Input: "Buscar mini-apps..."
├── CategoryChips
│   ├── Chip: "Todas"
│   ├── Chip: "Productividad"
│   ├── Chip: "Utilidades"
│   └── ...
├── MiniAppList
│   ├── MiniAppCard
│   │   ├── Icono (64x64)
│   │   ├── Nombre
│   │   ├── Descripción (2 líneas)
│   │   ├── Rating (estrellas)
│   │   └── Button: [Instalar]
│   └── ...
└── BottomNavigation
```

### 2. MiniAppDetailScreen (detalle)

```
MiniAppDetailScreen
├── AppBar
│   ├── Back
│   └── Title: {name}
├── Header
│   ├── Icono (96x96)
│   ├── Nombre
│   ├── Autor
│   ├── Rating (estrellas + número)
│   └── Button: [Instalar/Actualizar/Desinstalar]
├── Screenshots (horizontal scroll)
│   ├── Screenshot 1
│   ├── Screenshot 2
│   └── ...
├── Descripción
│   └── Text: {longDescription}
├── Información
│   ├── Versión: {version}
│   ├── Tamaño: {size}
│   ├── Categoría: {category}
│   ├── Licencia: {license}
│   └── Actualizado: {updatedAt}
└── Reviews (opcional)
    └── ...
```

### 3. SearchScreen (búsqueda)

```
SearchScreen
├── AppBar
│   ├── Back
│   └── SearchInput
├── SearchResults
│   ├── MiniAppCard
│   └── ...
└── EmptyState
    └── "No se encontraron resultados"
```

## Componentes

### MiniAppCard

```kotlin
@Composable
fun MiniAppCard(
    miniApp: MiniAppInfo,
    onInstall: () -> Unit,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icono
            AsyncImage(
                model = miniApp.icon,
                contentDescription = miniApp.name,
                modifier = Modifier.size(64.dp)
            )
            
            Spacer(modifier = Modifier.width(16.dp))
            
            // Info
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = miniApp.name,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = miniApp.description,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                RatingBar(rating = miniApp.rating)
            }
            
            // Button
            Button(
                onClick = onInstall,
                modifier = Modifier.padding(start = 8.dp)
            ) {
                Text("Instalar")
            }
        }
    }
}
```

### RatingBar

```kotlin
@Composable
fun RatingBar(
    rating: Float,
    maxRating: Int = 5
) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(maxRating) { index ->
            Icon(
                imageVector = if (index < rating.toInt()) Icons.Default.Star else Icons.Default.StarBorder,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Text(
            text = " $rating",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}
```

### CategoryChips

```kotlin
@Composable
fun CategoryChips(
    categories: List<CategoryInfo>,
    selectedCategory: String?,
    onCategorySelected: (String?) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { onCategorySelected(null) },
                label = { Text("Todas") }
            )
        }
        
        items(categories) { category ->
            FilterChip(
                selected = selectedCategory == category.id,
                onClick = { onCategorySelected(category.id) },
                label = { Text(category.name) }
            )
        }
    }
}
```

### InstallButton

```kotlin
@Composable
fun InstallButton(
    state: InstallState,
    onInstall: () -> Unit,
    onUpdate: () -> Unit,
    onUninstall: () -> Unit
) {
    when (state) {
        InstallState.NOT_INSTALLED -> {
            Button(
                onClick = onInstall,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Instalar")
            }
        }
        InstallState.INSTALLED -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onUninstall,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Desinstalar")
                }
                Button(
                    onClick = onUpdate,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Actualizar")
                }
            }
        }
        InstallState.UPDATING -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onUninstall,
                    modifier = Modifier.weight(1f),
                    enabled = false
                ) {
                    Text("Desinstalar")
                }
                Button(
                    onClick = { },
                    modifier = Modifier.weight(1f),
                    enabled = false
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Actualizando...")
                }
            }
        }
    }
}

enum class InstallState {
    NOT_INSTALLED,
    INSTALLED,
    UPDATING
}
```

## ViewModel

```kotlin
class StoreViewModel(
    private val storeService: StoreService,
    private val miniAppManager: MiniAppManager
) : ViewModel() {
    
    private val _miniApps = MutableStateFlow<List<MiniAppInfo>>(emptyList())
    val miniApps: StateFlow<List<MiniAppInfo>> = _miniApps.asStateFlow()
    
    private val _categories = MutableStateFlow<List<CategoryInfo>>(emptyList())
    val categories: StateFlow<List<CategoryInfo>> = _categories.asStateFlow()
    
    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory: StateFlow<String?> = _selectedCategory.asStateFlow()
    
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    init {
        loadCategories()
        loadMiniApps()
    }
    
    fun loadCategories() {
        viewModelScope.launch {
            _categories.value = storeService.getCategories()
        }
    }
    
    fun loadMiniApps() {
        viewModelScope.launch {
            _isLoading.value = true
            _miniApps.value = storeService.getMiniApps(_selectedCategory.value)
            _isLoading.value = false
        }
    }
    
    fun selectCategory(categoryId: String?) {
        _selectedCategory.value = categoryId
        loadMiniApps()
    }
    
    fun search(query: String) {
        _searchQuery.value = query
        viewModelScope.launch {
            _isLoading.value = true
            _miniApps.value = storeService.searchMiniApps(query)
            _isLoading.value = false
        }
    }
    
    fun install(miniAppId: String) {
        viewModelScope.launch {
            miniAppManager.install(miniAppId)
            loadMiniApps()
        }
    }
    
    fun uninstall(miniAppId: String) {
        viewModelScope.launch {
            miniAppManager.uninstall(miniAppId)
            loadMiniApps()
        }
    }
    
    fun update(miniAppId: String) {
        viewModelScope.launch {
            miniAppManager.update(miniAppId)
            loadMiniApps()
        }
    }
}
```

## Navegación

```kotlin
NavHost(...) {
    // Store
    composable("store") { StoreScreen() }
    composable("store/search") { SearchScreen() }
    composable("store/miniapp/{id}") { MiniAppDetailScreen() }
    
    // Plugins
    composable("plugins") { PluginsScreen() }
    
    // App screens
    composable("home") { HomeScreen(...) }
}
```

## Accesibilidad

- Todos los botones tienen `contentDescription`
- Los iconos tienen `contentDescription`
- El estado de carga se anuncia con `liveRegion`
- Los touch targets son ≥ 48dp
- El contraste cumple WCAG AAA

## Próximos pasos

1. Implementar `StoreScreen`
2. Implementar `MiniAppDetailScreen`
3. Implementar `SearchScreen`
4. Implementar `StoreViewModel`
5. Tests de UI
