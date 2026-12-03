package jp.co.deltana.hcinspector.healthconnect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class RecordTypesTest {

    @Test
    fun `every record type has a unique nonblank name and can be looked up by name`() {
        val types = RecordTypes.all
        val names = types.map { it.displayName }

        assertTrue("Expected at least one record type", types.isNotEmpty())
        assertTrue("Expected nonblank display names", names.none { it.isBlank() })
        assertEquals("Expected unique display names", names.size, names.toSet().size)
        for (type in types) {
            assertEquals("Lookup for ${type.displayName}", type, RecordTypes.find(type.displayName))
        }
    }

    @Test
    fun `every record type appears exactly once in its category`() {
        val expected = RecordTypes.all.groupBy { it.category }
        val actual = RecordTypes.byCategory

        assertEquals(expected.keys, actual.keys)
        for ((category, types) in expected) {
            assertEquals(
                "Record types in $category",
                types.sortedBy { it.displayName },
                actual.getValue(category).sortedBy { it.displayName },
            )
        }
    }

    @Test
    fun `read permissions cover all record types and include history and background access`() {
        val requiredPermissions = RecordTypes.all.map { it.readPermission }.toSet() +
            RecordTypes.PERMISSION_READ_HISTORY + RecordTypes.PERMISSION_READ_BACKGROUND
        val missingPermissions = requiredPermissions - RecordTypes.allReadPermissions

        assertTrue("Missing read permissions: $missingPermissions", missingPermissions.isEmpty())
    }

    @Test
    fun `manifest health permissions match the catalog read permissions`() {
        val manifest = listOf(File("src/main/AndroidManifest.xml"), File("app/src/main/AndroidManifest.xml"))
            .firstOrNull { it.isFile }
            ?: error("AndroidManifest.xml was not found relative to the app module or repository root")
        val factory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val declaredPermissions = factory.newDocumentBuilder().parse(manifest)
            .getElementsByTagName("uses-permission")
        val healthPermissions = (0 until declaredPermissions.length)
            .map { index ->
                val permission = declaredPermissions.item(index) as Element
                permission.getAttributeNS("http://schemas.android.com/apk/res/android", "name")
            }
            .filter { it.startsWith("android.permission.health.") }
            .toSet()

        assertEquals(RecordTypes.allReadPermissions, healthPermissions)
    }
}
