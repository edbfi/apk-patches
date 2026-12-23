// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.patches.shared

import app.edbfi.behaviour.xml.nodes.XmlNode
import org.w3c.dom.Document
import org.w3c.dom.Element

/** The document's root, for the rules in behaviour/patch/. */
internal fun Document.rootNode(): XmlNode = ElementNode(documentElement)

private class ElementNode(private val element: Element) : XmlNode {
    override fun tag(): String = element.tagName

    override fun parent() = (element.parentNode as? Element)?.let(::ElementNode)

    override fun children() = element.childElements().map(::ElementNode)

    override fun get(attribute: String): String? = element.getAttributeNode(attribute)?.value

    override fun set(
        attribute: String,
        value: String,
    ) = element.setAttribute(attribute, value)

    override fun rename(
        from: String,
        to: String,
    ) {
        element.setAttribute(to, element.getAttribute(from))
        element.removeAttribute(from)
    }

    override fun remove() {
        element.parentNode.removeChild(element)
    }
}
