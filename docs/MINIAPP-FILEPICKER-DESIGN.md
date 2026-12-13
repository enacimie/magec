# Design: MiniAppFilePicker

## Overview

The MiniAppFilePicker manages the files pickers for mini-apps. It provides files selection with filtering for type and preview.

## Responsibilities

1. **Render** files pickers defined in YAML
2. **Select** device files
3. **Filter** files for type
4. **Show** files preview

## Architecture

```
MiniAppFilePicker
├── FilePickerRenderer (picker renderer)
├── FileSelector (multi-select file picker)
├── FileFilter (files filteringr)
└── FilePreviewManager (preview manager)
```

## multi Flow-select file picker

```
1. MiniAppFilePicker.render(config)
   └── FilePickerRenderer.render(config)
       └── Show selection button
       └── Configure filters
       └── Return FilePickerView
   
2. MiniAppFilePicker.selectFile()
   └── FileSelector.select()
       └── Open multi-select sistema picker
       └── Filter for type
       └── Return file ruta
   
3. MiniAppFilePicker.preview(file)
   └── FilePreviewManager.preview(file)
       └── Show preview
       └── Return Boolean
```

## Components

### MiniAppFilePicker

```kotlin
class MiniAppFilePicker(
    private val renderer: FilePickerRenderer,
    private val selector: FileSelector,
    private val filter: FileFilter,
    private val previewManager: FilePreviewManager
) {
    /**
     * Renders a multi-select file picker.
     */
    @Composable
    fun Render(config: FilePickerConfig) {
        renderer.Render(config)
    }
    
    /**
     * Selects a file.
     */
    suspend fun selectFile(): String? {
        return selector.select()
    }
    
    /**
     * Filters files for type.
     */
    fun filterFiles(files: List<String>): List<String> {
        return filter.filter(files)
    }
    
    /**
     * Reveals a file preview.
     */
    @Composable
    fun Preview(file: String) {
        previewManager.Preview(file)
    }
    
    /**
     * Returns the file type.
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
            // selection Button
            Button(
                onClick = { /* Open multi-select picker */ },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Select File")
            }
            
            // Files selected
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
        // Open multi-select sistema picker
        return null
    }
    
    suspend fun selectMultiple(): List<String> {
        // Open multiselect picker
        return emptyList()
    }
}
```

### FileFilter

```kotlin
class FileFilter {
    
    fun filter(files: List<String>): List<String> {
        return files.filter { file ->
            // Filter for type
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
                // Show image
            }
            file.endsWith(".pdf") -> {
                // Show PDF
            }
            else -> {
                // Show icon generic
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

## UI integration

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

## Error handling

```kotlin
sealed class FilePickerException(message: String) : Exception(message) {
    class InvalidFile(message: String) : FilePickerException(message)
    class PermissionDenied(message: String) : FilePickerException(message)
    class StorageError(message: String) : FilePickerException(message)
}
```

## Performance

### Objetivos

- **Rendered:** < 16ms
- **Selection:** sistema Depends
- **preview:** < 100ms

### Optimizations

1. **files cache** - files in memory
2. **lazy loading** - load only when to needs
3. **efficient preview** - preview optimized

## Security

1. **file validation** - file valid
2. **size limit** - files < 10MB
3. **file type** - only types permitidos

## Next steps

1. Implement `MiniAppFilePicker`
2. Implement `FilePickerRenderer`
3. Implement `FileSelector`
4. Implement `FileFilter`
5. Implement `FilePreviewManager`
6. Tests unitarios
