/*
 * Copyright 2026 Elara contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package verification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.assertj.core.api.ListAssert;
import org.atpfivt.elara.api.ComparisonArguments;
import org.atpfivt.elara.api.ComparisonContext;
import org.atpfivt.elara.api.ComparisonSource;
import org.atpfivt.elara.api.ComparisonTest;
import org.atpfivt.elara.api.Skip;
import org.atpfivt.elara.api.SkipMarker;
import org.atpfivt.elara.api.Variant;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.api.extension.support.TypeBasedParameterResolver;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.platform.launcher.TestIdentifier;

@NullMarked
class VariantSkipTest {

    @Test
    void skipsSourceVariantsOnEveryArgumentSetBeforeCreatingTheirArguments() {
        Run run = Run.of(selectClass(FromSource.class));
        String tree = run.tree(FromSource.class.getName());
        assertThat(run.leaves()).as(tree).hasSize(3).allSatisfy(path -> assertThat(path).endsWith(" > DIRECT"));
        assertThat(run.all()).extracting(TestIdentifier::getDisplayName).doesNotContain(Backend.UNAVAILABLE.testName());
        lines(tree, "Via proxy ↷ the proxy rejects strings").hasSize(2);
        lines(tree, "Via proxy ↷ skipped by @SkipOne").hasSize(1);
        assertThat(tree).contains("Via proxy ↷ whole method disabled");
        lines(tree, "↷ disabled by the author despite an invalid skip").hasSize(2);
        assertThat(tree).doesNotContain("✘");
        assertThat(run.violations).isEmpty();
    }

    @Test
    void readsOneConstantAnArrayOrRepeatedAnnotations() {
        Run run = Run.of(selectClass(ValueShapes.class));
        String tree = run.tree(ValueShapes.class.getName());
        assertThat(methodLeaves(run)).as(tree)
                .containsExactlyInAnyOrder("scalar(String) > DIRECT", "array(String) > DIRECT",
                    "repeated(String) > DIRECT");
        lines(tree, "Via proxy ↷ skipped by @SkipOne").hasSize(1);
        lines(tree, "Via proxy ↷ skipped by @SkipBackend").hasSize(1);
        lines(tree, "Via proxy ↷ the proxy, by one of two annotations").hasSize(1);
        lines(tree, "DIRECT ↷ every selected variant").hasSize(1);
        lines(tree, "Via proxy ↷ every selected variant").hasSize(1);
        assertThat(tree).doesNotContain("✘");
        assertThat(run.violations).isEmpty();
    }

    @Test
    void skipsByNameWithTheGenericAnnotation() {
        Run run = Run.of(selectClass(Generic.class));
        String tree = run.tree(Generic.class.getName());
        assertThat(methodLeaves(run)).as(tree)
                .containsExactlyInAnyOrder("plain(String) > DIRECT", "repeated(String) > DIRECT");
        lines(tree, "Via proxy ↷ skipped by @Skip").hasSize(1);
        lines(tree, "Via proxy ↷ the proxy, by name").hasSize(1);
        assertThat(tree).contains("unknown(String) ↷ @Skip names NOPE but Backend has no such constant");
        assertThat(tree).doesNotContain("✘");
        assertThat(run.violations).isEmpty();
    }

    @Test
    void reportsSkipsOfAnotherEnumAsAnUnsupportedMethod() {
        Run run = Run.of(selectClass(ForeignSkip.class));
        String tree = run.tree(ForeignSkip.class.getName());
        assertThat(tree)
                .contains("↷ @SkipOther skips Other.ONE but the comparison source supplies Backend variants")
                .doesNotContain("✘");
        assertThat(run.violations).isEmpty();
    }

    /** The lines of the tree containing the text. */
    private static ListAssert<String> lines(String tree, String text) {
        return assertThat(tree.lines()).as(tree).filteredOn(line -> line.contains(text));
    }

    /** The executed leaves without the class prefix, in any order. */
    private static Set<String> methodLeaves(Run run) {
        return run.leaves().stream().map(path -> path.substring(path.indexOf(" > ") + 3)).collect(Collectors.toSet());
    }

    @ComparisonTest(source = Source.class)
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class FromSource {
        @ParameterizedTest
        @ValueSource(strings = {"first", "second"})
        @ComparisonArguments(1)
        @SkipBackend(value = {Backend.PROXY, Backend.UNAVAILABLE}, description = "the proxy rejects strings")
        void comparison(String input, String argument) {
            assertThat(input).isIn("first", "second");
            assertThat(argument).isEqualTo("direct");
        }

        @ParameterizedTest
        @EnumSource(value = Backend.class, names = "PROXY")
        @ComparisonArguments(1)
        @SkipOne(Backend.PROXY)
        void enumArgument(Backend input, Backend variant) {
            assertThat(input).isEqualTo(Backend.PROXY);
            assertThat(variant).isEqualTo(Backend.DIRECT);
        }

        @Test
        @Disabled("whole method disabled")
        @SkipBackend(value = Backend.PROXY, description = "never reported: @Disabled wins")
        void disabled() {
            throw new AssertionError("disabled test was invoked");
        }

        @Test
        @Disabled("disabled by the author despite an invalid skip")
        @Skip("UNKNOWN")
        void disabledWithUnknownSkip() {
            throw new AssertionError("disabled test was invoked");
        }
    }

    /** {@code value()} as one constant, as an array, and the annotation repeated through its container. */
    @ComparisonTest(source = Source.class)
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class ValueShapes {
        @Test
        @SkipOne(Backend.PROXY)
        void scalar(String argument) {
            assertThat(argument).isEqualTo("direct");
        }

        @Test
        @SkipBackend({Backend.PROXY, Backend.UNAVAILABLE})
        void array(String argument) {
            assertThat(argument).isEqualTo("direct");
        }

        @Test
        @SkipBackend(value = Backend.PROXY, description = "the proxy, by one of two annotations")
        @SkipBackend(value = Backend.UNAVAILABLE, description = "unselected: never shown")
        void repeated(String argument) {
            assertThat(argument).isEqualTo("direct");
        }

        @Test
        @SkipBackend(value = {Backend.DIRECT, Backend.PROXY}, description = "every selected variant")
        void all(String argument) {
            throw new AssertionError("every variant is skipped");
        }
    }

    /** The library's {@link Skip}: constants by name, repeatable, validated against the enum. */
    @ComparisonTest(source = Source.class)
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class Generic {
        @Test
        @Skip("PROXY")
        void plain(String argument) {
            assertThat(argument).isEqualTo("direct");
        }

        @Test
        @Skip(value = "PROXY", description = "the proxy, by name")
        @Skip("UNAVAILABLE")
        void repeated(String argument) {
            assertThat(argument).isEqualTo("direct");
        }

        @Test
        @Skip("NOPE")
        void unknown(String argument) {
            throw new AssertionError("a method with an invalid skip was invoked");
        }
    }

    @ComparisonTest(source = Source.class)
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention"})
    static class ForeignSkip {
        @Test
        @SkipOther(Other.ONE)
        void foreign(String argument) {
            throw new AssertionError("a method with an invalid skip was invoked");
        }
    }

    /**
     * A project's repeatable skip annotation with an array {@code value()} and the conventional {@code description()}.
     * It must be public: the container's proxy lives in a JDK module and cannot return a package-private type.
     */
    @SkipMarker
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @Repeatable(SkipBackend.List.class)
    public @interface SkipBackend {
        Backend[] value();

        String description() default "";

        @Target(ElementType.METHOD)
        @Retention(RetentionPolicy.RUNTIME)
        @interface List {
            SkipBackend[] value();
        }
    }

    /** A single-constant skip annotation without a description: the reason names the annotation. */
    @SkipMarker
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface SkipOne {
        Backend value();
    }

    @SkipMarker
    @Target(ElementType.METHOD)
    @Retention(RetentionPolicy.RUNTIME)
    @interface SkipOther {
        Other value();
    }

    enum Other {
        ONE
    }

    /** Public for the same reason as {@link SkipBackend}: its proxy returns these constants. */
    public enum Backend implements Variant {
        DIRECT,
        PROXY {
            @Override
            public String testName() {
                return "Via proxy";
            }
        },
        UNAVAILABLE
    }

    static class Source implements ComparisonSource<Backend>, BeforeEachCallback {
        @Override
        public void beforeEach(ExtensionContext context) {
            assertThat(ComparisonContext.variant(context)).hasValue(Backend.DIRECT);
        }

        @Override
        public Class<Backend> variantType() {
            return Backend.class;
        }

        @Override
        public List<Backend> variants() {
            return List.of(Backend.DIRECT, Backend.PROXY);
        }

        @Override
        public List<ParameterResolver> parameterResolvers(Backend variant) {
            if (variant == Backend.PROXY) {
                throw new AssertionError("a skipped variant must not create an argument");
            }
            return List.of(new TypeBasedParameterResolver<String>() {
                @Override
                public String resolveParameter(ParameterContext parameter, ExtensionContext context) {
                    return "direct";
                }
            });
        }
    }
}
