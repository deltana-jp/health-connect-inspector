package jp.co.deltana.hcinspector.feature.records

import androidx.health.connect.client.records.Record
import jp.co.deltana.hcinspector.export.Csv
import jp.co.deltana.hcinspector.export.Json
import jp.co.deltana.hcinspector.inspect.FieldNode
import jp.co.deltana.hcinspector.inspect.FieldTree
import jp.co.deltana.hcinspector.inspect.displayType
import jp.co.deltana.hcinspector.inspect.displayValue
import java.time.Instant

/** Converts records and field trees to JSON / CSV / text for export and clipboard. */
object RecordExport {

    fun recordsToJson(
        typeName: String,
        records: List<Record>,
        exportedAt: Instant,
        fetchedAt: Instant? = null,
    ): String = nodesToJson(typeName, records.map(FieldTree::dump), exportedAt, fetchedAt)

    fun recordsToCsv(records: List<Record>, fetchedAt: Instant? = null): String =
        nodesToCsv(records.map(FieldTree::dump), fetchedAt)

    fun nodesToJson(
        typeName: String,
        records: List<List<FieldNode>>,
        exportedAt: Instant,
        fetchedAt: Instant? = null,
    ): String = Json.write(
        linkedMapOf(
            "recordType" to typeName,
            "exportedAt" to exportedAt.toString(),
            "fetchedAt" to fetchedAt?.toString(),
            "count" to records.size,
            "records" to records.map(::objectValue),
        ),
    )

    /**
     * One row per record. Top-level fields become columns, and metadata is flattened through its
     * nested objects into columns like `metadata.dataOrigin.packageName`. Any other list, map, or
     * object is written as compact JSON so it fits in one cell. Columns are the union across all
     * records, in order of first appearance.
     */
    fun nodesToCsv(records: List<List<FieldNode>>, fetchedAt: Instant? = null): String {
        if (records.isEmpty()) return ""
        val rows = records.map(::flattenRecord)
        val timestamp = fetchedAt?.toString()
        val columns = LinkedHashSet<String>().apply {
            rows.forEach { addAll(it.keys) }
            if (timestamp != null) add("fetchedAt")
        }.toList()
        return Csv.write(columns, rows.map { row ->
            columns.map { column ->
                row[column] ?: if (column == "fetchedAt") timestamp.orEmpty() else ""
            }
        })
    }

    fun recordToJson(record: Record): String = Json.write(objectValue(FieldTree.dump(record)))

    /** Indented text in the same `name = value  : Type` format as the on-screen tree. */
    fun nodesToText(nodes: List<FieldNode>): String = buildString {
        fun appendNode(node: FieldNode, depth: Int) {
            append("  ".repeat(depth)).append(node.name)
            node.displayValue()?.let { append(" = ").append(it) }
            node.displayType()?.let { append("  : ").append(it) }
            append('\n')
            if (node is FieldNode.Branch) node.children.forEach { appendNode(it, depth + 1) }
        }
        nodes.forEach { appendNode(it, 0) }
    }.trimEnd('\n')

    /** The display value for a leaf, or the subtree as JSON for a branch. */
    fun nodeToClipboard(node: FieldNode): String = when (node) {
        is FieldNode.Branch -> Json.write(nodeValue(node))
        is FieldNode.Leaf, is FieldNode.Unreadable -> node.displayValue().orEmpty()
    }

    private fun objectValue(nodes: List<FieldNode>): Map<String, Any?> =
        nodes.associateTo(LinkedHashMap()) { it.name to nodeValue(it) }

    private fun nodeValue(node: FieldNode): Any? = when (node) {
        is FieldNode.Leaf -> node.label ?: node.value
        is FieldNode.Unreadable -> node.displayValue()
        is FieldNode.Branch -> when (node.kind) {
            FieldNode.Branch.Kind.LIST -> node.children.map(::nodeValue)
            FieldNode.Branch.Kind.OBJECT, FieldNode.Branch.Kind.MAP -> objectValue(node.children)
        }
    }

    private fun flattenRecord(nodes: List<FieldNode>): Map<String, String> {
        val row = LinkedHashMap<String, String>()
        fun flattenObject(prefix: String, node: FieldNode.Branch) {
            for (child in node.children) {
                val key = "$prefix.${child.name}"
                if (child is FieldNode.Branch && child.kind == FieldNode.Branch.Kind.OBJECT) {
                    flattenObject(key, child)
                } else {
                    row[key] = cellValue(child)
                }
            }
        }
        for (node in nodes) {
            if (node.name == "metadata" && node is FieldNode.Branch && node.kind == FieldNode.Branch.Kind.OBJECT) {
                flattenObject(node.name, node)
            } else {
                row[node.name] = cellValue(node)
            }
        }
        return row
    }

    private fun cellValue(node: FieldNode): String = when (node) {
        is FieldNode.Leaf -> node.label ?: node.value?.toString().orEmpty()
        is FieldNode.Unreadable -> node.displayValue().orEmpty()
        is FieldNode.Branch -> Json.write(nodeValue(node), pretty = false)
    }
}
