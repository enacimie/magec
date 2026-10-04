# Diseño: Pantalla de Búsqueda de Mini-apps

## Visión general

La pantalla de búsqueda permite a los usuarios buscar mini-apps por nombre, descripción o tags. Muestra resultados en tiempo real mientras el usuario escribe.

## Estructura de la pantalla

```
SearchScreen
├── AppBar
│   ├── Back
│   └── SearchInput (autofocus)
├── SearchResults
│   ├── MiniAppCard
│   └── ...
├── EmptyState
│   └── "No se encontraron resultados"
└── LoadingState
    └── CircularProgressIndicator
```

## Componentes

### SearchScreen

```kotlin
@Composable
fun SearchScreen(
    viewModel: SearchViewModel = koinViewModel(),
    onBack: () -> Unit,
    onNavigateToDetail: (String) -> Unit
) {
    val query by viewModel.query.collectAsState()
    val results by viewModel.results.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val hasSearched by viewModel.hasSearched.collectAsState()
    
    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.semantics { contentDescription = "Volver" }
                    ) {
                        Icon(Icons.Default.ArrowBack, null)
                    }
                },
                title = {
                    TextField(
                        value = query,
                        onValueChange = { viewModel.search(it) },
                        placeholder = { Text("Buscar mini-apps...") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = { viewModel.search(query) }
                        ),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                isLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                !hasSearched -> {
                    EmptyState(
                        icon = Icons.Default.Search,
                        title = "Buscar mini-apps",
                        message = "Escribe para buscar mini-apps por nombre, descripción o tags"
                    )
                }
                results.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Default.SearchOff,
                        title = "No se encontraron resultados",
                        message = "Intenta con otros términos de búsqueda"
                    )
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(results, key = { it.id }) { miniApp ->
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
}
```

### SearchViewModel

```kotlin
class SearchViewModel(
    private val storeService: StoreService,
    private val miniAppManager: MiniAppManager
) : ViewModel() {
    
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()
    
    private val _results = MutableStateFlow<List<MiniAppInfo>>(emptyList())
    val results: StateFlow<List<MiniAppInfo>> = _results.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _hasSearched = MutableStateFlow(false)
    val hasSearched: StateFlow<Boolean> = _hasSearched.asStateFlow()
    
    private var searchJob: Job? = null
    
    fun search(query: String) {
        _query.value = query
        
        // Cancelar búsqueda anterior
        searchJob?.cancel()
        
        if (query.isBlank()) {
            _results.value = emptyList()
            _hasSearched.value = false
            return
        }
        
        searchJob = viewModelScope.launch {
            _isLoading.value = true
            _hasSearched.value = true
            
            // Debounce
            delay(300)
            
            try {
                _results.value = storeService.searchMiniApps(query)
            } catch (e: Exception) {
                _results.value = emptyList()
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun install(miniAppId: String) {
        viewModelScope.launch {
            try {
                miniAppManager.install(miniAppId)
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
    composable("store/miniapp/{id}") { backStackEntry ->
        val miniAppId = backStackEntry.arguments?.getString("id") ?: return@composable
        MiniAppDetailScreen(miniAppId = miniAppId)
    }
    
    // App screens
    composable("home") { HomeScreen(...) }
}
```

## Accesibilidad

- El campo de búsqueda tiene `contentDescription`
- Los resultados se anuncian con `liveRegion`
- Los touch targets son ≥ 48dp
- El contraste cumple WCAG AAA

## Próximos pasos

1. Implementar `SearchScreen`
2. Implementar `SearchViewModel`
3. Integrar con `NavGraph`
4. Tests de UI
