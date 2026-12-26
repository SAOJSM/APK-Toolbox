package io.github.bl3xand.apkcloner.clone.build

import com.reandroid.arsc.chunk.TableBlock
import com.reandroid.arsc.value.ValueType
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile

/**
 * Renames `android:accountType` (and `android:contentAuthority` on `<sync-adapter>`) in compiled
 * `res/xml/` authenticator / sync-adapter XMLs so a cloned app's `AccountManager` authenticator
 * does not collide with the original app's UID and lose persisted logins on close.
 *
 * Returns the patched XML entry bytes plus the `oldAccountType -> newAccountType` mapping so DEX
 * `const-string` references to the account type can be rewritten to match.
 */
object AccountTypePatcher {

    private const val RES_STRING_POOL = 0x0001
    private const val RES_XML = 0x0003
    private const val RES_XML_START_ELEMENT = 0x0102
    private const val RES_XML_RESOURCE_MAP = 0x0180
    private const val POOL_START = 8
    private const val POOL_HEADER_SIZE = 28
    private const val FLAG_UTF8 = 1 shl 8
    private const val TYPE_REFERENCE = 0x01
    private const val TYPE_STRING = 0x03

    private val TARGET_TAGS = setOf("account-authenticator", "sync-adapter")

    /**
     * Scans `res/xml/` entries in [apk] and returns `(xmlReplacements, accountTypeMap)`.
     */
    fun scanAndPatch(
        apk: File,
        oldPackage: String,
        newPackage: String,
    ): Pair<Map<String, ByteArray>, Map<String, String>> {
        if (oldPackage.isEmpty() || oldPackage == newPackage) return emptyMap<String, ByteArray>() to emptyMap()
        val xmlReplacements = LinkedHashMap<String, ByteArray>()
        val accountTypeMap = LinkedHashMap<String, String>()
        val resIdRenames = LinkedHashMap<Int, String>()
        ZipFile(apk).use { zip ->
            val tableLazy: Lazy<TableBlock?> = lazy {
                runCatching {
                    zip.getEntry("resources.arsc")?.let { entry ->
                        zip.getInputStream(entry).use { TableBlock.load(it) }
                    }
                }.getOrNull()
            }
            val resolveRef: (Int) -> String? = { resId ->
                tableLazy.value?.let { table ->
                    runCatching {
                        table.getResource(resId)?.get()?.resValue?.valueAsString
                    }.getOrNull()
                }
            }
            for (entry in zip.entries()) {
                if (entry.isDirectory) continue
                if (!entry.name.startsWith("res/xml/") || !entry.name.endsWith(".xml")) continue
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                val patched = patchXml(bytes, oldPackage, newPackage, resolveRef, resIdRenames) ?: continue
                xmlReplacements[entry.name] = patched.first
                accountTypeMap.putAll(patched.second)
            }
            if (resIdRenames.isNotEmpty()) {
                tableLazy.value?.let { table ->
                    runCatching {
                        var tableChanged = false
                        for ((resId, renamed) in resIdRenames) {
                            val resEntry = table.getResource(resId) ?: continue
                            for (item in resEntry) {
                                if (item.resValue?.valueType == ValueType.STRING) {
                                    item.setValueAsString(renamed)
                                    tableChanged = true
                                }
                            }
                        }
                        if (tableChanged) {
                            table.refresh()
                            xmlReplacements[ResourceTableRenamer.ENTRY] = table.bytes
                        }
                    }
                }
            }
        }
        return xmlReplacements to accountTypeMap
    }

    /**
     * Patches a single binary XML file if it contains `<account-authenticator>` or
     * `<sync-adapter>`. Returns null when nothing needs changing.
     */
    fun patchXml(
        source: ByteArray,
        oldPackage: String,
        newPackage: String,
        resolveReference: ((Int) -> String?)? = null,
        resIdRenames: MutableMap<Int, String>? = null,
    ): Pair<ByteArray, Map<String, String>>? {
        if (source.size <= 16) return null
        val buf = ByteBuffer.wrap(source.copyOf()).order(ByteOrder.LITTLE_ENDIAN)
        fun ushort(offset: Int) = buf.getShort(offset).toInt() and 0xFFFF
        if (ushort(0) != RES_XML || ushort(POOL_START) != RES_STRING_POOL) return null
        // Styled string pools are rare in authenticator XMLs; bail out safely if encountered.
        if (buf.getInt(POOL_START + 12) != 0) return null

        val end = minOf(buf.getInt(4), source.size)
        val poolSize = buf.getInt(POOL_START + 4)
        val strings = readPool(buf, POOL_START)
        val appended = HashMap<String, Int>()
        var resIds = IntArray(0)
        val accountTypeMap = LinkedHashMap<String, String>()
        var changed = false

        fun attrName(attr: Int): String {
            val index = buf.getInt(attr + 4)
            resIds.getOrNull(index)?.let { KNOWN_ATTRS[it] }?.let { return it }
            return strings.getOrNull(index).orEmpty()
        }

        fun resolveAttrValue(attr: Int): Pair<String?, Int?> = when (buf.get(attr + 15).toInt()) {
            TYPE_STRING -> strings.getOrNull(buf.getInt(attr + 16)) to null
            TYPE_REFERENCE -> {
                val resId = buf.getInt(attr + 16)
                resolveReference?.invoke(resId) to resId
            }
            else -> null to null
        }

        fun setString(attr: Int, value: String) {
            val index = appended.getOrPut(value) { strings.add(value); strings.size - 1 }
            buf.putInt(attr + 8, index)
            buf.putShort(attr + 12, 8)
            buf.put(attr + 14, 0)
            buf.put(attr + 15, TYPE_STRING.toByte())
            buf.putInt(attr + 16, index)
        }

        fun rename(value: String): String =
            if (value.contains(oldPackage)) value.replace(oldPackage, newPackage) else "$newPackage.$value"

        var pos = POOL_START + poolSize
        while (pos + 8 <= end) {
            val size = buf.getInt(pos + 4)
            if (size < 8 || pos + size > end) return null
            when (ushort(pos)) {
                RES_XML_RESOURCE_MAP -> {
                    val header = ushort(pos + 2)
                    resIds = IntArray((size - header) / 4) { buf.getInt(pos + header + 4 * it) }
                }
                RES_XML_START_ELEMENT -> {
                    val tag = strings.getOrNull(buf.getInt(pos + 20)).orEmpty()
                    if (tag in TARGET_TAGS) {
                        val start = pos + 16 + ushort(pos + 24)
                        val attrSize = ushort(pos + 26)
                        val count = ushort(pos + 28)
                        repeat(count) { i ->
                            val attr = start + i * attrSize
                            val name = attrName(attr)
                            val (value, refId) = resolveAttrValue(attr)
                            if (value != null && value.isNotEmpty()) {
                                when (name) {
                                    "accountType" -> {
                                        val renamed = rename(value)
                                        if (renamed != value) {
                                            setString(attr, renamed)
                                            if (refId != null && !value.startsWith("www.")) resIdRenames?.put(refId, renamed)
                                            accountTypeMap[value] = renamed
                                            changed = true
                                        }
                                    }
                                    "contentAuthority" -> if (tag == "sync-adapter") {
                                        val renamed = rename(value)
                                        if (renamed != value) {
                                            setString(attr, renamed)
                                            if (refId != null) resIdRenames?.put(refId, renamed)
                                            changed = true
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            pos += size
        }

        if (!changed) return null
        val pool = writePool(strings)
        val tailStart = POOL_START + poolSize
        val out = ByteBuffer.allocate(POOL_START + pool.size + (end - tailStart)).order(ByteOrder.LITTLE_ENDIAN)
        out.put(buf.array(), 0, POOL_START)
        out.put(pool)
        out.put(buf.array(), tailStart, end - tailStart)
        out.putInt(4, out.capacity())
        return out.array() to accountTypeMap
    }

    private fun readPool(buf: ByteBuffer, pool: Int): MutableList<String> {
        val headerSize = buf.getShort(pool + 2).toInt() and 0xFFFF
        val count = buf.getInt(pool + 8)
        val utf8 = buf.getInt(pool + 16) and FLAG_UTF8 != 0
        val dataStart = pool + buf.getInt(pool + 20)
        val bytes = buf.array()
        return MutableList(count) { i ->
            var p = dataStart + buf.getInt(pool + headerSize + 4 * i)
            if (utf8) {
                p += if (bytes[p].toInt() and 0x80 != 0) 2 else 1
                var length = bytes[p++].toInt() and 0xFF
                if (length and 0x80 != 0) length = (length and 0x7F shl 8) or (bytes[p++].toInt() and 0xFF)
                String(bytes, p, length, Charsets.UTF_8)
            } else {
                var length = buf.getShort(p).toInt() and 0xFFFF
                p += 2
                if (length and 0x8000 != 0) {
                    length = (length and 0x7FFF shl 16) or (buf.getShort(p).toInt() and 0xFFFF)
                    p += 2
                }
                String(bytes, p, length * 2, Charsets.UTF_16LE)
            }
        }
    }

    private fun writePool(strings: List<String>): ByteArray {
        val data = ByteArrayOutputStream()
        val offsets = IntArray(strings.size)
        fun short(value: Int) {
            data.write(value and 0xFF)
            data.write(value shr 8 and 0xFF)
        }
        strings.forEachIndexed { i, s ->
            offsets[i] = data.size()
            if (s.length > 0x7FFF) short(s.length shr 16 or 0x8000)
            short(s.length and 0xFFFF)
            data.write(s.toByteArray(Charsets.UTF_16LE))
            short(0)
        }
        while (data.size() % 4 != 0) data.write(0)

        val stringsStart = POOL_HEADER_SIZE + 4 * strings.size
        val out = ByteBuffer.allocate(stringsStart + data.size()).order(ByteOrder.LITTLE_ENDIAN)
        out.putShort(RES_STRING_POOL.toShort()).putShort(POOL_HEADER_SIZE.toShort()).putInt(out.capacity())
        out.putInt(strings.size).putInt(0).putInt(0).putInt(stringsStart).putInt(0)
        offsets.forEach(out::putInt)
        out.put(data.toByteArray())
        return out.array()
    }

    private val KNOWN_ATTRS = mapOf(
        0x010102b7 to "accountType",
        0x010102b8 to "contentAuthority",
    )
}
