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
    static final IElementType ATOM = type("ATOM");
    static final IElementType STRING = type("STRING");
    static final IElementType UNTERMINATED_STRING = type("UNTERMINATED_STRING");

    static final IElementType FORM = type("FORM");
    static final IElementType COMMENT = type("COMMENT");
    static final IElementType PI = type("PI");
    static final IElementType MAP = type("MAP");
    static final IElementType ARRAY = type("ARRAY");
    static final IElementType TAG_NAME = type("TAG_NAME");
    static final IElementType PI_TARGET = type("PI_TARGET");
    static final IElementType ATTRIBUTE_NAME = type("ATTRIBUTE_NAME");
    static final IElementType ATTRIBUTE_VALUE = type("ATTRIBUTE_VALUE");
    static final IElementType MAP_KEY = type("MAP_KEY");
}
