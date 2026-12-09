package org.flowdigger.xir.intellij;

import com.intellij.lexer.Lexer;
import com.intellij.openapi.editor.DefaultLanguageHighlighterColors;
import com.intellij.openapi.editor.HighlighterColors;
import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.fileTypes.SyntaxHighlighterBase;
import com.intellij.psi.tree.IElementType;
import org.jetbrains.annotations.NotNull;

import static com.intellij.openapi.editor.colors.TextAttributesKey.createTextAttributesKey;

final class XirSyntaxHighlighter extends SyntaxHighlighterBase {
    private static TextAttributesKey xml(String name, TextAttributesKey fallback) {
        return createTextAttributesKey(name, fallback);
    }

    static final TextAttributesKey TAG = createTextAttributesKey("XIR_TAG_NAME",
            xml("XML_TAG_NAME", DefaultLanguageHighlighterColors.KEYWORD));
    static final TextAttributesKey DELIMITER = createTextAttributesKey("XIR_DELIMITER",
            xml("XML_TAG", DefaultLanguageHighlighterColors.MARKUP_TAG));
    static final TextAttributesKey ATTRIBUTE = createTextAttributesKey("XIR_ATTRIBUTE_NAME",
            xml("XML_ATTRIBUTE_NAME", DefaultLanguageHighlighterColors.MARKUP_ATTRIBUTE));
    static final TextAttributesKey VALUE = createTextAttributesKey("XIR_ATTRIBUTE_VALUE",
            xml("XML_ATTRIBUTE_VALUE", DefaultLanguageHighlighterColors.STRING));
    static final TextAttributesKey NAMESPACE = createTextAttributesKey("XIR_NAMESPACE",
            xml("XML_NS_PREFIX", DefaultLanguageHighlighterColors.INSTANCE_FIELD));
    static final TextAttributesKey COMMENT = createTextAttributesKey("XIR_COMMENT",
            xml("XML_COMMENT", DefaultLanguageHighlighterColors.LINE_COMMENT));
    static final TextAttributesKey PI = createTextAttributesKey("XIR_PI",
            xml("XML_PROLOGUE", HighlighterColors.TEXT));
    static final TextAttributesKey STRING = createTextAttributesKey("XIR_STRING", DefaultLanguageHighlighterColors.STRING);
    static final TextAttributesKey ATOM = createTextAttributesKey("XIR_ATOM", HighlighterColors.TEXT);
    static final TextAttributesKey MAP_KEY = createTextAttributesKey("XIR_MAP_KEY", DefaultLanguageHighlighterColors.IDENTIFIER);

    @Override public @NotNull Lexer getHighlightingLexer() { return new XirLexer(); }

    @Override
    public TextAttributesKey @NotNull [] getTokenHighlights(IElementType type) {
        if (type == XirTypes.LPAREN || type == XirTypes.RPAREN || type == XirTypes.LBRACE
                || type == XirTypes.RBRACE || type == XirTypes.LBRACKET || type == XirTypes.RBRACKET
                || type == XirTypes.EQUALS) {
            return pack(DELIMITER);
        }
        if (type == XirTypes.STRING || type == XirTypes.UNTERMINATED_STRING) return pack(STRING);
        if (type == XirTypes.ATOM || type == XirTypes.UNTERMINATED_ESCAPE) return pack(ATOM);
        return TextAttributesKey.EMPTY_ARRAY;
    }
}
