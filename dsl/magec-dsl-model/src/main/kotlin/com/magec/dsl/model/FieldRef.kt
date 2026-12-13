package com.magec.dsl.model

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlMap
import com.charleskorn.kaml.YamlNode
import com.charleskorn.kaml.YamlNull
import com.charleskorn.kaml.YamlPath
import com.charleskorn.kaml.YamlScalar
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.buildSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * An entry of `Screen.fields`: a plain field name or an embedded component
 * embebido de plugin (F4).
 *
 * ```yaml
 * fields:
 *   - title                    # FieldRef.Field("title")
 *   - component:               # FieldRef.Component(ComponentRef(...))
 *       plugin: palette
 *       component: swatches
 *       props: {field: color}
 * ```
 *
 * The serializer accepts both shapes (backward compatible: all existing
 * YAMLs with strings keep parsing the same). It works over
 * `YamlNode` (not over `JsonDecoder`): kaml picks the path by the
 * descriptor before calling `deserialize`, so a class descriptor
 * would reject the scalars (`- title`) without ever getting here.
 */
@Serializable(with = FieldRefSerializer::class)
sealed interface FieldRef {
    @Serializable
    data class Field(val name: String) : FieldRef

    @Serializable
    data class Component(val component: ComponentRef) : FieldRef
}

/** Reference to an embeddable `plugin/component` with its props. */
@Serializable
data class ComponentRef(
    val plugin: String? = null,
    val component: String? = null,
    val props: Map<String, String> = emptyMap(),
) {
    /** Full id `"plugin/component"` for registration and catalog. */
    fun fullId(): String = "${plugin?.trim().orEmpty()}/${component?.trim().orEmpty()}"
}

/** Plain field names of a screen (ignores embedded components). */
val Screen.fieldNames: List<String>
    get() = fields.mapNotNull { (it as? FieldRef.Field)?.name }

/** Component references of a screen, in order. */
val Screen.fieldComponents: List<ComponentRef>
    get() = fields.mapNotNull { (it as? FieldRef.Component)?.component }

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
object FieldRefSerializer : KSerializer<FieldRef> {
    override val descriptor: SerialDescriptor =
        buildSerialDescriptor("FieldRef", SerialKind.CONTEXTUAL)

    override fun deserialize(decoder: Decoder): FieldRef {
        val node = decoder.decodeSerializableValue(YamlNode.serializer())
        return when (node) {
            is YamlScalar -> FieldRef.Field(node.content)
            is YamlMap -> {
                val component = node.get<YamlMap>("component")
                    ?: throw IllegalArgumentException(
                        "Cada objeto en 'fields' debe tener clave 'component: {plugin, component, props}'; recibido: $node"
                    )
                FieldRef.Component(Yaml.default.decodeFromYamlNode(ComponentRef.serializer(), component))
            }
            else -> throw IllegalArgumentException(
                "Cada entrada de 'fields' debe ser un nombre de campo o " +
                    "'component: {plugin, component, props}'; recibido: $node"
            )
        }
    }

    override fun serialize(encoder: Encoder, value: FieldRef) {
        val node: YamlNode = when (value) {
            is FieldRef.Field -> YamlScalar(value.name, YamlPath.root)
            is FieldRef.Component -> {
                val props = value.component.props.entries.associate { (key, prop) ->
                    YamlScalar(key, YamlPath.root) to YamlScalar(prop, YamlPath.root) as YamlNode
                }
                val map = mutableMapOf<YamlScalar, YamlNode>()
                map[YamlScalar("plugin", YamlPath.root)] =
                    value.component.plugin?.let { YamlScalar(it, YamlPath.root) } ?: YamlNull(YamlPath.root)
                map[YamlScalar("component", YamlPath.root)] =
                    value.component.component?.let { YamlScalar(it, YamlPath.root) } ?: YamlNull(YamlPath.root)
                map[YamlScalar("props", YamlPath.root)] = YamlMap(props, YamlPath.root)
                YamlMap(
                    mapOf(YamlScalar("component", YamlPath.root) to YamlMap(map, YamlPath.root) as YamlNode),
                    YamlPath.root,
                )
            }
        }
        encoder.encodeSerializableValue(YamlNode.serializer(), node)
    }
}
