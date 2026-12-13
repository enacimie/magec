# Performance Budget: Mini-apps

## Overview

Performance budget for the mini-app system. It defines the time, memory and storage limits every component must meet.

## Objetivos globales

| Metric | Target | Critical |
|---------|----------|---------|
| download time (1MB) | < 5s | < 10s |
| verification time | < 100ms | < 500ms |
| install time | < 500ms | < 2s |
| render time | < 100ms | < 500ms |
| memory Use per mini-app | < 10MB | < 50MB |
| Size mini-app | < 1MB | < 10MB |
| cache Size | < 50MB | < 100MB |

## Presupuesto for component

### MiniAppManager

| Operation | Target | Critical |
|-----------|----------|---------|
| `download()` | < 5s | < 10s |
| `verify()` | < 100ms | < 500ms |
| `install()` | < 500ms | < 2s |
| `uninstall()` | < 200ms | < 1s |
| `update()` | < 6s | < 12s |
| `isInstalled()` | < 10ms | < 50ms |

### MiniAppInterpreter

| Operation | Target | Critical |
|-----------|----------|---------|
| `load()` | < 100ms | < 500ms |
| `parse()` | < 50ms | < 200ms |
| `render()` | < 16ms | < 50ms |
| `getRoutes()` | < 50ms | < 200ms |
| `clearCache()` | < 10ms | < 50ms |

### MiniAppRegistry

| Operation | Target | Critical |
|-----------|----------|---------|
| `register()` | < 10ms | < 50ms |
| `unregister()` | < 10ms | < 50ms |
| `toggle()` | < 10ms | < 50ms |
| `getRoutes()` | < 50ms | < 200ms |
| `persist()` | < 20ms | < 100ms |

### MiniAppVerifier

| Operation | Target | Critical |
|-----------|----------|---------|
| `verifyHash()` | < 50ms | < 200ms |
| `verifySignature()` | < 50ms | < 200ms |
| `calculateHash()` | < 30ms | < 100ms |

## memory Presupuesto

| Component | Memory | Critical |
|------------|---------|---------|
| Screens in cache | < 10MB | < 30MB |
| Images in cache | < 20MB | < 50MB |
| Fonts in cache | < 5MB | < 20MB |
| Data in memory | < 5MB | < 20MB |
| **Total per mini-app** | **< 10MB** | **< 50MB** |

## storage Presupuesto

| Type | Size | Critical |
|------|--------|---------|
| Mini-app installed | < 1MB | < 10MB |
| Cache of mini-apps | < 5MB | < 20MB |
| Cache of images | < 20MB | < 50MB |
| fonts Cache | < 5MB | < 10MB |
| Backups | < 10MB | < 50MB |
| **Total** | **< 50MB** | **< 100MB** |

## network Presupuesto

| Operation | Data | Critical |
|-----------|-------|---------|
| Downloads mini-app | < 1MB | < 10MB |
| icon Downloads | < 50KB | < 200KB |
| screenshot Downloads | < 200KB | < 1MB |
| Sync | < 500KB | < 5MB |
| **For session** | **< 5MB** | **< 20MB** |

## Optimizaciones

### Cache

1. **LRU cache** for screens interpretadas (50 screens)
2. **LRU cache** for images (50MB)
3. **LRU cache** for fonts (10MB)
4. **Cache on disk** for packages (100MB)

### Lazy loading

1. **lazy loading** of screenshots
2. **lazy loading** of lists long
3. **lazy loading** of images

### Compression

1. **ZIP** with deflate for packages
2. **WebP** for images
3. **Gzip** for respuestas HTTP

### Async

1. **Coroutines** for I/O operations
2. **Flow** for data reactive
3. **WorkManager** for operations in background

## Measurement

### Tools

| Herramienta | Use |
|-------------|-----|
| Android Profiler | Memory and CPU |
| Systrace | UI Performance |
| Network Profiler | network Use |
| Macrobenchmark | startup Performance |

### Metrics

```kotlin
class PerformanceMetrics {
    fun measureDownload(miniAppId: String) {
        val start = System.currentTimeMillis()
        // Download
        val duration = System.currentTimeMillis() - start
        Log.d("Perf", "Download $miniAppId: ${duration}ms")
    }
    
    fun measureRender(screen: String) {
        val start = System.nanoTime()
        // Render
        val duration = (System.nanoTime() - start) / 1_000_000
        Log.d("Perf", "Render $screen: ${duration}ms")
    }
}
```

## CI/CD

```yaml
# Benchmark in CI
- name: Run benchmarks
  run: ./gradlew :runtime:benchmark
- name: Check performance budget
  run: ./gradlew :runtime:checkPerformanceBudget
```

## Next steps

1. Implement benchmarks
2. Measure current performance
3. Optimize components slow
4. Configure performance alerts
