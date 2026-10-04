# Diseño: MiniAppSpacer

## Visión general

El MiniAppSpacer es el componente que gestiona los espaciadores de las mini-apps. Proporciona espacio vacío entre elementos de la UI.

## Responsabilidades

1. **Renderizar** espaciadores definidos en YAML
2. **Gestionar** tamaño de espaciador
3. **Mostrar** espaciadores con estilos
4. **Personalizar** según el contexto

## Arquitectura

```
MiniAppSpacer
├── SpacerRenderer (renderizador de espaciadores)
├── SpacerSizeManager (gestor de tamaños)
└── SpacerStyleManager (gestor de estilos)
```

## Flujo de espaciador

```
1. MiniAppSpacer.render(config)
   └── SpacerRenderer.render(config)
       └── Aplicar tamaño
       └── Aplicar estilo
       └── Retornar SpacerView
```

## Componentes

### MiniAppSpacer

```kotlin
class MiniAppSpacer(
    private val renderer: SpacerRenderer,
    private val sizeManager: SpacerSizeManager,
    private val styleManager: SpacerStyleManager
) {
    /**
     * Renderiza un espaciador.
     */
    @Composable
    fun Render(config: SpacerConfig? = null) {
        renderer.Render(config)
    }
    
    /**
     * Obtiene el tamaño del espaciador.
     */
    fun getSize(config: SpacerConfig?): Dp {
        return sizeManager.getSize(config)
    }
    
    /**
     * Obtiene el estilo del espaciador.
     */
    fun getStyle(config: SpacerConfig?): SpacerStyle {
        return styleManager.getStyle(config)
    }
}

data class SpacerConfig(
    val width: Dp? = null,
    val height: Dp? = null,
    val size: SpacerSize = SpacerSize.MEDIUM
)

enum class SpacerSize {
    XS,
    SM,
    MD,
    LG,
    XL
}

enum class SpacerStyle {
    HORIZONTAL,
    VERTICAL,
    BOTH
}
```

### SpacerRenderer

```kotlin
class SpacerRenderer {
    
    @Composable
    fun Render(config: SpacerConfig?) {
        val width = config?.width ?: getSize(config?.size ?: SpacerSize.MEDIUM)
        val height = config?.height ?: getSize(config?.size ?: SpacerSize.MEDIUM)
        
        Spacer(
            modifier = Modifier
                .width(width)
                .height(height)
        )
    }
    
    private fun getSize(size: SpacerSize): Dp {
        return when (size) {
            SpacerSize.XS -> 4.dp
            SpacerSize.SM -> 8.dp
            SpacerSize.MD -> 16.dp
            SpacerSize.LG -> 24.dp
            SpacerSize.XL -> 32.dp
        }
    }
}
```

### SpacerSizeManager

```kotlin
class SpacerSizeManager {
    
    fun getSize(config: SpacerConfig?): Dp {
        return config?.height ?: 16.dp
    }
}
```

### SpacerStyleManager

```kotlin
class SpacerStyleManager {
    
    fun getStyle(config: SpacerConfig?): SpacerStyle {
        return SpacerStyle.BOTH
    }
}
```

## Integración con UI

```kotlin
@Composable
fun SpacerScreen(
    viewModel: SpacerViewModel = koinViewModel()
) {
    val config by viewModel.config.collectAsState()
    
    MiniAppSpacer.Render(config)
}
```

## Manejo de errores

```kotlin
sealed class SpacerException(message: String) : Exception(message) {
    class InvalidConfig(message: String) : SpacerException(message)
    class RenderFailed(message: String) : SpacerException(message)
}
```

## Rendimiento

### Objetivos

- **Renderizado:** < 16ms

### Optimizaciones

1. **Caché de configuración** — configuración en memoria
2. **Renderizado eficiente** — renderizar solo cambios

## Seguridad

1. **Validación de configuración** — configuración válida
2. **Tamaño válido** — tamaño >= 0

## Próximos pasos

1. Implementar `MiniAppSpacer`
2. Implementar `SpacerRenderer`
3. Implementar `SpacerSizeManager`
4. Implementar `SpacerStyleManager`
5. Tests unitarios
