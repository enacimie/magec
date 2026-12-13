# Design: MiniAppEntity

## Overview

The MiniAppEntity component manages mini-app entities. It lets mini-apps define their own entities in YAML and use them in their screens.

## Responsibilities

1. **Load** entities defined in YAML
2. **Provide** access to the entities from the screens
3. **Manage** relaciones between entities
4. **Validate** the entities structure

## Architecture

```
MiniAppEntity
├── EntityParser (YAML → Entity)
├── EntityProvider (entities proveedor)
└── EntityValidator (entitie validator)
```

## entity Flow

```
1. MiniAppEntity.load(miniAppId)
   └── Read /data/miniapps/{miniAppId}/entities.yaml
   └── EntityParser.parse(yaml)
   └── Return Map<String, Entity>
   
2. MiniAppEntity.getEntity(miniAppId, entityName)
   └── Get map entity
   └── Return Entity
   
3. MiniAppEntity.validate(entity)
   └── Validate structure
   └── Return Boolean
```

## Components

### MiniAppEntity

```kotlin
class MiniAppEntity(
    private val context: Context,
    private val entityParser: EntityParser
) {
    private val _entities = MutableStateFlow<Map<String, Entity>>(emptyMap())
    val entities: StateFlow<Map<String, Entity>> = _entities.asStateFlow()
    
    /**
     * Loads the entities of the mini-app.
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
     * Returns an entity for nombre.
     */
    fun getEntity(entityName: String): Entity? {
        return _entities.value[entityName]
    }
    
    /**
     * Returns all the entities.
     */
    fun getAll(): Map<String, Entity> {
        return _entities.value
    }
    
    /**
     * Validates an entity.
     */
    fun validate(entity: Entity): Boolean {
        // Validate the entity structure
        return entity.fields.isNotEmpty()
    }
    
    /**
     * Clears the entities cargadas.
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

## Integration with MiniAppScreen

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
    
    // Render screen with entities
    screen?.let { screen ->
        interpreter.Render(screen, entities)
    }
}
```

## entities Example.yaml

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

## Error handling

```kotlin
sealed class EntityException(message: String) : Exception(message) {
    class EntityNotFound(message: String) : EntityException(message)
    class InvalidEntity(message: String) : EntityException(message)
    class InvalidField(message: String) : EntityException(message)
}
```

## Performance

### Objetivos

- **entities loads:** < 10ms
- **Validation:** < 5ms

### Optimizations

1. **entities cache** - entities in memory
2. **lazy loading** - load only when to needs
3. **incremental validation** - validate only fields modificados

## Security

1. **Validation structure** - entities valid
2. **size limit** - files YAML < 100KB
3. **Sandbox** - mini-apps cannot access native code

## Next steps

1. Implement `MiniAppEntity`
2. Implement `EntityParser`
3. Integrate with `MiniAppScreen`
4. Tests unitarios
