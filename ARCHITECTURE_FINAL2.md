# Magec — Documento de Arquitectura (v1.0)

> **Estado:** Especificación congelada para implementación.
> **Licencia:** AGPL-3.0
> **Principio rector:** App development Android radicalmente declarativo, CLI-first, sin Android Studio, sin editar manifiestos ni Gradle.

---

## Tabla de Contenidos

1. [Decisiones Arquitectónicas Fundamentales](#1-decisiones-arquitectónicas-fundamentales)
2. [Modelo de Compilación](#2-modelo-de-compilación)
3. [Lenguaje de Expresiones (SEL)](#3-lenguaje-de-expresiones-sel)
4. [Sistema de Plugins](#4-sistema-de-plugins)
5. [Stack Tecnológico Definitivo](#5-stack-tecnológico-definitivo)
6. [Arquitectura del CLI](#6-arquitectura-del-cli)
7. [Capa de Datos](#7-capa-de-datos)
8. [Estructura del Monorepo](#8-estructura-del-monorepo)
9. [Esquema DSL Completo](#9-esquema-dsl-completo)
10. [Estrategia de Codegen](#10-estrategia-de-codegen)
11. [Runtime Library](#11-runtime-library)
12. [Auth, Secretos y Entornos](#12-auth-secretos-y-entornos)
13. [Estrategia de Testing](#13-estrategia-de-testing)
14. [Funcionalidades Adicionales (post-MVP)](#14-funcionalidades-adicionales-post-mvp)
15. [Roadmap](#15-roadmap)
16. [Resumen de Decisiones](#16-resumen-de-decisiones)

---

## 1. Decisiones Arquitectónicas Fundamentales

### 1.1 Modelo de ejecución: Codegen nativo + Runtime compartida

**Se rechaza la interpretación en runtime.** Motivos: rendimiento, debugging, APK ligero, integración nativa de plugins.

```
app.yaml  →  [Magec Compiler]  →  Kotlin/Compose fuente  →  Gradle/AGP  →  APK/AAB
               (KotlinPoet)             (.android-generated/)    (compilación nativa)
```

El compilador emite código Kotlin legible, formateado y determinista en `.android-generated/`. Ese código nunca lo edita el desarrollador. La app generada depende de `magec-runtime-android`, librería publicada en Maven.

### 1.2 Separación de responsabilidades

```
┌─────────────────────────────────────────────────────────────┐
│                     MAGEC CLI                             │
│  (Kotlin/JVM → GraalVM native)                               │
│                                                              │
│  Responsabilidades:                                          │
│  • magec doctor       → Diagnóstico de entorno            │
│  • magec install-sdk  → Gestión de Android SDK            │
│  • magec create       → Scaffolding de proyecto           │
│  • magec emulator     → Gestión de AVDs                   │
│  • magec devices      → Listar dispositivos               │
│  • magec dashboard    → Servidor web de desarrollo        │
│  • magec run/build    → Orquestación Gradle               │
└──────────┬──────────────────────────────────────┬───────────┘
           │                                      │
           ▼                                      ▼
┌──────────────────────────┐    ┌──────────────────────────────┐
│  MAGEC GRADLE PLUGIN  │    │  MAGEC RUNTIME ANDROID    │
│  (codegen + build hooks) │    │  (librería Android publicada) │
│                          │    │                               │
│  • Lee app.yaml          │    │  • AsyncValue<T>              │
│  • Valida JSON Schema    │    │  • RefreshState               │
│  • Valida semántica      │    │  • FormState                  │
│  • Resuelve plugins      │    │  • ValidationResult           │
│  • Genera .android-gen/  │    │  • PermissionState            │
│  • Genera manifiesto     │    │  • NetworkBoundResource       │
│  • Genera recursos       │    │  • PluginRegistry             │
│  • Genera navegación     │    │  • ActionDispatcher           │
│  • Genera DI modules     │    │  • ThemeManager               │
│  • Genera reglas R8      │    │  • ErrorMapper                │
│  • Mergea consumer rules │    │  • AuthManager                │
│                          │    │  • Logger                     │
│                          │    │  • WorkerManager              │
└──────────────────────────┘    └──────────────────────────────┘
```

### 1.3 Layout del proyecto del usuario

`.android-generated/` es la **raíz Gradle única** del proyecto Android. El wrapper se genera dentro. Las extensiones y assets del usuario se integran vía source sets relativos o copia en codegen.

```
mi-app/
├── app.yaml                        # ÚNICO archivo que edita el desarrollador
├── assets/                         # Imágenes, fuentes
│   └── icon.png
├── extensions/                     # Código manual (escape hatch)
│   └── src/main/kotlin/
│       └── com/example/custom/
├── plugins/                        # Plugins locales
├── .android-generated/             # GENERADO — NO TOCAR
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── gradle.properties
│   ├── gradlew
│   ├── gradlew.bat
│   ├── gradle/
│   │   ├── libs.versions.toml
│   │   └── wrapper/
│   └── app/
│       ├── build.gradle.kts
│       └── src/main/
│           ├── AndroidManifest.xml
│           ├── java/com/example/.../
│           │   ├── MagecApp.kt
│           │   ├── MainActivity.kt
│           │   ├── theme/
│           │   ├── entity/
│           │   ├── screen/
│           │   ├── nav/
│           │   ├── di/
│           │   └── rules/
│           └── res/
├── build/                          # Build outputs
└── .gitignore
```

El CLI invoca Gradle dentro de `.android-generated/`:

```bash
cd .android-generated && ./gradlew assembleDebug
```

Las `extensions/` se integran como source set adicional relativo en `app/build.gradle.kts`:

```kotlin
sourceSets {
    getByName("main") {
        kotlin.srcDir("../../extensions/src/main/kotlin")
    }
}
```

`.gitignore` del proyecto:

```gitignore
.android-generated/
.env.local
local.properties
*.jks
*.keystore
```

---

## 2. Modelo de Compilación

### 2.1 Pipeline de compilación

```
Fase 1: PARSE
  app.yaml ──► [kaml + JSON Schema] ──► AppSpec (modelo Kotlin tipado)

Fase 2: VALIDATE
  AppSpec ──► [Validación semántica] ──► Errores o AppSpec validado
              (entidades referenciadas, screens, plugins, campos, ciclos, tipos)

Fase 3: RESOLVE
  AppSpec ──► [Plugin resolver] ──► Dependencias, permisos, features

Fase 4: GENERATE
  AppSpec + Plugins ──► [KotlinPoet] ──► Código fuente en .android-generated/

Fase 5: BUILD
  .android-generated/ ──► [Gradle + AGP] ──► APK / AAB
```

### 2.2 Qué se genera por cada elemento del DSL

| Elemento DSL | Archivos generados |
|-------------|-------------------|
| `app` | `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `libs.versions.toml` |
| `theme` | `Theme.kt`, `Color.kt`, `Type.kt`, `themes.xml` |
| `use` | Permisos en `AndroidManifest.xml`, runtime permission flows |
| `auth` | `AuthManager.kt`, `TokenStorage.kt`, `LoginScreen.kt`, `RegisterScreen.kt`, `authModule` Koin |
| `entities` (c/u) | `Entity.kt`, `EntityDao.kt`, `EntityRepository.kt`, `EntityApi.kt` (si remote), `Converters.kt` |
| `screens` (c/u) | `ScreenViewModel.kt`, `ScreenUiState.kt`, `ScreenContent.kt` |
| `navigation` | `NavGraph.kt`, `MainActivity.kt`, `MagecApp.kt` |
| `rules` | `Rules.kt` (propiedades computadas desde SEL) |
| `plugins` | `PluginModules.kt` (Koin), entradas en manifest, consumer rules merge |
| `data` | `AppDatabase.kt`, `HttpClientFactory.kt` |
| `settings` | `SettingsDataStore.kt`, `SettingsRepository.kt` |

### 2.3 Ejemplos de código generado

**Entidad (app.yaml):**
```yaml
entities:
  Expense:
    fields:
      amount:
        type: currency
        required: true
        min: 0
      category:
        type: enum
        values: [Food, Transport, Home]
      date:
        type: date
        default: now
      note:
        type: longText
        optional: true
```

**Código generado (`Expense.kt`):**
```kotlin
// GENERADO POR MAGEC 0.3.0 — NO EDITAR
// RUNTIME MÍNIMO: >= 0.3.0
// Licencia del código generado: sin restricciones para el usuario.

package com.example.expenses.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

@Entity(tableName = "expenses")
data class Expense(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String = UUID.randomUUID().toString(),

    @ColumnInfo(name = "amount")
    val amount: Long,          // en céntimos

    @ColumnInfo(name = "category")
    val category: String,

    @ColumnInfo(name = "date")
    val date: LocalDate,

    @ColumnInfo(name = "note")
    val note: String? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Instant = Instant.now(),

    @ColumnInfo(name = "updated_at")
    val updatedAt: Instant = Instant.now(),
)
```

**Código generado (`ExpenseDao.kt`):**
```kotlin
@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE deleted_at IS NULL ORDER BY date DESC")
    fun getAll(): Flow<List<Expense>>

    @Query("SELECT * FROM expenses WHERE id = :id")
    suspend fun getById(id: String): Expense?

    @Query("SELECT * FROM expenses WHERE sync_state IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    suspend fun getPendingSync(): List<Expense>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: Expense)

    @Update
    suspend fun update(entity: Expense)

    @Delete
    suspend fun delete(entity: Expense)

    @Upsert
    suspend fun upsertAll(entities: List<Expense>)
}
```

**Código generado (`ExpenseRepository.kt`) — sin backend:**
```kotlin
class ExpenseRepository(
    private val dao: ExpenseDao,
) {
    fun getAll(): Flow<List<Expense>> = dao.getAll()
    suspend fun save(entity: Expense) { dao.insert(entity) }
    suspend fun delete(entity: Expense) { dao.delete(entity) }
}
```

**Código generado (`ExpenseRepository.kt`) — con backend:**
```kotlin
class ExpenseRepository(
    private val dao: ExpenseDao,
    private val api: ExpenseApi,
    private val connectivity: ConnectivityChecker,
) {
    fun getAll(): NetworkBoundResource<List<Expense>> = NetworkBoundResource(
        query = { dao.getAll() },
        fetch = { api.getAll() },
        saveFetchResult = { dao.upsertAll(it) },
    )
}
```

**Código generado (`HomeViewModel.kt`):**
```kotlin
class HomeViewModel(
    private val expenseRepository: ExpenseRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    init { loadExpenses() }

    fun loadExpenses() {
        viewModelScope.launch {
            val resource = expenseRepository.getAll()
            resource.data
                .catch { e -> _state.update { it.copy(expenses = AsyncValue.Error(e)) } }
                .collect { list ->
                    _state.update {
                        it.copy(
                            expenses = if (list.isEmpty()) AsyncValue.Empty
                                       else AsyncValue.Success(list),
                            total = list.sumOf { exp -> exp.amount },
                            count = list.size,
                        )
                    }
                }
        }
    }
}

data class HomeUiState(
    val expenses: AsyncValue<List<Expense>> = AsyncValue.Loading,
    val total: Long = 0,
    val count: Int = 0,
    val searchQuery: String = "",
    val filterCategory: String? = null,
)
```

**Código generado (`AppDatabase.kt`):**
```kotlin
@Database(
    entities = [Expense::class, Category::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun categoryDao(): CategoryDao
}
```

**Módulos Koin generados (`AppModule.kt`) — sin backend:**
```kotlin
val databaseModule = module {
    single {
        val builder = Room.databaseBuilder(
            androidContext(),
            AppDatabase::class.java,
            "magec.db",
        )
        if (BuildConfig.DEBUG) {
            builder.fallbackToDestructiveMigration()
        }
        builder.build()
    }
    single { get<AppDatabase>().expenseDao() }
    single { get<AppDatabase>().categoryDao() }
}

val repositoryModule = module {
    single { ExpenseRepository(get()) }
    single { CategoryRepository(get()) }
}

val screenModule = module {
    viewModel { HomeViewModel(get()) }
    viewModel { ExpenseFormViewModel(get()) }
}

val runtimeModule = module {
    single { PluginRegistry() }
    single { ActionDispatcher(get()) }
    single { ConnectivityChecker(get()) }
    single { ThemeManager() }
    single { Logger() }
    single { ErrorMapper() }
}
```

**Módulos Koin generados — con backend y auth:**
```kotlin
val networkModule = module {
    single { HttpClientFactory.create(get()) }
    single { ExpenseApi(get()) }
}

val authModule = module {
    single { AuthManager(get()) }
    single { TokenStorage(androidContext()) }
}

val settingsModule = module {
    single { SettingsRepository(get()) }
}
```

---

## 3. Lenguaje de Expresiones (SEL)

### 3.1 Filosofía

SEL es un lenguaje de expresiones que transpila a Kotlin. No se interpreta en runtime: se compila junto con el resto del código generado, garantizando type-safety y rendimiento nativo.

### 3.2 Gramática completa

```text
expression     →  ternary
ternary        →  null_coalesce ("?" expression ":" expression)?
null_coalesce  →  or_expr ("??" or_expr)*
or_expr        →  and_expr ("or" and_expr)*
and_expr       →  not_expr ("and" not_expr)*
not_expr       →  "not" not_expr | comparison
comparison     →  term (("==" | "!=" | ">" | ">=" | "<" | "<=") term)?
term           →  factor (("+" | "-") factor)*
factor         →  unary (("*" | "/" | "%") unary)*
unary          →  "-" unary | primary
primary        →  NUMBER | STRING | BOOLEAN | "true" | "false" | "null" | "empty"
               |  path
               |  function_call
               |  query_expression
               |  "(" expression ")"
path           →  IDENTIFIER (("." | "?.") IDENTIFIER)*
function_call  →  IDENTIFIER "(" (expression ("," expression)*)? ")"
query_expression → path "where" expression ("orderBy" IDENTIFIER ("asc"|"desc")?)? ("limit" NUMBER)?
```

### 3.3 Sintaxis de agregación filtrada

```text
agg(collection where predicate, valueExpression)

sum(expenses where date.month == today.month, amount)
avg(expenses where date >= today - 7, amount)
count(expenses where category == "Food")

sum(amount)        -- agregación simple
avg(amount)
count()
```

El `valueExpression` se evalúa contra cada elemento de la colección resultante del primer argumento:

```text
sum(expenses where date.month == today.month, amount)
```
Transpila a:
```kotlin
expenses
    .filter { it.date.monthValue == LocalDate.now().monthValue }
    .sumOf { it.amount }
```

### 3.4 Binding rules — orden de resolución

1. Variable explícita (`it`, `item`) — insertada por el transpilador en contextos `where`
2. Campo del contexto actual (entity/form item)
3. Colección del contexto (dentro de `where` en el path de `query_expression`)
4. `settings.*`
5. `state.*` (UiState tipado de la pantalla actual)
6. Built-ins (`today`, `now`)
7. Funciones registradas
8. **Prohibido shadowing silencioso** (error si un identificador es ambiguo)

### 3.5 `state` en contextos SEL

`state` es el UiState tipado de la pantalla actual. En formularios es `FormState`, en listados `ListUiState`, en detalle `DetailUiState`. 

Ejemplo:
```text
state.isDirty and state.isValid
```

### 3.6 `empty` — Semántica por nullability

| Tipo de campo | `field == empty` transpila a |
|--------------|---------------------------|
| `T?` (nullable) | `field == null` |
| `String` (not null) | `field.isEmpty()` |
| `String?` | `field.isNullOrEmpty()` |
| `List<T>` (not null) | `field.isEmpty()` |
| `List<T>?` | `field == null \|\| field.isEmpty()` |
| `Int`, `Long`, `Double`, `Boolean` | Error de compilación |
| `currency?` | `field == null` |
| `currency` (required) | Error de compilación |
| `date?` | `field == null` |
| `date` (required) | Error de compilación |
| `datetime?` | `field == null` |
| `datetime` (required) | Error de compilación |

`empty` se permite en tipos nullable. En tipos no nullable primitivos o equivalentes, es error.

### 3.7 Safe navigation

- `?.` para safe access (transpila a `?.`)
- `??` para elvis (transpila a `?:`)

### 3.8 Aritmética de fechas

```text
date + number = date     -- number son días. date - 7 transpila a date.minusDays(7)
date - number = date
```

Para `datetime`, la aritmética directa no se soporta en MVP. Usar funciones: `plusDays(datetime, 1)`.

### 3.9 Propiedades de fecha

Para `date` (tipo `LocalDate`):
```text
date.year   → date.year
date.month  → date.monthValue
date.day    → date.dayOfMonth
date.dayOfWeek → date.dayOfWeek.value
```

Para `datetime` (tipo `Instant`):

> Las propiedades de `datetime` en SEL se evalúan en la zona local del dispositivo porque se usan para UI.
> El almacenamiento canónico sigue siendo UTC.

```text
datetime.year    → atZone(ZoneId.systemDefault()).year
datetime.month   → atZone(ZoneId.systemDefault()).monthValue
datetime.day     → atZone(ZoneId.systemDefault()).dayOfMonth
datetime.hour    → atZone(ZoneId.systemDefault()).hour
datetime.minute  → atZone(ZoneId.systemDefault()).minute
datetime.second  → atZone(ZoneId.systemDefault()).second
```

### 3.10 Ternario

```text
condition ? trueValue : falseValue
item.id != null ? "Editar Gasto" : "Nuevo Gasto"
```

### 3.11 Aritmética de currency

- `currency + currency = currency`
- `currency - currency = currency`
- `currency * number = currency` (redondeo `HALF_UP`)
- `currency / number = currency` (redondeo `HALF_UP`)
- `currency / currency = decimal`
- `sum(currency...) = currency`
- `avg(currency...) = currency`

**Precisión:** La aritmética de currency usa `BigDecimal` internamente para evitar errores de coma flotante. El transpilador emite llamadas a `CurrencyMath`:

```kotlin
object CurrencyMath {
    fun multiply(amount: Long, factor: Double): Long =
        BigDecimal(amount)
            .multiply(BigDecimal.valueOf(factor))
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()

    fun divide(amount: Long, divisor: Double): Long =
        BigDecimal(amount)
            .divide(BigDecimal.valueOf(divisor), 0, RoundingMode.HALF_UP)
            .longValueExact()

    fun add(a: Long, b: Long): Long = a + b
    fun subtract(a: Long, b: Long): Long = a - b
    fun toDecimal(a: Long, b: Long): Double = a.toDouble() / b.toDouble()
    fun sum(values: List<Long>): Long = values.sumOf { it }
    fun avg(values: List<Long>): Long =
        if (values.isEmpty()) 0L
        else BigDecimal(values.sumOf { it })
            .divide(BigDecimal(values.size), 0, RoundingMode.HALF_UP)
            .longValueExact()
}
```

Ejemplo: `amount * 1.21` transpila a `CurrencyMath.multiply(amount, 1.21)`.

### 3.12 Type system completo

| Tipo SEL | Kotlin | Room storage |
|----------|--------|-------------|
| `text` | `String` | `TEXT` |
| `longText` | `String` | `TEXT` |
| `int` | `Int` | `INTEGER` |
| `decimal` | `Double` | `REAL` |
| `currency` | `Long` | `INTEGER` |
| `boolean` | `Boolean` | `INTEGER` |
| `date` | `LocalDate` | `INTEGER` (epoch day) |
| `datetime` | `Instant` | `INTEGER` (epoch millis) |
| `time` | `LocalTime` | `INTEGER` (nanos) |
| `email` | `String` | `TEXT` |
| `phone` | `String` | `TEXT` |
| `url` | `String` | `TEXT` |
| `enum` | `String` | `TEXT` |
| `image` | `String` | `TEXT` (URI) |
| `file` | `String` | `TEXT` (URI) |
| `relation` | `String` | `TEXT` (FK) |
| `relationList` | `List<String>` | `TEXT` (JSON array) |
| `json` | `String` | `TEXT` |
| `password` | `String` | `TEXT` |
| `location` | `Location` | `TEXT` (JSON) |
| `collection` | `List<T>` | — |

### 3.13 Precedencia de operadores

| Nivel | Operadores |
|-------|-----------|
| 1 | `?:` (ternario) |
| 2 | `??` (null coalesce) |
| 3 | `or` |
| 4 | `and` |
| 5 | `not` |
| 6 | `==` `!=` `>` `<` `>=` `<=` |
| 7 | `+` `-` |
| 8 | `*` `/` `%` |
| 9 | `-` (unario) |
| 10 | `?.` `.` `()` |

### 3.14 Contexto de evaluación

| Contexto | Variables disponibles |
|----------|----------------------|
| `entity validation` | Campos de la entidad |
| `screen summary` | Colección de entidades |
| `rule global` | Todas las colecciones + `settings` + `today`/`now` |
| `screen label` | `item` (entidad actual) |
| `computed field` | Otros campos de la misma entidad |
| `conditional navigation` | `item` + `state` |
| `action enabledIf` | `item` + `state` |

### 3.15 Funciones built-in

| Categoría | Funciones |
|-----------|----------|
| Agregación | `sum()`, `count()`, `avg()`, `min()`, `max()` |
| Colección | `isEmpty()`, `size()` |
| Fecha | `today`, `now`, `plusDays(date, n)`, `minusDays(date, n)` |
| String | `upper()`, `lower()`, `contains()`, `startsWith()`, `endsWith()`, `length()`, `trim()` |
| Matemáticas | `abs()`, `round()`, `ceil()`, `floor()` |
| Conversión | `toString()`, `toInt()`, `toDecimal()` |

**Semántica de `count()`:** `count()` sin argumentos cuenta la colección del contexto actual. En un screen summary, cuenta la colección de la entidad de la pantalla. En una rule global, debe especificarse la colección explícitamente.

Ejemplo: `count()` en `Home` con entidad `Expense` transpila a `expenses.size`.

### 3.16 Limitaciones MVP

- `orderBy` de un solo campo
- Sin subqueries anidadas
- Sin `groupBy` en queries
- Sin index access (`[]`)
- `datetime` sin aritmética directa (usar funciones)
- Computed fields no pueden depender de otras entidades

### 3.17 TypeConverters generados

```kotlin
class Converters {
    @TypeConverter
    fun fromLocalDate(value: LocalDate?): Long? = value?.toEpochDay()
    @TypeConverter
    fun toLocalDate(value: Long?): LocalDate? = value?.let { LocalDate.ofEpochDay(it) }

    @TypeConverter
    fun fromInstant(value: Instant?): Long? = value?.toEpochMilli()
    @TypeConverter
    fun toInstant(value: Long?): Instant? = value?.let { Instant.ofEpochMilli(it) }

    @TypeConverter
    fun fromLocalTime(value: LocalTime?): Long? = value?.toNanoOfDay()
    @TypeConverter
    fun toLocalTime(value: Long?): LocalTime? = value?.let { LocalTime.ofNanoOfDay(it) }

    @TypeConverter
    fun fromSyncState(value: SyncState?): String? = value?.name
    @TypeConverter
    fun toSyncState(value: String?): SyncState? = runCatching {
        value?.let { SyncState.valueOf(it) }
    }.getOrDefault(SyncState.LOCAL_ONLY)

    @TypeConverter
    fun fromStringList(value: List<String>?): String? =
        value?.let { Json.encodeToString(it) }
    @TypeConverter
    fun toStringList(value: String?): List<String>? =
        value?.let { Json.decodeFromString(it) }

    @TypeConverter
    fun fromLocation(value: Location?): String? =
        value?.let { Json.encodeToString(it) }
    @TypeConverter
    fun toLocation(value: String?): Location? =
        value?.let { Json.decodeFromString(it) }
}
```

Timezones: almacenar siempre en UTC. Convertir a zona local solo en UI.

`Location` se define como:
```kotlin
@Serializable
data class Location(
    val lat: Double,
    val lng: Double,
)
```

---

## 4. Sistema de Plugins

### 4.1 Filosofía

Los plugins se resuelven en **tiempo de compilación vía Gradle**. No hay hot-loading en runtime.

Un plugin de Magec es un conjunto de hasta 3 artefactos:

```
mi-plugin/
├── plugin.yaml                  # Manifiesto declarativo
├── mi-plugin-gradle/            # Gradle plugin (deps, permisos, manifest entries)
├── mi-plugin-runtime/           # Android library (acciones, componentes, funciones)
└── mi-plugin-compiler/          # (Opcional) Extensiones de codegen
```

### 4.2 Manifiesto de plugin (`plugin.yaml`)

```yaml
plugin:
  id: magec-barcode-scanner
  name: Barcode Scanner
  version: 1.0.0
  description: Escanea códigos de barras y QR usando ML Kit
  author: Magec Team
  license: AGPL-3.0

trust:
  level: official                # official | community | custom
  signatureVerified: true

capabilities:
  network: false
  fileSystem: false
  location: false
  background: false

platform:
  android:
    minSdk: 26
    permissions:
      - CAMERA
    features:
      - android.hardware.camera
    dependencies:
      - com.google.mlkit:barcode-scanning:17.3.0
    gradlePlugin: com.magec.plugins:barcode-scanner-gradle:1.0.0
    runtimeArtifact: com.magec.plugins:barcode-scanner-runtime:1.0.0

actions:
  scan:
    description: Abre el escáner y devuelve el código leído
    input:
      format:
        type: text
        optional: true
      prompt:
        type: text
        optional: true
    output:
      code:
        type: text
      format:
        type: text

components:
  BarcodeScannerButton:
    description: Botón que abre el escáner
    props:
      label:
        type: text
        default: Escanear
    events:
      onScan:
        payload:
          code: text
          format: text
```

### 4.3 Consumo declarativo (app.yaml)

```yaml
plugins:
  - id: magec-barcode-scanner
    version: ">=1.0.0"

screens:
  ProductForm:
    type: form
    entity: Product
    fields:
      - name
      - price
      - barcode:
          component: BarcodeScannerButton
          label: Escanear código

  Inventory:
    type: list
    entity: Product
    actions:
      - type: call
        plugin: magec-barcode-scanner
        action: scan
        params:
          format: EAN-13
        onSuccess:
          - type: set
            field: barcode
            value: result.code
```

### 4.4 Shorthand de plugin action

```yaml
action: pluginId.actionName
```
Se normaliza a:
```yaml
type: call
plugin: pluginId
action: actionName
```

### 4.5 Resolución de plugins

Orden de prioridad:
1. Carpeta `plugins/` local
2. Repositorio Maven declarado en `settings.gradle.kts`
3. Registry oficial (`registry.magec.dev`)
4. Git repository (referencia directa)

```yaml
plugins:
  - id: magec-barcode-scanner
    version: ">=1.0.0"
    # source: auto
  - id: mi-plugin-custom
    version: ">=1.0.0"
    source: git
    url: https://github.com/org/plugin
    ref: main
```

### 4.6 Lockfile de plugins (`plugins.lock.yaml`)

El lockfile se encuentra en `<project-root>/plugins.lock.yaml` y debe versionarse para garantizar builds reproducibles.

```yaml
plugins:
  - id: magec-barcode-scanner
    version: ">=1.0.0"
    resolvedVersion: 1.0.1
    source: registry
    integrity: sha256:abc123def456...
    dependencies:
      - com.google.mlkit:barcode-scanning:17.3.0
```

### 4.7 Auditoría

```bash
magec plugin audit              # audita todos los plugins
magec plugin inspect <id>       # permisos, deps, capabilities, trust, checksum
```

### 4.8 Modelo de confianza

Las `capabilities` son **declarativas** (informan qué necesita el plugin). Sirven para auditoría, advertencias al desarrollador, y políticas de registry. No garantizan aislamiento en runtime.

**Nota futura:** ejecución en proceso separado (`:plugin`) como opción avanzada.

### 4.9 Consumer R8/ProGuard rules

Cada plugin incluye `proguard-consumer.txt` en su runtime AAR. El Gradle plugin de Magec mergea todas las consumer rules. Conflictos generan warning.

---

## 5. Stack Tecnológico Definitivo

| Componente | Tecnología | Justificación |
|-----------|-----------|--------------|
| **UI** | Jetpack Compose + Material 3 | Declarativo, oficial |
| **Navegación** | Compose Navigation type-safe | Rutas type-safe |
| **BD local** | Room | Oficial, maduro, fácil codegen |
| **Red** | Ktor Client + kotlinx.serialization | Kotlin-nativo, ligero |
| **Async** | Kotlin Coroutines + Flow | Estándar |
| **DI** | **Koin** (sin annotation processing) | Fácil de generar, plugins friendly |
| **Carga imágenes** | Coil | Compose-native |
| **Preferencias** | DataStore | Moderno |
| **Secure storage** | EncryptedSharedPreferences | Tokens de auth |
| **Background** | WorkManager | Trabajos garantizados |
| **Testing unitario** | JUnit 5 + MockK + Turbine | Moderno, flows |
| **Testing UI** | Compose UI Test + Paparazzi | Sin emulador |
| **CLI build** | Kotlin/JVM + shadowJar → GraalVM | JDK ya requerido |
| **Codegen** | KotlinPoet | Standard de facto |
| **Parser DSL** | kaml + JSON Schema | Validación fuerte |
| **Paginación** | Paging 3 + PagingSource / RemoteMediator | Estándar |
| **Gradle** | Kotlin DSL + Version Catalogs | Build moderno |

---

## 6. Arquitectura del CLI

### 6.1 Distribución

MVP: Fat JAR distribuido vía curl. V1.0: GraalVM native image.

### 6.2 Comandos

| Comando | Responsabilidad | ¿Invoca Gradle? |
|---------|----------------|:---------------:|
| `magec init` | Inicializa proyecto | No |
| `magec create <name>` | Scaffolding desde template | No |
| `magec doctor` | Diagnostica entorno | No |
| `magec doctor --fix` | Repara problemas | No |
| `magec install-sdk` | Instala Android SDK | No |
| `magec devices` | Lista dispositivos y AVDs | No |
| `magec emulator create` | Crea AVD | No |
| `magec emulator start` | Inicia emulador | No |
| `magec emulator stop` | Detiene emulador | No |
| `magec run [--env dev]` | DSL → Codegen → Build → Run | Sí |
| `magec build debug [--env dev]` | DSL → Codegen → Build APK | Sí |
| `magec build release [--env prod]` | DSL → Codegen → Build APK release | Sí |
| `magec build aab [--env prod]` | DSL → Codegen → Build AAB | Sí |
| `magec test [--with-instrumented]` | Ejecuta tests | Sí |
| `magec lint` | Linter | Sí |
| `magec preview` | Screenshots Paparazzi | Sí |
| `magec logs` | Stream logcat | No |
| `magec dashboard` | Servidor local dev | No |

**Dashboard local — Seguridad:** El dashboard escucha solo en `127.0.0.1` (loopback). Puerto aleatorio o configurable. Token aleatorio generado al iniciar. No sirve filesystem arbitrario. Deshabilitado en CI con `MAGEC_CI=true`.

> **Estado real (2026-10):** este bloque es de diseño. Implementados hoy: `init`,
> `create`, `doctor`, `run`, `build`, `test`, `preview`, `logs`, `clean`,
> `translate`, `plugin create|publish|audit` (los `plugin` y `dashboard` fallan
> honestamente con exit≠0 hasta su implementación real — ver
> `docs/ENGINEERING-ROADMAP.md`, F7/F8). `magec lint`, `magec plugin build` y
> `magec plugin test` no existen todavía.
| `magec plugin create` | Scaffold plugin | No |
| `magec plugin build` | Build plugin | Sí |
| `magec plugin test` | Test plugin | Sí |
| `magec plugin audit` | Auditoría de plugins | No |
| `magec plugin inspect <id>` | Inspección de plugin | No |
| `magec plugin update` | Recalcula lockfile | No |
| `magec plugin verify` | Verifica integridad | No |
| `magec plugin publish` | Publica plugin al registry | No |
| `magec clean` | Limpia artifacts | Sí |
| `magec upgrade` | Actualiza CLI | No |

**Asset pipeline:** Entrada: `assets/icon.png` (1024x1024 PNG). Salida: mipmaps generados vía `BitmapFactory` + adaptive icon XML + splash con AndroidX SplashScreen. Validación en `magec doctor`. Sin dependencias externas.

---

## 7. Capa de Datos

### 7.1 Modelo de datos

Todas las entidades usan tipos ricos. `currency` es `Long` en unidad menor. Fechas son `LocalDate`/`Instant`/`LocalTime` con TypeConverters numéricos.

`default: now` se resuelve por tipo: `LocalDate.now()` para `date`, `Instant.now()` para `datetime`, `LocalTime.now()` para `time`.

`default` para currency está en major units: `default: 10` → `1000L`.

### 7.2 Tipos de campo y su mapping

| Tipo DSL | Kotlin | Room/SQLite | Widget Compose |
|----------|--------|-------------|---------------|
| `text` | `String` | `TEXT` | `OutlinedTextField` |
| `longText` | `String` | `TEXT` | `OutlinedTextField` (multiline) |
| `int` | `Int` | `INTEGER` | `OutlinedTextField` (number) |
| `decimal` | `Double` | `REAL` | `OutlinedTextField` (decimal) |
| `boolean` | `Boolean` | `INTEGER` | `Switch` / `Checkbox` |
| `date` | `LocalDate` | `INTEGER` (epoch day) | `DatePickerDialog` |
| `datetime` | `Instant` | `INTEGER` (epoch millis) | `DatePicker` + `TimePicker` |
| `time` | `LocalTime` | `INTEGER` (nanos) | `TimePickerDialog` |
| `email` | `String` | `TEXT` | `OutlinedTextField` (email) |
| `phone` | `String` | `TEXT` | `OutlinedTextField` (phone) |
| `url` | `String` | `TEXT` | `OutlinedTextField` (url) |
| `enum` | `String` | `TEXT` | `DropdownMenu` / chips |
| `image` | `String` | `TEXT` (URI) | Image picker + Coil |
| `file` | `String` | `TEXT` (URI) | File picker |
| `relation` | `String` | `TEXT` (FK) | `DropdownMenu` con query |
| `relationList` | `List<String>` | TypeConverter JSON | Multi-select chips |
| `json` | `String` | `TEXT` (JSON) | `OutlinedTextField` (mono) |
| `password` | `String` | `TEXT` | `OutlinedTextField` (password) |
| `currency` | `Long` | `INTEGER` | `OutlinedTextField` (decimal + símbolo) |
| `location` | `Location` (lat, lng) | TypeConverter JSON | Map picker |

### 7.3 Patrón offline-first

`NetworkBoundResource` expone dos flujos separados:

```kotlin
sealed interface RefreshState {
    object Idle : RefreshState
    object Refreshing : RefreshState
    object Success : RefreshState
    data class Error(val throwable: Throwable) : RefreshState
}

class NetworkBoundResource<T>(
    private val query: () -> Flow<T>,
    private val fetch: suspend () -> T,
    private val saveFetchResult: suspend (T) -> Unit,
    private val shouldFetch: (T?) -> Boolean = { true },
) {
    val data: Flow<T>
    val refreshState: StateFlow<RefreshState>
}
```

`shouldFetch` se evalúa con el primer valor de `query`, o `null` si no hay datos locales.

### 7.4 Metadata de sincronización

Cuando `data.backend != none`, todas las entidades incluyen:

```kotlin
enum class SyncState { LOCAL_ONLY, PENDING_UPLOAD, SYNCED, CONFLICT, PENDING_DELETE }

@ColumnInfo(name = "sync_state")
val syncState: SyncState = SyncState.LOCAL_ONLY

@ColumnInfo(name = "server_id")
val serverId: String? = null

@ColumnInfo(name = "deleted_at")
val deletedAt: Instant? = null

@ColumnInfo(name = "version")
val version: Long = 1
```

Transiciones:
```
LOCAL_ONLY → PENDING_UPLOAD → SYNCED
SYNCED → PENDING_UPLOAD (al editar)
SYNCED → CONFLICT (409 del servidor)
PENDING_DELETE → (borrado tras confirmación servidor)
```

Soft delete: queries excluyen `deletedAt != null`. Estrategia de conflictos: server wins.

Cuando `data.backend != none`, el repositorio generado implementa la siguiente lógica de sync:
- `save(entity)`: marca `syncState = PENDING_UPLOAD`. Si es nueva (`LOCAL_ONLY`), pasa a `PENDING_UPLOAD`. Si estaba `SYNCED`, pasa a `PENDING_UPLOAD`.
- `delete(entity)`: marca `deletedAt = Instant.now()` y `syncState = PENDING_DELETE`.
- `version` se incrementa en edición local.
- `SyncWorker` procesa periódicamente `PENDING_UPLOAD` y `PENDING_DELETE`.

### 7.5 Contrato REST

```
GET    /api/{entity}              → { "data": [Entity], "total": N }
GET    /api/{entity}/{id}         → { "data": Entity }
POST   /api/{entity}              → { "data": Entity }
PUT    /api/{entity}/{id}         → { "data": Entity }   (body incluye version)
DELETE /api/{entity}/{id}         → 204 No Content
GET    /api/{entity}?since={ts}   → { "data": [Entity] }  (sync incremental)
```

Control de concurrencia: `PUT` incluye `version`. Servidor responde `200` o `409 Conflict`.

Formato de error:
```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "fields": { "amount": "must be greater than 0" }
  }
}
```

Paginación: `GET /api/{entity}?page=1&limit=50` → `{ "data": [...], "total": 150, "page": 1, "pages": 3 }`

### 7.6 Configuración de auth

```yaml
data:
  auth: apiKey
  apiKeyName: X-API-Key
  apiKeyIn: header
  apiKey: secret:API_KEY
```

Tipos soportados en MVP: `none`, `bearer`, `apiKey`.

### 7.7 Estrategia `id` / `serverId`

El cliente genera `id` como UUID. El servidor puede usar ese `id`. `serverId` queda opcional para backends que asignen identificador propio.

### 7.8 Paginación

- **Local-only**: `PagingSource` generado a partir de Room DAO
- **Remoto**: `RemoteMediator` con llamadas paginadas al endpoint REST

### 7.9 Relaciones

- **`relation`**: FK a otra entidad. Room `@ForeignKey` con `CASCADE`
- **`relationList`**: `List<String>` como JSON en columna `TEXT` (MVP). Post-MVP: tabla intermedia

Las queries que cargan relaciones se generan con `@Transaction` para evitar resultados inconsistentes.

### 7.10 Migraciones de BD

Default debug: `fallbackToDestructiveMigration()`. Release: el usuario elige destructiva o manual. El codegen genera `Migration_X_Y.kt` skeleton al detectar cambios. El CLI advierte.

### 7.11 Computed fields

MVP: calculados en memoria (`@Ignore`). Se recalculan en el repositorio antes de emitir. Pueden depender de otros campos de la misma entidad. No se pueden ordenar ni filtrar en queries SQL.

### 7.12 Background sync

`SyncWorker` generado cuando `data.backend != none`. Procesa `PENDING_UPLOAD` y `PENDING_DELETE`. Constraints configurables.

---

## 8. Estructura del Monorepo

```
magec/
├── README.md
├── LICENSE                              # AGPL-3.0
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   ├── wrapper/
│   └── convention-plugins/
│
├── docs/
│
├── dsl/
│   ├── magec-dsl-schema/             # JSON Schema v1 (appspec-v1.json)
│   ├── magec-dsl-model/              # AppSpec (modelo Kotlin)
│   └── magec-dsl-parser/             # Parser + validador semántico
│
├── sel/
│   ├── magec-sel-grammar/            # Gramática PEG
│   ├── magec-sel-parser/             # Parser → SEL AST
│   └── magec-sel-transpiler/         # SEL AST → KotlinPoet
│
├── codegen/
│   ├── magec-codegen-core/           # Core generators + KotlinPoet helpers
│   ├── magec-codegen-entity/         # Entity + DAO + Repository + Api
│   ├── magec-codegen-screen/         # Screen + ViewModel + UiState
│   ├── magec-codegen-app/            # App, Manifest, Theme, NavGraph, DI, Database
│   └── magec-codegen-gradle/         # Build files
│
├── gradle-plugin/
│   └── magec-gradle-plugin/          # Magec Gradle plugin
│
├── runtime/
│   └── magec-runtime-android/
│       ├── ui/
│       ├── nav/
│       ├── form/
│       ├── perm/
│       ├── data/
│       ├── plugin/
│       ├── theme/
│       ├── error/
│       ├── auth/
│       ├── sync/
│       └── analytics/
│
├── cli/
│   └── magec-cli/
│
├── plugins/
│   ├── official/
│   └── examples/
│
├── examples/
│   ├── expenses/
│   ├── inventory/
│   └── booking/
│
├── test-fixtures/
│   └── dsl-samples/                      # minimal.yaml, full-featured.yaml, invalid-*.yaml
├── templates/
└── ci/
```

---

## 9. Esquema DSL Completo

> **JSON Schema canónico:** `dsl/magec-dsl-schema/src/main/resources/schemas/appspec-v1.json`
> **Fixtures de validación:** `test-fixtures/dsl-samples/` (minimal.yaml, full-featured.yaml, invalid-*.yaml)

### 9.1 App spec completo de ejemplo (v1.0)

```yaml
schema: "1.0"

app:
  name: Expenses
  id: com.example.expenses
  version: 1.0.0
  versionCode: 1
  minSdk: 26
  targetSdk: latest
  description: Gestor de gastos personales
  category: finance

theme:
  primary: "#2563EB"
  secondary: "#7C3AED"
  surface: "#FFFFFF"
  darkMode: system
  font: default
  rounding: medium

use:
  - internet
  - camera
  - notifications

auth:
  email:
    enabled: true
    verification: true
  biometric:
    enabled: true

data:
  backend: rest
  baseUrl: https://api.example.com
  auth: bearer
  env:
    dev:
      baseUrl: https://dev.api.example.com
    prod:
      baseUrl: https://api.example.com

secrets:
  - API_KEY
  - SUPABASE_ANON_KEY

entities:
  Expense:
    label: Gasto
    pluralLabel: Gastos
    fields:
      amount:
        type: currency
        required: true
        min: 0
        label: Importe
      category:
        type: enum
        values: [Food, Transport, Home, Leisure]
        label: Categoría
      date:
        type: date
        default: now
        label: Fecha
      note:
        type: longText
        optional: true
        label: Nota
      photo:
        type: image
        optional: true
        label: Foto
      total:
        type: currency
        computed: amount * 1.21
    permissions:
      write: authenticated
      read: authenticated
      delete: authenticated

screens:
  Home:
    type: list
    entity: Expense
    label: Mis Gastos
    sort: date desc
    search:
      - note
      - category
    filter:
      - field: category
        type: chips
      - field: date
        type: dateRange
    summary:
      total:
        label: Total mensual
        expression: sum(expenses where date.month == today.month, amount)
      count:
        label: Total gastos
        expression: count()
    items:
      title: note
      subtitle: category
      trailing: amount
      image: photo
    empty:
      icon: receipt
      title: Sin gastos aún
      message: Registra tu primer gasto tocando el botón +
    actions:
      - type: navigate
        label: Nuevo
        icon: add
        route: ExpenseForm

  ExpenseForm:
    type: form
    entity: Expense
    label: >
      item.id != null ? "Editar Gasto" : "Nuevo Gasto"
    fields:
      - amount
      - category
      - date
      - note
      - photo
    layout: vertical
    onSave:
      - type: save
        validate: true
      - type: back
    onDelete:
      - type: delete
        confirm: "¿Eliminar este gasto?"
      - type: back

  ExpenseDetail:
    type: detail
    entity: Expense
    label: note
    fields:
      - amount
      - category
      - date
      - note
      - photo
    actions:
      - type: navigate
        label: Editar
        icon: edit
        route: ExpenseForm
      - type: delete
        label: Eliminar
        icon: delete
        confirm: "¿Eliminar este gasto?"
        onSuccess:
          - type: back

  Summary:
    type: dashboard
    label: Resumen
    widgets:
      - type: chart
        kind: pie
        entity: Expense
        groupBy: category
        value: amount
      - type: stat
        label: Total mensual
        expression: sum(expenses where date.month == today.month, amount)
      - type: list
        label: Recientes
        entity: Expense
        limit: 5
        sort: date desc

  Settings:
    type: settings
    label: Configuración
    sections:
      - title: Preferencias
        fields:
          - monthlyBudget
          - currency
      - title: Cuenta
        fields:
          - email      # built-in: muestra el email del usuario, read-only
          - logout     # built-in: botón de cerrar sesión

navigation:
  start: Home
  type: bottomTabs
  tabs:
    - label: Gastos
      icon: receipt
      route: Home
    - label: Resumen
      icon: chart
      route: Summary
    - label: Ajustes
      icon: settings
      route: Settings
  routes:
    ExpenseForm:
      screen: ExpenseForm
    ExpenseDetail:
      screen: ExpenseDetail
      params:
        id: string

rules:
  expenseValid: amount > 0 and category != empty and date <= today
  overBudget: sum(expenses where date.month == today.month, amount) > settings.monthlyBudget
  recentExpenses: expenses where date >= today - 7 orderBy date desc limit 5

plugins:
  - id: magec-charts
    version: ">=1.0.0"

settings:
  monthlyBudget:
    type: currency
    default: 1000
    label: Presupuesto mensual
  currency:
    type: enum
    values: [EUR, USD, MXN]
    default: EUR
    label: Moneda
```
**Campos especiales de Settings:** `fields` en secciones de settings puede referenciar controles built-in: `email` (muestra el email del usuario actual, read-only) y `logout` (botón de cerrar sesión).

### 9.2 Forma canónica de acciones

Toda acción tiene `type` explícito. El parser acepta shorthand y normaliza:

```yaml
# Shorthand
- label: Nuevo
  navigate: ExpenseForm

# Normalizado a
- type: navigate
  label: Nuevo
  route: ExpenseForm
```

```yaml
# Shorthand plugin action
action: magec-barcode-scanner.scan

# Normalizado a
type: call
plugin: magec-barcode-scanner
action: scan
```

Tipos de acción:

| `type` | Requerido | Opcional |
|--------|----------|---------|
| `navigate` | `route` | `params` |
| `back` | — | — |
| `save` | — | `validate` (bool) |
| `delete` | — | `confirm` |
| `call` | `plugin`, `action` | `params` |
| `set` | `field`, `value` | — |
| `openUrl` | `url` | — |
| `share` | `data` | — |
| `logout` | — | `confirm` |
| `startWorker` | `worker` | `constraints` |
| `submitForm` | — | — |
| `refresh` | — | — |
| `showSnackbar` | `message` | — |
| `showDialog` | `title`, `message` | `actions` |
| `requestPermission` | `permission` | — |

Propiedades comunes: `label`, `icon`, `confirm`, `enabledIf`, `visibleIf`, `onSuccess` (acción o array), `onError` (acción o array).

`value` en acciones `set` es una expresión SEL evaluada en el contexto del resultado de la acción anterior.

### 9.3 Schema de pantalla

| Propiedad | Tipo | Descripción |
|-----------|------|-------------|
| `type` | `list|detail|form|login|register|settings|dashboard|custom|web|wizard` | Tipo de pantalla |
| `entity` | `string` | Entidad asociada |
| `label` | `string` (SEL) | Título, puede ser expresión |
| `sort` | `string` | Patrón `field asc\|desc` |
| `search` | `string[]` | Campos buscables |
| `filter` | `{field, type}[]` | Filtros (type: chips, dateRange, select, toggle) |
| `summary` | `{label, expression}` | Indicadores resumen |
| `items` | `{title, subtitle?, trailing?, image?}` | Configuración de items de lista |
| `empty` | `{icon, title, message?}` | Estado vacío |
| `fields` | `(string|{field: {component?, label?, visibleIf?, enabledIf?}})[]` | Campos visibles |
| `layout` | `vertical|horizontal|grid` | Layout del formulario |
| `actions` | `action[]` | Acciones de la pantalla |
| `onSave` | `action|action[]` | Pipeline de guardado |
| `onDelete` | `action|action[]` | Pipeline de borrado |
| `sections` | `{title, fields}[]` | Solo para settings |
| `widgets` | `widget[]` | Solo para dashboard |

### 9.4 Schema de rutas

| Propiedad | Tipo | Descripción |
|-----------|------|-------------|
| `screen` | `string` | Screen destino |
| `params` | `object` (nombre → tipo) | Parámetros de navegación |
| `deepLinks` | `string[]` | Patrones de deep link |

Ejemplo:

```yaml
routes:
  ExpenseDetail:
    screen: ExpenseDetail
    params:
      id: string
    deepLinks:
      - "expenses/{id}"
```

### 9.5 Mapping `use:` → permisos Android

| `use:` | API < 33 | API >= 33 | Notas |
|--------|----------|-----------|-------|
| `internet` | `INTERNET`, `ACCESS_NETWORK_STATE` | Mismos | — |
| `camera` | `CAMERA` | `CAMERA` | Feature declaration |
| `notifications` | — | `POST_NOTIFICATIONS` | Obligatorio API 33+ |
| `biometrics` | `USE_FINGERPRINT` (26-27) / `USE_BIOMETRIC` (28+) | `USE_BIOMETRIC` | **Retirado (T23)**: sin puerta biométrica real en codegen/runtime; vuelve con ella. No declarar permisos huérfanos |
| `location` | `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Mismos | Foreground disclosure |
| `locationBackground` | `ACCESS_BACKGROUND_LOCATION` | Mismo | Justificación Play Store |
| `storage` | `READ/WRITE_EXTERNAL_STORAGE` | `READ_MEDIA_*` | Solo si se declara |
| `bluetooth` | API < 31: `BLUETOOTH`, `BLUETOOTH_ADMIN` | API >= 31: `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` | — |
| `alarms` | — | `SCHEDULE_EXACT_ALARM` | Restringido |

---

## 10. Estrategia de Codegen

### 10.1 Principios

1. **Determinismo**: mismo spec → mismo código
2. **Legibilidad**: código formateado, convenciones Kotlin
3. **Modularidad**: un archivo por responsabilidad
4. **Estabilidad**: regeneraciones no rompen el build
5. **Separación**: todo en `.android-generated/`, nunca mezclado con código de usuario

### 10.2 Flujo de generación

```
AppSpec (modelo validado)
  │
  ├─► GradleGenerator ─────► build.gradle.kts, settings.gradle.kts, libs.versions.toml
  ├─► ManifestGenerator ───► AndroidManifest.xml
  ├─► ThemeGenerator ──────► Theme.kt, Color.kt, Type.kt
  ├─► EntityGenerator ─────► Por entidad: Entity.kt, Dao.kt, Repository.kt [+ Api.kt]
  ├─► DatabaseGenerator ───► AppDatabase.kt
  ├─► ScreenGenerator ─────► Por screen: ViewModel.kt, UiState.kt, ScreenContent.kt
  ├─► NavGraphGenerator ───► NavGraph.kt, MainActivity.kt
  ├─► DiGenerator ─────────► AppModule.kt (condicional: database, network, auth, settings, runtime)
  ├─► AppClassGenerator ───► MagecApp.kt
  ├─► RulesGenerator ──────► Rules.kt
  ├─► SettingsGenerator ───► SettingsDataStore.kt, SettingsRepository.kt
  ├─► ResourceGenerator ───► strings.xml, colors.xml, themes.xml
  └─► ConvertersGenerator ─► Converters.kt
```

### 10.3 Estructura de `.android-generated/`

```
.android-generated/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew
├── gradlew.bat
├── gradle/
│   └── libs.versions.toml
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/example/expenses/
│       │   ├── MagecApp.kt
│       │   ├── MainActivity.kt
│       │   ├── theme/
│       │   ├── entity/
│       │   ├── screen/
│       │   │   ├── home/
│       │   │   ├── expenseform/
│       │   │   ├── expensedetail/
│       │   │   ├── summary/
│       │   │   └── settings/
│       │   ├── nav/
│       │   ├── di/
│       │   ├── rules/
│       │   ├── settings/
│       │   └── Converters.kt
│       └── res/
```

### 10.4 Validación semántica

El parser valida post-JSON Schema:

- Screen referencia entidad existente
- Navegación apunta a screen existente
- Rule usa campos existentes
- `relationTo` apunta a entidad definida
- Plugin action existe en el plugin declarado
- `onSuccess.set.field` existe en la entidad
- `computed` no genera ciclos (detección topológica)
- Tipos de expresiones compatibles con el contexto
- `state.campo` existe en el UiState de esa pantalla
- Toda referencia `secret:NAME` está declarada en `secrets:`
- `app.id` cumple el patrón `^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$` (mínimo 2 segmentos)

Errores incluyen ubicación y sugerencia:

```
Error: screen 'Home' references entity 'Expnese' which is not defined.
       Did you mean 'Expense'?
       at app.yaml:42

Error: data.apiKey references secret 'API_KEY' which is not declared.
       at app.yaml:31
```

---

## 11. Runtime Library

### 11.1 AsyncValue

```kotlin
sealed class AsyncValue<out T> {
    object Loading : AsyncValue<Nothing>()
    object Empty : AsyncValue<Nothing>()
    data class Success<T>(val data: T) : AsyncValue<T>()
    data class Error(val throwable: Throwable) : AsyncValue<Nothing>()
}
```

### 11.2 FormState

```kotlin
data class FormState<T>(
    val entity: T,
    val original: T,
    val errors: Map<String, List<String>> = emptyMap(),
    val isDirty: Boolean = false,
    val isSaving: Boolean = false,
)
```

### 11.3 NetworkBoundResource

```kotlin
class NetworkBoundResource<T>(
    query: () -> Flow<T>,
    fetch: suspend () -> T,
    saveFetchResult: suspend (T) -> Unit,
    shouldFetch: (T?) -> Boolean = { true },
) {
    val data: Flow<T>
    val refreshState: StateFlow<RefreshState>
}
```

### 11.4 PluginRegistry

```kotlin
class PluginRegistry {
    fun registerAction(id: String, handler: ActionHandler)
    fun registerComponent(id: String, component: PluginComponent)
    fun registerFunction(id: String, fn: PluginFunction)
    fun registerValidator(id: String, validator: PluginValidator)
    fun registerAuthProvider(id: String, provider: AuthProvider)
    fun registerDataSource(id: String, source: DataSource)

    suspend fun dispatchAction(id: String, input: ActionInput): ActionResult
}
```

### 11.5 Componentes Compose base

- `LoadingScreen(message)` — `CircularProgressIndicator` + texto
- `ErrorScreen(message, onRetry?)` — icono error + botón reintentar
- `EmptyScreen(icon, title, message?, actionLabel?, onAction?)` — estado vacío

### 11.6 MagecApp

```kotlin
open class MagecApp : Application() {
    override fun onCreate() {
        super.onCreate()
        startKoin {
            androidContext(this@MagecApp)
            modules(databaseModule, repositoryModule, screenModule, runtimeModule)
        }
        initializePlugins()
    }
}
```

### 11.7 ErrorMapper

```kotlin
class ErrorMapper {
    fun map(throwable: Throwable): String
    // NetworkError → "Sin conexión"
    // 401 → refresh token o logout
    // 403 → mensaje del servidor
    // 409 → "El elemento fue modificado. Recarga para ver los cambios."
    // 422 → errores de validación por campo
    // 5xx → "Error del servidor. Intenta más tarde."
}
```

---

## 12. Auth, Secretos y Entornos

### 12.1 Auth Model

```kotlin
data class User(
    val id: String,
    val email: String?,
    val displayName: String?,
)

data class AuthSession(
    val token: String,
    val refreshToken: String,
    val expiresAt: Instant,
    val user: User,
)

sealed interface AuthState {
    object Unknown : AuthState
    object LoggedOut : AuthState
    object LoggingIn : AuthState
    data class LoggedIn(val session: AuthSession) : AuthState
    object Expired : AuthState
    object Refreshing : AuthState
}
```

- Token storage: `EncryptedSharedPreferences`
- Refresh: automático vía Ktor interceptor
- Logout: limpia tokens + navega a login
- Email verification: pantalla post-registro con reenvío
- Password reset: pantalla de solicitud + nueva contraseña

### 12.2 Ownership

**MVP**: solo `authenticated` y `public` como niveles de permiso. `owner` se reintroduce en fase backend con campos `createdBy` y `updatedBy`.

### 12.3 Secretos

`app.yaml` nunca contiene secretos reales. La sintaxis `secret:NAME` referencia una variable de entorno:

```yaml
secrets:
  - API_KEY
  - SUPABASE_ANON_KEY

data:
  auth: apiKey
  apiKey: secret:API_KEY
```

- Resolución en build: `System.getenv("API_KEY")`
- `.env.local`: valores para desarrollo (gitignored)
- `local.properties`: valores Android-specific
- **Precedencia:** `System.getenv()` tiene prioridad sobre `.env.local`

### 12.4 Release signing

Solo por variables de entorno, nunca argumentos CLI:

```bash
MAGEC_KEYSTORE_PATH=/path/to/release.jks \
MAGEC_KEYSTORE_PASSWORD=... \
MAGEC_KEY_ALIAS=upload \
MAGEC_KEY_PASSWORD=... \
magec build release
```

Debug keystore se genera automáticamente.

Opcional: `--keystore-password-stdin` permite pasar la contraseña del keystore por stdin.

### 12.5 Selección de entorno

```bash
magec run --env dev
magec build release --env prod
```

Default: `dev` para run/debug, `prod` para release.

---

## 13. Estrategia de Testing

### 13.1 Pirámide

```
         ┌──────────┐
         │   E2E    │  Paparazzi screenshots + instrumented
         ├──────────┤
         │Integration│  Build + APK assembly + emulator smoke
         ├──────────┤
         │   Unit   │  DSL parsing, SEL transpiler, codegen output, runtime
         └──────────┘
```

### 13.2 Unit tests

Los fixtures de test están en `test-fixtures/dsl-samples/`:
- `minimal.yaml` — app mínima válida
- `full-featured.yaml` — app completa válida
- `invalid-*.yaml` — casos de error (validación semántica)

Tests mínimos:
- DSL parser acepta `minimal.yaml` y `full-featured.yaml`
- DSL parser rechaza `invalid-*.yaml` con mensajes de error específicos
- SEL transpiler: input → expected Kotlin (snapshot)
- Codegen snapshot: AppSpec → expected file output
- Runtime: AsyncValue, FormState, NetworkBoundResource, PluginRegistry

### 13.3 Screenshot tests (Paparazzi)

- List: loading, empty, error, success
- Detail: cargado, con imagen, sin imagen
- Form: crear, editar, errores de validación
- Auth: login, registro, recuperación
- Settings: secciones
- Dashboard: widgets

### 13.4 CI

- Unit tests + Paparazzi: siempre
- Build APK debug: siempre
- Instrumented tests: opcional (`--with-instrumented`)
- Integración con Firebase Test Lab documentada

### 13.5 Abstracción de screenshot testing

Interfaz `ScreenshotProvider` en runtime. Paparazzi como principal. Roborazzi como alternativa. Emulador headless como fallback.

---

## 14. Funcionalidades Adicionales (post-MVP)

### 14.1 i18n

- Claves generadas como `entity_Expense_field_amount_label`
- Plurales desde `pluralLabel`
- Formatos de fecha/moneda según locale del dispositivo
- RTL: `android:supportsRtl="true"` automático
- Fallback: `app.yaml` default, `app.{locale}.yaml` overrides

### 14.2 Accesibilidad

- Content descriptions auto-generados de labels
- Focus order según `fields:` en DSL
- Touch targets mínimo 48dp
- Contraste validado contra WCAG AA (warning)
- Error labels en `semantics {}`
- Live regions en listas y summaries

### 14.3 Límites del DSL

Apps no aptas para Magec:
- Juegos
- UI extremadamente custom (fuera de Material 3)
- Múltiples Activities/Services complejos
- Rendimiento extremo (audio/video real-time)
- Control granular del ciclo de vida Android

### 14.4 Escalabilidad

- Configuration cache Gradle
- Remote build cache para CI
- Codegen incremental
- Fast-run mode (futuro)

### 14.5 Secure self-update

- `magec upgrade` con checksums y firmas
- Canal stable/beta

### 14.6 Telemetría opt-in

- Nunca por defecto
- Sin contenido de `app.yaml`
- `MAGEC_TELEMETRY=0` para deshabilitar

### 14.7 Licencia del código generado

El código generado pertenece al usuario. Sin restricciones de licencia. Runtime bajo Apache-2.0.

### 14.8 Migración de versión del DSL

`magec migrate` para `schema: "1.0"` → `"2.0"`. Breaking changes documentados por versión.

---

## 15. Roadmap

### Fase 1 — Fundación (Meses 1-3)
**Objetivo:** App local con una entidad corriendo desde CLI sin Android Studio.

- Setup monorepo Gradle + version catalog + convention plugins
- `magec-dsl-model`, `magec-dsl-parser` (YAML → AppSpec + JSON Schema + validación semántica)
- `magec-codegen-*` (core, entity, screen, app, gradle)
- `magec-runtime-android` core (AsyncValue, LoadingScreen, ErrorScreen, EmptyScreen, NetworkBoundResource)
- `magec-gradle-plugin` (codegen task integrada en build)
- CLI: `init`, `create`, `doctor`, `run`, `build debug`, `clean`, `install-sdk`
- `magec-sel-*` (grammar, parser, transpiler)
- Ejemplo `expenses` local-only
- Tests unitarios + Paparazzi screenshots
- CI pipeline básico

### Fase 2 — DSL Completo (Meses 3-5)

- Todos los tipos de campo en codegen y runtime
- Screen types restantes (dashboard, wizard, web, login, register)
- Auth básico (email)
- `magec test`, `magec preview`, `magec lint`
- `magec doctor --fix` completo
- SEL completo (date arithmetic, computed fields, rules globales)
- Ejemplo `inventory` local
- Screenshot tests para todos los estados

### Fase 3 — Plugins (Meses 5-8)

- Plugin manifest parser + resolution (Maven, git, local, registry)
- PluginRegistry + ActionDispatcher en runtime
- Plugins oficiales: barcode-scanner, biometric-auth, charts
- `magec plugin create/build/test/publish/audit/inspect`
- `magec emulator create/start/stop`
- `magec dashboard`
- Ejemplo `inventory` con barcode plugin + `booking`

### Fase 4 — Backend y Offline (Meses 8-11)

- Ktor ApiGenerator en codegen
- SyncEngine + ConnectivityChecker + SyncWorker en runtime
- Supabase + Firebase backend support
- Auth providers (Google, biometric)
- `magec build aab`
- Configuración de entornos (`--env`)
- Ejemplo `expenses` con backend REST

### Fase 5 — Avanzado (Meses 11-14)

- Wizard screens, push notifications, Stripe payments
- Google Maps plugin
- i18n completo
- Widgets (Glance)

### Fase 6 — Producción (Meses 14-18)

- CLI GraalVM native image
- Plugin registry público
- Documentación completa (MkDocs)
- CI/CD templates
- AI-assisted app spec generation

---

## 16. Resumen de Decisiones

| Decisión | Elección | Rechazado | Motivo |
|----------|---------|-----------|--------|
| **Modelo ejecución** | Codegen Kotlin nativo | Runtime interpretado | Rendimiento, debugging, APK ligero |
| **Motor expresiones** | Transpilador SEL → Kotlin | JEXL, MVEL | Type-safe, compilado |
| **Sistema plugins** | Gradle plugins + AARs | Hot-loading runtime | Simple, tipo-safe |
| **DI** | Koin (sin annotations) | Hilt | Fácil codegen, extensible |
| **Currency** | `Long` (minor units) | `Double` | Precisión exacta |
| **Fechas** | `LocalDate`/`Instant`/`LocalTime` | `Long` | Type-safe, compatible con SEL |
| **DateConverter** | `Long` (epoch) | `String` ISO | Eficiente, queries rápidas |
| **SyncState storage** | `String` (TypeConverter) | `Int` ordinal | Legible en BD |
| **Offline-first** | `NetworkBoundResource` con flujos separados | `Flow<ResourceState>` | Más simple para ViewModels |
| **Auth storage** | `EncryptedSharedPreferences` | DataStore encrypt | Más simple para tokens |
| **Route** | Type-safe Compose Navigation | String-based | Sin errores en runtime |
| **Screenshot** | Paparazzi | Roborazzi, emulador | Standalone, maduro |
| **Codegen** | KotlinPoet | String templates | Imports management |
| **Parser DSL** | kaml + JSON Schema | SnakeYAML suelto | Validación fuerte |
| **Red** | Ktor Client | Retrofit | Kotlin-native, ligero |
| **Paginación** | Paging 3 | Custom | Estándar, PagingSource y RemoteMediator |
| **Relaciones** | JSON columna (MVP) | Tabla intermedia | Simple, suficiente para MVP |
| **Sandbox plugins** | No (trust model) | SecurityManager | Inviable en Android |
| **Licencia** | Apache-2.0 | MIT, GPL | Permisivo, protege patentes |

---

## Apéndice A: Flujo completo de `magec run`

```
$ magec run --env dev

1.  [CLI] Leer app.yaml
2.  [CLI] Validar contra JSON Schema v1
3.  [CLI] Parsear AppSpec (YAML → modelo Kotlin)
4.  [CLI] Validar semántica (entidades, screens, plugins, campos, ciclos, tipos)
5.  [CLI] Resolver plugins (registry/maven/local → classpath)
6.  [CLI] Verificar SDK tools (si no: sugerir magec install-sdk)
7.  [CLI] Verificar dispositivo (si no: sugerir magec emulator start)
8.  [CLI] Invocar ./gradlew magecCodegen
    └─► [Gradle Plugin] Generar .android-generated/
        ├── build.gradle.kts, settings.gradle.kts
        ├── AndroidManifest.xml
        ├── Entities, DAOs, Repositories
        ├── AppDatabase, Converters
        ├── ViewModels, UiStates, Screens
        ├── NavGraph, MainActivity, MagecApp
        ├── Theme, Colors, Typography
        ├── DI modules (Koin, condicionales)
        ├── Rules (SEL transpilado a Kotlin)
        ├── strings.xml, colors.xml, themes.xml
        └── ProGuard/R8 de plugins
9.  [CLI] Invocar ./gradlew assembleDebug
10. [CLI] Invocar adb install app/build/outputs/apk/debug/app-debug.apk
11. [CLI] Invocar adb shell am start -n <app.id>/.generated.MainActivity
12. [CLI] Invocar adb logcat --pid=$(adb shell pidof <app.id>)
```

## Apéndice B: `magec doctor`

```
$ magec doctor

[✓] JDK 17 (Temurin) — /usr/lib/jvm/java-17-temurin
[✓] ANDROID_HOME — /home/user/Android/Sdk
[✓] cmdline-tools 13.0
[✓] platform-tools 35.0.2
[✓] platforms;android-35
[✓] build-tools;35.0.0
[✓] Licencias aceptadas
[✓] Gradle wrapper — 8.7
[✓] ADB — 35.0.2
[✓] icon.png — 1024x1024 PNG
[!] Emulador no encontrado → magec install-sdk --emulator
[!] KVM no disponible → instala kvm o ejecuta en CI mode
[✓] Disco: 42 GB libres
[✓] Dispositivos: 1 (emulator-5554)
```

## Apéndice C: Compatibilidad runtime ↔ codegen

Cada archivo generado incluye header:

```kotlin
// GENERADO POR MAGEC 0.3.0 — NO EDITAR
// RUNTIME MÍNIMO: >= 0.3.0
// Licencia del código generado: sin restricciones para el usuario.
```

El Gradle plugin valida la versión del runtime en build. Breaking changes requieren major version bump y regeneración. Runtime nuevo soporta código generado por CLI anterior dentro de la misma major.
