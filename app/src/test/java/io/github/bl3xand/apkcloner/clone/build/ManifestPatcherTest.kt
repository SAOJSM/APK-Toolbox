package io.github.bl3xand.apkcloner.clone.build

import com.reandroid.arsc.chunk.xml.ResXmlDocument
import com.reandroid.arsc.chunk.xml.ResXmlElement
import java.io.ByteArrayInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ManifestPatcherTest {
    private val nameAttribute = 0x01010003

    /** A small compiled manifest: a package, some permissions and an application. */
    private fun manifest(vararg permissions: String): ByteArray {
        val document = ResXmlDocument()
        val root = document.newElement("manifest")
        root.getOrCreateAttribute(null, null, "package", 0).setValueAsString("com.example.app")
        for (permission in permissions) {
            root.newElement("uses-permission").getOrCreateAndroidAttribute("name", nameAttribute).setValueAsString(permission)
        }
        root.newElement("application").getOrCreateAndroidAttribute("name", nameAttribute).setValueAsString(".App")
        document.refreshFull()
        return document.bytes
    }

    private fun parse(bytes: ByteArray): ResXmlElement =
        ResXmlDocument().also { it.readBytes(ByteArrayInputStream(bytes)) }.documentElement

    private fun permissionsOf(root: ResXmlElement): List<String> =
        root.getElements("uses-permission").asSequence().map { it.searchAttributeByResourceId(nameAttribute).valueAsString }.toList()

    @Test
    fun renamesThePackage() {
        val patcher = ManifestPatcher("com.example.app.clone", null)
        val root = parse(patcher.patch(manifest("android.permission.INTERNET")))
        assertEquals("com.example.app", patcher.oldPackage)
        assertEquals("com.example.app.clone", root.searchAttributeByName("package").valueAsString)
        assertEquals(listOf("android.permission.INTERNET"), permissionsOf(root))
    }

    @Test
    fun leavesOutThePermissionsAskedFor() {
        val source = manifest("android.permission.INTERNET", "android.permission.CAMERA", "android.permission.RECORD_AUDIO")
        val patcher = ManifestPatcher("com.example.app.clone", null, setOf("android.permission.INTERNET", "android.permission.RECORD_AUDIO"))
        val root = parse(patcher.patch(source))
        assertEquals(listOf("android.permission.CAMERA"), permissionsOf(root))
        // Everything after the removed elements is still there and still well formed.
        assertTrue(root.getElements("application").hasNext())
    }

    @Test
    fun removingNothingKeepsEveryPermission() {
        val source = manifest("android.permission.INTERNET", "android.permission.CAMERA")
        val root = parse(ManifestPatcher("com.example.app.clone", null, setOf("android.permission.NFC")).patch(source))
        assertEquals(listOf("android.permission.INTERNET", "android.permission.CAMERA"), permissionsOf(root))
        assertFalse(permissionsOf(root).contains("android.permission.NFC"))
    }

    @Test
    fun addsTheOriginalToQueriesWhenAsked() {
        // The mimicry flag: the original's name must become visible to the clone.
        val source = manifest("android.permission.INTERNET")
        val patcher = ManifestPatcher("com.example.app.clone", null, addOriginalToQueries = true)
        val root = parse(patcher.patch(source))
        val queries = root.getElements("queries").asSequence().toList()
        assertEquals("one <queries> element", 1, queries.size)
        val packages = queries.single().getElements("package").asSequence().toList()
        assertEquals("one <package> entry", 1, packages.size)
        assertEquals(
            "the entry names the ORIGINAL package",
            "com.example.app",
            packages.single().searchAttributeByResourceId(nameAttribute).valueAsString,
        )
    }

    @Test
    fun noQueriesElementWithoutTheFlag() {
        val root = parse(ManifestPatcher("com.example.app.clone", null).patch(manifest()))
        assertFalse(root.getElements("queries").hasNext())
    }

    @Test
    fun renamesPushCategoryAndMetaData() {
        val document = ResXmlDocument()
        val root = document.newElement("manifest")
        root.getOrCreateAttribute(null, null, "package", 0).setValueAsString("com.example.app")
        val app = root.newElement("application")
        app.getOrCreateAndroidAttribute("name", nameAttribute).setValueAsString(".App")
        val meta = app.newElement("meta-data")
        meta.getOrCreateAndroidAttribute("name", nameAttribute).setValueAsString("push_pkg")
        meta.getOrCreateAndroidAttribute("value", 0x01010024).setValueAsString("com.example.app")
        val receiver = app.newElement("receiver")
        receiver.getOrCreateAndroidAttribute("name", nameAttribute).setValueAsString(".PushReceiver")
        val filter = receiver.newElement("intent-filter")
        filter.newElement("category").getOrCreateAndroidAttribute("name", nameAttribute).setValueAsString("com.example.app")
        document.refreshFull()

        val patched = parse(ManifestPatcher("com.example.app.clone", null).patch(document.bytes))
        val patchedApp = patched.getElements("application").next()
        val patchedMeta = patchedApp.getElements("meta-data").next()
        assertEquals("com.example.app.clone", patchedMeta.searchAttributeByResourceId(0x01010024).valueAsString)
        val patchedCat = patchedApp.getElements("receiver").next()
            .getElements("intent-filter").next()
            .getElements("category").next()
        assertEquals("com.example.app.clone", patchedCat.searchAttributeByResourceId(nameAttribute).valueAsString)
    }

    @Test
    fun addsBrowserToQueriesWhenAsked() {
        val source = manifest("android.permission.INTERNET")
        val root = parse(ManifestPatcher("com.example.app.clone", null, addBrowserToQueries = true).patch(source))
        val queries = root.getElements("queries").asSequence().single()
        val actions = queries.getElements("intent").asSequence()
            .flatMap { it.getElements("action").asSequence() }
            .map { it.searchAttributeByResourceId(nameAttribute).valueAsString }
            .toList()
        assertEquals(listOf(ManifestPatcher.ACTION_VIEW, ManifestPatcher.ACTION_CUSTOM_TABS), actions)
    }

    @Test
    fun stripsBrowsableIntentFiltersWhenAsked() {
        val document = ResXmlDocument()
        val root = document.newElement("manifest")
        root.getOrCreateAttribute(null, null, "package", 0).setValueAsString("com.example.app")
        val app = root.newElement("application")
        val activity = app.newElement("activity")
        activity.getOrCreateAndroidAttribute("name", nameAttribute).setValueAsString(".MainActivity")

        val launcherFilter = activity.newElement("intent-filter")
        launcherFilter.newElement("action").getOrCreateAndroidAttribute("name", nameAttribute).setValueAsString("android.intent.action.MAIN")
        launcherFilter.newElement("category").getOrCreateAndroidAttribute("name", nameAttribute).setValueAsString("android.intent.category.LAUNCHER")

        val deepLinkFilter = activity.newElement("intent-filter")
        deepLinkFilter.newElement("action").getOrCreateAndroidAttribute("name", nameAttribute).setValueAsString("android.intent.action.VIEW")
        deepLinkFilter.newElement("category").getOrCreateAndroidAttribute("name", nameAttribute).setValueAsString(ManifestPatcher.CATEGORY_BROWSABLE)
        document.refreshFull()

        val patched = parse(ManifestPatcher("com.example.app.clone", null, stripDeepLinks = true).patch(document.bytes))
        val filters = patched.getElements("application").next()
            .getElements("activity").next()
            .getElements("intent-filter").asSequence().toList()
        assertEquals(1, filters.size)
        assertEquals(
            "android.intent.action.MAIN",
            filters.single().getElements("action").next().searchAttributeByResourceId(nameAttribute).valueAsString,
        )
    }
}
