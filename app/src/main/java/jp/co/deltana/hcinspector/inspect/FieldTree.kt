package jp.co.deltana.hcinspector.inspect

import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.reflect.KClass
import kotlin.reflect.KVisibility
import kotlin.reflect.full.memberProperties

/** A node in the key-value tree built from an arbitrary Record via reflection. */
sealed interface FieldNode {
    val name: String

    /** A terminal value. [value] is the raw value; [label] overrides it for display when set. */
    data class Leaf(
        override val name: String,
        val value: Any?,
        val type: String?,
        val label: String? = null,
    ) : FieldNode

    /** An object, list, or map with child nodes (possibly empty). */
    data class Branch(
        override val name: String,
        val type: String,
        val kind: Kind,
        val children: List<FieldNode>,
    ) : FieldNode {
        enum class Kind { OBJECT, LIST, MAP }
    }

    /** A field that could not be read through reflection. */
    data class Unreadable(override val name: String, val reason: String) : FieldNode
}

/** Value text shown after `=` on screen and in text copies; null means no value part. */
fun FieldNode.displayValue(): String? = when (this) {
    is FieldNode.Leaf -> label ?: value?.toString() ?: "null"
    is FieldNode.Branch -> if (kind == FieldNode.Branch.Kind.OBJECT) null else "size=${children.size}"
    is FieldNode.Unreadable -> "<unavailable: $reason>"
}

/** Type name shown after `:`; null means no type part. */
fun FieldNode.displayType(): String? = when (this) {
    is FieldNode.Leaf -> type
    is FieldNode.Branch -> type
    is FieldNode.Unreadable -> null
}

/**
 * Generic inspector that shows every field plus metadata without a per-type renderer.
 * Fields added by future SDK versions show up automatically.
 */
object FieldTree {

    private const val MAX_DEPTH = 6

    fun dump(record: Any): List<FieldNode> = objectChildren(record, 0)

    private fun toNode(name: String, value: Any?, owner: Any?, depth: Int): FieldNode = when {
        value == null -> FieldNode.Leaf(name, value = null, type = null)

        // For well-known int constants, label the value with the constant name.
        owner is Metadata && name == "recordingMethod" && value is Int ->
            FieldNode.Leaf(name, value = value, type = "Int", label = "$value (${RECORDING_METHOD_NAMES[value] ?: "?"})")

        owner is Device && name == "type" && value is Int ->
            FieldNode.Leaf(name, value = value, type = "Int", label = "$value (${DEVICE_TYPE_NAMES[value] ?: "?"})")

        isLeaf(value) -> FieldNode.Leaf(name, value = value, type = value.javaClass.simpleName)

        depth >= MAX_DEPTH -> FieldNode.Leaf(name, value = value.toString(), type = value.javaClass.simpleName)

        value is Collection<*> -> FieldNode.Branch(
            name,
            value.javaClass.simpleName,
            FieldNode.Branch.Kind.LIST,
            value.mapIndexed { i, item -> toNode("[$i]", item, null, depth + 1) },
        )

        value is Map<*, *> -> FieldNode.Branch(
            name,
            value.javaClass.simpleName,
            FieldNode.Branch.Kind.MAP,
            value.entries.map { (k, v) -> toNode(k.toString(), v, null, depth + 1) },
        )

        else -> FieldNode.Branch(
            name,
            value.javaClass.simpleName,
            FieldNode.Branch.Kind.OBJECT,
            objectChildren(value, depth + 1),
        )
    }

    private fun objectChildren(obj: Any, depth: Int): List<FieldNode> {
        val props = try {
            @Suppress("UNCHECKED_CAST")
            (obj::class as KClass<Any>).memberProperties.filter { it.visibility == KVisibility.PUBLIC }
        } catch (e: Throwable) {
            return listOf(FieldNode.Unreadable("<reflection error>", "${e.javaClass.simpleName}: ${e.message}"))
        }
        return props.map { prop ->
            val value = try {
                prop.get(obj)
            } catch (e: Throwable) {
                return@map FieldNode.Unreadable(prop.name, e.javaClass.simpleName)
            }
            toNode(prop.name, value, obj, depth)
        }
    }

    private fun isLeaf(v: Any): Boolean = when {
        v is String || v is Boolean || v is Number || v is Char || v is Enum<*> -> true
        v is Instant || v is ZoneOffset || v is Duration || v is ZonedDateTime -> true
        v is LocalDateTime || v is LocalDate || v is LocalTime -> true
        // Unit types such as Energy / Mass / Length are leaves: their toString() returns "value + unit".
        v.javaClass.`package`?.name == "androidx.health.connect.client.units" -> true
        else -> false
    }

    private val RECORDING_METHOD_NAMES = mapOf(
        Metadata.RECORDING_METHOD_UNKNOWN to "UNKNOWN",
        Metadata.RECORDING_METHOD_ACTIVELY_RECORDED to "ACTIVELY_RECORDED",
        Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED to "AUTOMATICALLY_RECORDED",
        Metadata.RECORDING_METHOD_MANUAL_ENTRY to "MANUAL_ENTRY",
    )

    private val DEVICE_TYPE_NAMES = mapOf(
        Device.TYPE_UNKNOWN to "UNKNOWN",
        Device.TYPE_WATCH to "WATCH",
        Device.TYPE_PHONE to "PHONE",
        Device.TYPE_SCALE to "SCALE",
        Device.TYPE_RING to "RING",
        Device.TYPE_HEAD_MOUNTED to "HEAD_MOUNTED",
        Device.TYPE_FITNESS_BAND to "FITNESS_BAND",
        Device.TYPE_CHEST_STRAP to "CHEST_STRAP",
        Device.TYPE_SMART_DISPLAY to "SMART_DISPLAY",
    )
}
