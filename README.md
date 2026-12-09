# Flowdigger XIR IntelliJ plugin

By Jurgen Hildebrand. Adds `.xir` and `.xir.txt` file recognition, XML-inspired syntax coloring, structural diagnostics, formatting, and XML conversion to IntelliJ Platform IDEs. The plugin targets IntelliJ Platform 2024.3 and newer.

```xir
(?xir version=1)
(catalog xmlns:book=urn:books
  (book:item id=B1 "Learning XIR")
  {owner=team tags=[java xml]})
```

Element names, namespace prefixes, attributes, values, delimiters, comments, processing instructions, and map keys have configurable colors. XML-related colors inherit from the active XML editor scheme; other colors inherit from platform defaults. Change them under **Settings | Editor | Color Scheme | XIR**.

Diagnostics cover missing or mismatched delimiters, form heads, separators and values, invalid comment or processing-instruction data, and unterminated strings or escapes. They do not validate schemas, names, number formats, namespace semantics, or document constraints. XIR permits editing incomplete files; diagnostics update as text changes.

The plugin supports [XIR 1](https://flowdigger.github.io/xir-starter-kit/spec/XIR-1-Specification/): elements use direct `name=value` attributes, maps use `{key=value}`, and processing instructions use `(?target data)` with opaque data. Bare element text preserves whitespace; quoted text preserves its contents exactly, while surrounding syntax whitespace is ignored. Single- and double-quoted scalars have equivalent values; comments and PI data escape parentheses as `\(` and `\)`. `(?xdm)` marks an XDM sequence. XIR 0 attribute maps and `(? target ...)` processing instructions are not supported. Name recognition uses a provisional XML-like subset while the draft's Unicode grammar remains open.

## Formatting and conversion

Use **Tools | XIR** with an editor open:

- **Beautify XIR** and **Compact XIR** format the complete XIR document in place. Both support document and XDM profiles, including maps and arrays. Undo restores the original text.
- **Convert XML to XIR** and **Convert XIR to XML** write converted output beside the source, then open it. When a source path contains an `xml` or `xir` directory, conversion uses the matching `xir` or `xml` directory instead. Missing target directories are created; existing files are never overwritten. Non-local editor sources open as editable temporary tabs and can be saved with **Save Converted Output**.

Actions use current editor contents, including unsaved edits. Formatting preserves XIR values and significant text whitespace, prefers bare text when safe, canonicalizes quoting and namespace ordering, and omits the optional XIR declaration. Indentation may use empty quoted text to distinguish formatting whitespace from significant text.

XML conversion preserves names, namespaces, attributes, text, comments and processing instructions, but not entity spelling, CDATA boundaries, or XML declarations. XML-to-XIR omits whitespace-only indentation when an element has child elements; mixed-content text and leaf-element whitespace are preserved. XIR-to-XML output is indented. XML input with a DOCTYPE or external entities is rejected. XIR values that cannot be represented as one XML document, including maps, arrays, multiple sequence items and XML-incompatible comments or processing instructions, are rejected with an error.

Formatting and conversion bundle XIR 1 runtime sources from `xir-sax` commit `333acd71266a58b7ca887f827103a43a3f2af254`, including its unpublished local XIR 1 fixes; the formatter has additional indentation changes. The runtime's MIT license is included in `META-INF/XIR-SAX-LICENSE`. A published XIR 1 release was not available when this snapshot was taken.

## Build and install

Requires JDK 21 and network access to Gradle and JetBrains repositories.

```shell
./gradlew test buildPlugin
```

Install `build/distributions/xir-flowdigger.zip` using **Settings | Plugins | Install Plugin from Disk**. If the previous plugin with ID `org.flowdigger.xir` is installed, uninstall it before installing this version: the new ID is `xir-flowdigger`, so IntelliJ treats it as a different plugin.

To launch a development IDE:

```shell
./gradlew runIde
```

Run `./gradlew verifyPlugin` to check binary compatibility against the build target and latest available IntelliJ IDEA release. This downloads additional IDE distributions.
