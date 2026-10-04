# Diseño: MiniAppEntity

## Visión general

El MiniAppEntity es el componente que gestiona las entidades de las mini-apps. Permite que las mini-apps definan sus propias entidades en YAML y las usen en sus pantallas.

## Responsabilidades

1. **Cargar** entidades definidas en YAML
2. **Proporcionar** acceso a las entidades desde las pantallas
3. **Gestionar** relaciones entre entidades
4. **Validar** la estructura de las entidades

## Arquitectura

```
MiniAppEntity
├── EntityParser (YAML → Entity)
├── EntityProvider (proveedor de entidades)
└── EntityValidator (validador de entidades)
```

## Flujo de entidad

```
1. MiniAppEntity.load(miniAppId)
   └── Leer /data/miniapps/{miniAppId}/entities.yaml
   └── EntityParser.parse(yaml)
   └── Retornar Map<String, Entity>
   
2. MiniAppEntity.getEntity(miniAppId, entityName)
   └── Obtener entidad del mapa
   └── Retornar Entity
   
3. MiniAppEntity.validate(entity)
   └── Validar estructura
   └── Retornar Boolean
```

## Componentes

### MiniAppEntity

```kotlin
class MiniAppEntity(
    private val context: Context,
    private val entityParser: EntityParser
) {
    private val _entities = MutableStateFlow<Map<String, Entity>>(emptyMap())
    val entities: StateFlow<Map<String, Entity>> = _entities.asStateFlow()
    
    /**
     * Carga las entidades de una mini-app.
     */
    suspend fun load(miniAppId: String): Map<String, Entity> {
        val entitiesFile = File(context.filesDir, "miniapps/$miniAppId/entities.yaml")
        
        if (!entitiesFile.exists()) {
            return emptyMap()
        }
        
        val yaml = entitiesFile.readText()
        val entities = entityParser.parse(yaml)
        _entities.value = entities
        
        return entities
    }
    
    /**
     * Obtiene una entidad por nombre.
     */
    fun getEntity(entityName: String): Entity? {
        return _entities.value[entityName]
    }
    
    /**
     * Obtiene todas las entidades.
     */
    fun getAll(): Map<String, Entity> {
        return _entities.value
    }
    
    /**
     * Valida una entidad.
     */
    fun validate(entity: Entity): Boolean {
        // Validar estructura de la entidad
        return entity.fields.isNotEmpty()
    }
    
    /**
     * Limpia las entidades cargadas.
     */
    fun clear() {
        _entities.value = emptyMap()
    }
}
```

### EntityParser

```kotlin
class EntityParser {
    private val yaml = Yaml()
    
    fun parse(yamlString: String): Map<String, Entity> {
        val data = yaml.load<Map<String, Map<String, Any>>>(yamlString)
        
        return data.mapValues { (name, fields) ->
            Entity(
                name = name,
                label = fields["label"] as? String ?: name,
                pluralLabel = fields["pluralLabel"] as? String ?: "${name}s",
                fields = parseFields(fields["fields"] as? Map<String, Any> ?: emptyMap())
            )
        }
    }
    
    private fun parseFields(data: Map<String, Any>): Map<String, Field> {
        return data.mapValues { (name, fieldData) ->
            val fieldMap = fieldData as? Map<String, Any> ?: emptyMap()
            
            Field(
                name = name,
                type = parseFieldType(fieldMap["type"] as? String),
                label = fieldMap["label"] as? String ?: name,
                required = fieldMap["required"] as? Boolean ?: false,
                optional = fieldMap["optional"] as? Boolean ?: false,
                values = fieldMap["values"] as? List<String>,
                relationTo = fieldMap["relationTo"] as? String
            )
        }
    }
    
    private fun parseFieldType(type: String?): FieldType {
        return when (type) {
            "text" -> FieldType.TEXT
            "longText" -> FieldType.LONG_TEXT
            "int" -> FieldType.INT
            "decimal" -> FieldType.DECIMAL
            "currency" -> FieldType.CURRENCY
            "boolean" -> FieldType.BOOLEAN
            "date" -> FieldType.DATE
            "datetime" -> FieldType.DATETIME
            "time" -> FieldType.TIME
            "email" -> FieldType.EMAIL
            "phone" -> FieldType.PHONE
            "url" -> FieldType.URL
            "enum" -> FieldType.ENUM
            "image" -> FieldType.IMAGE
            "file" -> FieldType.FILE
            "relation" -> FieldType.RELATION
            "relationList" -> FieldType.RELATION_LIST
            "json" -> FieldType.JSON
            "password" -> FieldType.PASSWORD
            "location" -> FieldType.LOCATION
            else -> FieldType.TEXT
        }
    }
}
```

### Entity

```kotlin
data class Entity(
    val name: String,
    val label: String,
    val pluralLabel: String,
    val fields: Map<String, Field>
)

data class Field(
    val name: String,
    val type: FieldType,
    val label: String,
    val required: Boolean = false,
    val optional: Boolean = false,
    val values: List<String>? = null,
    val relationTo: String? = null
)

enum class FieldType {
    TEXT,
    LONG_TEXT,
    INT,
    DECIMAL,
    CURRENCY,
    BOOLEAN,
    DATE,
    DATETIME,
    TIME,
    EMAIL,
    PHONE,
    URL,
    ENUM,
    IMAGE,
    FILE,
    RELATION,
    RELATION_LIST,
    JSON,
    PASSWORD,
    LOCATION
}
```

## Integración con MiniAppScreen

```kotlin
@Composable
fun MiniAppScreen(
    route: String,
    navController: NavController
) {
    val interpreter = remember { getMiniAppInterpreter() }
    val entityManager = remember { getMiniAppEntity() }
    
    var screen by remember { mutableStateOf<Screen?>(null) }
    var entities by remember { mutableStateOf<Map<String, Entity>>(emptyMap()) }
    
    LaunchedEffect(route) {
        val (miniAppId, screenId) = parseRoute(route)
        screen = interpreter.load(miniAppId, screenId)
        entities = entityManager.load(miniAppId)
    }
    
    // Renderizar pantalla con entidades
    screen?.let { screen ->
        interpreter.Render(screen, entities)
    }
}
```

## Ejemplo de entities.yaml

```yaml
Task:
  label: "Task"
  pluralLabel: "Tasks"
  fields:
    title:
      type: text
      required: true
      label: "Title"
    description:
      type: longText
      optional: true
      label: "Description"
    completed:
      type: boolean
      default: "false"
      label: "Completed"
    priority:
      type: enum
      values: ["low", "medium", "high"]
      label: "Priority"
    dueDate:
      type: date
      optional: true
      label: "Due Date"
    category:
      type: relation
      relationTo: Category
      label: "Category"

Category:
  label: "Category"
  pluralLabel: "Categories"
  fields:
    name:
      type: text
      required: true
      label: "Name"
    color:
      type: text
      label: "Color"
```

## Manejo de errores

```kotlin
sealed class EntityException(message: String) : Exception(message) {
    class EntityNotFound(message: String) : EntityException(message)
    class InvalidEntity(message: String) : EntityException(message)
    class InvalidField(message: String) : EntityException(message)
}
```

## Rendimiento

### Objetivos

- **Carga de entidades:** < 10ms
- **Validación:** < 5ms

### Optimizaciones

1. **Caché de entidades** — entidades en memoria
2. **Lazy loading** — cargar solo cuando se necesita
3. **Validación incremental** — validar solo campos modificados

## Seguridad

1. **Validación de estructura** — entidades válidas
2. **Límite de tamaño** — archivos YAML < 100KB
3. **Sandbox** — las mini-apps no pueden acceder a código nativo

## Próximos pasos

1. Implementar `MiniAppEntity`
2. Implementar `EntityParser`
3. Integrar con `MiniAppScreen`
4. Tests unitarios
