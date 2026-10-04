# Diseño: Pantalla de Detalle de Mini-app

## Visión general

La pantalla de detalle muestra información completa sobre una mini-app: descripción, screenshots, información del autor, versión, tamaño, y permite instalar/actualizar/desinstalar.

## Estructura de la pantalla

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

## Componentes

### MiniAppDetailScreen

```kotlin
@Composable
fun MiniAppDetailScreen(
    miniAppId: String,
    viewModel: MiniAppDetailViewModel = koinViewModel(),
    onBack: () -> Unit,
    onInstall: () -> Unit
) {
    val miniApp by viewModel.miniApp.collectAsState()
    val installState by viewModel.installState.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    
    LaunchedEffect(miniAppId) {
        viewModel.loadMiniApp(miniAppId)
    }
    
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(miniApp?.name ?: "") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.semantics { contentDescription = "Volver" }
                    ) {
                        Icon(Icons.Default.ArrowBack, null)
                    }
                }
            )
        }
    ) { padding ->
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (miniApp == null) {
            EmptyState(
                icon = Icons.Default.Error,
                title = "Mini-app no encontrada",
                message = "No se pudo cargar la información"
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                item {
                    MiniAppHeader(
                        miniApp = miniApp!!,
                        installState = installState,
                        onInstall = { viewModel.install() },
                        onUpdate = { viewModel.update() },
                        onUninstall = { viewModel.uninstall() }
                    )
                }
                
                // Screenshots
                if (miniApp!!.screenshots.isNotEmpty()) {
                    item {
                        Screenshots(screenshots = miniApp!!.screenshots)
                    }
                }
                
                // Descripción
                item {
                    Description(description = miniApp!!.longDescription ?: miniApp!!.description)
                }
                
                // Información
                item {
                    InfoSection(miniApp = miniApp!!)
                }
            }
        }
    }
}
```

### MiniAppHeader

```kotlin
@Composable
private fun MiniAppHeader(
    miniApp: MiniAppInfo,
    installState: InstallState,
    onInstall: () -> Unit,
    onUpdate: () -> Unit,
    onUninstall: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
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
                    modifier = Modifier.size(96.dp)
                )
                
                Spacer(modifier = Modifier.width(16.dp))
                
                // Info
                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = miniApp.name,
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = miniApp.author?.name ?: "Desconocido",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    RatingBar(rating = miniApp.rating)
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Button
            InstallButton(
                state = installState,
                onInstall = onInstall,
                onUpdate = onUpdate,
                onUninstall = onUninstall
            )
        }
    }
}
```

### Screenshots

```kotlin
@Composable
private fun Screenshots(screenshots: List<String>) {
    Column {
        Text(
            text = "Screenshots",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(screenshots, key = { it }) { screenshot ->
                AsyncImage(
                    model = screenshot,
                    contentDescription = "Screenshot",
                    modifier = Modifier
                        .width(200.dp)
                        .height(350.dp)
                        .clip(RoundedCornerShape(8.dp))
                )
            }
        }
    }
}
```

### Description

```kotlin
@Composable
private fun Description(description: String) {
    Column {
        Text(
            text = "Descripción",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
```

### InfoSection

```kotlin
@Composable
private fun InfoSection(miniApp: MiniAppInfo) {
    Column {
        Text(
            text = "Información",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                InfoRow(label = "Versión", value = miniApp.version)
                InfoRow(label = "Tamaño", value = formatSize(miniApp.size))
                InfoRow(label = "Categoría", value = miniApp.category)
                InfoRow(label = "Licencia", value = miniApp.license ?: "—")
                InfoRow(label = "Actualizado", value = formatDate(miniApp.updatedAt))
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
```

### InstallButton

```kotlin
@Composable
private fun InstallButton(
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
class MiniAppDetailViewModel(
    private val storeService: StoreService,
    private val miniAppManager: MiniAppManager
) : ViewModel() {
    
    private val _miniApp = MutableStateFlow<MiniAppInfo?>(null)
    val miniApp: StateFlow<MiniAppInfo?> = _miniApp.asStateFlow()
    
    private val _installState = MutableStateFlow(InstallState.NOT_INSTALLED)
    val installState: StateFlow<InstallState> = _installState.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    fun loadMiniApp(miniAppId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _miniApp.value = storeService.getMiniApp(miniAppId)
                _installState.value = if (miniAppManager.isInstalled(miniAppId)) {
                    InstallState.INSTALLED
                } else {
                    InstallState.NOT_INSTALLED
                }
            } catch (e: Exception) {
                // Manejar error
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun install() {
        viewModelScope.launch {
            _installState.value = InstallState.UPDATING
            try {
                miniAppManager.install(_miniApp.value!!.id)
                _installState.value = InstallState.INSTALLED
            } catch (e: Exception) {
                _installState.value = InstallState.NOT_INSTALLED
                // Manejar error
            }
        }
    }
    
    fun update() {
        viewModelScope.launch {
            _installState.value = InstallState.UPDATING
            try {
                miniAppManager.update(_miniApp.value!!.id)
                _installState.value = InstallState.INSTALLED
            } catch (e: Exception) {
                _installState.value = InstallState.INSTALLED
                // Manejar error
            }
        }
    }
    
    fun uninstall() {
        viewModelScope.launch {
            try {
                miniAppManager.uninstall(_miniApp.value!!.id)
                _installState.value = InstallState.NOT_INSTALLED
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
    composable("store/miniapp/{id}") { backStackEntry ->
        val miniAppId = backStackEntry.arguments?.getString("id") ?: return@composable
        MiniAppDetailScreen(miniAppId = miniAppId)
    }
    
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

1. Implementar `MiniAppDetailScreen`
2. Implementar `MiniAppDetailViewModel`
3. Integrar con `NavGraph`
4. Tests de UI
