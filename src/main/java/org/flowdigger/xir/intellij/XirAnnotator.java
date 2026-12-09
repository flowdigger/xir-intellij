package org.flowdigger.xir.intellij;

import com.intellij.lang.annotation.AnnotationHolder;
import com.intellij.lang.annotation.Annotator;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.lang.ASTNode;
import com.intellij.openapi.editor.colors.TextAttributesKey;
import com.intellij.openapi.util.TextRange;
import com.intellij.psi.PsiElement;
import com.intellij.psi.tree.IElementType;
import org.jetbrains.annotations.NotNull;

public final class XirAnnotator implements Annotator {
    @Override
    public void annotate(@NotNull PsiElement element, @NotNull AnnotationHolder holder) {
        ASTNode node = element.getNode();
        if (node == null) return;
        IElementType type = node.getElementType();
        if (type == XirTypes.COMMENT_TOKEN || type == XirTypes.INVALID_COMMENT
                || type == XirTypes.UNTERMINATED_COMMENT) {
            color(holder, element.getTextRange(), XirSyntaxHighlighter.COMMENT);
            return;
        }
        TextAttributesKey key = null;
        if (type == XirTypes.TAG_NAME) key = XirSyntaxHighlighter.TAG;
        else if (type == XirTypes.ATTRIBUTE_NAME) key = XirSyntaxHighlighter.ATTRIBUTE;
        else if (type == XirTypes.ATTRIBUTE_VALUE) key = XirSyntaxHighlighter.VALUE;
        else if (type == XirTypes.BARE_VALUE) key = XirSyntaxHighlighter.ATOM;
        else if (type == XirTypes.MAP_KEY) key = XirSyntaxHighlighter.MAP_KEY;
        else if (type == XirTypes.PI_TARGET || type == XirTypes.PI_TOKEN || type == XirTypes.INVALID_PI
                || type == XirTypes.INVALID_PI_TARGET
                || type == XirTypes.UNTERMINATED_PI) key = XirSyntaxHighlighter.PI;
        if (key == null) return;
        if (insideComment(node)) return;
        TextRange range = element.getTextRange();
        String text = element.getText();
        int colon = text.indexOf(':');
        if ((type == XirTypes.TAG_NAME || type == XirTypes.ATTRIBUTE_NAME) && colon > 0) {
            color(holder, new TextRange(range.getStartOffset(), range.getStartOffset() + colon), XirSyntaxHighlighter.NAMESPACE);
            color(holder, new TextRange(range.getStartOffset() + colon, range.getEndOffset()), key);
        } else {
            color(holder, range, key);
        }
    }

    private static boolean insideComment(ASTNode node) {
        for (ASTNode parent = node.getTreeParent(); parent != null; parent = parent.getTreeParent()) {
            if (parent.getElementType() == XirTypes.COMMENT) return true;
        }
        return false;
    }

    private static void color(AnnotationHolder holder, TextRange range, TextAttributesKey key) {
        holder.newSilentAnnotation(HighlightSeverity.INFORMATION).range(range).textAttributes(key).create();
    }
}
