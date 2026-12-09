package org.flowdigger.xir.intellij;

import com.intellij.lang.ASTNode;
import com.intellij.lang.PsiBuilder;
import com.intellij.lang.PsiParser;
import com.intellij.psi.tree.IElementType;
import org.jetbrains.annotations.NotNull;

final class XirParser implements PsiParser {
    @Override
    public @NotNull ASTNode parse(@NotNull IElementType root, @NotNull PsiBuilder builder) {
        PsiBuilder.Marker file = builder.mark();
        while (!builder.eof()) {
            if (builder.getTokenType() == XirTypes.WHITESPACE) {
                builder.advanceLexer();
            } else if (isClosing(builder.getTokenType())) {
                builder.error("Unexpected closing delimiter");
                builder.advanceLexer();
            } else {
                parseItem(builder, false);
            }
        }
        file.done(root);
        return builder.getTreeBuilt();
    }

    private static void parseItem(PsiBuilder b, boolean attributeValue) {
        IElementType token = b.getTokenType();
        if (token == XirTypes.WHITESPACE) {
            b.advanceLexer();
        } else if (token == XirTypes.COMMENT_TOKEN || token == XirTypes.PI_TOKEN
                || token == XirTypes.UNTERMINATED_COMMENT || token == XirTypes.INVALID_COMMENT
                || token == XirTypes.UNTERMINATED_PI || token == XirTypes.INVALID_PI
                || token == XirTypes.INVALID_PI_TARGET) {
            b.advanceLexer();
            if (token == XirTypes.INVALID_COMMENT) b.error("Unescaped '(' in comment data");
            else if (token == XirTypes.INVALID_PI) b.error("Unescaped '(' in processing instruction data");
            else if (token == XirTypes.INVALID_PI_TARGET) b.error("Invalid processing-instruction target");
            else if (token == XirTypes.UNTERMINATED_COMMENT) b.error("Unclosed comment");
            else if (token == XirTypes.UNTERMINATED_PI) b.error("Unclosed processing instruction");
        } else if (token == XirTypes.LPAREN) {
            parseForm(b);
        } else if (token == XirTypes.LBRACE) {
            parseMap(b);
        } else if (token == XirTypes.LBRACKET) {
            parseArray(b);
        } else {
            parseScalar(b, attributeValue);
        }
    }

    private static void parseScalar(PsiBuilder b, boolean attributeValue) {
        PsiBuilder.Marker value = b.mark();
        IElementType type = b.getTokenType();
        boolean quoted = type == XirTypes.STRING || type == XirTypes.UNTERMINATED_STRING;
        boolean containsEquals = false;
        do {
            type = b.getTokenType();
            containsEquals |= type == XirTypes.EQUALS;
            String text = b.getTokenText();
            int end = b.getCurrentOffset() + (text == null ? 0 : text.length());
            b.advanceLexer();
            if (type == XirTypes.UNTERMINATED_STRING) b.error("Unterminated string");
            if (type == XirTypes.UNTERMINATED_ESCAPE) b.error("Unterminated escape");
            if (quoted || b.eof() || b.getCurrentOffset() != end) break;
        } while (b.getTokenType() == XirTypes.ATOM || b.getTokenType() == XirTypes.EQUALS
                || b.getTokenType() == XirTypes.UNTERMINATED_ESCAPE);
        if (attributeValue) value.done(XirTypes.ATTRIBUTE_VALUE);
        else if (!quoted && containsEquals) value.done(XirTypes.BARE_VALUE);
        else value.drop();
    }

    private static void parseForm(PsiBuilder b) {
        PsiBuilder.Marker form = b.mark();
        b.advanceLexer();
        if (b.getTokenType() != XirTypes.ATOM) {
            b.error("Expected form head");
            finishForm(b);
            form.done(XirTypes.FORM);
            return;
        }
        String head = b.getTokenText();
        boolean comment = head != null && head.startsWith("!");
        boolean pi = head != null && head.startsWith("?");
        PsiBuilder.Marker name = b.mark();
        b.advanceLexer();
        name.done(pi ? XirTypes.PI_TARGET : XirTypes.TAG_NAME);
        if ("?".equals(head)) b.error("Expected processing instruction target");

        boolean startRegion = !comment && (!pi || "?xir".equals(head));
        boolean hadWhitespace = false;
        while (!b.eof() && !isClosing(b.getTokenType())) {
            if (b.getTokenType() == XirTypes.WHITESPACE) {
                b.advanceLexer();
                hadWhitespace = true;
                continue;
            }
            if (comment || (pi && !"?xir".equals(head))) {
                String kind = comment ? "comment" : "processing instruction";
                if ("?xdm".equals(head)) {
                    b.error("XDM declaration does not accept data");
                } else if (pi && b.rawLookup(-1) != XirTypes.WHITESPACE) {
                    b.error("Expected whitespace before " + kind + " data");
                }
                parseOpaqueBody(b, kind);
                break;
            } else {
                if (startRegion && !hadWhitespace) {
                    b.error("Expected whitespace between form parts");
                }
                if (startRegion && isAssociation(b)) {
                    parseAssociation(b, true);
                } else {
                    startRegion = false;
                    parseItem(b, false);
                }
                hadWhitespace = false;
            }
        }
        close(b, XirTypes.RPAREN, "Expected ')'");
        form.done(comment ? XirTypes.COMMENT : pi ? XirTypes.PI : XirTypes.FORM);
    }

    private static void parseOpaqueBody(PsiBuilder b, String kind) {
        while (!b.eof() && b.getTokenType() != XirTypes.RPAREN) {
            IElementType type = b.getTokenType();
            if (type == XirTypes.LPAREN) {
                b.error("Unescaped '(' in " + kind + " data");
            } else if ((type == XirTypes.STRING || type == XirTypes.UNTERMINATED_STRING)
                    && containsUnescapedParenthesis(b.getTokenText())) {
                b.error("Unescaped parenthesis in " + kind + " data");
            }
            b.advanceLexer();
        }
    }

    private static boolean containsUnescapedParenthesis(String token) {
        boolean escaped = false;
        for (int i = 1; i < token.length(); i++) {
            char ch = token.charAt(i);
            if (escaped) {
                escaped = false;
            } else if (ch == '\\') {
                escaped = true;
            } else if (ch == '(' || ch == ')') {
                return true;
            }
        }
        return false;
    }

    private static void finishForm(PsiBuilder b) {
        while (!b.eof() && !isClosing(b.getTokenType())) parseItem(b, false);
        close(b, XirTypes.RPAREN, "Expected ')'");
    }

    private static void parseMap(PsiBuilder b) {
        PsiBuilder.Marker map = b.mark();
        b.advanceLexer();
        while (!b.eof() && !isClosing(b.getTokenType())) {
            if (b.getTokenType() == XirTypes.WHITESPACE) {
                b.advanceLexer();
            } else if (isAssociation(b)) {
                parseAssociation(b, false);
            } else if (b.getTokenType() == XirTypes.ATOM && isName(b.getTokenText())) {
                PsiBuilder.Marker key = b.mark();
                b.advanceLexer();
                key.done(XirTypes.MAP_KEY);
                b.error("Expected '=' after map key");
            } else {
                b.error("Expected map key");
                parseItem(b, false);
            }
        }
        close(b, XirTypes.RBRACE, "Expected '}'");
        map.done(XirTypes.MAP);
    }

    private static void parseAssociation(PsiBuilder b, boolean attribute) {
        PsiBuilder.Marker name = b.mark();
        b.advanceLexer();
        name.done(attribute ? XirTypes.ATTRIBUTE_NAME : XirTypes.MAP_KEY);
        int valueOffset = b.getCurrentOffset() + 1;
        b.advanceLexer();
        if (b.eof() || isClosing(b.getTokenType())) {
            b.error(attribute ? "Expected attribute value" : "Expected map value");
            return;
        }
        if (b.getCurrentOffset() != valueOffset || b.getTokenType() == XirTypes.WHITESPACE) {
            b.error("Expected value immediately after '='");
        }
        if (attribute && !isScalar(b.getTokenType())) {
            b.error("Expected scalar attribute value");
            parseItem(b, false);
        } else {
            parseItem(b, attribute);
        }
    }

    private static boolean isAssociation(PsiBuilder b) {
        return b.getTokenType() == XirTypes.ATOM && isName(b.getTokenText())
                && b.rawLookup(1) == XirTypes.EQUALS;
    }

    private static boolean isName(String name) {
        if (name == null || name.isEmpty()) return false;
        boolean start = true;
        boolean colon = false;
        for (int i = 0; i < name.length();) {
            int ch = name.codePointAt(i);
            i += Character.charCount(ch);
            if (ch == ':') {
                if (start || colon) return false;
                colon = true;
                start = true;
            } else if (start) {
                if (!Character.isLetter(ch) && ch != '_') return false;
                start = false;
            } else {
                int type = Character.getType(ch);
                if (!Character.isLetterOrDigit(ch) && ch != '_' && ch != '-' && ch != '.'
                        && ch != 0xB7 && ch != 0x203F && ch != 0x2040 && type != Character.NON_SPACING_MARK
                        && type != Character.COMBINING_SPACING_MARK && type != Character.ENCLOSING_MARK) {
                    return false;
                }
            }
        }
        return !start;
    }

    private static boolean isScalar(IElementType type) {
        return type == XirTypes.ATOM || type == XirTypes.EQUALS || type == XirTypes.STRING
                || type == XirTypes.UNTERMINATED_STRING || type == XirTypes.UNTERMINATED_ESCAPE;
    }

    private static void parseArray(PsiBuilder b) {
        PsiBuilder.Marker array = b.mark();
        b.advanceLexer();
        while (!b.eof() && !isClosing(b.getTokenType())) parseItem(b, false);
        close(b, XirTypes.RBRACKET, "Expected ']'");
        array.done(XirTypes.ARRAY);
    }

    private static void close(PsiBuilder b, IElementType expected, String message) {
        if (b.getTokenType() == expected) b.advanceLexer();
        else b.error(message);
    }

    private static boolean isClosing(IElementType type) {
        return type == XirTypes.RPAREN || type == XirTypes.RBRACE || type == XirTypes.RBRACKET;
    }
}
