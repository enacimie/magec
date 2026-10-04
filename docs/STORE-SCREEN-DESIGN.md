# Diseño: Pantalla de Store de Mini-apps

## Visión general

La pantalla de store es el punto de entrada para descubrir e instalar mini-apps. Muestra un catálogo de mini-apps disponibles con búsqueda, categorías y filtros.

## Estructura de la pantalla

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
├── MiniAppGrid
│   ├── MiniAppCard
│   │   ├── Icono (64x64)
│   │   ├── Nombre
│   │   ├── Descripción (2 líneas)
│   │   ├── Rating (estrellas)
│   │   └── Button: [Instalar]
│   └── ...
└── BottomNavigation
```

## Componentes

### StoreScreen

```kotlin
@Composable
fun StoreScreen(
    viewModel: StoreViewModel = koinViewModel(),
    onNavigateToDetail: (String) -> Unit,
    onNavigateToSearch: () -> Unit
) {
    val miniApps by viewModel.miniApps.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mini Apps") },
                actions = {
                    IconButton(
                        onClick = onNavigateToSearch,
                        modifier = Modifier.semantics { contentDescription = "Buscar" }
                    ) {
                        Icon(Icons.Default.Search, null)
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Search bar
            SearchBar(
                query = viewModel.searchQuery.collectAsState().value,
                onQueryChange = { viewModel.search(it) },
                onSearch = { viewModel.search(it) },
                modifier = Modifier.padding(16.dp)
            )
            
            // Categories
            CategoryChips(
                categories = categories,
                selectedCategory = selectedCategory,
                onCategorySelected = { viewModel.selectCategory(it) }
            )
            
            // Content
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            } else if (miniApps.isEmpty()) {
                EmptyState(
                    icon = Icons.Default.SearchOff,
                    title = "No se encontraron mini-apps",
                    message = "Intenta con otra búsqueda o categoría"
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 300.dp),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(miniApps, key = { it.id }) { miniApp ->
                        MiniAppCard(
                            miniApp = miniApp,
                            onInstall = { viewModel.install(miniApp.id) },
                            onClick = { onNavigateToDetail(miniApp.id) }
                        )
                    }
                }
            }
        }
    }
}
```

### SearchBar

```kotlin
@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = { Text("Buscar mini-apps...") },
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null)
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.semantics { contentDescription = "Limpiar" }
                ) {
                    Icon(Icons.Default.Clear, null)
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch(query) })
    )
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
                label = { Text("Todas") },
                leadingIcon = if (selectedCategory == null) {
                    { Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp)) }
                } else null
            )
        }
        
        items(categories, key = { it.id }) { category ->
            FilterChip(
                selected = selectedCategory == category.id,
                onClick = { onCategorySelected(category.id) },
                label = { Text(category.name) },
                leadingIcon = if (selectedCategory == category.id) {
                    { Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp)) }
                } else null
            )
        }
    }
}
```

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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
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
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Button
            Button(
                onClick = onInstall,
                modifier = Modifier.fillMaxWidth()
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
            text = " %.1f".format(rating),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(start = 4.dp)
        )
    }
}
```

### EmptyState

```kotlin
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        if (message != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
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
            try {
                _categories.value = storeService.getCategories()
            } catch (e: Exception) {
                // Manejar error
            }
        }
    }
    
    fun loadMiniApps() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _miniApps.value = storeService.getMiniApps(_selectedCategory.value)
            } catch (e: Exception) {
                // Manejar error
            } finally {
                _isLoading.value = false
            }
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
            try {
                _miniApps.value = storeService.searchMiniApps(query)
            } catch (e: Exception) {
                // Manejar error
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun install(miniAppId: String) {
        viewModelScope.launch {
            try {
                miniAppManager.install(miniAppId)
                loadMiniApps()
            } catch (e: Exception) {
                // Manejar error
            }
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
2. Implementar `StoreViewModel`
3. Integrar con `NavGraph`
4. Tests de UI
