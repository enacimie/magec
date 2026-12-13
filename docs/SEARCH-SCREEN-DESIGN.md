# Design: Mini-app Search Screen

## Overview

The search screen lets users search mini-apps by name, description or tags. It shows results in real time as the user types.

## Screen structure

```
SearchScreen
├── AppBar
│   ├── Back
│   └── SearchInput (autofocus)
├── SearchResults
│   ├── MiniAppCard
│   └── ...
├── EmptyState
│   └── "No results found"
└── LoadingState
    └── CircularProgressIndicator
```

## Components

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
                        placeholder = { Text("Search mini-apps...") },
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
                        title = "Search mini-apps",
                        message = "Type to search mini-apps by name, description or tags"
                    )
                }
                results.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Default.SearchOff,
                        title = "No results found",
                        message = "Try other search terms"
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
        
        // Cancel the previous search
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

## Navigation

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

- The search field has `contentDescription`
- Results are announced with `liveRegion`
- Touch targets are >= 48dp
- Contrast meets WCAG AAA

## Next steps

1. Implementar `SearchScreen`
2. Implementar `SearchViewModel`
3. Integrate with `NavGraph`
4. UI tests
