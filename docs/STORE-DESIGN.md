# Diseño: Store Interno de Mini-apps

## Visión general

El store interno es un servidor REST que proporciona un catálogo de mini-apps y permite su descarga. Es el punto central para descubrir, descargar e instalar mini-apps.

## API del store

### Endpoints

```
GET /store/miniapps                    # Listar mini-apps
GET /store/miniapps/{id}               # Obtener metadatos
GET /store/miniapps/{id}/download      # Descargar paquete
GET /store/miniapps/{id}/icon          # Obtener icono
GET /store/miniapps/{id}/screenshots   # Obtener screenshots
GET /store/categories                 # Listar categorías
GET /store/search?q={query}            # Buscar mini-apps
```

### Respuestas

#### Listar mini-apps

```json
{
  "miniapps": [
    {
      "id": "com.example.miniapp",
      "name": "My Mini App",
      "version": "1.0.0",
      "description": "A mini app for Magec",
      "icon": "https://store.example.com/miniapps/com.example.miniapp/icon.png",
      "size": 102400,
      "hash": "sha256:abc123...",
      "signature": "base64:xyz789...",
      "category": "productivity",
      "rating": 4.5,
      "downloads": 1000,
      "updatedAt": "2026-10-04T12:00:00Z"
    }
  ],
  "total": 100,
  "page": 1,
  "pageSize": 20
}
```

#### Obtener metadatos

```json
{
  "id": "com.example.miniapp",
  "name": "My Mini App",
  "version": "1.0.0",
  "description": "A mini app for Magec",
  "longDescription": "A detailed description of the mini app...",
  "icon": "https://store.example.com/miniapps/com.example.miniapp/icon.png",
  "screenshots": [
    "https://store.example.com/miniapps/com.example.miniapp/screenshot1.png",
    "https://store.example.com/miniapps/com.example.miniapp/screenshot2.png"
  ],
  "size": 102400,
  "hash": "sha256:abc123...",
  "signature": "base64:xyz789...",
  "category": "productivity",
  "tags": ["tasks", "productivity"],
  "rating": 4.5,
  "downloads": 1000,
  "author": {
    "name": "Example Inc.",
    "url": "https://example.com"
  },
  "license": "MIT",
  "minAppVersion": "1.0.0",
  "targetAppVersion": "1.0.0",
  "createdAt": "2026-01-01T12:00:00Z",
  "updatedAt": "2026-10-04T12:00:00Z"
}
```

#### Descargar paquete

```
HTTP/1.1 200 OK
Content-Type: application/zip
Content-Length: 102400
X-MiniApp-Hash: sha256:abc123...
X-MiniApp-Signature: base64:xyz789...

[binary ZIP data]
```

## Estructura del servidor

```
store/
├── api/
│   ├── __init__.py
│   ├── main.py              # FastAPI app
│   ├── models.py            # Pydantic models
│   ├── endpoints/
│   │   ├── miniapps.py      # Endpoints de mini-apps
│   │   ├── categories.py    # Endpoints de categorías
│   │   └── search.py        # Endpoints de búsqueda
│   └── dependencies.py      # Dependencias
├── services/
│   ├── catalog.py           # Servicio de catálogo
│   ├── download.py          # Servicio de descarga
│   └── verification.py      # Servicio de verificación
├── storage/
│   ├── miniapps/            # Paquetes de mini-apps
│   │   └── {id}/
│   │       ├── manifest.json
│   │       ├── screens/
│   │       ├── entities.yaml
│   │       └── assets/
│   └── icons/               # Iconos de mini-apps
│       └── {id}.png
├── database/
│   └── miniapps.db          # SQLite con metadatos
├── keys/
│   ├── private.pem          # Clave privada para firmar
│   └── public.pem           # Clave pública para verificar
├── tests/
└── requirements.txt
```

## Modelos de datos

```python
from pydantic import BaseModel
from typing import List, Optional
from datetime import datetime

class MiniApp(BaseModel):
    id: str
    name: str
    version: str
    description: str
    long_description: Optional[str] = None
    icon: str
    screenshots: List[str] = []
    size: int
    hash: str
    signature: str
    category: str
    tags: List[str] = []
    rating: float = 0.0
    downloads: int = 0
    author: Optional[dict] = None
    license: Optional[str] = None
    min_app_version: str
    target_app_version: str
    created_at: datetime
    updated_at: datetime

class MiniAppList(BaseModel):
    miniapps: List[MiniApp]
    total: int
    page: int
    page_size: int

class Category(BaseModel):
    id: str
    name: str
    icon: str
    count: int
```

## Seguridad

### Verificación de paquetes

1. **Hash SHA-256** — se calcula al subir y se verifica al descargar
2. **Firma ECDSA** — se firma con la clave privada del store y se verifica con la clave pública

### Autenticación

- **API Key** — para subir mini-apps
- **JWT** — para usuarios (opcional)

### Rate limiting

- 100 requests/minuto por IP
- 10 descargas/minuto por usuario

## Interfaz de usuario

### StoreScreen

```
StoreScreen
├── AppBar
│   ├── Title: "Mini Apps"
│   └── Actions: [Buscar]
├── SearchBar
├── CategoryChips
├── MiniAppList
│   ├── MiniAppCard
│   │   ├── Icono
│   │   ├── Nombre
│   │   ├── Descripción
│   │   ├── Rating
│   │   └── Button: [Instalar]
│   └── ...
└── BottomNavigation
```

### MiniAppDetailScreen

```
MiniAppDetailScreen
├── AppBar
│   ├── Back
│   └── Title: {name}
├── Header
│   ├── Icono
│   ├── Nombre
│   ├── Autor
│   ├── Rating
│   └── Button: [Instalar/Actualizar/Desinstalar]
├── Screenshots
├── Descripción
├── Información
│   ├── Versión
│   ├── Tamaño
│   ├── Categoría
│   └── Licencia
└── Reviews (opcional)
```

## Caché

### Cliente (app)

- **Catálogo:** 1 hora
- **Metadatos:** 24 horas
- **Iconos:** 7 días
- **Paquetes:** Hasta desinstalar

### Servidor

- **Catálogo:** 5 minutos
- **Metadatos:** 1 hora
- **Iconos:** 24 horas

## Métricas

- **Disponibilidad:** 99.9%
- **Latencia:** < 200ms (p95)
- **Descargas:** 1000/día
- **Tamaño medio:** 500KB

## Próximos pasos

1. **Fase 2.4.1:** Crear estructura del servidor
2. **Fase 2.4.2:** Implementar endpoints de catálogo
3. **Fase 2.4.3:** Implementar endpoints de descarga
4. **Fase 2.4.4:** Implementar verificación de paquetes
5. **Fase 2.4.5:** Crear interfaz de store en la app
6. **Fase 2.4.6:** Tests de integración
