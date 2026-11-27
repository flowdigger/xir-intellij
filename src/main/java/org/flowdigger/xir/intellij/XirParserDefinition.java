package org.flowdigger.xir.intellij;

import com.intellij.extapi.psi.ASTWrapperPsiElement;
import com.intellij.extapi.psi.PsiFileBase;
import com.intellij.lang.ASTNode;
import com.intellij.lang.ParserDefinition;
import com.intellij.lang.PsiParser;
import com.intellij.lexer.Lexer;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.project.Project;
import com.intellij.psi.FileViewProvider;
import com.intellij.psi.PsiElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.tree.IFileElementType;
import com.intellij.psi.tree.TokenSet;
import org.jetbrains.annotations.NotNull;

public final class XirParserDefinition implements ParserDefinition {
    private static final IFileElementType FILE = new IFileElementType(XirLanguage.INSTANCE);
    private static final TokenSet STRINGS = TokenSet.create(XirTypes.STRING, XirTypes.UNTERMINATED_STRING);

    @Override public @NotNull Lexer createLexer(Project project) { return new XirLexer(); }
    @Override public @NotNull PsiParser createParser(Project project) { return new XirParser(); }
    @Override public @NotNull IFileElementType getFileNodeType() { return FILE; }
    @Override public @NotNull TokenSet getCommentTokens() { return TokenSet.EMPTY; }
    @Override public @NotNull TokenSet getStringLiteralElements() { return STRINGS; }
    @Override public @NotNull PsiElement createElement(ASTNode node) { return new ASTWrapperPsiElement(node); }
    @Override public @NotNull PsiFile createFile(@NotNull FileViewProvider provider) {
        return new PsiFileBase(provider, XirLanguage.INSTANCE) {
            @Override public @NotNull FileType getFileType() { return XirFileType.INSTANCE; }
        };
    }
}
