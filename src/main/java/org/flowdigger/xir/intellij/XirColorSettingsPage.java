package org.flowdigger.xir.intellij;

import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.fileTypes.SyntaxHighlighter;
import com.intellij.openapi.options.colors.AttributesDescriptor;
import com.intellij.openapi.options.colors.ColorDescriptor;
import com.intellij.openapi.options.colors.ColorSettingsPage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;
import java.util.Map;

public final class XirColorSettingsPage implements ColorSettingsPage {
    private static final AttributesDescriptor[] DESCRIPTORS = {
            new AttributesDescriptor("Element name", XirSyntaxHighlighter.TAG),
            new AttributesDescriptor("Delimiter", XirSyntaxHighlighter.DELIMITER),
            new AttributesDescriptor("Attribute name", XirSyntaxHighlighter.ATTRIBUTE),
            new AttributesDescriptor("Attribute value", XirSyntaxHighlighter.VALUE),
            new AttributesDescriptor("Namespace prefix", XirSyntaxHighlighter.NAMESPACE),
            new AttributesDescriptor("Comment", XirSyntaxHighlighter.COMMENT),
            new AttributesDescriptor("Processing instruction", XirSyntaxHighlighter.PI),
            new AttributesDescriptor("String", XirSyntaxHighlighter.STRING),
            new AttributesDescriptor("Atom", XirSyntaxHighlighter.ATOM),
            new AttributesDescriptor("Map key", XirSyntaxHighlighter.MAP_KEY)
    };

    @Override public @Nullable Icon getIcon() { return null; }
    @Override public @NotNull SyntaxHighlighter getHighlighter() { return new XirSyntaxHighlighter(); }
    @Override public @NotNull String getDisplayName() { return "XIR"; }
    @Override public AttributesDescriptor @NotNull [] getAttributeDescriptors() { return DESCRIPTORS; }
    @Override public ColorDescriptor @NotNull [] getColorDescriptors() { return ColorDescriptor.EMPTY_ARRAY; }
    @Override public @NotNull Map<String, TextAttributesKey> getAdditionalHighlightingTagToDescriptorMap() {
        return Map.of("tag", XirSyntaxHighlighter.TAG, "attr", XirSyntaxHighlighter.ATTRIBUTE,
                "value", XirSyntaxHighlighter.VALUE, "ns", XirSyntaxHighlighter.NAMESPACE,
                "comment", XirSyntaxHighlighter.COMMENT, "pi", XirSyntaxHighlighter.PI,
                "key", XirSyntaxHighlighter.MAP_KEY);
    }
    @Override public @NotNull String getDemoText() {
        return """
                (<tag>.</tag>
                  (<pi>?</pi> <pi>xml-stylesheet</pi> {<attr>href</attr> <value>"style.xsl"</value>})
                  <comment>(! "Example document")</comment>
                  (<ns>book</ns>:<tag>catalog</tag> {<attr>xmlns:book</attr> <value>"urn:books"</value>}
                    (<tag>book</tag> {<attr>id</attr> <value>"b1"</value>} "XML")
                    {<key>name</key> "XIR"}
                    ["one" "two"]))
                """;
    }
}
