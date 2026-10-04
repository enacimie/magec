# Diseño: MiniAppFilePicker

## Visión general

El MiniAppFilePicker es el componente que gestiona los selectores de archivos de las mini-apps. Proporciona selección de archivos con filtrado por tipo y vista previa.

## Responsabilidades

1. **Renderizar** selectores de archivos definidos en YAML
2. **Seleccionar** archivos del dispositivo
3. **Filtrar** archivos por tipo
4. **Mostrar** vista previa de archivos

## Arquitectura

```
MiniAppFilePicker
├── FilePickerRenderer (renderizador de selectores)
├── FileSelector (selector de archivos)
├── FileFilter (filtrador de archivos)
└── FilePreviewManager (gestor de vista previa)
```

## Flujo de selector de archivos

```
1. MiniAppFilePicker.render(config)
   └── FilePickerRenderer.render(config)
       └── Mostrar botón de selección
       └── Configurar filtros
       └── Retornar FilePickerView
   
2. MiniAppFilePicker.selectFile()
   └── FileSelector.select()
       └── Abrir selector del sistema
       └── Filtrar por tipo
       └── Retornar ruta del archivo
   
3. MiniAppFilePicker.preview(file)
   └── FilePreviewManager.preview(file)
       └── Mostrar vista previa
       └── Retornar Boolean
```

## Componentes

### MiniAppFilePicker

```kotlin
class MiniAppFilePicker(
    private val renderer: FilePickerRenderer,
    private val selector: FileSelector,
    private val filter: FileFilter,
    private val previewManager: FilePreviewManager
) {
    /**
     * Renderiza un selector de archivos.
     */
    @Composable
    fun Render(config: FilePickerConfig) {
        renderer.Render(config)
    }
    
    /**
     * Selecciona un archivo.
     */
    suspend fun selectFile(): String? {
        return selector.select()
    }
    
    /**
     * Filtra archivos por tipo.
     */
    fun filterFiles(files: List<String>): List<String> {
        return filter.filter(files)
    }
    
    /**
     * Muestra vista previa de un archivo.
     */
    @Composable
    fun Preview(file: String) {
        previewManager.Preview(file)
    }
    
    /**
     * Obtiene el tipo de archivo.
     */
    fun getFileType(file: String): FileType {
        return filter.getFileType(file)
    }
}

data class FilePickerConfig(
    val accept: List<String> = listOf("*/*"),
    val multiple: Boolean = false,
    val showPreview: Boolean = true
)

enum class FileType {
    IMAGE,
    VIDEO,
    AUDIO,
    DOCUMENT,
    OTHER
}
```

### FilePickerRenderer

```kotlin
class FilePickerRenderer {
    
    @Composable
    fun Render(config: FilePickerConfig) {
        var selectedFiles by remember { mutableStateOf<List<String>>(emptyList()) }
        
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Botón de selección
            Button(
                onClick = { /* Abrir selector */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Select File")
            }
            
            // Archivos seleccionados
            if (selectedFiles.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                
                selectedFiles.forEach { file ->
                    FileItem(
                        file = file,
                        onRemove = { selectedFiles = selectedFiles - file }
                    )
                }
            }
        }
    }
    
    @Composable
    private fun FileItem(
        file: String,
        onRemove: () -> Unit
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = getFileIcon(file),
                contentDescription = null,
                modifier = Modifier.size(24.dp)
            )
            
            Spacer(modifier = Modifier.width(8.dp))
            
            Text(
                text = file.substringAfterLast("/"),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Close, "Remove")
            }
        }
    }
    
    private fun getFileIcon(file: String): ImageVector {
        return when {
            file.endsWith(".jpg") || file.endsWith(".png") -> Icons.Default.Image
            file.endsWith(".mp4") -> Icons.Default.VideoFile
            file.endsWith(".mp3") -> Icons.Default.AudioFile
            file.endsWith(".pdf") -> Icons.Default.PictureAsPdf
            else -> Icons.Default.InsertDriveFile
        }
    }
}
```

### FileSelector

```kotlin
class FileSelector(
    private val context: Context
) {
    suspend fun select(): String? {
        // Abrir selector del sistema
        return null
    }
    
    suspend fun selectMultiple(): List<String> {
        // Abrir selector múltiple
        return emptyList()
    }
}
```

### FileFilter

```kotlin
class FileFilter {
    
    fun filter(files: List<String>): List<String> {
        return files.filter { file ->
            // Filtrar por tipo
            true
        }
    }
    
    fun getFileType(file: String): FileType {
        return when {
            file.endsWith(".jpg") || file.endsWith(".png") || file.endsWith(".gif") -> FileType.IMAGE
            file.endsWith(".mp4") || file.endsWith(".avi") || file.endsWith(".mov") -> FileType.VIDEO
            file.endsWith(".mp3") || file.endsWith(".wav") || file.endsWith(".aac") -> FileType.AUDIO
            file.endsWith(".pdf") || file.endsWith(".doc") || file.endsWith(".docx") -> FileType.DOCUMENT
            else -> FileType.OTHER
        }
    }
}
```

### FilePreviewManager

```kotlin
class FilePreviewManager {
    
    @Composable
    fun Preview(file: String) {
        when {
            file.endsWith(".jpg") || file.endsWith(".png") -> {
                // Mostrar imagen
            }
            file.endsWith(".pdf") -> {
                // Mostrar PDF
            }
            else -> {
                // Mostrar icono genérico
                Icon(
                    imageVector = Icons.Default.InsertDriveFile,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp)
                )
            }
        }
    }
}
```

## Integración con UI

```kotlin
@Composable
fun FilePickerScreen(
    viewModel: FilePickerViewModel = koinViewModel()
) {
    val selectedFiles by viewModel.selectedFiles.collectAsState()
    
    Column {
        MiniAppFilePicker.Render(FilePickerConfig())
        
        selectedFiles.forEach { file ->
            Text(text = file)
        }
    }
}
```

## Manejo de errores

```kotlin
sealed class FilePickerException(message: String) : Exception(message) {
    class InvalidFile(message: String) : FilePickerException(message)
    class PermissionDenied(message: String) : FilePickerException(message)
    class StorageError(message: String) : FilePickerException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms
- **Selección:** Depende del sistema
- **Vista previa:** < 100ms

### Optimizaciones

1. **Caché de archivos** — archivos en memoria
2. **Lazy loading** — cargar solo cuando se necesita
3. **Vista previa eficiente** — vista previa optimizada

## Seguridad

1. **Validación de archivo** — archivo válido
2. **Límite de tamaño** — archivos < 10MB
3. **Tipo de archivo** — solo tipos permitidos

## Próximos pasos

1. Implementar `MiniAppFilePicker`
2. Implementar `FilePickerRenderer`
3. Implementar `FileSelector`
4. Implementar `FileFilter`
5. Implementar `FilePreviewManager`
6. Tests unitarios
