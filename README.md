# Flowdigger XIR IntelliJ plugin

![img.png](img.png)

By Jurgen Hildebrand. Adds `.xir` and `.xir.txt` file recognition, XML-inspired syntax coloring, and structural diagnostics to IntelliJ Platform IDEs. The plugin targets IntelliJ Platform 2024.3 and newer.

Element names, namespace prefixes, attributes, values, delimiters, comments, processing instructions, and map keys have configurable colors. XML-related colors inherit from the active XML editor scheme; other colors inherit from platform defaults. Change them under **Settings | Editor | Color Scheme | XIR**.

Diagnostics cover missing or mismatched delimiters, missing form heads and processing-instruction targets, missing map values, and unterminated strings. They do not validate schemas, names, number formats, namespace semantics, or document constraints. XIR permits editing incomplete files; diagnostics update as text changes.

The [XIR language definition](https://github.com/jurgenei/jurgenei/blob/main/xir-starter-kit/spec/XIR-LANGUAGE.md), [quick reference](https://github.com/jurgenei/jurgenei/blob/main/xir-starter-kit/spec/XIR-QUICK-REFERENCE.md), and [examples](https://github.com/jurgenei/jurgenei/tree/main/xir-starter-kit/examples) define supported notation. In particular, processing instructions use `(? target ...)` as in the starter kit. The plugin does not depend on the `xir-sax` parser.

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
