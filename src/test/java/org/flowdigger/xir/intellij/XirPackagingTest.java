package org.flowdigger.xir.intellij;

import junit.framework.TestCase;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.util.jar.JarEntry;
import java.util.jar.JarInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class XirPackagingTest extends TestCase {
    public void testPackagedMetadata() throws Exception {
        File archive = new File(System.getProperty("xir.plugin.archive"));
        assertEquals("xir-flowdigger.zip", archive.getName());
        assertTrue(archive.isFile());

        byte[] descriptor = null;
        boolean runtimeLicense = false;
        try (ZipFile zip = new ZipFile(archive)) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (!entry.getName().endsWith(".jar")) continue;
                try (JarInputStream jar = new JarInputStream(zip.getInputStream(entry))) {
                    JarEntry jarEntry;
                    while ((jarEntry = jar.getNextJarEntry()) != null) {
                        if ("META-INF/plugin.xml".equals(jarEntry.getName())) {
                            assertNull("Multiple plugin descriptors", descriptor);
                            descriptor = jar.readAllBytes();
                        }
                        if ("META-INF/XIR-SAX-LICENSE".equals(jarEntry.getName())) runtimeLicense = true;
                    }
                }
            }
        }
        assertNotNull("Missing packaged plugin descriptor", descriptor);
        assertTrue("Missing XIR runtime license", runtimeLicense);
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        Document document = factory.newDocumentBuilder().parse(new ByteArrayInputStream(descriptor));
        Element plugin = document.getDocumentElement();
        assertEquals("xir-flowdigger", text(plugin, "id"));
        assertEquals("Flowdigger XIR", text(plugin, "name"));
        assertEquals("Jurgen Hildebrand", text(plugin, "vendor"));
        assertTrue(text(plugin, "description").contains("https://github.com/flowdigger/xir-intellij"));
        Element fileType = (Element) plugin.getElementsByTagName("fileType").item(0);
        assertEquals("xir", fileType.getAttribute("extensions"));
        assertEquals("*.xir.txt", fileType.getAttribute("patterns"));
        assertEquals(5, plugin.getElementsByTagName("action").getLength());
    }

    private static String text(Element element, String tag) {
        return element.getElementsByTagName(tag).item(0).getTextContent().trim();
    }
}
