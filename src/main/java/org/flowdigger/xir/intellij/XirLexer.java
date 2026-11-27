package org.flowdigger.xir.intellij;

import com.intellij.lexer.LexerBase;
import com.intellij.psi.TokenType;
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
        token = switch (ch) {
            case '(' -> XirTypes.LPAREN;
            case ')' -> XirTypes.RPAREN;
            case '{' -> XirTypes.LBRACE;
            case '}' -> XirTypes.RBRACE;
            case '[' -> XirTypes.LBRACKET;
            case ']' -> XirTypes.RBRACKET;
            case '"' -> readString();
            default -> {
                if (Character.isWhitespace(ch)) {
                    while (end < endOffset && Character.isWhitespace(buffer.charAt(end))) end++;
                    yield TokenType.WHITE_SPACE;
                }
                while (end < endOffset && !isBoundary(buffer.charAt(end))) end++;
                yield XirTypes.ATOM;
            }
        };
    }

    private IElementType readString() {
        while (end < endOffset) {
            char ch = buffer.charAt(end++);
            if (ch == '"') return XirTypes.STRING;
            if (ch == '\\' && end < endOffset) end++;
        }
        return XirTypes.UNTERMINATED_STRING;
    }

    private static boolean isBoundary(char ch) {
        return Character.isWhitespace(ch) || ch == '(' || ch == ')' || ch == '{'
                || ch == '}' || ch == '[' || ch == ']' || ch == '"';
    }
}
