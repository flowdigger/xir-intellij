package org.flowdigger.xir.intellij;

import com.intellij.openapi.actionSystem.ActionUpdateThread;
import com.intellij.openapi.actionSystem.AnAction;
import com.intellij.openapi.actionSystem.AnActionEvent;
import com.intellij.openapi.actionSystem.CommonDataKeys;
import com.intellij.openapi.application.ApplicationManager;
import com.intellij.openapi.command.WriteCommandAction;
import com.intellij.openapi.editor.Document;
import com.intellij.openapi.editor.Editor;
import com.intellij.openapi.fileChooser.FileChooserFactory;
import com.intellij.openapi.fileChooser.FileSaverDescriptor;
import com.intellij.openapi.fileEditor.FileEditorManager;
import com.intellij.openapi.fileTypes.FileType;
import com.intellij.openapi.fileTypes.FileTypeManager;
import com.intellij.openapi.progress.ProgressIndicator;
import com.intellij.openapi.progress.ProgressManager;
import com.intellij.openapi.progress.Task;
import com.intellij.openapi.project.Project;
import com.intellij.openapi.ui.Messages;
import com.intellij.openapi.util.Key;
import com.intellij.openapi.vfs.LocalFileSystem;
import com.intellij.openapi.vfs.VirtualFile;
import com.intellij.openapi.vfs.VirtualFileWrapper;
import com.intellij.testFramework.LightVirtualFile;
import org.jetbrains.annotations.NotNull;
import org.xml.sax.SAXException;

import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerConfigurationException;
import java.io.IOException;
import java.util.Locale;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

public final class XirActions {
    private static final Key<Boolean> CONVERTED = Key.create("org.flowdigger.xir.converted");

    private XirActions() { }

    private enum Operation { BEAUTIFY, COMPACT, XML_TO_XIR, XIR_TO_XML }

    public abstract static class Action extends AnAction {
        private final Operation operation;

        private Action(Operation operation) {
            this.operation = operation;
        }

        @Override public @NotNull ActionUpdateThread getActionUpdateThread() {
            return ActionUpdateThread.EDT;
        }

        @Override public void update(@NotNull AnActionEvent event) {
            Project project = event.getProject();
            Editor editor = event.getData(CommonDataKeys.EDITOR);
            VirtualFile file = event.getData(CommonDataKeys.VIRTUAL_FILE);
            boolean matching = file != null && (operation == Operation.XML_TO_XIR
                    ? "XML".equals(file.getFileType().getName())
                    : file.getFileType() == XirFileType.INSTANCE);
            boolean formatting = operation == Operation.BEAUTIFY || operation == Operation.COMPACT;
            event.getPresentation().setEnabled(project != null && editor != null && matching
                    && (!formatting || editor.getDocument().isWritable()));
        }

        @Override public void actionPerformed(@NotNull AnActionEvent event) {
            Project project = event.getProject();
            Editor editor = event.getData(CommonDataKeys.EDITOR);
            VirtualFile file = event.getData(CommonDataKeys.VIRTUAL_FILE);
            if (project == null || editor == null || file == null) return;
            Document document = editor.getDocument();
            String input = document.getText();
            long stamp = document.getModificationStamp();
            ProgressManager.getInstance().run(new Task.Backgroundable(project, "Processing XIR", false) {
                @Override public void run(@NotNull ProgressIndicator indicator) {
                    try {
                        String result = switch (operation) {
                            case BEAUTIFY -> XirConversion.format(input, true);
                            case COMPACT -> XirConversion.format(input, false);
                            case XML_TO_XIR -> XirConversion.xmlToXir(input);
                            case XIR_TO_XML -> XirConversion.xirToXml(input);
                        };
                        Path outputPath = null;
                        if (operation == Operation.XML_TO_XIR || operation == Operation.XIR_TO_XML) {
                            if (file.getFileSystem() == LocalFileSystem.getInstance()) {
                                outputPath = outputPath(Path.of(file.getPath()), operation == Operation.XML_TO_XIR);
                                Path parent = outputPath.getParent();
                                if (parent != null) {
                                    Files.createDirectories(parent);
                                }
                                Files.writeString(outputPath, result, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
                            }
                        }
                        Path convertedPath = outputPath;
                        ApplicationManager.getApplication().invokeLater(() -> {
                            if (project.isDisposed()) return;
                            if (operation == Operation.BEAUTIFY || operation == Operation.COMPACT) {
                                if (document.getModificationStamp() != stamp) {
                                    Messages.showErrorDialog(project, "Document changed while formatting. Try again.", "XIR Formatting");
                                    return;
                                }
                                if (!document.isWritable()) {
                                    Messages.showErrorDialog(project, "Document is read-only.", "XIR Formatting");
                                    return;
                                }
                                WriteCommandAction.runWriteCommandAction(project,
                                        () -> document.setText(result));
                            } else if (convertedPath != null) {
                                VirtualFile output = LocalFileSystem.getInstance()
                                        .refreshAndFindFileByNioFile(convertedPath);
                                if (output == null) {
                                    Messages.showErrorDialog(project, "Could not open " + convertedPath,
                                            "XIR Processing Failed");
                                    return;
                                }
                                FileEditorManager.getInstance(project).openFile(output, true);
                            } else {
                                String extension = operation == Operation.XML_TO_XIR ? "xir" : "xml";
                                String sourceName = file.getName();
                                String stem = operation == Operation.XIR_TO_XML && sourceName.endsWith(".xir.txt")
                                        ? sourceName.substring(0, sourceName.length() - ".xir.txt".length())
                                        : file.getNameWithoutExtension();
                                String name = stem + "." + extension;
                                FileType type = operation == Operation.XML_TO_XIR ? XirFileType.INSTANCE
                                        : FileTypeManager.getInstance().getFileTypeByFileName(name);
                                LightVirtualFile output = new LightVirtualFile(name, type, result);
                                output.putUserData(CONVERTED, true);
                                FileEditorManager.getInstance(project).openFile(output, true);
                            }
                        });
                    } catch (IOException | SAXException | ParserConfigurationException
                             | TransformerConfigurationException exception) {
                        ApplicationManager.getApplication().invokeLater(() -> {
                            if (!project.isDisposed()) {
                                Messages.showErrorDialog(project, exception.getMessage(), "XIR Processing Failed");
                            }
                        });
                    }
                }
            });
        }
    }

    public static final class Beautify extends Action {
        public Beautify() { super(Operation.BEAUTIFY); }
    }

    public static final class Compact extends Action {
        public Compact() { super(Operation.COMPACT); }
    }

    public static final class XmlToXir extends Action {
        public XmlToXir() { super(Operation.XML_TO_XIR); }
    }

    public static final class XirToXml extends Action {
        public XirToXml() { super(Operation.XIR_TO_XML); }
    }

    public static final class SaveOutput extends AnAction {
        @Override public @NotNull ActionUpdateThread getActionUpdateThread() {
            return ActionUpdateThread.EDT;
        }

        @Override public void update(@NotNull AnActionEvent event) {
            VirtualFile file = event.getData(CommonDataKeys.VIRTUAL_FILE);
            event.getPresentation().setEnabled(event.getProject() != null
                    && event.getData(CommonDataKeys.EDITOR) != null
                    && file != null && Boolean.TRUE.equals(file.getUserData(CONVERTED)));
        }

        @Override public void actionPerformed(@NotNull AnActionEvent event) {
            Project project = event.getProject();
            Editor editor = event.getData(CommonDataKeys.EDITOR);
            VirtualFile file = event.getData(CommonDataKeys.VIRTUAL_FILE);
            if (project == null || editor == null || file == null) return;
            FileSaverDescriptor descriptor = new FileSaverDescriptor("Save Converted Output", "Choose a destination");
            VirtualFileWrapper selected = FileChooserFactory.getInstance()
                    .createSaveFileDialog(descriptor, project).save((Path) null, file.getName());
            if (selected == null) return;
            Path path = selected.getFile().toPath();
            String text = editor.getDocument().getText();
            ProgressManager.getInstance().run(new Task.Backgroundable(project, "Saving Converted Output", false) {
                @Override public void run(@NotNull ProgressIndicator indicator) {
                    try {
                        saveOutput(path, text);
                        LocalFileSystem.getInstance().refreshAndFindFileByNioFile(path);
                    } catch (IOException exception) {
                        ApplicationManager.getApplication().invokeLater(() -> {
                            if (!project.isDisposed()) {
                                Messages.showErrorDialog(project, exception.getMessage(), "Save Failed");
                            }
                        });
                    }
                }
            });
        }
    }

    static void saveOutput(Path path, String text) throws IOException {
        Files.writeString(path, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
    }

    static Path outputPath(Path source, boolean xmlToXir) {
        String sourceName = source.getFileName().toString();
        String lowerName = sourceName.toLowerCase(Locale.ROOT);
        String stem;
        if (xmlToXir) {
            stem = lowerName.endsWith(".xml")
                    ? sourceName.substring(0, sourceName.length() - ".xml".length())
                    : sourceName;
        } else if (lowerName.endsWith(".xir.txt")) {
            stem = sourceName.substring(0, sourceName.length() - ".xir.txt".length());
        } else if (lowerName.endsWith(".xir")) {
            stem = sourceName.substring(0, sourceName.length() - ".xir".length());
        } else {
            stem = sourceName;
        }

        String sourceDirectory = xmlToXir ? "xml" : "xir";
        String targetDirectory = xmlToXir ? "xir" : "xml";
        Path parent = source.getParent();
        if (parent != null) {
            Path mappedParent = parent.getRoot();
            boolean replaced = false;
            for (Path component : parent) {
                if (!replaced && component.toString().equals(sourceDirectory)) {
                    mappedParent = mappedParent == null
                            ? Path.of(targetDirectory)
                            : mappedParent.resolve(targetDirectory);
                    replaced = true;
                } else {
                    mappedParent = mappedParent == null
                            ? component
                            : mappedParent.resolve(component);
                }
            }
            if (replaced) {
                parent = mappedParent;
            }
        }
        return (parent == null ? Path.of(stem + (xmlToXir ? ".xir" : ".xml"))
                : parent.resolve(stem + (xmlToXir ? ".xir" : ".xml")));
    }
}
