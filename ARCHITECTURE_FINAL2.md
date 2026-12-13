# Magec - Architecture Document (v1.0)

> **Status:** specification frozen for implementation.
> **Licencia:** AGPL-3.0
> **Guiding principle:** radically declarative Android app development, CLI-first, no Android Studio, no editing manifests or Gradle.

---

## Table of Contents

1. [Fundamental Architectural Decisions](#1-fundamental-architectural-decisions)
2. [Compilation Model](#2-compilation-model)
3. [Expression Language (SEL)](#3-expression-language-sel)
4. [Plugin System](#4-plugin-system)
5. [Definitive Technology Stack](#5-definitive-technology-stack)
6. [CLI Architecture](#6-cli-architecture)
7. [Data Layer](#7-data-layer)
8. [Monorepo Structure](#8-monorepo-structure)
9. [Complete DSL Schema](#9-complete-dsl-schema)
10. [Codegen Strategy](#10-codegen-strategy)
11. [Runtime Library](#11-runtime-library)
12. [Auth, Secrets and Environments](#12-auth-secrets-and-environments)
13. [Testing Strategy](#13-testing-strategy)
14. [Funcionalidades Adicionales (post-MVP)](#14-funcionalidades-adicionales-post-mvp)
15. [Roadmap](#15-roadmap)
16. [Decision Summary](#16-decision-summary)

---

## 1. Fundamental Architectural Decisions

### 1.1 Execution model: native codegen + shared runtime

**Runtime interpretation is rejected.** Reasons: performance, debugging, lightweight APK, native plugin integration.

```
app.yaml  →  [Magec Compiler]  →  Kotlin/Compose fuente  →  Gradle/AGP  →  APK/AAB
               (KotlinPoet)             (.android-generated/)    (native compilation)
```

The compiler emits readable, formatted, deterministic Kotlin code in `.android-generated/`. The developer never edits that code. The generated app depends on `magec-runtime-android`, a library published to Maven.

### 1.2 Separation of responsibilities

```
┌─────────────────────────────────────────────────────────────┐
│                     MAGEC CLI                             │
│  (Kotlin/JVM → GraalVM native)                               │
│                                                              │
│  Responsibilities:                                           │
│  • magec doctor       → Environment diagnostics         │
│  • magec install-sdk  → Android SDK management          │
│  • magec create       → Project scaffolding               │
│  • magec emulator     → AVD management                  │
│  • magec devices      → Listar dispositivos               │
│  • magec dashboard    → Development web server            │
│  • magec run/build    → Gradle orchestration              │
└──────────┬──────────────────────────────────────┬───────────┘
           │                                      │
           ▼                                      ▼
┌──────────────────────────┐    ┌──────────────────────────────┐
│  MAGEC GRADLE PLUGIN  │    │  MAGEC RUNTIME ANDROID    │
│  (codegen + build hooks) │    │  (published Android library) │
│                          │    │                               │
│  • Lee app.yaml          │    │  • AsyncValue<T>              │
│  • Valida JSON Schema    │    │  • RefreshState               │
│  • Validates semantics   │    │  • FormState                  │
│  • Resuelve plugins      │    │  • ValidationResult           │
│  • Genera .android-gen/  │    │  • PermissionState            │
│  • Genera manifiesto     │    │  • NetworkBoundResource       │
│  • Genera recursos       │    │  • PluginRegistry             │
│  • Generates navigation    │    │  • ActionDispatcher           │
│  • Genera DI modules     │    │  • ThemeManager               │
│  • Genera reglas R8      │    │  • ErrorMapper                │
│  • Mergea consumer rules │    │  • AuthManager                │
│                          │    │  • Logger                     │
│                          │    │  • WorkerManager              │
└──────────────────────────┘    └──────────────────────────────┘
```

### 1.3 User project layout

`.android-generated/` is the **single Gradle root** of the Android project. The wrapper is generated inside it. The user's extensions and assets are integrated via relative source sets or copying during codegen.

```
mi-app/
├── app.yaml                        # THE ONLY file the developer edits
├── assets/                         # Images, fonts
│   └── icon.png
├── extensions/                     # Manual code (escape hatch)
│   └── src/main/kotlin/
│       └── com/example/custom/
├── plugins/                        # Plugins locales
├── .android-generated/             # GENERATED - DO NOT TOUCH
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

The CLI invokes Gradle inside `.android-generated/`:

```bash
cd .android-generated && ./gradlew assembleDebug
```

`extensions/` are integrated as an additional relative source set in `app/build.gradle.kts`:

```kotlin
sourceSets {
    getByName("main") {
        kotlin.srcDir("../../extensions/src/main/kotlin")
    }
}
```

The project's `.gitignore`:

```gitignore
.android-generated/
.env.local
local.properties
*.jks
*.keystore
```

---

## 2. Compilation Model

### 2.1 Compilation pipeline

```
Fase 1: PARSE
  app.yaml ──► [kaml + JSON Schema] ──► AppSpec (modelo Kotlin tipado)

Fase 2: VALIDATE
  AppSpec ──► [Semantic validation] ──► Errors or validated AppSpec
              (referenced entities, screens, plugins, fields, cycles, types)

Fase 3: RESOLVE
  AppSpec ──► [Plugin resolver] ──► Dependencias, permisos, features

Fase 4: GENERATE
  AppSpec + Plugins ──► [KotlinPoet] ──► Source code in .android-generated/

Fase 5: BUILD
  .android-generated/ ──► [Gradle + AGP] ──► APK / AAB
```

### 2.2 What is generated for each DSL element

| Elemento DSL | Archivos generados |
|-------------|-------------------|
| `app` | `build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `libs.versions.toml` |
| `theme` | `Theme.kt`, `Color.kt`, `Type.kt`, `themes.xml` |
| `use` | Permissions in `AndroidManifest.xml`, runtime permission flows |
| `auth` | `AuthManager.kt`, `TokenStorage.kt`, `LoginScreen.kt`, `RegisterScreen.kt`, `authModule` Koin |
| `entities` (c/u) | `Entity.kt`, `EntityDao.kt`, `EntityRepository.kt`, `EntityApi.kt` (si remote), `Converters.kt` |
| `screens` (c/u) | `ScreenViewModel.kt`, `ScreenUiState.kt`, `ScreenContent.kt` |
| `navigation` | `NavGraph.kt`, `MainActivity.kt`, `MagecApp.kt` |
| `rules` | `Rules.kt` (propiedades computadas desde SEL) |
| `plugins` | `PluginModules.kt` (Koin), manifest entries, consumer rules merge |
| `data` | `AppDatabase.kt`, `HttpClientFactory.kt` |
| `settings` | `SettingsDataStore.kt`, `SettingsRepository.kt` |

### 2.3 Generated code examples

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

**Generated code (`Expense.kt`):**
```kotlin
// GENERATED BY MAGEC 0.3.0 - DO NOT EDIT
// MINIMUM RUNTIME: >= 0.3.0
// Generated code license: no restrictions for the user.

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
    val amount: Long,          // in cents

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

**Generated code (`ExpenseDao.kt`):**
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

**Generated code (`ExpenseRepository.kt`) - without backend:**
```kotlin
class ExpenseRepository(
    private val dao: ExpenseDao,
) {
    fun getAll(): Flow<List<Expense>> = dao.getAll()
    suspend fun save(entity: Expense) { dao.insert(entity) }
    suspend fun delete(entity: Expense) { dao.delete(entity) }
}
```

**Generated code (`ExpenseRepository.kt`) - with backend:**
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

**Generated code (`HomeViewModel.kt`):**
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

**Generated code (`AppDatabase.kt`):**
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

**Generated Koin modules (`AppModule.kt`) - without backend:**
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

**Generated Koin modules - with backend and auth:**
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

## 3. Expression Language (SEL)

### 3.1 Philosophy

SEL is an expression language that transpiles to Kotlin. It is not interpreted at runtime: it is compiled together with the rest of the generated code, guaranteeing type-safety and native performance.

### 3.2 Complete grammar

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

### 3.3 Filtered aggregation syntax

```text
agg(collection where predicate, valueExpression)

sum(expenses where date.month == today.month, amount)
avg(expenses where date >= today - 7, amount)
count(expenses where category == "Food")

sum(amount)        -- simple aggregation
avg(amount)
count()
```

`valueExpression` is evaluated against every element of the collection produced by the first argument:

```text
sum(expenses where date.month == today.month, amount)
```
Transpila a:
```kotlin
expenses
    .filter { it.date.monthValue == LocalDate.now().monthValue }
    .sumOf { it.amount }
```

### 3.4 Binding rules - resolution order

1. Explicit variable (`it`, `item`) - inserted by the transpiler in `where` contexts
2. Field of the current context (entity/form item)
3. Collection of the context (inside `where` in the `query_expression` path)
4. `settings.*`
5. `state.*` (typed UiState of the current screen)
6. Built-ins (`today`, `now`)
7. Funciones registradas
8. **Silent shadowing is forbidden** (error if an identifier is ambiguous)

### 3.5 `state` in SEL contexts

`state` is the typed UiState of the current screen. In forms it is `FormState`, in lists `ListUiState`, in detail `DetailUiState`.

Ejemplo:
```text
state.isDirty and state.isValid
```

### 3.6 `empty` - semantics by nullability

| Field type | `field == empty` transpiles to |
|--------------|---------------------------|
| `T?` (nullable) | `field == null` |
| `String` (not null) | `field.isEmpty()` |
| `String?` | `field.isNullOrEmpty()` |
| `List<T>` (not null) | `field.isEmpty()` |
| `List<T>?` | `field == null \|\| field.isEmpty()` |
| `Int`, `Long`, `Double`, `Boolean` | Compile error |
| `currency?` | `field == null` |
| `currency` (required) | Compile error |
| `date?` | `field == null` |
| `date` (required) | Compile error |
| `datetime?` | `field == null` |
| `datetime` (required) | Compile error |

`empty` is allowed on nullable types. On primitive or equivalent non-nullable types it is an error.

### 3.7 Safe navigation

- `?.` for safe access (transpiles to `?.`)
- `??` for elvis (transpiles to `?:`)

### 3.8 Date arithmetic

```text
date + number = date     -- number is days. date - 7 transpiles to date.minusDays(7)
date - number = date
```

For `datetime`, direct arithmetic is not supported in the MVP. Use functions: `plusDays(datetime, 1)`.

### 3.9 Date properties

For `date` (type `LocalDate`):
```text
date.year   → date.year
date.month  → date.monthValue
date.day    → date.dayOfMonth
date.dayOfWeek → date.dayOfWeek.value
```

For `datetime` (type `Instant`):

> `datetime` properties in SEL are evaluated in the device's local time zone because they are used for UI.
> The canonical storage remains UTC.

```text
datetime.year    → atZone(ZoneId.systemDefault()).year
datetime.month   → atZone(ZoneId.systemDefault()).monthValue
datetime.day     → atZone(ZoneId.systemDefault()).dayOfMonth
datetime.hour    → atZone(ZoneId.systemDefault()).hour
datetime.minute  → atZone(ZoneId.systemDefault()).minute
datetime.second  → atZone(ZoneId.systemDefault()).second
```

### 3.10 Ternary

```text
condition ? trueValue : falseValue
item.id != null ? "Editar Gasto" : "Nuevo Gasto"
```

### 3.11 Currency arithmetic

- `currency + currency = currency`
- `currency - currency = currency`
- `currency * number = currency` (redondeo `HALF_UP`)
- `currency / number = currency` (redondeo `HALF_UP`)
- `currency / currency = decimal`
- `sum(currency...) = currency`
- `avg(currency...) = currency`

**Precision:** currency arithmetic uses `BigDecimal` internally to avoid floating-point errors. The transpiler emits calls to `CurrencyMath`:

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

### 3.12 Complete type system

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

### 3.13 Operator precedence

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

### 3.14 Evaluation context

| Contexto | Variables disponibles |
|----------|----------------------|
| `entity validation` | Entity fields |
| `screen summary` | Entity collection |
| `rule global` | All collections + `settings` + `today`/`now` |
| `screen label` | `item` (entidad actual) |
| `computed field` | Other fields of the same entity |
| `conditional navigation` | `item` + `state` |
| `action enabledIf` | `item` + `state` |

### 3.15 Built-in functions

| Category | Functions |
|-----------|----------|
| Aggregation | `sum()`, `count()`, `avg()`, `min()`, `max()` |
| Collection | `isEmpty()`, `size()` |
| Fecha | `today`, `now`, `plusDays(date, n)`, `minusDays(date, n)` |
| String | `upper()`, `lower()`, `contains()`, `startsWith()`, `endsWith()`, `length()`, `trim()` |
| Math | `abs()`, `round()`, `ceil()`, `floor()` |
| Conversion | `toString()`, `toInt()`, `toDecimal()` |

**`count()` semantics:** argument-less `count()` counts the current context's collection. In a screen summary it counts the screen entity's collection. In a global rule the collection must be specified explicitly.

Example: `count()` in `Home` with entity `Expense` transpiles to `expenses.size`.

### 3.16 MVP limitations

- single-field `orderBy`
- Sin subqueries anidadas
- No `groupBy` in queries
- Sin index access (`[]`)
- `datetime` without direct arithmetic (use functions)
- Computed fields cannot depend on other entities

### 3.17 Generated TypeConverters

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

Timezones: always store in UTC. Convert to the local time zone only in the UI.

`Location` is defined as:
```kotlin
@Serializable
data class Location(
    val lat: Double,
    val lng: Double,
)
```

---

## 4. Plugin System

### 4.1 Philosophy

Plugins are resolved at **compile time via Gradle**. There is no runtime hot-loading.

A Magec plugin is a set of up to 3 artifacts:

```
mi-plugin/
├── plugin.yaml                  # Manifiesto declarativo
├── mi-plugin-gradle/            # Gradle plugin (deps, permisos, manifest entries)
├── mi-plugin-runtime/           # Android library (acciones, componentes, funciones)
└── mi-plugin-compiler/          # (Optional) Codegen extensions
```

### 4.2 Plugin manifest (`plugin.yaml`)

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

### 4.3 Declarative consumption (app.yaml)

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

### 4.4 Plugin action shorthand

```yaml
action: pluginId.actionName
```
It normalizes to:
```yaml
type: call
plugin: pluginId
action: actionName
```

### 4.5 Plugin resolution

Priority order:
1. Carpeta `plugins/` local
2. Maven repository declared in `settings.gradle.kts`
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

### 4.6 Plugin lockfile (`plugins.lock.yaml`)

The lockfile lives at `<project-root>/plugins.lock.yaml` and must be committed to version control to guarantee reproducible builds.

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

### 4.7 Auditing

```bash
magec plugin audit              # audits all plugins
magec plugin inspect <id>       # permisos, deps, capabilities, trust, checksum
```

### 4.8 Trust model

`capabilities` are **declarative** (they state what the plugin needs). They serve auditing, developer warnings, and registry policies. They do not guarantee runtime isolation.

**Future note:** execution in a separate process (`:plugin`) as an advanced option.

### 4.9 Consumer R8/ProGuard rules

Every plugin includes `proguard-consumer.txt` in its runtime AAR. The Magec Gradle plugin merges all consumer rules. Conflicts produce a warning.

---

## 5. Definitive Technology Stack

| Component | Technology | Justification |
|-----------|-----------|--------------|
| **UI** | Jetpack Compose + Material 3 | Declarativo, oficial |
| **Navigation** | Compose Navigation type-safe | Type-safe routes |
| **Local DB** | Room | Official, mature, easy codegen |
| **Red** | Ktor Client + kotlinx.serialization | Kotlin-nativo, ligero |
| **Async** | Kotlin Coroutines + Flow | Standard |
| **DI** | **Koin** (no annotation processing) | Easy to generate, plugin friendly |
| **Image loading** | Coil | Compose-native |
| **Preferencias** | DataStore | Moderno |
| **Secure storage** | EncryptedSharedPreferences | Auth tokens |
| **Background** | WorkManager | Trabajos garantizados |
| **Testing unitario** | JUnit 5 + MockK + Turbine | Moderno, flows |
| **Testing UI** | Compose UI Test + Paparazzi | Sin emulador |
| **CLI build** | Kotlin/JVM + shadowJar → GraalVM | JDK ya requerido |
| **Codegen** | KotlinPoet | De facto standard |
| **DSL parser** | kaml + JSON Schema | Strong validation |
| **Pagination** | Paging 3 + PagingSource / RemoteMediator | Standard |
| **Gradle** | Kotlin DSL + Version Catalogs | Build moderno |

---

## 6. CLI Architecture

### 6.1 Distribution

MVP: Fat JAR distributed via curl. V1.0: GraalVM native image.

### 6.2 Commands

| Command | Responsibility | Invokes Gradle? |
|---------|----------------|:---------------:|
| `magec init` | Initializes the project | No |
| `magec create <name>` | Scaffolding from template | No |
| `magec doctor` | Diagnoses the environment | No |
| `magec doctor --fix` | Repairs problems | No |
| `magec install-sdk` | Installs the Android SDK | No |
| `magec devices` | Lists devices and AVDs | No |
| `magec emulator create` | Creates an AVD | No |
| `magec emulator start` | Starts the emulator | No |
| `magec emulator stop` | Stops the emulator | No |
| `magec run [--env dev]` | DSL -> Codegen -> Build -> Run | Yes |
| `magec build debug [--env dev]` | DSL -> Codegen -> Build APK | Yes |
| `magec build release [--env prod]` | DSL -> Codegen -> Build APK release | Yes |
| `magec build aab [--env prod]` | DSL -> Codegen -> Build AAB | Yes |
| `magec test [--with-instrumented]` | Runs tests | Yes |
| `magec lint` | Linter | Yes |
| `magec preview` | Paparazzi screenshots | Yes |
| `magec logs` | Streams logcat | No |
| `magec dashboard` | Local dev server | No |

**Local dashboard - Security:** the dashboard listens only on `127.0.0.1` (loopback). Random or configurable port. Random token generated at startup. It never serves an arbitrary filesystem. Disabled in CI with `MAGEC_CI=true`.

> **Actual status (2026-10):** this block is design. Implemented today: `init`,
> `create`, `doctor`, `run`, `build`, `test`, `preview`, `logs`, `clean`,
> `translate`, `plugin create|publish|audit` (`plugin` and `dashboard` fail
> honestly with a non-zero exit until their real implementation - see
> `docs/ENGINEERING-ROADMAP.md`, F7/F8). `magec lint`, `magec plugin build` and
> `magec plugin test` does not exist yet.
| `magec plugin create` | Scaffold a plugin | No |
| `magec plugin build` | Build plugin | Yes |
| `magec plugin test` | Test plugin | Yes |
| `magec plugin audit` | Plugin audit | No |
| `magec plugin inspect <id>` | Plugin inspection | No |
| `magec plugin update` | Recomputes the lockfile | No |
| `magec plugin verify` | Verifies integrity | No |
| `magec plugin publish` | Publishes a plugin to the registry | No |
| `magec clean` | Cleans artifacts | Yes |
| `magec upgrade` | Updates the CLI | No |

**Asset pipeline:** Input: `assets/icon.png` (1024x1024 PNG). Output: mipmaps generated via `BitmapFactory` + adaptive icon XML + splash with AndroidX SplashScreen. Validated in `magec doctor`. No external dependencies.

---

## 7. Data Layer

### 7.1 Data model

All entities use rich types. `currency` is a `Long` in minor units. Dates are `LocalDate`/`Instant`/`LocalTime` with numeric TypeConverters.

`default: now` resolves per type: `LocalDate.now()` for `date`, `Instant.now()` for `datetime`, `LocalTime.now()` for `time`.

The `default` for currency is in major units: `default: 10` -> `1000L`.

### 7.2 Field types and their mapping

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
| `relation` | `String` | `TEXT` (FK) | `DropdownMenu` with query |
| `relationList` | `List<String>` | TypeConverter JSON | Multi-select chips |
| `json` | `String` | `TEXT` (JSON) | `OutlinedTextField` (mono) |
| `password` | `String` | `TEXT` | `OutlinedTextField` (password) |
| `currency` | `Long` | `INTEGER` | `OutlinedTextField` (decimal + symbol) |
| `location` | `Location` (lat, lng) | TypeConverter JSON | Map picker |

### 7.3 Offline-first pattern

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

`shouldFetch` is evaluated with the first value of `query`, or `null` if there is no local data.

### 7.4 Sync metadata

When `data.backend != none`, every entity includes:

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
SYNCED -> PENDING_UPLOAD (on edit)
SYNCED -> CONFLICT (409 from the server)
PENDING_DELETE -> (deleted after server confirmation)
```

Soft delete: queries exclude `deletedAt != null`. Conflict strategy: server wins.

When `data.backend != none`, the generated repository implements the following sync logic:
- `save(entity)`: marca `syncState = PENDING_UPLOAD`. Si es nueva (`LOCAL_ONLY`), pasa a `PENDING_UPLOAD`. Si estaba `SYNCED`, pasa a `PENDING_UPLOAD`.
- `delete(entity)`: sets `deletedAt = Instant.now()` and `syncState = PENDING_DELETE`.
- `version` is incremented on local edit.
- `SyncWorker` periodically processes `PENDING_UPLOAD` and `PENDING_DELETE`.

### 7.5 REST contract

```
GET    /api/{entity}              → { "data": [Entity], "total": N }
GET    /api/{entity}/{id}         → { "data": Entity }
POST   /api/{entity}              → { "data": Entity }
PUT    /api/{entity}/{id}         → { "data": Entity }   (body incluye version)
DELETE /api/{entity}/{id}         -> 204 No Content
GET    /api/{entity}?since={ts}   → { "data": [Entity] }  (sync incremental)
```

Concurrency control: `PUT` includes `version`. The server answers `200` or `409 Conflict`.

Error format:
```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Validation failed",
    "fields": { "amount": "must be greater than 0" }
  }
}
```

Pagination: `GET /api/{entity}?page=1&limit=50` -> `{ "data": [...], "total": 150, "page": 1, "pages": 3 }`

### 7.6 Auth configuration

```yaml
data:
  auth: apiKey
  apiKeyName: X-API-Key
  apiKeyIn: header
  apiKey: secret:API_KEY
```

Types supported in the MVP: `none`, `bearer`, `apiKey`.

### 7.7 `id` / `serverId` strategy

The client generates `id` as a UUID. The server may use that `id`. `serverId` stays optional for backends that assign their own identifier.

### 7.8 Pagination

- **Local-only**: `PagingSource` generated from the Room DAO
- **Remote**: `RemoteMediator` with paged calls to the REST endpoint

### 7.9 Relations

- **`relation`**: FK to another entity. Room `@ForeignKey` with `CASCADE`
- **`relationList`**: `List<String>` as JSON in a `TEXT` column (MVP). Post-MVP: join table

Queries that load relations are generated with `@Transaction` to avoid inconsistent results.

### 7.10 DB migrations

Debug default: `fallbackToDestructiveMigration()`. Release: the user chooses destructive or manual. The codegen generates a `Migration_X_Y.kt` skeleton when it detects changes. The CLI warns.

### 7.11 Computed fields

MVP: computed in memory (`@Ignore`). They are recomputed in the repository before emission. They may depend on other fields of the same entity. They cannot be ordered or filtered in SQL queries.

### 7.12 Background sync

`SyncWorker` is generated when `data.backend != none`. It processes `PENDING_UPLOAD` and `PENDING_DELETE`. Configurable constraints.

---

## 8. Monorepo Structure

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
│   └── magec-dsl-parser/             # Parser + semantic validator
│
├── sel/
│   ├── magec-sel-grammar/            # PEG grammar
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

## 9. Complete DSL Schema

> **Canonical JSON Schema:** `dsl/magec-dsl-schema/src/main/resources/schemas/appspec-v1.json`
> **Validation fixtures:** `test-fixtures/dsl-samples/` (minimal.yaml, full-featured.yaml, invalid-*.yaml)

### 9.1 Full example app spec (v1.0)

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
          - email      # built-in: shows the user's email, read-only
          - logout     # built-in: sign-out button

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
**Special Settings fields:** `fields` in settings sections can reference built-in controls: `email` (shows the current user's email, read-only) and `logout` (sign-out button).

### 9.2 Canonical form of actions

Every action has an explicit `type`. The parser accepts shorthand and normalizes:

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

Action types:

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

Common properties: `label`, `icon`, `confirm`, `enabledIf`, `visibleIf`, `onSuccess` (action or array), `onError` (action or array).

In `set` actions, `value` is a SEL expression evaluated in the context of the previous action's result.

### 9.3 Screen schema

| Property | Type | Description |
|-----------|------|-------------|
| `type` | `list|detail|form|login|register|settings|dashboard|custom|web|wizard` | Screen type |
| `entity` | `string` | Entidad asociada |
| `label` | `string` (SEL) | Title, may be an expression |
| `sort` | `string` | Pattern `field asc\|desc` |
| `search` | `string[]` | Searchable fields |
| `filter` | `{field, type}[]` | Filtros (type: chips, dateRange, select, toggle) |
| `summary` | `{label, expression}` | Indicadores resumen |
| `items` | `{title, subtitle?, trailing?, image?}` | List item configuration |
| `empty` | `{icon, title, message?}` | Empty state |
| `fields` | `(string|{field: {component?, label?, visibleIf?, enabledIf?}})[]` | Visible fields |
| `layout` | `vertical|horizontal|grid` | Form layout |
| `actions` | `action[]` | Screen actions |
| `onSave` | `action|action[]` | Save pipeline |
| `onDelete` | `action|action[]` | Delete pipeline |
| `sections` | `{title, fields}[]` | Settings only |
| `widgets` | `widget[]` | Dashboard only |

### 9.4 Routes schema

| Property | Type | Description |
|-----------|------|-------------|
| `screen` | `string` | Screen destino |
| `params` | `object` (name -> type) | Navigation parameters |
| `deepLinks` | `string[]` | Deep link patterns |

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

### 9.5 Mapping `use:` to Android permissions

| `use:` | API < 33 | API >= 33 | Notas |
|--------|----------|-----------|-------|
| `internet` | `INTERNET`, `ACCESS_NETWORK_STATE` | Mismos | — |
| `camera` | `CAMERA` | `CAMERA` | Feature declaration |
| `notifications` | — | `POST_NOTIFICATIONS` | Obligatorio API 33+ |
| `biometrics` | `USE_FINGERPRINT` (26-27) / `USE_BIOMETRIC` (28+) | `USE_BIOMETRIC` | **Withdrawn (T23)**: no real biometric gate in codegen/runtime; returns with one. Do not declare orphan permissions |
| `location` | `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Mismos | Foreground disclosure |
| `locationBackground` | `ACCESS_BACKGROUND_LOCATION` | Same | Play Store justification |
| `storage` | `READ/WRITE_EXTERNAL_STORAGE` | `READ_MEDIA_*` | Only if declared |
| `bluetooth` | API < 31: `BLUETOOTH`, `BLUETOOTH_ADMIN` | API >= 31: `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN` | — |
| `alarms` | — | `SCHEDULE_EXACT_ALARM` | Restringido |

---

## 10. Codegen Strategy

### 10.1 Principles

1. **Determinism**: same spec -> same code
2. **Readability**: formatted code, Kotlin conventions
3. **Modularity**: one file per responsibility
4. **Stability**: regenerations never break the build
5. **Separation**: everything in `.android-generated/`, never mixed with user code

### 10.2 Generation flow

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

### 10.3 Structure of `.android-generated/`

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

### 10.4 Semantic validation

The parser validates after the JSON Schema:

- Screen referencia entidad existente
- Navigation points to an existing screen
- Rule uses existing fields
- `relationTo` apunta a entidad definida
- Plugin action exists in the declared plugin
- `onSuccess.set.field` exists on the entity
- `computed` produces no cycles (topological detection)
- Expression types compatible with the context
- `state.field` exists in that screen's UiState
- Every `secret:NAME` reference is declared in `secrets:`
- `app.id` matches the pattern `^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$` (minimum 2 segments)

Errors include location and suggestion:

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

### 11.5 Base Compose components

- `LoadingScreen(message)` — `CircularProgressIndicator` + texto
- `ErrorScreen(message, onRetry?)` - error icon + retry button
- `EmptyScreen(icon, title, message?, actionLabel?, onAction?)` - empty state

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
    // NetworkError -> "No connection"
    // 401 -> refresh token or logout
    // 403 -> server message
    // 409 -> "The item was modified. Reload to see the changes."
    // 422 -> per-field validation errors
    // 5xx -> "Server error. Try again later."
}
```

---

## 12. Auth, Secrets and Environments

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
- Refresh: automatic via Ktor interceptor
- Logout: limpia tokens + navega a login
- Email verification: post-registration screen with resend
- Password reset: request screen + new password

### 12.2 Ownership

**MVP**: only `authenticated` and `public` as permission levels. `owner` is reintroduced in the backend phase with `createdBy` and `updatedBy` fields.

### 12.3 Secrets

`app.yaml` never contains real secrets. The `secret:NAME` syntax references an environment variable:

```yaml
secrets:
  - API_KEY
  - SUPABASE_ANON_KEY

data:
  auth: apiKey
  apiKey: secret:API_KEY
```

- Resolution at build time: `System.getenv("API_KEY")`
- `.env.local`: development values (gitignored)
- `local.properties`: Android-specific values
- **Precedencia:** `System.getenv()` tiene prioridad sobre `.env.local`

### 12.4 Release signing

Environment variables only, never CLI arguments:

```bash
MAGEC_KEYSTORE_PATH=/path/to/release.jks \
MAGEC_KEYSTORE_PASSWORD=... \
MAGEC_KEY_ALIAS=upload \
MAGEC_KEY_PASSWORD=... \
magec build release
```

The debug keystore is generated automatically.

Optional: `--keystore-password-stdin` allows passing the keystore password via stdin.

### 12.5 Environment selection

```bash
magec run --env dev
magec build release --env prod
```

Default: `dev` for run/debug, `prod` for release.

---

## 13. Testing Strategy

### 13.1 Pyramid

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

Test fixtures live in `test-fixtures/dsl-samples/`:
- `minimal.yaml` - minimal valid app
- `full-featured.yaml` - valid complete app
- `invalid-*.yaml` - error cases (semantic validation)

Minimum tests:
- DSL parser accepts `minimal.yaml` and `full-featured.yaml`
- DSL parser rejects `invalid-*.yaml` with specific error messages
- SEL transpiler: input → expected Kotlin (snapshot)
- Codegen snapshot: AppSpec → expected file output
- Runtime: AsyncValue, FormState, NetworkBoundResource, PluginRegistry

### 13.3 Screenshot tests (Paparazzi)

- List: loading, empty, error, success
- Detail: loaded, with image, without image
- Form: create, edit, validation errors
- Auth: login, registration, recovery
- Settings: secciones
- Dashboard: widgets

### 13.4 CI

- Unit tests + Paparazzi: siempre
- Build APK debug: siempre
- Instrumented tests: opcional (`--with-instrumented`)
- Firebase Test Lab integration documented

### 13.5 Screenshot testing abstraction

`ScreenshotProvider` interface in the runtime. Paparazzi as primary. Roborazzi as alternative. Headless emulator as fallback.

---

## 14. Funcionalidades Adicionales (post-MVP)

### 14.1 i18n

- Claves generadas como `entity_Expense_field_amount_label`
- Plurales desde `pluralLabel`
- Date/currency formats per the device locale
- RTL: automatic `android:supportsRtl="true"`
- Fallback: `app.yaml` default, `app.{locale}.yaml` overrides

### 14.2 Accessibility

- Content descriptions auto-generated from labels
- Focus order per the DSL's `fields:`
- Touch targets at least 48dp
- Contraste validado contra WCAG AA (warning)
- Error labels in `semantics {}`
- Live regions in lists and summaries

### 14.3 DSL limits

Apps that are not a fit for Magec:
- Juegos
- Extremely custom UI (outside Material 3)
- Multiple complex Activities/Services
- Rendimiento extremo (audio/video real-time)
- Granular control of the Android life cycle

### 14.4 Scalability

- Configuration cache Gradle
- Remote build cache for CI
- Codegen incremental
- Fast-run mode (futuro)

### 14.5 Secure self-update

- `magec upgrade` with checksums and signatures
- Canal stable/beta

### 14.6 Opt-in telemetry

- Nunca por defecto
- No `app.yaml` content
- `MAGEC_TELEMETRY=0` to disable

### 14.7 Generated code license

The generated code belongs to the user. No license restrictions. The runtime is under Apache-2.0.

### 14.8 DSL version migration

`magec migrate` for `schema: "1.0"` -> `"2.0"`. Breaking changes documented per version.

---

## 15. Roadmap

### Phase 1 - Foundation (Months 1-3)
**Goal:** local app with one entity running from the CLI without Android Studio.

- Setup monorepo Gradle + version catalog + convention plugins
- `magec-dsl-model`, `magec-dsl-parser` (YAML -> AppSpec + JSON Schema + semantic validation)
- `magec-codegen-*` (core, entity, screen, app, gradle)
- `magec-runtime-android` core (AsyncValue, LoadingScreen, ErrorScreen, EmptyScreen, NetworkBoundResource)
- `magec-gradle-plugin` (codegen task integrated into the build)
- CLI: `init`, `create`, `doctor`, `run`, `build debug`, `clean`, `install-sdk`
- `magec-sel-*` (grammar, parser, transpiler)
- `expenses` example, local-only
- Unit tests + Paparazzi screenshots
- Basic CI pipeline

### Phase 2 - Complete DSL (Months 3-5)

- All field types in codegen and runtime
- Remaining screen types (dashboard, wizard, web, login, register)
- Basic auth (email)
- `magec test`, `magec preview`, `magec lint`
- Full `magec doctor --fix`
- Complete SEL (date arithmetic, computed fields, global rules)
- `inventory` example, local
- Screenshot tests for all states

### Phase 3 - Plugins (Months 5-8)

- Plugin manifest parser + resolution (Maven, git, local, registry)
- PluginRegistry + ActionDispatcher in the runtime
- Plugins oficiales: barcode-scanner, biometric-auth, charts
- `magec plugin create/build/test/publish/audit/inspect`
- `magec emulator create/start/stop`
- `magec dashboard`
- `inventory` example with barcode plugin + `booking`

### Phase 4 - Backend and Offline (Months 8-11)

- Ktor ApiGenerator in codegen
- SyncEngine + ConnectivityChecker + SyncWorker in the runtime
- Supabase + Firebase backend support
- Auth providers (Google, biometric)
- `magec build aab`
- Environment configuration (`--env`)
- `expenses` example with REST backend

### Phase 5 - Advanced (Months 11-14)

- Wizard screens, push notifications, Stripe payments
- Google Maps plugin
- Full i18n
- Widgets (Glance)

### Phase 6 - Production (Months 14-18)

- CLI GraalVM native image
- Public plugin registry
- Complete documentation (MkDocs)
- CI/CD templates
- AI-assisted app spec generation

---

## 16. Decision Summary

| Decision | Choice | Rejected | Reason |
|----------|---------|-----------|--------|
| **Execution model** | Native Kotlin codegen | Interpreted runtime | Performance, debugging, lightweight APK |
| **Expression engine** | SEL -> Kotlin transpiler | JEXL, MVEL | Type-safe, compiled |
| **Plugin system** | Gradle plugins + AARs | Runtime hot-loading | Simple, type-safe |
| **DI** | Koin (no annotations) | Hilt | Easy codegen, extensible |
| **Currency** | `Long` (minor units) | `Double` | Exact precision |
| **Dates** | `LocalDate`/`Instant`/`LocalTime` | `Long` | Type-safe, compatible with SEL |
| **DateConverter** | `Long` (epoch) | `String` ISO | Efficient, fast queries |
| **SyncState storage** | `String` (TypeConverter) | `Int` ordinal | Readable in the DB |
| **Offline-first** | `NetworkBoundResource` with separate flows | `Flow<ResourceState>` | Simpler for ViewModels |
| **Auth storage** | `EncryptedSharedPreferences` | DataStore encrypt | Simpler for tokens |
| **Route** | Type-safe Compose Navigation | String-based | No runtime errors |
| **Screenshot** | Paparazzi | Roborazzi, emulator | Standalone, mature |
| **Codegen** | KotlinPoet | String templates | Imports management |
| **DSL parser** | kaml + JSON Schema | bare SnakeYAML | Strong validation |
| **Networking** | Ktor Client | Retrofit | Kotlin-native, lightweight |
| **Pagination** | Paging 3 | Custom | Standard, PagingSource and RemoteMediator |
| **Relations** | JSON column (MVP) | Join table | Simple, enough for the MVP |
| **Plugin sandbox** | No (trust model) | SecurityManager | Not viable on Android |
| **License** | Apache-2.0 | MIT, GPL | Permissive, protects patents |

---

## Appendix A: Full `magec run` flow

```
$ magec run --env dev

1.  [CLI] Leer app.yaml
2.  [CLI] Validate against JSON Schema v1
3.  [CLI] Parsear AppSpec (YAML → modelo Kotlin)
4.  [CLI] Validate semantics (entities, screens, plugins, fields, cycles, types)
5.  [CLI] Resolver plugins (registry/maven/local → classpath)
6.  [CLI] Verify SDK tools (if not: suggest magec install-sdk)
7.  [CLI] Verify device (if not: suggest magec emulator start)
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
        └── ProGuard/R8 for plugins
9.  [CLI] Invocar ./gradlew assembleDebug
10. [CLI] Invocar adb install app/build/outputs/apk/debug/app-debug.apk
11. [CLI] Invocar adb shell am start -n <app.id>/.generated.MainActivity
12. [CLI] Invocar adb logcat --pid=$(adb shell pidof <app.id>)
```

## Appendix B: `magec doctor`

```
$ magec doctor

[✓] JDK 17 (Temurin) — /usr/lib/jvm/java-17-temurin
[✓] ANDROID_HOME — /home/user/Android/Sdk
[✓] cmdline-tools 13.0
[✓] platform-tools 35.0.2
[✓] platforms;android-35
[✓] build-tools;35.0.0
[✓] Licenses accepted
[✓] Gradle wrapper — 8.7
[✓] ADB — 35.0.2
[✓] icon.png — 1024x1024 PNG
[!] Emulator not found -> magec install-sdk --emulator
[!] KVM unavailable -> install kvm or run in CI mode
[✓] Disk: 42 GB free
[✓] Devices: 1 (emulator-5554)
```

## Appendix C: Runtime <-> codegen compatibility

Every generated file includes a header:

```kotlin
// GENERATED BY MAGEC 0.3.0 - DO NOT EDIT
// MINIMUM RUNTIME: >= 0.3.0
// Generated code license: no restrictions for the user.
```

The Gradle plugin validates the runtime version at build time. Breaking changes require a major version bump and regeneration. A new runtime supports code generated by an older CLI within the same major version.
