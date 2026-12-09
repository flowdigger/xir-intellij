package org.flowdigger.xir.intellij;

import com.intellij.psi.tree.IElementType;

final class XirTypes {
    private XirTypes() {}

    private static IElementType type(String name) { return new IElementType(name, XirLanguage.INSTANCE); }

    static final IElementType LPAREN = type("LPAREN");
    static final IElementType RPAREN = type("RPAREN");
    static final IElementType LBRACE = type("LBRACE");
    static final IElementType RBRACE = type("RBRACE");
    static final IElementType LBRACKET = type("LBRACKET");
    static final IElementType RBRACKET = type("RBRACKET");
    static final IElementType EQUALS = type("EQUALS");
    static final IElementType WHITESPACE = type("WHITESPACE");
    static final IElementType ATOM = type("ATOM");
    static final IElementType STRING = type("STRING");
    static final IElementType UNTERMINATED_STRING = type("UNTERMINATED_STRING");
    static final IElementType UNTERMINATED_ESCAPE = type("UNTERMINATED_ESCAPE");
    static final IElementType UNTERMINATED_COMMENT = type("UNTERMINATED_COMMENT");
    static final IElementType INVALID_COMMENT = type("INVALID_COMMENT");
    static final IElementType COMMENT_TOKEN = type("COMMENT_TOKEN");
    static final IElementType UNTERMINATED_PI = type("UNTERMINATED_PI");
    static final IElementType INVALID_PI = type("INVALID_PI");
    static final IElementType INVALID_PI_TARGET = type("INVALID_PI_TARGET");
    static final IElementType PI_TOKEN = type("PI_TOKEN");

    static final IElementType FORM = type("FORM");
    static final IElementType COMMENT = type("COMMENT");
    static final IElementType PI = type("PI");
    static final IElementType MAP = type("MAP");
    static final IElementType ARRAY = type("ARRAY");
    static final IElementType TAG_NAME = type("TAG_NAME");
    static final IElementType PI_TARGET = type("PI_TARGET");
    static final IElementType ATTRIBUTE_NAME = type("ATTRIBUTE_NAME");
    static final IElementType ATTRIBUTE_VALUE = type("ATTRIBUTE_VALUE");
    static final IElementType BARE_VALUE = type("BARE_VALUE");
    static final IElementType MAP_KEY = type("MAP_KEY");
}
