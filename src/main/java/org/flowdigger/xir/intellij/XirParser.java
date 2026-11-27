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
            if (isClosing(builder.getTokenType())) {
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
        if (token == XirTypes.LPAREN) {
            parseForm(b);
        } else if (token == XirTypes.LBRACE) {
            parseMap(b, false);
        } else if (token == XirTypes.LBRACKET) {
            parseArray(b);
        } else if (token == XirTypes.UNTERMINATED_STRING) {
            PsiBuilder.Marker value = attributeValue ? b.mark() : null;
            b.advanceLexer();
            if (value != null) value.done(XirTypes.ATTRIBUTE_VALUE);
            b.error("Unterminated string");
        } else {
            PsiBuilder.Marker value = attributeValue ? b.mark() : null;
            b.advanceLexer();
            if (value != null) value.done(XirTypes.ATTRIBUTE_VALUE);
        }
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
        boolean comment = "!".equals(head);
        boolean pi = head != null && head.startsWith("?");
        PsiBuilder.Marker name = b.mark();
        b.advanceLexer();
        name.done(pi ? XirTypes.PI_TARGET : XirTypes.TAG_NAME);
        if ("?".equals(head)) {
            if (b.getTokenType() == XirTypes.ATOM) {
                PsiBuilder.Marker target = b.mark();
                b.advanceLexer();
                target.done(XirTypes.PI_TARGET);
            } else {
                b.error("Expected processing instruction target");
            }
        }
        boolean first = true;
        while (!b.eof() && !isClosing(b.getTokenType())) {
            if (first && !comment && b.getTokenType() == XirTypes.LBRACE) {
                parseMap(b, true);
            } else {
                parseItem(b, false);
            }
            first = false;
        }
        close(b, XirTypes.RPAREN, "Expected ')'");
        form.done(comment ? XirTypes.COMMENT : pi ? XirTypes.PI : XirTypes.FORM);
    }

    private static void finishForm(PsiBuilder b) {
        while (!b.eof() && !isClosing(b.getTokenType())) parseItem(b, false);
        close(b, XirTypes.RPAREN, "Expected ')'");
    }

    private static void parseMap(PsiBuilder b, boolean attributes) {
        PsiBuilder.Marker map = b.mark();
        b.advanceLexer();
        while (!b.eof() && !isClosing(b.getTokenType())) {
            IElementType type = b.getTokenType();
            if (type != XirTypes.ATOM && type != XirTypes.STRING && type != XirTypes.UNTERMINATED_STRING) {
                parseItem(b, false);
            } else {
                PsiBuilder.Marker key = b.mark();
                b.advanceLexer();
                key.done(attributes ? XirTypes.ATTRIBUTE_NAME : XirTypes.MAP_KEY);
                if (type == XirTypes.UNTERMINATED_STRING) b.error("Unterminated string");
            }
            if (b.eof() || isClosing(b.getTokenType())) {
                b.error("Expected map value");
                break;
            }
            parseItem(b, attributes);
        }
        close(b, XirTypes.RBRACE, "Expected '}'");
        map.done(XirTypes.MAP);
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
