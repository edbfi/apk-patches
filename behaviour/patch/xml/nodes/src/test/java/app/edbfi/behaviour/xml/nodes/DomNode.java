// SPDX-License-Identifier: AGPL-3.0-or-later
package app.edbfi.behaviour.xml.nodes;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.InputSource;

/** Test XML as {@link XmlNode}s. */
public final class DomNode implements XmlNode {
    private final Element element;

    private DomNode(Element element) {
        this.element = element;
    }

    public static DomNode parse(String xml) throws Exception {
        InputSource source = new InputSource(new StringReader(xml));
        return new DomNode(DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(source).getDocumentElement());
    }

    /** The element as text: its tag and attributes, then its children. */
    @Override
    public String toString() {
        StringBuilder text = new StringBuilder("<").append(tag());
        for (int i = 0; i < element.getAttributes().getLength(); i++) {
            Node attribute = element.getAttributes().item(i);
            text.append(' ').append(attribute.getNodeName()).append('=').append(attribute.getNodeValue());
        }
        text.append('>');
        for (XmlNode child : children()) text.append(child);
        return text.append("</>").toString();
    }

    @Override
    public String tag() {
        return element.getTagName();
    }

    @Override
    public XmlNode parent() {
        Node parent = element.getParentNode();
        return parent instanceof Element ? new DomNode((Element) parent) : null;
    }

    @Override
    public List<XmlNode> children() {
        List<XmlNode> children = new ArrayList<>();
        for (Node node = element.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element) children.add(new DomNode((Element) node));
        }
        return children;
    }

    @Override
    public String get(String attribute) {
        return element.hasAttribute(attribute) ? element.getAttribute(attribute) : null;
    }

    @Override
    public void set(String attribute, String value) {
        element.setAttribute(attribute, value);
    }

    @Override
    public void rename(String from, String to) {
        element.setAttribute(to, element.getAttribute(from));
        element.removeAttribute(from);
    }

    @Override
    public void remove() {
        element.getParentNode().removeChild(element);
    }
}
