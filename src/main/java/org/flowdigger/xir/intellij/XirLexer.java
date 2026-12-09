package org.flowdigger.xir.intellij;

import com.intellij.lexer.LexerBase;
import com.intellij.psi.tree.IElementType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

final class XirLexer extends LexerBase {
    private CharSequence buffer = "";
    private int endOffset;
    private int start;
    private int end;
    private IElementType token;

    @Override
    public void start(@NotNull CharSequence text, int startOffset, int endOffset, int initialState) {
        buffer = text;
        this.endOffset = endOffset;
        end = startOffset;
        advance();
    }

    @Override public int getState() { return 0; }
    @Override public @Nullable IElementType getTokenType() { return token; }
    @Override public int getTokenStart() { return start; }
    @Override public int getTokenEnd() { return end; }
    @Override public @NotNull CharSequence getBufferSequence() { return buffer; }
    @Override public int getBufferEnd() { return endOffset; }

    @Override
    public void advance() {
        start = end;
        if (start >= endOffset) {
            token = null;
            return;
        }
        char ch = buffer.charAt(end++);
        if (ch == '(' && end < endOffset && buffer.charAt(end) == '!') {
            end++;
            token = readOpaqueBody(false);
            return;
        }
        if (ch == '(' && end < endOffset && buffer.charAt(end) == '?') {
            IElementType pi = readProcessingInstruction();
            if (pi != null) {
                token = pi;
                return;
            }
        }
        token = switch (ch) {
            case '(' -> XirTypes.LPAREN;
            case ')' -> XirTypes.RPAREN;
            case '{' -> XirTypes.LBRACE;
            case '}' -> XirTypes.RBRACE;
            case '[' -> XirTypes.LBRACKET;
            case ']' -> XirTypes.RBRACKET;
            case '=' -> XirTypes.EQUALS;
            case '"' -> readString('"');
            case '\'' -> readString('\'');
            default -> {
                if (Character.isWhitespace(ch)) {
                    while (end < endOffset && Character.isWhitespace(buffer.charAt(end))) end++;
                    yield XirTypes.WHITESPACE;
                }
                yield readAtom(ch);
            }
        };
    }

    private IElementType readProcessingInstruction() {
        int targetStart = end + 1;
        int targetEnd = targetStart;
        while (targetEnd < endOffset && !Character.isWhitespace(buffer.charAt(targetEnd))
                && buffer.charAt(targetEnd) != ')') {
            targetEnd++;
        }
        if (targetEnd == targetStart) {
            token = XirTypes.LPAREN;
            return token;
        }
        String target = buffer.subSequence(targetStart, targetEnd).toString();
        if (target.equals("xir") || target.equals("xdm")) {
            token = XirTypes.LPAREN;
            return token;
        }
        boolean invalidTarget = !isXmlName(target) || target.equalsIgnoreCase("xml");
        end = targetEnd;
        if (targetEnd == endOffset) return XirTypes.UNTERMINATED_PI;
        if (buffer.charAt(end) == ')') {
            end++;
            return invalidTarget ? XirTypes.INVALID_PI_TARGET : XirTypes.PI_TOKEN;
        }
        end++;
        IElementType body = readOpaqueBody(true);
        return invalidTarget && body == XirTypes.PI_TOKEN ? XirTypes.INVALID_PI_TARGET : body;
    }

    private static boolean isXmlName(String name) {
        if (name.isEmpty()) return false;
        int index = 0;
        int ch = name.codePointAt(index);
        if (!isXmlNameStart(ch)) return false;
        index += Character.charCount(ch);
        while (index < name.length()) {
            ch = name.codePointAt(index);
            if (!isXmlNameStart(ch) && !Character.isLetterOrDigit(ch) && ch != '-' && ch != '.'
                    && ch != 0xB7 && ch != 0x203F && ch != 0x2040
                    && !isCombiningMark(ch)) {
                return false;
            }
            index += Character.charCount(ch);
        }
        return true;
    }

    private static boolean isXmlNameStart(int ch) {
        return Character.isLetter(ch) || ch == '_' || ch == ':';
    }

    private static boolean isCombiningMark(int ch) {
        int type = Character.getType(ch);
        return type == Character.NON_SPACING_MARK || type == Character.COMBINING_SPACING_MARK
                || type == Character.ENCLOSING_MARK;
    }

    private IElementType readOpaqueBody(boolean processingInstruction) {
        boolean invalid = false;
        while (end < endOffset) {
            char ch = buffer.charAt(end++);
            if (ch == ')') {
                return invalid
                    ? (processingInstruction ? XirTypes.INVALID_PI : XirTypes.INVALID_COMMENT)
                    : (processingInstruction ? XirTypes.PI_TOKEN : XirTypes.COMMENT_TOKEN);
            }
            if (ch == '\\') {
                if (end == endOffset) {
                    return processingInstruction ? XirTypes.UNTERMINATED_PI : XirTypes.UNTERMINATED_COMMENT;
                }
                end++;
            } else if (ch == '(') {
                invalid = true;
            }
        }
        return processingInstruction ? XirTypes.UNTERMINATED_PI : XirTypes.UNTERMINATED_COMMENT;
    }

    private IElementType readAtom(char first) {
        if (first == '\\') {
            if (end == endOffset) return XirTypes.UNTERMINATED_ESCAPE;
            end++;
        }
        while (end < endOffset && !isBoundary(buffer.charAt(end))) {
            if (buffer.charAt(end++) == '\\') {
                if (end == endOffset) return XirTypes.UNTERMINATED_ESCAPE;
                end++;
            }
        }
        return XirTypes.ATOM;
    }

    private IElementType readString(char quote) {
        while (end < endOffset) {
            char ch = buffer.charAt(end++);
            if (ch == quote) return XirTypes.STRING;
            if (ch == '\\' && end < endOffset) end++;
        }
        return XirTypes.UNTERMINATED_STRING;
    }

    private static boolean isBoundary(char ch) {
        return Character.isWhitespace(ch) || ch == '(' || ch == ')' || ch == '{'
                || ch == '}' || ch == '[' || ch == ']' || ch == '"' || ch == '=';
    }
}
