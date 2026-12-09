package org.flowdigger.xir.intellij;

import com.intellij.codeInsight.daemon.impl.HighlightInfo;
import com.intellij.openapi.actionSystem.ActionManager;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.actionSystem.IdeActions;
import com.intellij.openapi.actionSystem.impl.SimpleDataContext;
import com.intellij.lang.annotation.HighlightSeverity;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.psi.PsiErrorElement;
import com.intellij.psi.PsiFile;
import com.intellij.psi.tree.IElementType;
import com.intellij.psi.util.PsiTreeUtil;
import com.intellij.testFramework.fixtures.BasePlatformTestCase;
import com.intellij.testFramework.PlatformTestUtil;

import java.util.ArrayList;
import java.util.List;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.FileAlreadyExistsException;

public class XirPluginTest extends BasePlatformTestCase {
    public void testMenuActionsEnabledForMatchingEditor() {
        PsiFile xir = myFixture.configureByText("action.xir", "(root)");
        assertEnabled("org.flowdigger.xir.Beautify", xir, true);
        assertEnabled("org.flowdigger.xir.Compact", xir, true);
        assertEnabled("org.flowdigger.xir.XirToXml", xir, true);
        assertEnabled("org.flowdigger.xir.XmlToXir", xir, false);
        PsiFile xml = myFixture.configureByText("action.xml", "<root/>");
        assertEnabled("org.flowdigger.xir.XmlToXir", xml, true);
        assertEnabled("org.flowdigger.xir.Beautify", xml, false);
        assertEnabled("org.flowdigger.xir.XirToXml", xml, false);
    }

    public void testFormatActionAndUndo() {
        String original = "(root (one) (two))";
        PsiFile file = myFixture.configureByText("action.xir", original);
        invokeAction("org.flowdigger.xir.Beautify", file);
        waitForResult(() -> !myFixture.getEditor().getDocument().getText().equals(original));
        assertTrue(myFixture.getEditor().getDocument().getText().contains("\n  (one)"));
        myFixture.performEditorAction(IdeActions.ACTION_UNDO);
        assertEquals(original, myFixture.getEditor().getDocument().getText());
    }

    public void testCompactActionAndUndo() {
        String original = "(?xdm)\n{a=[1 2]}\n(root)";
        PsiFile file = myFixture.configureByText("action.xir", original);
        invokeAction("org.flowdigger.xir.Compact", file);
        waitForResult(() -> !myFixture.getEditor().getDocument().getText().equals(original));
        assertFalse(myFixture.getEditor().getDocument().getText().contains("\n"));
        myFixture.performEditorAction(IdeActions.ACTION_UNDO);
        assertEquals(original, myFixture.getEditor().getDocument().getText());
    }

    public void testConversionOpensNewTabWithoutChangingSource() {
        PsiFile file = myFixture.configureByText("source.xml", "<root/>");
        var source = myFixture.getEditor().getDocument();
        WriteCommandAction.runWriteCommandAction(getProject(), () -> source.setText("<root><child/></root>"));
        invokeAction("org.flowdigger.xir.XmlToXir", file);
        FileEditorManager manager = FileEditorManager.getInstance(getProject());
        waitForResult(() -> manager.getSelectedFiles().length > 0
                && manager.getSelectedFiles()[0].getName().equals("source.xir"));
        assertEquals("<root><child/></root>", source.getText());
        assertSame(XirFileType.INSTANCE, manager.getSelectedFiles()[0].getFileType());
        assertTrue(manager.getSelectedTextEditor().getDocument().getText().contains("(child)"));
        AnAction save = ActionManager.getInstance().getAction("org.flowdigger.xir.SaveOutput");
        var context = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .add(CommonDataKeys.EDITOR, manager.getSelectedTextEditor())
                .add(CommonDataKeys.VIRTUAL_FILE, manager.getSelectedFiles()[0])
                .build();
        AnActionEvent event = AnActionEvent.createFromAnAction(save, null, "ToolsMenu", context);
        save.update(event);
        assertTrue(event.getPresentation().isEnabled());
    }

    public void testSaveOutputRequiresExplicitOverwrite() throws Exception {
        Path directory = Files.createTempDirectory("xir-save-test");
        Path path = directory.resolve("saved.xir");
        try {
            XirActions.saveOutput(path, "(root \"é\")");
            assertEquals("(root \"é\")", Files.readString(path));
            try {
                XirActions.saveOutput(path, "(changed)");
                fail("Existing output was replaced");
            } catch (FileAlreadyExistsException expected) {
                assertEquals("(root \"é\")", Files.readString(path));
            }
        } finally {
            Files.deleteIfExists(path);
            Files.delete(directory);
        }
    }

    public void testOutputPathMapping() {
        assertEquals(Path.of("/project/xir/a/file.xir"),
                XirActions.outputPath(Path.of("/project/xml/a/file.xml"), true));
        assertEquals(Path.of("/project/xml/a/file.xml"),
                XirActions.outputPath(Path.of("/project/xir/a/file.xir"), false));
        assertEquals(Path.of("/project/a/file.xir"),
                XirActions.outputPath(Path.of("/project/a/file.xml"), true));
        assertEquals(Path.of("/project/xml/a/file.xml"),
                XirActions.outputPath(Path.of("/project/xir/a/file.xir.txt"), false));
    }

    public void testConversionWritesToMappedDirectory() throws Exception {
        Path projectDirectory = Path.of(getProject().getBasePath());
        Files.createDirectories(projectDirectory);
        Path directory = Files.createTempDirectory(projectDirectory, "xir-conversion-test");
        Path xmlDirectory = Files.createDirectory(directory.resolve("xml"));
        Path sourcePath = xmlDirectory.resolve("source.xml");
        Path outputPath = directory.resolve("xir/source.xir");
        Files.writeString(sourcePath, "<root><child/></root>");
        try {
            VirtualFile source = LocalFileSystem.getInstance().refreshAndFindFileByNioFile(sourcePath);
            assertNotNull(source);
            myFixture.configureByText("source.xml", "<root><child/></root>");
            AnAction action = ActionManager.getInstance().getAction("org.flowdigger.xir.XmlToXir");
            var context = SimpleDataContext.builder()
                    .add(CommonDataKeys.PROJECT, getProject())
                    .add(CommonDataKeys.EDITOR, myFixture.getEditor())
                    .add(CommonDataKeys.VIRTUAL_FILE, source)
                    .build();
            action.actionPerformed(AnActionEvent.createFromAnAction(action, null, "ToolsMenu", context));
            FileEditorManager manager = FileEditorManager.getInstance(getProject());
            waitForResult(() -> Files.exists(outputPath) && manager.getSelectedFiles().length > 0
                    && manager.getSelectedFiles()[0].getPath().equals(outputPath.toString()));
            assertTrue(Files.readString(outputPath).contains("(child)"));
            assertEquals("<root><child/></root>", myFixture.getEditor().getDocument().getText());
        } finally {
            Files.deleteIfExists(outputPath);
            Files.deleteIfExists(outputPath.getParent());
            Files.deleteIfExists(sourcePath);
            Files.deleteIfExists(xmlDirectory);
            Files.deleteIfExists(directory);
        }
    }

    public void testXirToXmlOpensXmlTab() {
        PsiFile file = myFixture.configureByText("source.xir.txt", "(root (child))");
        var source = myFixture.getEditor().getDocument();
        invokeAction("org.flowdigger.xir.XirToXml", file);
        FileEditorManager manager = FileEditorManager.getInstance(getProject());
        waitForResult(() -> manager.getSelectedFiles().length > 0
                && manager.getSelectedFiles()[0].getName().equals("source.xml"));
        assertEquals("(root (child))", source.getText());
        assertEquals("XML", manager.getSelectedFiles()[0].getFileType().getName());
        assertTrue(manager.getSelectedTextEditor().getDocument().getText().contains("<child"));
    }

    private void invokeAction(String id, PsiFile file) {
        AnAction action = ActionManager.getInstance().getAction(id);
        assertNotNull(id, action);
        var context = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .add(CommonDataKeys.EDITOR, myFixture.getEditor())
                .add(CommonDataKeys.VIRTUAL_FILE, file.getVirtualFile())
                .build();
        action.actionPerformed(AnActionEvent.createFromAnAction(action, null, "ToolsMenu", context));
    }

    private void waitForResult(java.util.function.BooleanSupplier ready) {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(10);
        while (!ready.getAsBoolean() && System.nanoTime() < deadline) {
            PlatformTestUtil.dispatchAllEventsInIdeEventQueue();
            try {
                Thread.sleep(10);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new AssertionError(exception);
            }
        }
        assertTrue("Background action did not finish", ready.getAsBoolean());
    }

    private void assertEnabled(String id, PsiFile file, boolean enabled) {
        AnAction action = ActionManager.getInstance().getAction(id);
        assertNotNull(id, action);
        var context = SimpleDataContext.builder()
                .add(CommonDataKeys.PROJECT, getProject())
                .add(CommonDataKeys.EDITOR, myFixture.getEditor())
                .add(CommonDataKeys.VIRTUAL_FILE, file.getVirtualFile())
                .build();
        AnActionEvent event = AnActionEvent.createFromAnAction(action, null, "ToolsMenu", context);
        action.update(event);
        assertEquals(id, enabled, event.getPresentation().isEnabled());
    }

    public void testXirOneExamples() {
        String[] examples = {
                "(?xir version=1)\n(customer id=123 (name Jurgen))",
                "(risk:Exposure xmlns=urn:example xmlns:risk=urn:risk xmlns:gov=urn:governance " +
                        "id=E1 (risk:Outstanding 1000) (gov:Owner team-a))",
                "(entity id=E1 {status=active score=42} (map-only {} {name=value}))",
                "(roles [architect developer] (matrix [[1 2] [3 4]]))",
                "(?xml-stylesheet \"href='style.xsl' type='text/xsl'\") (! \"Example document\") (root)",
                "(!this is a \\(comment\\)) (?process a=b) (?process \\(ab\\)) (root)",
                "(?xdm)\n{nested=[1 {name=value}]} {a={}b=[]c=(item)d=\"\"} [one (item)] (.)",
                "(app:Component xmlns:app=urn:application xmlns:data=urn:data xmlns:prov=urn:provenance " +
                        "id=processor-1 (data:Input ref=contracts) (data:Output ref=exposures) " +
                        "(prov:Source ref=repository-1))",
                "(root path=one\\ two\\) url=https://example.org/a?x=1&y=2 \\{text\\} x\\=y)"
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
                "(ns:root xmlns:ns=urn:example id=\"1\" url=https://example.org/?x=1&y=2 " +
                        "{name=value nested=[1 {x=2}]} (child attr=yes))");
        assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
        assertEquals(List.of("ns:root", "child"), texts(file, XirTypes.TAG_NAME));
        assertEquals(List.of("xmlns:ns", "id", "url", "attr"), texts(file, XirTypes.ATTRIBUTE_NAME));
        assertEquals(List.of("urn:example", "\"1\"", "https://example.org/?x=1&y=2", "yes"),
                texts(file, XirTypes.ATTRIBUTE_VALUE));
        assertEquals(List.of("name", "nested", "x"), texts(file, XirTypes.MAP_KEY));
    }

    public void testDeclarationsAndOpaqueProcessingInstructionData() {
        PsiFile file = myFixture.configureByText("pi.xir",
                "(?xir version=1) (?xml-stylesheet \"href=x type=text/xsl\") (?ns:pi href=x) " +
                        "(?xdm) (root id=1) (other)");
        assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
        assertEquals(List.of("?xir", "?xdm"), texts(file, XirTypes.PI_TARGET));
        assertEquals(List.of("(?xir version=1)", "(?xdm)"), texts(file, XirTypes.PI));
        assertEquals(List.of("(?xml-stylesheet \"href=x type=text/xsl\")", "(?ns:pi href=x)"),
                texts(file, XirTypes.PI_TOKEN));
        assertEquals(List.of("version", "id"), texts(file, XirTypes.ATTRIBUTE_NAME));
    }

    public void testContentMapAndEscapedValues() {
        PsiFile file = myFixture.configureByText("escaped.xir",
                "(root path=one\\ two\\) equals=a\\=b {key=one\\ two uri=https://x/?a=b} " +
                        "(child) later=value)");
        assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
        assertEquals(List.of("path", "equals"), texts(file, XirTypes.ATTRIBUTE_NAME));
        assertEquals(List.of("one\\ two\\)", "a\\=b"), texts(file, XirTypes.ATTRIBUTE_VALUE));
        assertEquals(List.of("key", "uri"), texts(file, XirTypes.MAP_KEY));
    }

    public void testSingleQuotedScalarsAndOpaqueBodies() {
        PsiFile file = myFixture.configureByText("quotes.xir",
                "(root bare=c double=\"c\" single='c' apostrophe=don't text\\ content " +
                        "(!this is a \"quoted\" \\(comment\\)) (?process a=b with spaces))");
        assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
        assertError("(!this is a (comment))", "Unescaped '(' in comment data");
        assertError("(?process (raw))", "Unescaped '(' in processing instruction data");
    }

    public void testOpaqueBodiesIgnoreQuotesWhenFindingClosingDelimiter() {
        PsiFile file = myFixture.configureByText("opaque.xir",
                "(! \"quoted ) (root) (?process \"quoted ) (next)");
        assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
        assertEquals(List.of("root", "next"), texts(file, XirTypes.TAG_NAME));
    }

    public void testWhitespacePreservingElementTextSyntax() {
        String[] examples = {
                "(el two  spaces)",
                "(el end spaces  )",
                "(el  start space)",
                "(el one\ntwo\nthree)",
                "      (el one\n      two\n      three)",
                "(el one (bold two) three)",
                "(el one\\(two\\)three)",
                "(el \"one \" (bold \"two\") \" three\")",
                "(el \"one \"(bold \"two\")\" three\")"
        };
        for (String example : examples) {
            PsiFile file = myFixture.configureByText("whitespace.xir", example);
            assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
        }
    }

    public void testUnicodeAssociationNames() {
        PsiFile file = myFixture.configureByText("unicode.xir",
                "(root na\u0301me=1 \uD801\uDC00=2 {a\u203fb=3})");
        assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
        assertEquals(List.of("na\u0301me", "\uD801\uDC00"), texts(file, XirTypes.ATTRIBUTE_NAME));
        assertEquals(List.of("a\u203fb"), texts(file, XirTypes.MAP_KEY));
    }

    public void testEqualsInsideBareValuesRemainAtomColored() {
        String source = "(root {url=https://x/?a=b} first name=value (?pi href=x))";
        PsiFile file = myFixture.configureByText("equals.xir", source);
        assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
        assertEquals(List.of("https://x/?a=b", "name=value"), texts(file, XirTypes.BARE_VALUE));
        List<HighlightInfo> highlights = myFixture.doHighlighting();
        for (String value : List.of("https://x/?a=b", "name=value")) {
            assertTrue(highlights.stream().anyMatch(info -> info.forcedTextAttributesKey == XirSyntaxHighlighter.ATOM
                    && source.substring(info.getStartOffset(), info.getEndOffset()).equals(value)));
        }
    }

    public void testCompoundSuffixHighlightingAndDiagnostics() {
        PsiFile file = myFixture.configureByText("highlight.xir.txt", "(root id=\"1\" [2)");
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
        assertError("(root {id})", "Expected '=' after map key");
        assertError("(root {id=})", "Expected map value");
        assertError("(root id=)", "Expected attribute value");
        assertError("(root id= value)", "Expected value immediately after '='");
        assertError("(root id=[1])", "Expected scalar attribute value");
        assertError("(root id=\"1\"next=2)", "Expected whitespace between form parts");
        assertError("(root(child))", "Expected whitespace between form parts");
        assertError("(?pi\"data\")", "Invalid processing-instruction target");
        assertError("(?pi (child))", "Unescaped '(' in processing instruction data");
        assertError("(! this is (unescaped))", "Unescaped '(' in comment data");
        assertError("(?xdm data)", "XDM declaration does not accept data");
        assertError("(root [1 2)", "Expected ']'");
        assertError("( )", "Expected form head");
        assertError("(? target data)", "Expected processing instruction target");
        assertError("(root \"unfinished", "Unterminated string");
        assertError("(root dangling\\", "Unterminated escape");
        assertError("(root", "Expected ')'");
        assertError("]", "Unexpected closing delimiter");
    }

    public void testRecoveryAndIncrementalEdit() {
        PsiFile file = myFixture.configureByText("edit.xir", "(root [1) (next id=\"ok\")");
        assertFalse(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class).isEmpty());
        assertTrue(texts(file, XirTypes.TAG_NAME).contains("next"));
        int offset = file.getText().indexOf(')');
        WriteCommandAction.runWriteCommandAction(getProject(), () ->
                myFixture.getEditor().getDocument().insertString(offset, "]"));
        myFixture.doHighlighting();
        assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
    }

    public void testIncrementalAssociationEdit() {
        PsiFile file = myFixture.configureByText("edit-association.xir", "(root id=)");
        assertFalse(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class).isEmpty());
        int offset = file.getText().indexOf(')');
        WriteCommandAction.runWriteCommandAction(getProject(), () ->
                myFixture.getEditor().getDocument().insertString(offset, "value"));
        myFixture.doHighlighting();
        assertEmpty(PsiTreeUtil.findChildrenOfType(file, PsiErrorElement.class));
        assertEquals(List.of("id"), texts(file, XirTypes.ATTRIBUTE_NAME));
        assertEquals(List.of("value"), texts(file, XirTypes.ATTRIBUTE_VALUE));
    }

    public void testHighlighterAndColorSettings() {
        XirSyntaxHighlighter highlighter = new XirSyntaxHighlighter();
        assertEquals(XirSyntaxHighlighter.DELIMITER, highlighter.getTokenHighlights(XirTypes.LPAREN)[0]);
        assertEquals(XirSyntaxHighlighter.DELIMITER, highlighter.getTokenHighlights(XirTypes.EQUALS)[0]);
        assertEquals(XirSyntaxHighlighter.STRING, highlighter.getTokenHighlights(XirTypes.STRING)[0]);
        assertEquals("XML_TAG_NAME", XirSyntaxHighlighter.TAG.getFallbackAttributeKey().getExternalName());
        assertEquals("XML_ATTRIBUTE_NAME", XirSyntaxHighlighter.ATTRIBUTE.getFallbackAttributeKey().getExternalName());
        assertTrue(new XirColorSettingsPage().getAttributeDescriptors().length >= 9);
        myFixture.configureByText("highlight.xir",
                "(ns:root xmlns:ns=urn:ns id=\"1\" {name=value} (?target \"href=x\") (! \"comment\"))");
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
        String text = "(root id=\"a\\\"b\" {url=https://x/?a=b} [x\\ y 42] (! \"note\"))";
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
