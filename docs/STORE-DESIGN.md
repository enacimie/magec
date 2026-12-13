# Design: Internal Mini-app Store

## Overview

The internal store is a REST server that provides a mini-app catalog and allows downloading from it. It is the central point to discover, download and install mini-apps.

## Store API

### Endpoints

```
GET /store/miniapps                    # List mini-apps
GET /store/miniapps/{id}               # Get metadata
GET /store/miniapps/{id}/download      # Download package
GET /store/miniapps/{id}/icon          # Get icon
GET /store/miniapps/{id}/screenshots   # Get screenshots
GET /store/categories                 # List categories
GET /store/search?q={query}            # Search mini-apps
```

### Responses

#### List mini-apps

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

#### Get metadata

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

#### Download package

```
HTTP/1.1 200 OK
Content-Type: application/zip
Content-Length: 102400
X-MiniApp-Hash: sha256:abc123...
X-MiniApp-Signature: base64:xyz789...

[binary ZIP data]
```

## Server structure

```
store/
├── api/
│   ├── __init__.py
│   ├── main.py              # FastAPI app
│   ├── models.py            # Pydantic models
│   ├── endpoints/
│   │   ├── miniapps.py      # Mini-app endpoints
│   │   ├── categories.py    # Category endpoints
│   │   └── search.py        # Search endpoints
│   └── dependencies.py      # Dependencies
├── services/
│   ├── catalog.py           # Catalog service
│   ├── download.py          # Download service
│   └── verification.py      # Verification service
├── storage/
│   ├── miniapps/            # Mini-app packages
│   │   └── {id}/
│   │       ├── manifest.json
│   │       ├── screens/
│   │       ├── entities.yaml
│   │       └── assets/
│   └── icons/               # Mini-app icons
│       └── {id}.png
├── database/
│   └── miniapps.db          # SQLite with metadata
├── keys/
│   ├── private.pem          # Private key for signing
│   └── public.pem           # Public key for verification
├── tests/
└── requirements.txt
```

## Data models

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

## Security

### Package verification

1. **SHA-256 hash** - computed on upload, verified on download
2. **ECDSA signature** - signed with the store's private key and verified with the public key

### Authentication

- **API Key** - for uploading mini-apps
- **JWT** - for users (optional)

### Rate limiting

- 100 requests/minute per IP
- 10 downloads/minute per user

## User interface

### StoreScreen

```
StoreScreen
├── AppBar
│   ├── Title: "Mini Apps"
│   └── Actions: [Search]
├── SearchBar
├── CategoryChips
├── MiniAppList
│   ├── MiniAppCard
│   │   ├── Icon
│   │   ├── Name
│   │   ├── Description
│   │   ├── Rating
│   │   └── Button: [Install]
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
│   ├── Icon
│   ├── Name
│   ├── Author
│   ├── Rating
│   └── Button: [Install/Update/Uninstall]
├── Screenshots
├── Description
├── Information
│   ├── Version
│   ├── Size
│   ├── Category
│   └── Licencia
└── Reviews (optional)
```

## Cache

### Client (app)

- **Catalog:** 1 hour
- **Metadata:** 24 hours
- **Icons:** 7 days
- **Packages:** Until uninstall

### Servidor

- **Catalog:** 5 minutes
- **Metadata:** 1 hour
- **Icons:** 24 hours

## Metrics

- **Availability:** 99.9%
- **Latency:** < 200ms (p95)
- **Downloads:** 1000/day
- **Average size:** 500KB

## Next steps

1. **Phase 2.4.1:** Create the server structure
2. **Phase 2.4.2:** Implement catalog endpoints
3. **Phase 2.4.3:** Implement download endpoints
4. **Phase 2.4.4:** Implement package verification
5. **Phase 2.4.5:** Create the in-app store interface
6. **Phase 2.4.6:** Integration tests
