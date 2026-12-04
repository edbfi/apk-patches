// SPDX-License-Identifier: AGPL-3.0-or-later

package app.edbfi.patches.rifisfun

import app.reseam.patch.PatchRuntime
import app.reseam.patch.XmlDocument
import java.nio.ByteBuffer
import java.nio.ByteOrder

// AndroidX prefers the app's key attribute to android:key, regardless of its XML prefix.
// Both shipped screens use framework keys exclusively. Check the compiled attribute ID table.
internal fun PatchRuntime.stockPreferenceScreen(name: String): XmlDocument {
    val path = resources.paths("xml", name).distinct().singleOrNull()
        ?: error("Expected one compiled XML layout for $name")
    val appKey = checkNotNull(resources.id("attr", "key")).toInt()
    val xml = ByteBuffer.wrap(checkNotNull(files.read(path))).order(ByteOrder.LITTLE_ENDIAN)
    var offset = xml.getShort(2).toInt() and 0xffff
    while (offset <= xml.limit() - 8) {
        val header = xml.getShort(offset + 2).toInt() and 0xffff
        val size = xml.getInt(offset + 4)
        check(header >= 8 && size in header..(xml.limit() - offset)) { "Invalid binary XML chunk in $name" }
        if (xml.getShort(offset).toInt() == 0x0180) { // RES_XML_RESOURCE_MAP_TYPE
            check((size - header) % 4 == 0) { "Invalid XML resource map in $name" }
            check((offset + header until offset + size step 4).none { xml.getInt(it) == appKey }) {
                "Unexpected app:key in $name; stock preferences use android:key"
            }
            return files.xml(path)
        }
        offset += size
    }
    error("Missing XML resource map in $name")
}

internal fun XmlDocument.requirePreference(key: String, tag: String) =
    findByAttribute("android:key", key).singleOrNull()?.also {
        check(it.tag == tag) { "Expected $tag for preference $key, found ${it.tag}" }
    } ?: error("Expected exactly one preference with android:key=$key")
