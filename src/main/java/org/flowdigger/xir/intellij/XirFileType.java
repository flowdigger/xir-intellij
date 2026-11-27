package org.flowdigger.xir.intellij;

import com.intellij.openapi.fileTypes.LanguageFileType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import javax.swing.Icon;

public final class XirFileType extends LanguageFileType {
    public static final XirFileType INSTANCE = new XirFileType();

    private XirFileType() {
        super(XirLanguage.INSTANCE);
    }

    @Override public @NotNull String getName() { return "XIR"; }
    @Override public @NotNull String getDescription() { return "XIR file"; }
    @Override public @NotNull String getDefaultExtension() { return "xir"; }
    @Override public @Nullable Icon getIcon() { return null; }
}
