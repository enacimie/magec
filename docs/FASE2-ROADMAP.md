# Roadmap Fase 2: Mini-apps Instalables

## Visión general

La Fase 2 añade soporte para mini-apps instalables desde un store interno. Las mini-apps son paquetes de pantallas definidas en YAML que se descargan, verifican e instalan en runtime.

## Objetivos

1. **MiniAppManager** — descarga, verificación e instalación de mini-apps
2. **MiniAppInterpreter** — interpretación de YAML a Compose
3. **MiniAppRegistry** — gestión de mini-apps instaladas
4. **Store interno** — API REST para catálogo y descarga
5. **Interfaz de usuario** — pantalla de store y gestión

## Fases

### Fase 2.1: MiniAppManager (semana 1-2)

**Objetivo:** Descargar, verificar e instalar mini-apps.

**Tareas:**
- [ ] Crear `MiniAppManager` con descarga HTTP
- [ ] Implementar verificación de hash SHA-256
- [ ] Implementar verificación de firma ECDSA
- [ ] Crear sistema de caché de paquetes
- [ ] Implementar instalación en `/data/miniapps/{id}/`
- [ ] Implementar desinstalación
- [ ] Implementar actualización

**Entregables:**
- `MiniAppManager.kt`
- `MiniAppVerifier.kt`
- Tests unitarios

**Criterios de aceptación:**
- Descargar una mini-app desde una URL
- Verificar la integridad del paquete
- Instalar la mini-app en el directorio correcto
- Desinstalar una mini-app correctamente

### Fase 2.2: MiniAppInterpreter (semana 3-4)

**Objetivo:** Interpretar YAML de pantallas y renderizar con Compose.

**Tareas:**
- [ ] Crear `MiniAppInterpreter`
- [ ] Implementar parser de YAML a `Screen`
- [ ] Implementar `ScreenRenderer` para Compose
- [ ] Soportar todos los tipos de pantalla (list, detail, form, dashboard, etc.)
- [ ] Soportar entidades definidas en YAML
- [ ] Soportar temas específicos de mini-app
- [ ] Implementar caché de pantallas interpretadas

**Entregables:**
- `MiniAppInterpreter.kt`
- `ScreenRenderer.kt`
- Tests unitarios

**Criterios de aceptación:**
- Interpretar un archivo YAML de pantalla
- Renderizar una pantalla de lista con Compose
- Renderizar una pantalla de detalle con Compose
- Renderizar una pantalla de formulario con Compose

### Fase 2.3: MiniAppRegistry (semana 5)

**Objetivo:** Gestionar mini-apps instaladas.

**Tareas:**
- [ ] Crear `MiniAppRegistry`
- [ ] Implementar registro de mini-apps
- [ ] Implementar obtención de rutas de mini-apps
- [ ] Implementar activación/desactivación
- [ ] Implementar persistencia del registro
- [ ] Integrar con `NavGraph`

**Entregables:**
- `MiniAppRegistry.kt`
- Tests unitarios

**Criterios de aceptación:**
- Registrar una mini-app instalada
- Obtener las rutas de una mini-app
- Activar/desactivar una mini-app
- Persistir el registro entre sesiones

### Fase 2.4: Store interno (semana 6-7)

**Objetivo:** API REST para catálogo y descarga de mini-apps.

**Tareas:**
- [ ] Crear endpoints del store
- [ ] Implementar catálogo de mini-apps
- [ ] Implementar descarga de paquetes
- [ ] Implementar verificación de firma
- [ ] Crear interfaz de store en la app
- [ ] Implementar búsqueda y filtrado

**Entregables:**
- `GET /store/miniapps` — listar mini-apps
- `GET /store/miniapps/{id}` — obtener metadatos
- `GET /store/miniapps/{id}/download` — descargar paquete
- `StoreScreen.kt` — interfaz de store

**Criterios de aceptación:**
- Listar mini-apps disponibles
- Obtener metadatos de una mini-app
- Descargar una mini-app
- Verificar la firma del paquete

### Fase 2.5: Interfaz de usuario (semana 8)

**Objetivo:** Pantalla de store y gestión de mini-apps.

**Tareas:**
- [ ] Crear `StoreScreen` con catálogo
- [ ] Crear `MiniAppDetailScreen`
- [ ] Implementar búsqueda y filtrado
- [ ] Implementar instalación desde la interfaz
- [ ] Implementar notificaciones de actualización
- [ ] Tests de UI

**Entregables:**
- `StoreScreen.kt`
- `MiniAppDetailScreen.kt`
- Tests de UI

**Criterios de aceptación:**
- Mostrar catálogo de mini-apps
- Buscar y filtrar mini-apps
- Instalar una mini-app desde la interfaz
- Ver detalles de una mini-app

## Arquitectura final

```
┌─────────────────────────────────────────────────────────────────────┐
│                        Magec App (Host)                             │
│                                                                     │
│  ┌─────────────┐  ┌──────────────┐  ┌─────────────────────────┐    │
│  │ Plugin      │  │ MiniApp      │  │ MiniApp                 │    │
│  │ Registry    │  │ Manager      │  │ Interpreter             │    │
│  │ (fábrica)   │  │ (descarga)   │  │ (YAML → Compose)        │    │
│  └─────────────┘  └──────────────┘  └─────────────────────────┘    │
│         │                  │                      │                  │
│         ▼                  ▼                      ▼                  │
│  ┌─────────────────────────────────────────────────────────────┐   │
│  │                    NavGraph                                  │   │
│  │  - Pantallas de plugins de fábrica                          │   │
│  │  - Pantallas de mini-apps instaladas                        │   │
│  └─────────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────┘
                              │
                              ▼ HTTPS
┌─────────────────────────────────────────────────────────────────────┐
│                        Store Interno                                │
│                                                                     │
│  ┌─────────────┐  ┌──────────────┐  ┌─────────────────────────┐    │
│  │ Catálogo    │  │ Paquetes     │  │ Verificación            │    │
│  │ (JSON)      │  │ (ZIP)        │  │ (hash/firma)            │    │
│  └─────────────┘  └──────────────┘  └─────────────────────────┘    │
└─────────────────────────────────────────────────────────────────────┘
```

## Dependencias

| Componente | Dependencias |
|------------|--------------|
| MiniAppManager | HttpClient, MiniAppVerifier |
| MiniAppInterpreter | YAML parser, ScreenRenderer |
| MiniAppRegistry | MiniAppManager, SharedPreferences |
| Store interno | MiniAppManager, API REST |
| Interfaz de usuario | Store interno, MiniAppRegistry |

## Riesgos y mitigaciones

| Riesgo | Mitigación |
|--------|------------|
| Paquetes maliciosos | Verificación de hash y firma |
| Paquetes corruptos | Verificación de integridad |
| Mini-apps incompatibles | Verificación de versión mínima |
| Almacenamiento insuficiente | Límite de tamaño y caché |
| Red lenta | Descarga en segundo plano con progreso |

## Métricas de éxito

- **Descarga:** 95% de descargas exitosas
- **Verificación:** 100% de paquetes verificados
- **Instalación:** 90% de instalaciones exitosas
- **Rendimiento:** Pantallas interpretadas < 100ms
- **Tamaño:** Mini-apps < 1MB de media

## Próximos pasos

1. **Fase 2.1:** MiniAppManager
2. **Fase 2.2:** MiniAppInterpreter
3. **Fase 2.3:** MiniAppRegistry
4. **Fase 2.4:** Store interno
5. **Fase 2.5:** Interfaz de usuario
