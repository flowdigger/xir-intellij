package org.flowdigger.xir.intellij;

import org.flowdigger.xir.Xir1Emitter;
import org.flowdigger.xir.Xir1Parser;
import org.flowdigger.xir.XirProfile;
import org.flowdigger.xir.XirSaxEmitter;
import org.flowdigger.xir.XirSaxReceiver;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;
import org.xml.sax.XMLReader;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerConfigurationException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.sax.SAXTransformerFactory;
import javax.xml.transform.sax.TransformerHandler;
import javax.xml.transform.stream.StreamResult;
import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.regex.Pattern;
import org.w3c.dom.Document;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

final class XirConversion {
    private static final Pattern XDM = Pattern.compile(
            "\\A\\s*(?:\\(\\?xir\\s+[^)]*\\)\\s*)?\\(\\?xdm\\s*\\)");

    private XirConversion() { }

    static String format(String input, boolean beautified) throws IOException {
        StringWriter output = new StringWriter();
        XirProfile profile = XDM.matcher(input).find() ? XirProfile.XDM : XirProfile.DOCUMENT;
        new Xir1Parser().parse(new StringReader(input), new Xir1Emitter(output, profile, beautified));
        return output.toString();
    }

    static String xmlToXir(String input) throws IOException, SAXException, ParserConfigurationException {
        StringWriter output = new StringWriter();
        XirSaxEmitter handler = new XirSaxEmitter(new Xir1Emitter(output, XirProfile.DOCUMENT, true));
        XMLReader reader = xmlReader();
        reader.setContentHandler(handler);
        reader.setProperty("http://xml.org/sax/properties/lexical-handler", handler);
        reader.parse(new InputSource(new StringReader(input)));
        return output.toString();
    }

    static String xirToXml(String input) throws IOException, SAXException, ParserConfigurationException,
            TransformerConfigurationException {
        SAXTransformerFactory factory = (SAXTransformerFactory) TransformerFactory.newInstance();
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        TransformerHandler handler = factory.newTransformerHandler();
        handler.getTransformer().setOutputProperty(OutputKeys.INDENT, "no");
        StringWriter output = new StringWriter();
        handler.setResult(new StreamResult(output));
        new Xir1Parser().parse(new StringReader(input), new XirSaxReceiver(handler, handler));
        return indentXml(output.toString());
    }

    private static String indentXml(String xml) throws ParserConfigurationException, SAXException, IOException {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setXIncludeAware(false);
        factory.setExpandEntityReferences(false);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        var builder = factory.newDocumentBuilder();
        builder.setEntityResolver((publicId, systemId) -> {
            throw new SAXException("External entities are not supported");
        });
        Document document = builder.parse(new InputSource(new StringReader(xml)));

        StringBuilder result = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        NodeList children = document.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (child.getNodeType() == Node.ELEMENT_NODE) {
                writeElement(child, result, 0, true);
                result.append('\n');
            } else if (child.getNodeType() == Node.COMMENT_NODE) {
                writeComment(child, result);
                result.append('\n');
            } else if (child.getNodeType() == Node.PROCESSING_INSTRUCTION_NODE) {
                writeProcessingInstruction(child, result);
                result.append('\n');
            }
        }
        return result.toString();
    }

    private static void writeElement(Node element, StringBuilder output, int depth, boolean indented) {
        if (indented) { indent(output, depth); }
        output.append('<').append(element.getNodeName());
        NamedNodeMap attributes = element.getAttributes();
        for (int i = 0; i < attributes.getLength(); i++) {
            Node attribute = attributes.item(i);
            output.append(' ').append(attribute.getNodeName()).append("=\"");
            escapeAttribute(attribute.getNodeValue(), output);
            output.append('"');
        }
        NodeList children = element.getChildNodes();
        if (children.getLength() == 0) {
            output.append("/>");
            return;
        }

        boolean hasElement = false;
        boolean hasText = false;
        for (int i = 0; i < children.getLength(); i++) {
            short type = children.item(i).getNodeType();
            hasElement |= type == Node.ELEMENT_NODE;
            hasText |= type == Node.TEXT_NODE || type == Node.CDATA_SECTION_NODE;
        }
        boolean block = hasElement && !hasText;
        output.append('>');
        if (block) { output.append('\n'); }
        for (int i = 0; i < children.getLength(); i++) {
            Node child = children.item(i);
            if (block) {
                if (child.getNodeType() == Node.ELEMENT_NODE) {
                    writeElement(child, output, depth + 1, true);
                } else if (child.getNodeType() == Node.COMMENT_NODE) {
                    indent(output, depth + 1);
                    writeComment(child, output);
                } else if (child.getNodeType() == Node.PROCESSING_INSTRUCTION_NODE) {
                    indent(output, depth + 1);
                    writeProcessingInstruction(child, output);
                }
                output.append('\n');
            } else {
                writeInline(child, output);
            }
        }
        if (block) { indent(output, depth); }
        output.append("</").append(element.getNodeName()).append('>');
    }

    private static void writeInline(Node node, StringBuilder output) {
        switch (node.getNodeType()) {
            case Node.ELEMENT_NODE -> writeElement(node, output, 0, false);
            case Node.TEXT_NODE, Node.CDATA_SECTION_NODE -> escapeText(node.getNodeValue(), output);
            case Node.COMMENT_NODE -> writeComment(node, output);
            case Node.PROCESSING_INSTRUCTION_NODE -> writeProcessingInstruction(node, output);
            default -> { }
        }
    }

    private static void writeComment(Node comment, StringBuilder output) {
        output.append("<!--").append(comment.getNodeValue()).append("-->");
    }

    private static void writeProcessingInstruction(Node instruction, StringBuilder output) {
        output.append("<?").append(instruction.getNodeName());
        if (!instruction.getNodeValue().isEmpty()) {
            output.append(' ').append(instruction.getNodeValue());
        }
        output.append("?>");
    }

    private static void escapeText(String value, StringBuilder output) {
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '&' -> output.append("&amp;");
                case '<' -> output.append("&lt;");
                case '>' -> output.append("&gt;");
                case '\r' -> output.append("&#13;");
                default -> output.append(ch);
            }
        }
    }

    private static void escapeAttribute(String value, StringBuilder output) {
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '&' -> output.append("&amp;");
                case '<' -> output.append("&lt;");
                case '"' -> output.append("&quot;");
                case '\t' -> output.append("&#9;");
                case '\n' -> output.append("&#10;");
                case '\r' -> output.append("&#13;");
                default -> output.append(ch);
            }
        }
    }

    private static void indent(StringBuilder output, int depth) {
        output.append("    ".repeat(depth));
    }

    private static XMLReader xmlReader() throws ParserConfigurationException, SAXException {
        SAXParserFactory factory = SAXParserFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        XMLReader reader = factory.newSAXParser().getXMLReader();
        reader.setEntityResolver((publicId, systemId) -> {
            throw new SAXException("External entities are not supported");
        });
        return reader;
    }
}
