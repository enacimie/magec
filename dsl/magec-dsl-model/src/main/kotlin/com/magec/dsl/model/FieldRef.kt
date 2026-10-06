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
 * Una entrada de `Screen.fields`: nombre de campo plano o componente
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
 * El serializador acepta ambas formas (compatible hacia atrás: todos los
 * YAML existentes con strings siguen parseando igual). Trabaja sobre
 * `YamlNode` (no sobre `JsonDecoder`): kaml decide el camino por el
 * descriptor antes de llamar a `deserialize`, así que un descriptor de clase
 * rechazaría los escalares (`- title`) sin llegar aquí.
 */
@Serializable(with = FieldRefSerializer::class)
sealed interface FieldRef {
    @Serializable
    data class Field(val name: String) : FieldRef

    @Serializable
    data class Component(val component: ComponentRef) : FieldRef
}

/** Referencia a un componente embebible `plugin/componente` con sus props. */
@Serializable
data class ComponentRef(
    val plugin: String? = null,
    val component: String? = null,
    val props: Map<String, String> = emptyMap(),
) {
    /** Id completo `"plugin/componente"` para registro y catálogo. */
    fun fullId(): String = "${plugin?.trim().orEmpty()}/${component?.trim().orEmpty()}"
}

/** Nombres de campo planos de una pantalla (ignora componentes embebidos). */
val Screen.fieldNames: List<String>
    get() = fields.mapNotNull { (it as? FieldRef.Field)?.name }

/** Referencias a componentes de una pantalla, en orden. */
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
