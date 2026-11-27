package org.flowdigger.xir.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.psi.PsiErrorElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;

import java.util.ArrayList;
import java.util.List;

public class XirPluginTest extends BasePlatformTestCase {
    public void testStarterKitExamples() {
        String[] examples = {
                "(. (customer {id \"123\"} (name \"Jurgen\")))",
                "(. {xmlns \"urn:example\" xmlns:risk \"urn:risk\" xmlns:gov \"urn:governance\"} " +
                        "(risk:Exposure {id \"E1\"} (risk:Outstanding 1000) (gov:Owner \"team-a\")))",
                "(. (entity {id \"E1\"} {status \"active\" score 42}) (map-only {} {name \"value\"}))",
                "(. (roles [\"architect\" \"developer\"]) (matrix [[1 2] [3 4]]))",
                "(. (? xml-stylesheet {href \"style.xsl\" type \"text/xsl\"}) (! \"Example document\") (root))",
                "{[1 2] \"array key\"}",
                "(. {xmlns:app \"urn:application\" xmlns:data \"urn:data\" xmlns:prov \"urn:provenance\"} " +
                        "(app:Component {id \"processor-1\"} (data:Input {ref \"contracts\"}) " +
                        "(data:Output {ref \"exposures\"}) (prov:Source {ref \"repository-1\"})))"
        };
        for (String example : examples) {
            PsiFile file = myFixture.configureByText("example.xir", example);
            assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
        }
    }

    public void testFileTypeAndContextRoles() {
        assertSame(XirFileType.INSTANCE, FileTypeManager.getInstance().getFileTypeByFileName("test.xir"));
        assertSame(XirFileType.INSTANCE, FileTypeManager.getInstance().getFileTypeByFileName("test.xir.txt"));
        assertNotSame(XirFileType.INSTANCE, FileTypeManager.getInstance().getFileTypeByFileName("test.txt"));
        assertNotSame(XirFileType.INSTANCE, FileTypeManager.getInstance().getFileTypeByFileName("test.xir.txt.bak"));
        PsiFile file = myFixture.configureByText("roles.xir",
                "(ns:root {id \"1\"} {name \"value\" nested [1 {x 2}]} (child {attr yes}))");
        assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
        assertEquals(List.of("ns:root", "child"), texts(file, XirTypes.TAG_NAME));
        assertEquals(List.of("id", "attr"), texts(file, XirTypes.ATTRIBUTE_NAME));
        assertEquals(List.of("\"1\"", "yes"), texts(file, XirTypes.ATTRIBUTE_VALUE));
        assertEquals(List.of("name", "nested", "x"), texts(file, XirTypes.MAP_KEY));
    }

    public void testCompoundSuffixHighlightingAndDiagnostics() {
        PsiFile file = myFixture.configureByText("highlight.xir.txt", "(root {id \"1\"} [2)");
        assertSame(XirFileType.INSTANCE, file.getFileType());
        assertTrue(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class).stream()
                .anyMatch(error -> error.getErrorDescription().equals("Expected ']'")));
        List<HighlightInfo> highlights = myFixture.doHighlighting();
        assertTrue(highlights.stream().anyMatch(info -> info.forcedTextAttributesKey == XirSyntaxHighlighter.TAG));
        assertTrue(highlights.stream().anyMatch(info -> info.forcedTextAttributesKey == XirSyntaxHighlighter.ATTRIBUTE));
        assertTrue(highlights.stream().anyMatch(info -> info.forcedTextAttributesKey == XirSyntaxHighlighter.VALUE));
        assertTrue(highlights.stream().anyMatch(info -> info.getSeverity() == HighlightSeverity.ERROR));
    }

    public void testInvalidAndIncompleteForms() {
        assertError("(root {id})", "Expected map value");
        assertError("(root [1 2)", "Expected ']'");
        assertError("( )", "Expected form head");
        assertError("(? {href \"x\"})", "Expected processing instruction target");
        assertError("(root \"unfinished", "Unterminated string");
        assertError("(root", "Expected ')'");
        assertError("]", "Unexpected closing delimiter");
    }

    public void testRecoveryAndIncrementalEdit() {
        PsiFile file = myFixture.configureByText("edit.xir", "(root [1) (next {id \"ok\"})");
        assertFalse(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class).isEmpty());
        assertTrue(texts(file, XirTypes.TAG_NAME).contains("next"));
        int offset = file.getText().indexOf(')');
        WriteCommandAction.runWriteCommandAction(getProject(), () ->
                myFixture.getEditor().getDocument().insertString(offset, "]"));
        myFixture.doHighlighting();
        assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
    }

    public void testHighlighterAndColorSettings() {
        XirSyntaxHighlighter highlighter = new XirSyntaxHighlighter();
        assertEquals(XirSyntaxHighlighter.DELIMITER, highlighter.getTokenHighlights(XirTypes.LPAREN)[0]);
        assertEquals(XirSyntaxHighlighter.STRING, highlighter.getTokenHighlights(XirTypes.STRING)[0]);
        assertEquals("XML_TAG_NAME", XirSyntaxHighlighter.TAG.getFallbackAttributeKey().getExternalName());
        assertEquals("XML_ATTRIBUTE_NAME", XirSyntaxHighlighter.ATTRIBUTE.getFallbackAttributeKey().getExternalName());
        assertTrue(new XirColorSettingsPage().getAttributeDescriptors().length >= 9);
        myFixture.configureByText("highlight.xir",
                "(ns:root {id \"1\"} {name \"value\"} (? target {href \"x\"}) (! \"comment\"))");
        List<HighlightInfo> highlights = myFixture.doHighlighting();
        assertTrue(highlights.stream().noneMatch(info -> info.getSeverity() == HighlightSeverity.ERROR));
        assertTrue(highlights.stream().anyMatch(info -> info.forcedTextAttributesKey == XirSyntaxHighlighter.TAG));
        assertTrue(highlights.stream().anyMatch(info -> info.forcedTextAttributesKey == XirSyntaxHighlighter.NAMESPACE));
        assertTrue(highlights.stream().anyMatch(info -> info.forcedTextAttributesKey == XirSyntaxHighlighter.ATTRIBUTE));
        assertTrue(highlights.stream().anyMatch(info -> info.forcedTextAttributesKey == XirSyntaxHighlighter.VALUE));
        assertTrue(highlights.stream().anyMatch(info -> info.forcedTextAttributesKey == XirSyntaxHighlighter.MAP_KEY));
        assertTrue(highlights.stream().anyMatch(info -> info.forcedTextAttributesKey == XirSyntaxHighlighter.PI));
        assertTrue(highlights.stream().anyMatch(info -> info.forcedTextAttributesKey == XirSyntaxHighlighter.COMMENT));
    }

    public void testLexerCoversInputAndRestartsAtTokenBoundaries() {
        String text = "(root {id \"a\\\"b\"} [x 42] (! \"note\"))";
        XirLexer lexer = new XirLexer();
        lexer.start(text, 0, text.length(), 0);
        int offset = 0;
        while (lexer.getTokenType() != null) {
            assertEquals(offset, lexer.getTokenStart());
            IElementType expected = lexer.getTokenType();
            int end = lexer.getTokenEnd();
            assertTrue(end > offset);
            XirLexer restarted = new XirLexer();
            restarted.start(text, offset, text.length(), 0);
            assertEquals(expected, restarted.getTokenType());
            assertEquals(end, restarted.getTokenEnd());
            offset = end;
            lexer.advance();
        }
        assertEquals(text.length(), offset);
    }

    private void assertError(String text, String expected) {
        PsiFile file = myFixture.configureByText("invalid.xir", text);
        assertTrue(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class).stream()
                .anyMatch(error -> error.getErrorDescription().equals(expected)));
    }

    private static List<String> texts(PsiFile file, IElementType type) {
        List<String> result = new ArrayList<>();
        PsiTreeUtil.processElements(file, element -> {
            if (element.getNode().getElementType() == type) result.add(element.getText());
            return true;
        });
        return result;
    }
}
