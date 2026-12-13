# Roadmap Fase 2: Mini-apps Instalables

## Overview

Phase 2 adds support for mini-apps installable from an internal store. Mini-apps are packages of screens defined in YAML that are downloaded, verified and installed at runtime.

## Objetivos

1. **MiniAppManager** - mini-app download, verification and installation
2. **MiniAppInterpreter** - YAML to Compose interpretation
3. **MiniAppRegistry** - installed mini-app management
4. **Internal store** - REST API for catalog and download
5. **User interface** - store screen and management

## Fases

### Fase 2.1: MiniAppManager (semana 1-2)

**Objetivo:** Descargar, verificar e instalar mini-apps.

**Tareas:**
- [ ] Create `MiniAppManager` with HTTP download
- [ ] Implement SHA-256 hash verification
- [ ] Implement ECDSA signature verification
- [ ] Create a package cache system
- [ ] Implement installation into `/data/miniapps/{id}/`
- [ ] Implement uninstallation
- [ ] Implement updates

**Entregables:**
- `MiniAppManager.kt`
- `MiniAppVerifier.kt`
- Tests unitarios

**Acceptance criteria:**
- Download a mini-app from a URL
- Verify package integrity
- Install the mini-app in the correct directory
- Uninstall a mini-app cleanly

### Fase 2.2: MiniAppInterpreter (semana 3-4)

**Goal:** Interpret screen YAML and render it with Compose.

**Tareas:**
- [ ] Crear `MiniAppInterpreter`
- [ ] Implement the YAML to `Screen` parser
- [ ] Implement `ScreenRenderer` for Compose
- [ ] Support all screen types (list, detail, form, dashboard, etc.)
- [ ] Support entities defined in YAML
- [ ] Support per-mini-app themes
- [ ] Implement a cache of interpreted screens

**Entregables:**
- `MiniAppInterpreter.kt`
- `ScreenRenderer.kt`
- Tests unitarios

**Acceptance criteria:**
- Interpret a screen YAML file
- Render a list screen with Compose
- Render a detail screen with Compose
- Render a form screen with Compose

### Fase 2.3: MiniAppRegistry (semana 5)

**Objetivo:** Gestionar mini-apps instaladas.

**Tareas:**
- [ ] Crear `MiniAppRegistry`
- [ ] Implement the mini-app registry
- [ ] Implement mini-app route retrieval
- [ ] Implement enable/disable
- [ ] Implement registry persistence
- [ ] Integrate with `NavGraph`

**Entregables:**
- `MiniAppRegistry.kt`
- Tests unitarios

**Acceptance criteria:**
- Register an installed mini-app
- Get the routes of a mini-app
- Enable/disable a mini-app
- Persist the registry across sessions

### Fase 2.4: Store interno (semana 6-7)

**Goal:** REST API for the mini-app catalog and downloads.

**Tareas:**
- [ ] Create store endpoints
- [ ] Implement the mini-app catalog
- [ ] Implement package downloads
- [ ] Implement signature verification
- [ ] Create the in-app store interface
- [ ] Implement search and filtering

**Entregables:**
- `GET /store/miniapps` # list available mini-apps
- `GET /store/miniapps/{id}` # get metadata
- `GET /store/miniapps/{id}/download` # download package
- `StoreScreen.kt` - store interface

**Acceptance criteria:**
- List available mini-apps
- Get mini-app metadata
- Download a mini-app
- Verify the package signature

### Phase 2.5: User interface (week 8)

**Goal:** Store screen and mini-app management.

**Tareas:**
- [ ] Create `StoreScreen` with a catalog
- [ ] Crear `MiniAppDetailScreen`
- [ ] Implement search and filtering
- [ ] Implement installation from the interface
- [ ] Implement update notifications
- [ ] UI tests

**Entregables:**
- `StoreScreen.kt`
- `MiniAppDetailScreen.kt`
- UI tests

**Acceptance criteria:**
- Show the mini-app catalog
- Search and filter mini-apps
- Install a mini-app from the interface
- View mini-app details

## Arquitectura final

```
┌─────────────────────────────────────────────────────────────────────┐
│                        Magec App (Host)                             │
│                                                                     │
│  ┌─────────────┐  ┌──────────────┐  ┌─────────────────────────┐    │
│  │ Plugin      │  │ MiniApp      │  │ MiniApp                 │    │
│  │ Registry    │  │ Manager      │  │ Interpreter             │    │
│  │ (factory)   │  │ (download)   │  │ (YAML -> Compose)       │    │
│  └─────────────┘  └──────────────┘  └─────────────────────────┘    │
│         │                  │                      │                  │
│         ▼                  ▼                      ▼                  │
│  ┌─────────────────────────────────────────────────────────────┐   │
│  │                    NavGraph                                  │   │
│  │  - Factory plugin screens                                     │   │
│  │  - Installed mini-app screens                                │   │
│  └─────────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────────┘
                              │
                              ▼ HTTPS
┌─────────────────────────────────────────────────────────────────────┐
│                        Store Interno                                │
│                                                                     │
│  ┌─────────────┐  ┌──────────────┐  ┌─────────────────────────┐    │
│  │ Catalog     │  │ Packages     │  │ Verification            │    │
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
| User interface | Internal store, MiniAppRegistry |

## Risks and mitigations

| Risk | Mitigation |
|--------|------------|
| Malicious packages | Hash and signature verification |
| Corrupted packages | Integrity verification |
| Incompatible mini-apps | Minimum version verification |
| Insufficient storage | Size and cache limits |
| Slow network | Background download with progress |

## Success metrics

- **Downloads:** 95% successful downloads
- **Verification:** 100% of packages verified
- **Installs:** 90% successful installs
- **Rendimiento:** Pantallas interpretadas < 100ms
- **Size:** mini-apps < 1MB on average

## Next steps

1. **Fase 2.1:** MiniAppManager
2. **Fase 2.2:** MiniAppInterpreter
3. **Fase 2.3:** MiniAppRegistry
4. **Fase 2.4:** Store interno
5. **Phase 2.5:** User interface
