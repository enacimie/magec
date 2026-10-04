# Performance Budget: Mini-apps

## Visión general

Presupuesto de rendimiento para el sistema de mini-apps. Define los límites de tiempo, memoria y almacenamiento que cada componente debe cumplir.

## Objetivos globales

| Métrica | Objetivo | Crítico |
|---------|----------|---------|
| Tiempo de descarga (1MB) | < 5s | < 10s |
| Tiempo de verificación | < 100ms | < 500ms |
| Tiempo de instalación | < 500ms | < 2s |
| Tiempo de renderizado | < 100ms | < 500ms |
| Uso de memoria por mini-app | < 10MB | < 50MB |
| Tamaño de mini-app | < 1MB | < 10MB |
| Tamaño de caché | < 50MB | < 100MB |

## Presupuesto por componente

### MiniAppManager

| Operación | Objetivo | Crítico |
|-----------|----------|---------|
| `download()` | < 5s | < 10s |
| `verify()` | < 100ms | < 500ms |
| `install()` | < 500ms | < 2s |
| `uninstall()` | < 200ms | < 1s |
| `update()` | < 6s | < 12s |
| `isInstalled()` | < 10ms | < 50ms |

### MiniAppInterpreter

| Operación | Objetivo | Crítico |
|-----------|----------|---------|
| `load()` | < 100ms | < 500ms |
| `parse()` | < 50ms | < 200ms |
| `render()` | < 16ms | < 50ms |
| `getRoutes()` | < 50ms | < 200ms |
| `clearCache()` | < 10ms | < 50ms |

### MiniAppRegistry

| Operación | Objetivo | Crítico |
|-----------|----------|---------|
| `register()` | < 10ms | < 50ms |
| `unregister()` | < 10ms | < 50ms |
| `toggle()` | < 10ms | < 50ms |
| `getRoutes()` | < 50ms | < 200ms |
| `persist()` | < 20ms | < 100ms |

### MiniAppVerifier

| Operación | Objetivo | Crítico |
|-----------|----------|---------|
| `verifyHash()` | < 50ms | < 200ms |
| `verifySignature()` | < 50ms | < 200ms |
| `calculateHash()` | < 30ms | < 100ms |

## Presupuesto de memoria

| Componente | Memoria | Crítico |
|------------|---------|---------|
| Pantallas en caché | < 10MB | < 30MB |
| Imágenes en caché | < 20MB | < 50MB |
| Fuentes en caché | < 5MB | < 20MB |
| Datos en memoria | < 5MB | < 20MB |
| **Total por mini-app** | **< 10MB** | **< 50MB** |

## Presupuesto de almacenamiento

| Tipo | Tamaño | Crítico |
|------|--------|---------|
| Mini-app instalada | < 1MB | < 10MB |
| Caché de mini-apps | < 5MB | < 20MB |
| Caché de imágenes | < 20MB | < 50MB |
| Caché de fuentes | < 5MB | < 10MB |
| Backups | < 10MB | < 50MB |
| **Total** | **< 50MB** | **< 100MB** |

## Presupuesto de red

| Operación | Datos | Crítico |
|-----------|-------|---------|
| Descarga de mini-app | < 1MB | < 10MB |
| Descarga de icono | < 50KB | < 200KB |
| Descarga de screenshot | < 200KB | < 1MB |
| Sincronización | < 500KB | < 5MB |
| **Por sesión** | **< 5MB** | **< 20MB** |

## Optimizaciones

### Caché

1. **LRU cache** para pantallas interpretadas (50 pantallas)
2. **LRU cache** para imágenes (50MB)
3. **LRU cache** para fuentes (10MB)
4. **Caché en disco** para paquetes (100MB)

### Lazy loading

1. **Lazy loading** de screenshots
2. **Lazy loading** de listas largas
3. **Lazy loading** de imágenes

### Compresión

1. **ZIP** con deflate para paquetes
2. **WebP** para imágenes
3. **Gzip** para respuestas HTTP

### Async

1. **Coroutines** para operaciones de I/O
2. **Flow** para datos reactivos
3. **WorkManager** para operaciones en background

## Medición

### Herramientas

| Herramienta | Uso |
|-------------|-----|
| Android Profiler | Memoria y CPU |
| Systrace | Rendimiento de UI |
| Network Profiler | Uso de red |
| Macrobenchmark | Rendimiento de arranque |

### Métricas

```kotlin
class PerformanceMetrics {
    fun measureDownload(miniAppId: String) {
        val start = System.currentTimeMillis()
        // Descargar
        val duration = System.currentTimeMillis() - start
        Log.d("Perf", "Download $miniAppId: ${duration}ms")
    }
    
    fun measureRender(screen: String) {
        val start = System.nanoTime()
        // Renderizar
        val duration = (System.nanoTime() - start) / 1_000_000
        Log.d("Perf", "Render $screen: ${duration}ms")
    }
}
```

## CI/CD

```yaml
# Benchmark en CI
- name: Run benchmarks
  run: ./gradlew :runtime:benchmark
- name: Check performance budget
  run: ./gradlew :runtime:checkPerformanceBudget
```

## Próximos pasos

1. Implementar benchmarks
2. Medir rendimiento actual
3. Optimizar componentes lentos
4. Configurar alertas de rendimiento
