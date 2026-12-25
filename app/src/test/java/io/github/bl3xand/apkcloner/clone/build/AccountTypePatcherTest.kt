package io.github.bl3xand.apkcloner.clone.build

import com.reandroid.arsc.chunk.xml.ResXmlDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream

class AccountTypePatcherTest {

    @Test
    fun renamesAuthenticatorAccountTypeAndRecordsMapping() {
        val doc = ResXmlDocument()
        val root = doc.newElement("account-authenticator")
        root.getOrCreateAndroidAttribute("accountType", 0x010102b7)
            .setValueAsString("com.twitter.android.auth.login")
        doc.refreshFull()

        val result = AccountTypePatcher.patchXml(doc.bytes, "com.twitter.android", "com.twitter.android.clone")
        assertNotNull(result)
        val (patchedBytes, map) = result!!
        assertEquals(
            mapOf("com.twitter.android.auth.login" to "com.twitter.android.clone.auth.login"),
            map,
        )

        val parsed = ResXmlDocument().also { it.readBytes(ByteArrayInputStream(patchedBytes)) }.documentElement
        assertEquals(
            "com.twitter.android.clone.auth.login",
            parsed.searchAttributeByResourceId(0x010102b7).valueAsString,
        )
    }

    @Test
    fun renamesSyncAdapterAccountTypeAndAuthority() {
        val doc = ResXmlDocument()
        val root = doc.newElement("sync-adapter")
        root.getOrCreateAndroidAttribute("accountType", 0x010102b7)
            .setValueAsString("com.example.app.account")
        root.getOrCreateAndroidAttribute("contentAuthority", 0x010102b8)
            .setValueAsString("com.example.app.provider")
        doc.refreshFull()

        val result = AccountTypePatcher.patchXml(doc.bytes, "com.example.app", "com.example.app.clone")
        assertNotNull(result)
        val (patchedBytes, map) = result!!
        assertEquals(mapOf("com.example.app.account" to "com.example.app.clone.account"), map)

        val parsed = ResXmlDocument().also { it.readBytes(ByteArrayInputStream(patchedBytes)) }.documentElement
        assertEquals("com.example.app.clone.account", parsed.searchAttributeByResourceId(0x010102b7).valueAsString)
        assertEquals("com.example.app.clone.provider", parsed.searchAttributeByResourceId(0x010102b8).valueAsString)
    }

    @Test
    fun resolvesReferenceAccountTypeAndConvertsToString() {
        val doc = ResXmlDocument()
        val root = doc.newElement("account-authenticator")
        val attr = root.getOrCreateAndroidAttribute("accountType", 0x010102b7)
        attr.valueType = com.reandroid.arsc.value.ValueType.REFERENCE
        attr.data = 0x7f130001
        doc.refreshFull()

        val result = AccountTypePatcher.patchXml(
            doc.bytes,
            "com.twitter.android",
            "com.twitter.android.clone",
            resolveReference = { id -> if (id == 0x7f130001) "com.twitter.android.auth.login" else null },
        )
        assertNotNull(result)
        val (patchedBytes, map) = result!!
        assertEquals(mapOf("com.twitter.android.auth.login" to "com.twitter.android.clone.auth.login"), map)
        val parsed = ResXmlDocument().also { it.readBytes(ByteArrayInputStream(patchedBytes)) }.documentElement
        assertEquals("com.twitter.android.clone.auth.login", parsed.searchAttributeByResourceId(0x010102b7).valueAsString)
    }

    @Test
    fun ignoresUnrelatedXml() {
        val doc = ResXmlDocument()
        doc.newElement("PreferenceScreen")
        doc.refreshFull()
        assertNull(AccountTypePatcher.patchXml(doc.bytes, "com.example.app", "com.example.app.clone"))
    }
}
