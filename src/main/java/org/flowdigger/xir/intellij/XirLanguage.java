package org.flowdigger.xir.intellij;

import com.intellij.lang.Language;

public final class XirLanguage extends Language {
    public static final XirLanguage INSTANCE = new XirLanguage();

    private XirLanguage() {
        super("XIR");
    }
}
