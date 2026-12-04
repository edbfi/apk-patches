// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.patches.rifisfun

import app.reseam.patch.PatchRuntime
import app.reseam.patch.XmlDocument
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val STRING_POOL = 0x0001
private const val START_NAMESPACE = 0x0100
private const val RESOURCE_MAP = 0x0180

// AndroidX prefers the app's key attribute to android:key, regardless of its XML prefix.
// Both shipped screens use framework keys exclusively. Check the compiled attribute ID table.
internal fun PatchRuntime.stockPreferenceScreen(name: String): XmlDocument {
    val path = preferenceScreenPath(name)
    val appKey = checkNotNull(resources.id("attr", "key")).toInt()
    val xml = ByteBuffer.wrap(checkNotNull(files.read(path))).order(ByteOrder.LITTLE_ENDIAN)
    val map = chunks(xml, name).firstOrNull { it.type == RESOURCE_MAP } ?: error("Missing XML resource map in $name")
    check((map.size - map.header) % 4 == 0) { "Invalid XML resource map in $name" }
    check((map.offset + map.header until map.offset + map.size step 4).none { xml.getInt(it) == appKey }) {
        "Unexpected app:key in $name; stock preferences use android:key"
    }
    return files.xml(path)
}

/**
 * Edits preference screen [name] after declaring xmlns:[prefix] as [uri], then puts the compiled file's chunks back
 * in the order Android reads.
 *
 * Reseam's `declare_namespace` (crates/apk/src/axml/edit.rs, still in 1.4.0) inserts the declaration at index 0 of the
 * document's events, so a file that didn't declare [prefix] is written with its namespace chunk ahead of the string
 * pool, and Android refuses it ("Corrupt XML binary file"). Delete this once a pinned SDK writes it after the
 * resource map.
 */
internal fun PatchRuntime.editStockPreferenceScreen(name: String, prefix: String, uri: String, edit: XmlDocument.() -> Unit) {
    val path = preferenceScreenPath(name)
    val stock = checkNotNull(files.read(path))
    stockPreferenceScreen(name).use { screen ->
        screen.declareNamespace(prefix, uri)
        screen.edit()
    }
    val written = checkNotNull(files.read(path))
    check(!written.contentEquals(stock)) { "$name was not written back when closed" }
    val repaired = namespacesAfterResourceMap(written, name)
    if (repaired !== written) {
        files.write(path, repaired)
        check(checkNotNull(files.read(path)).contentEquals(repaired)) { "$name did not keep its repaired chunk order" }
    }
}

private fun PatchRuntime.preferenceScreenPath(name: String) =
    resources.paths("xml", name).distinct().singleOrNull() ?: error("Expected one compiled XML layout for $name")

/**
 * [file] with the namespace chunks found ahead of its string pool moved to just after its resource map, or [file]
 * itself when its string pool and resource map already come first. Any other layout fails.
 */
private fun namespacesAfterResourceMap(file: ByteArray, name: String): ByteArray {
    val xml = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN)
    val chunks = chunks(xml, name)
    val leading = chunks.takeWhile { it.type == START_NAMESPACE }
    val pools = chunks.drop(leading.size).take(2).map { it.type }
    check(pools == listOf(STRING_POOL, RESOURCE_MAP)) {
        "Unexpected chunk order in $name: ${chunks.take(leading.size + 2).map { "0x%04x".format(it.type) }}"
    }
    check(chunks.drop(leading.size + 2).none { it.type == STRING_POOL || it.type == RESOURCE_MAP }) {
        "More than one string pool or resource map in $name"
    }
    if (leading.isEmpty()) return file
    val pool = chunks[leading.size]
    val map = chunks[leading.size + 1]
    val start = leading.first().offset
    val out = file.copyOf()
    var at = start
    for (chunk in listOf(pool, map) + leading) {
        System.arraycopy(file, chunk.offset, out, at, chunk.size)
        at += chunk.size
    }
    check(at == map.offset + map.size) { "Repaired chunks of $name don't fill their space" }
    namespacesAfterResourceMap(out, name).let { check(it === out) { "$name still has namespaces ahead of its string pool" } }
    return out
}

private class Chunk(val type: Int, val offset: Int, val header: Int, val size: Int)

/** The chunks of compiled XML file [xml], in order. */
private fun chunks(xml: ByteBuffer, name: String): List<Chunk> {
    check(xml.limit() >= 8 && xml.getShort(0).toInt() == 0x0003) { "$name is not compiled XML" }
    val end = xml.getInt(4)
    check(end in 8..xml.limit()) { "Invalid XML document size in $name" }
    val chunks = mutableListOf<Chunk>()
    var offset = xml.getShort(2).toInt() and 0xffff
    while (offset < end) {
        check(offset <= end - 8) { "Truncated binary XML chunk in $name" }
        val header = xml.getShort(offset + 2).toInt() and 0xffff
        val size = xml.getInt(offset + 4)
        check(header >= 8 && size in header..(end - offset)) { "Invalid binary XML chunk in $name" }
        chunks += Chunk(xml.getShort(offset).toInt() and 0xffff, offset, header, size)
        offset += size
    }
    return chunks
}

internal fun XmlDocument.requirePreference(key: String, tag: String) =
    findByAttribute("android:key", key).singleOrNull()?.also {
        check(it.tag == tag) { "Expected $tag for preference $key, found ${it.tag}" }
    } ?: error("Expected exactly one preference with android:key=$key")
