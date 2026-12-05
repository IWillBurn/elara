# Elara — comparison testing for JUnit Jupiter

[![Maven Central](https://img.shields.io/maven-central/v/org.atp-fivt/elara)](https://central.sonatype.com/artifact/org.atp-fivt/elara)

Elara runs the same JUnit Jupiter tests against multiple implementations of a contract. It gives each implementation a named result in the test tree so you can see which one failed and rerun it directly.

Use Elara to compare a reference implementation with a replacement, test several backends, or check an optimized implementation against the same inputs and assertions.

The [user guide](https://atp-mipt.github.io/elara/) explains the motivation, the API, lifecycle, extension compatibility, and reruns. The [Javadoc](https://atp-mipt.github.io/elara/apidocs/) is the API reference.

## Quick start

Elara runs on Java 17 or later with JUnit 6. Add it as a test dependency from [Maven Central](https://central.sonatype.com/artifact/org.atp-fivt/elara). Use the JUnit BOM to keep the Jupiter and Platform modules on **6.1.3**, the version Elara is built and verified against.

```xml
<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>org.junit</groupId>
            <artifactId>junit-bom</artifactId>
            <version>6.1.3</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <dependency>
        <groupId>org.atp-fivt</groupId>
        <artifactId>elara</artifactId>
        <version>1.3.0</version>
        <scope>test</scope>
    </dependency>
</dependencies>
```

Place your comparison class under `src/test/java` and run `mvn test` with Maven Surefire. Elara is discovered automatically on the test classpath.

The multiplication example runs two input rows against the `GOOD` and `BUGGY` variants returned by `CalcSource`. [MulTest.java](examples/src/test/java/examples/MulTest.java) · [CalcSource.java](examples/src/test/java/examples/CalcSource.java)

```java
import static org.junit.jupiter.api.Assertions.assertEquals;

import org.atpfivt.elara.api.ComparisonTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@ComparisonTest(CalcSource.class)
class MulTest {
    @ParameterizedTest(quoteTextArguments = false)
    @CsvSource({ "2, 3, 6", "4, 5, 20" })
    void mul(int a, int b, int expected, Calc calc) {
        assertEquals(expected, calc.mul(a, b));
    }
}
```

`CalcSource` declares a binding for `Calc`, so Elara infers that the first three parameters come from the argument set. Each input row has a separate result for each implementation. The example deliberately fails on the second row for `Buggy`.

```text
mul(int, int, int, Calc)
├── [1] 2, 3, 6
│   ├── Good  ✓
│   └── Buggy ✓
└── [2] 4, 5, 20
    ├── Good  ✓
    └── Buggy ✗ expected: <20> but was: <21>
```

The [user guide](https://atp-mipt.github.io/elara/) covers the rest: declaring variants and the source that supplies them, parameter order, skipping a variant, repeated tests, resource lifecycle, Jupiter extensions, reruns, and how the engine works.

## Contributing

The [`engine`](engine) module contains the API and the JUnit Platform engine; its [Javadoc](https://atp-mipt.github.io/elara/apidocs/) is the API reference. The [`examples`](examples) module demonstrates behavior, and [`verification`](verification) checks test trees, lifecycle, extension compatibility, and reruns through the Launcher API. The [`doc`](doc) module builds the user guide with Asciidoctor and unpacks the Javadoc jar of `engine` next to it: `mvn -pl doc -am -DskipTests verify` writes the site to `doc/target/generated-docs` (`index.html` and `apidocs/`); the docs workflow builds it for every pull request and publishes it to GitHub Pages on every push to `main`.

Building Elara needs JDK 21 and Maven 3.9 or later: the test sources use newer language features, and the build checks that the library and its dependencies stay compatible with Java 17. Run `mvn clean verify` before submitting a change. The build runs [Checkstyle](checkstyle.xml) on all sources and [SpotBugs](spotbugs-exclude.xml) on all classes, and every Java file must start with the [license header](checkstyle-header.txt). Every package needs a `package-info.java`, and every public or protected type and member needs a Javadoc comment with its `@param` and `@return` tags: Checkstyle checks the comments, and the Javadoc build fails on any doclint warning. The documentation sources (`*.adoc`, `*.md`) are spellchecked with aspell: run [`spellcheck`](spellcheck) and add project-specific words to [`allowed_spelling_words`](allowed_spelling_words). For a bug report, include the JDK and JUnit versions, the runner, and a minimal test that reproduces the behavior. [GitHub Issues](https://github.com/atp-mipt/elara/issues)

## License

Elara is released under the [Apache License, Version 2.0](LICENSE).
