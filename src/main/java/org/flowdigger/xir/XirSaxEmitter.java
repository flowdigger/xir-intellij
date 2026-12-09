package org.flowdigger.xir;

import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.ext.DefaultHandler2;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

/** Converts SAX document events into XIR Events without interpreting XML vocabularies. */
public final class XirSaxEmitter extends DefaultHandler2 {
    private record Namespace(String prefix, String uri) { }
    private record Attribute(XirName name, String value) { }
    private interface Content { }
    private record Text(String value) implements Content { }
    private record Comment(String value) implements Content { }
    private record ProcessingInstruction(String target, String data) implements Content { }
    private static final class Element implements Content {
        private final XirName name;
        private final List<Namespace> namespaces;
        private final List<Attribute> attributes = new ArrayList<>();
        private final List<Content> content = new ArrayList<>();

        private Element(XirName name, List<Namespace> namespaces) {
            this.name = name;
            this.namespaces = namespaces;
        }
    }

    @FunctionalInterface private interface Action { void run() throws IOException; }

    private final XirReceiver out;
    private final List<Namespace> pendingNamespaces = new ArrayList<>();
    private final Deque<Element> elements = new ArrayDeque<>();

    /**
     * Creates an adapter that forwards one SAX document to the receiver.
     * @param receiver destination for events
     */
    public XirSaxEmitter(XirReceiver receiver) {
        out = Objects.requireNonNull(receiver, "receiver");
    }

    private void emit(Action action) throws SAXException {
        try { action.run(); } catch (IOException e) { throw new SAXException("XIR event failed", e); }
    }

    private XirName name(String uri, String localName, String qName) throws SAXException {
        String namespace = uri == null ? "" : uri;
        String lexical = qName == null ? "" : qName;
        String local = localName == null ? "" : localName;
        if (lexical.isEmpty()) {
            if (!namespace.isEmpty()) {
                throw new SAXException("A qualified name is required for namespaced SAX nodes");
            }
            lexical = local;
        }
        int colon = lexical.indexOf(':');
        String prefix = colon < 0 ? "" : lexical.substring(0, colon);
        if (local.isEmpty()) { local = colon < 0 ? lexical : lexical.substring(colon + 1); }
        return new XirName(namespace, local, prefix);
    }

    @Override public void startDocument() throws SAXException {
        elements.clear();
        pendingNamespaces.clear();
        emit(out::startSequence);
        emit(out::startDocument);
    }
    @Override public void endDocument() throws SAXException {
        emit(out::endDocument);
        emit(out::endSequence);
    }
    @Override public void startPrefixMapping(String prefix, String uri) {
        pendingNamespaces.add(new Namespace(prefix == null ? "" : prefix, uri == null ? "" : uri));
    }
    @Override public void startElement(String uri, String localName, String qName, Attributes attributes) throws SAXException {
        XirName element = name(uri, localName, qName);
        Element frame = new Element(element, new ArrayList<>(pendingNamespaces));
        pendingNamespaces.clear();
        for (int i = 0; i < attributes.getLength(); i++) {
            if ("http://www.w3.org/2000/xmlns/".equals(attributes.getURI(i))) { continue; }
            XirName attr = name(attributes.getURI(i), attributes.getLocalName(i), attributes.getQName(i));
            frame.attributes.add(new Attribute(attr, attributes.getValue(i)));
        }
        elements.push(frame);
    }
    @Override public void endElement(String uri, String localName, String qName) throws SAXException {
        Element frame = elements.pop();
        if (elements.isEmpty()) {
            emit(() -> emitElement(frame));
        } else {
            elements.peek().content.add(frame);
        }
    }
    @Override public void characters(char[] ch, int start, int length) throws SAXException {
        if (length == 0) { return; }
        String value = new String(ch, start, length);
        if (elements.isEmpty()) {
            if (!value.isBlank()) { throw new SAXException("Text outside document element"); }
            return;
        }
        Element frame = elements.peek();
        int last = frame.content.size() - 1;
        if (last >= 0 && frame.content.get(last) instanceof Text previous) {
            frame.content.set(last, new Text(previous.value() + value));
        } else {
            frame.content.add(new Text(value));
        }
    }
    @Override public void ignorableWhitespace(char[] ch, int start, int length) throws SAXException {
        characters(ch, start, length);
    }
    @Override public void processingInstruction(String target, String data) throws SAXException {
        String value = data == null ? "" : data;
        if (elements.isEmpty()) {
            emit(() -> out.processingInstruction(target, value));
        } else {
            elements.peek().content.add(new ProcessingInstruction(target, value));
        }
    }
    @Override public void comment(char[] ch, int start, int length) throws SAXException {
        String value = new String(ch, start, length);
        if (elements.isEmpty()) {
            emit(() -> out.comment(value));
        } else {
            elements.peek().content.add(new Comment(value));
        }
    }
    @Override public void skippedEntity(String name) throws SAXException {
        throw new SAXException("Skipped entity cannot be represented losslessly: " + name);
    }

    private void emitElement(Element element) throws IOException {
        boolean hasChildElements = element.content.stream().anyMatch(Element.class::isInstance);
        boolean hasSignificantText = element.content.stream()
                .filter(Text.class::isInstance)
                .map(Text.class::cast)
                .anyMatch(text -> !isXmlWhitespace(text.value()));

        out.startElement(element.name);
        for (Namespace namespace : element.namespaces) {
            out.namespace(namespace.prefix(), namespace.uri());
        }
        for (Attribute attribute : element.attributes) {
            out.attribute(attribute.name(), attribute.value());
        }
        for (Content content : element.content) {
            if (content instanceof Text text) {
                if (!hasChildElements || hasSignificantText || !isXmlWhitespace(text.value())) {
                    out.text(text.value());
                }
            } else if (content instanceof Element child) {
                emitElement(child);
            } else if (content instanceof Comment comment) {
                out.comment(comment.value());
            } else if (content instanceof ProcessingInstruction instruction) {
                out.processingInstruction(instruction.target(), instruction.data());
            }
        }
        out.endElement();
    }

    private static boolean isXmlWhitespace(String value) {
        return value.chars().allMatch(ch -> ch == ' ' || ch == '\t' || ch == '\r' || ch == '\n');
    }
}
