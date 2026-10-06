package com.magec.runtime.miniapp

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlMap
import com.charleskorn.kaml.YamlNode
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
 * Una entrada de `MiniAppScreen.fields`: nombre de campo plano o componente
 * embebido (mismo vocabulario que app.yaml, F4).
 *
 * ```yaml
 * fields:
 *   - title
 *   - component: {plugin: palette, component: swatches, props: {field: color}}
 * ```
 */
@Serializable(with = MiniAppFieldSerializer::class)
sealed interface MiniAppField {
    @Serializable
    data class Field(val name: String) : MiniAppField

    @Serializable
    data class Component(val component: MiniAppComponentRef) : MiniAppField
}

/** Referencia a un componente embebible `plugin/componente` con sus props. */
@Serializable
data class MiniAppComponentRef(
    val plugin: String? = null,
    val component: String? = null,
    val props: Map<String, String> = emptyMap(),
) {
    /** Id completo `"plugin/componente"` para registro y catálogo. */
    fun fullId(): String = "${plugin?.trim().orEmpty()}/${component?.trim().orEmpty()}"
}

/** Nombres de campo planos (ignora componentes embebidos). */
val MiniAppScreen.fieldNames: List<String>
    get() = fields.mapNotNull { (it as? MiniAppField.Field)?.name }

/** Referencias a componentes, en orden. */
val MiniAppScreen.fieldComponents: List<MiniAppComponentRef>
    get() = fields.mapNotNull { (it as? MiniAppField.Component)?.component }

@OptIn(kotlinx.serialization.InternalSerializationApi::class)
object MiniAppFieldSerializer : KSerializer<MiniAppField> {
    override val descriptor: SerialDescriptor =
        buildSerialDescriptor("MiniAppField", SerialKind.CONTEXTUAL)

    override fun deserialize(decoder: Decoder): MiniAppField {
        val node = decoder.decodeSerializableValue(YamlNode.serializer())
        return when (node) {
            is YamlScalar -> MiniAppField.Field(node.content)
            is YamlMap -> {
                val component = node.get<YamlMap>("component")
                    ?: throw IllegalArgumentException(
                        "Cada objeto en 'fields' debe tener clave 'component: {plugin, component, props}'; recibido: $node"
                    )
                MiniAppField.Component(Yaml.default.decodeFromYamlNode(MiniAppComponentRef.serializer(), component))
            }
            else -> throw IllegalArgumentException(
                "Cada entrada de 'fields' debe ser un nombre de campo o " +
                    "'component: {plugin, component, props}'; recibido: $node"
            )
        }
    }

    override fun serialize(encoder: Encoder, value: MiniAppField) {
        val node: YamlNode = when (value) {
            is MiniAppField.Field -> YamlScalar(value.name, YamlPath.root)
            is MiniAppField.Component -> {
                val props = value.component.props.entries.associate { (key, prop) ->
                    YamlScalar(key, YamlPath.root) to YamlScalar(prop, YamlPath.root) as YamlNode
                }
                val map = mutableMapOf<YamlScalar, YamlNode>()
                map[YamlScalar("plugin", YamlPath.root)] =
                    YamlScalar(value.component.plugin.orEmpty(), YamlPath.root)
                map[YamlScalar("component", YamlPath.root)] =
                    YamlScalar(value.component.component.orEmpty(), YamlPath.root)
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
