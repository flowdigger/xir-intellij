package org.flowdigger.xir.intellij;

import junit.framework.TestCase;
import org.flowdigger.xir.Xir1Parser;
import org.flowdigger.xir.XirReceiver;
import org.xml.sax.SAXException;

import java.io.IOException;
import java.io.StringReader;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class XirConversionTest extends TestCase {
    public void testFormattingPreservesEventsAndIsIdempotent() throws Exception {
        for (String input : List.of(
                "(root (one) (two (three)))",
                "(root \"one \" (bold \"two\") \" three\")",
                "(root  leading  (!note) (?pi data) trailing  )",
                "(?xir version=1) (?xdm) {nested=[1 {name=value}]} (. (root))",
                "(root xmlns:p=urn:p p:a=1 (p:child))")) {
            for (boolean pretty : List.of(false, true)) {
                String formatted = XirConversion.format(input, pretty);
                assertEquals(input, events(input), events(formatted));
                assertEquals(formatted, XirConversion.format(formatted, pretty));
            }
        }
        String pretty = XirConversion.format("(root (one) (two (three)))", true);
        assertTrue(pretty, pretty.contains("\n  (one)") && pretty.contains("\n    (three)"));
        assertFalse(XirConversion.format(pretty, false).contains("\n"));
        assertFalse(XirConversion.format("(?xdm)\n{a=[1 2]}\n(root)", false).contains("\n"));
    }

    public void testXmlRoundTrip() throws Exception {
        String xml = "<?xml version=\"1.0\"?><r xmlns:p=\"urn:p\"> before <p:c id=\"A\"/> after "
                + "<!--note--><?pi data?></r>";
        String xir = XirConversion.xmlToXir(xml);
        String roundTrip = XirConversion.xirToXml(xir);
        assertEquals(events(xir), events(XirConversion.xmlToXir(roundTrip)));
        assertTrue(roundTrip.contains("<!--note-->"));
        assertTrue(roundTrip.contains("<?pi data?>"));
    }

    public void testXmlToXirDropsElementIndentationAndKeepsTextWhitespace() throws Exception {
        String xml = "<root>\n  <leaf>  value \n  </leaf>\n  <blank> \n  </blank>\n"
                + "  <mixed>before <b/> after</mixed>\n</root>";
        String xir = XirConversion.xmlToXir(xml);
        List<String> text = events(xir).stream()
                .filter(event -> event.startsWith("text["))
                .toList();
        assertEquals(List.of("text[  value \n  ]", "text[ \n  ]", "text[before ]", "text[ after]"), text);
        assertTrue(xir, xir.contains("(leaf \"  value \n  \")"));
        assertTrue(xir, xir.contains("(mixed \"before \""));
        assertFalse(xir, xir.contains("\"\n  \""));
    }

    public void testXmlToXirUsesBareTextForSimpleValues() throws Exception {
        String xir = XirConversion.xmlToXir("<root><p>calculation of risk-weighted assets</p>"
                + "<ci>exposure</ci></root>");
        assertTrue(xir, xir.contains("(p calculation of risk-weighted assets)"));
        assertTrue(xir, xir.contains("(ci exposure)"));
    }

    public void testRdfMathXmlFixtureConvertsWithoutIndentationText() throws Exception {
        String xml = Files.readString(Path.of("src/test/xml/rdf-math.xml"));
        String xir = XirConversion.xmlToXir(xml);
        assertTrue(xir, xir.contains("(p calculation of risk-weighted assets)"));
        assertTrue(xir, xir.contains("(m:ci exposure)"));
        assertTrue(xir, xir.contains("(m:ci riskWeight)"));
        assertFalse(xir, xir.contains("\"\n    \""));
    }

    public void testXirToXmlIsIndented() throws Exception {
        String xml = XirConversion.xirToXml("(root (child (leaf)))");
        assertTrue(xml, xml.contains("\n    <child>"));
        assertTrue(xml, xml.contains("\n        <leaf"));
    }

    public void testExistingFixturesAreIdempotent() throws Exception {
        for (String name : List.of("compact.xir", "mixed.xir", "rdf-math.xir")) {
            String input = Files.readString(Path.of("src/test/xir", name));
            for (boolean pretty : List.of(false, true)) {
                String formatted = XirConversion.format(input, pretty);
                assertEquals(name, formatted, XirConversion.format(formatted, pretty));
            }
        }
    }

    public void testAdjacentTextAndXmlCharacters() throws Exception {
        String input = "(root \"a\" \"\" \"b\")";
        assertTrue(XirConversion.xirToXml(XirConversion.format(input, true)).contains(">ab</root>"));
        String xml = "<root value=\"a&#13;b\">a&#13;b</root>";
        String xir = XirConversion.xmlToXir(xml);
        assertEquals(events(xir), events(XirConversion.xmlToXir(XirConversion.xirToXml(xir))));
    }

    public void testInvalidAndUnsupportedInput() throws Exception {
        try {
            XirConversion.format("(root", true);
            fail("Invalid XIR accepted");
        } catch (IOException expected) {
            assertNotNull(expected.getMessage());
        }
        for (String input : List.of("(?xdm) [one two]", "(root {a=b})", "(root (!bad--comment))")) {
            try {
                XirConversion.xirToXml(input);
                fail("Unsupported XML input accepted: " + input);
            } catch (IOException expected) {
                assertNotNull(expected.getMessage());
            }
        }
        try {
            XirConversion.xmlToXir("<!DOCTYPE root [<!ENTITY x SYSTEM \"file:///etc/passwd\">]><root>&x;</root>");
            fail("DOCTYPE accepted");
        } catch (SAXException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    private List<String> events(String input) throws IOException {
        List<String> events = new ArrayList<>();
        XirReceiver receiver = (XirReceiver) Proxy.newProxyInstance(XirReceiver.class.getClassLoader(),
                new Class<?>[]{XirReceiver.class}, (proxy, method, args) -> {
                    if (method.getName().equals("text") && args[0].equals("")) return null;
                    events.add(method.getName() + (args == null ? "" : Arrays.toString(args)));
                    return null;
                });
        new Xir1Parser().parse(new StringReader(input), receiver);
        return events;
    }
}
