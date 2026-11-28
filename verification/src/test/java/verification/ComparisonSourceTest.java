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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectUniqueId;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.atpfivt.elara.api.ComparisonArguments;
import org.atpfivt.elara.api.ComparisonContext;
import org.atpfivt.elara.api.ComparisonSource;
import org.atpfivt.elara.api.ComparisonTest;
import org.atpfivt.elara.api.Variant;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterClassTemplateInvocationCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeClassTemplateInvocationCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ExtensionContext.StoreScope;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.api.extension.support.TypeBasedParameterResolver;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.platform.launcher.TestIdentifier;
import org.junit.platform.launcher.core.LauncherDiscoveryRequestBuilder;
import org.junit.platform.launcher.core.LauncherFactory;

@NullMarked
class ComparisonSourceTest {

    @Test
    void createsArgumentsPerLeafAndSharesResourcesPerClassInvocation() {
        Source.reset();
        LauncherFactory.create().discover(LauncherDiscoveryRequestBuilder.discoveryRequest()
                .selectors(selectClass(Fixture.class)).build());
        assertEquals(0, Source.ARGUMENTS.get());
        assertEquals(0, Resource.OPENED.get());

        Run full = Run.of(selectClass(Fixture.class));
        assertSuccessful(full, 12);
        assertEquals(12, Source.ARGUMENTS.get());
        assertEquals(12, Source.ENDPOINT_CLAIMS.get());
        assertEquals(2, Resource.OPENED.get());
        assertEquals(2, Resource.CLOSED.get());
        assertEquals(1, Source.BEFORE_ALL.get());
        assertEquals(1, Source.AFTER_ALL.get());
        assertEquals(2, Source.BEFORE_INVOCATION.get());
        assertEquals(2, Source.AFTER_INVOCATION.get());
        assertEquals(12, Source.BEFORE_EACH.get());
        assertEquals(12, Source.AFTER_EACH.get());
        assertEquals(1, RunResource.CLOSED.get());

        TestIdentifier selected = full.all().stream().filter(TestIdentifier::isTest)
                .filter(id -> id.getDisplayName().equals("via proxy"))
                .findFirst().orElseThrow();
        Source.reset();
        Run single = Run.of(selectUniqueId(selected.getUniqueIdObject()));
        assertSuccessful(single, 1);
        assertEquals(List.of(full.path(selected)), single.leaves());
        assertEquals(1, Source.ARGUMENTS.get());
        assertEquals(1, Source.ENDPOINT_CLAIMS.get());
        assertEquals(1, Resource.OPENED.get());
        assertEquals(1, Resource.CLOSED.get());
        assertEquals(1, Source.BEFORE_ALL.get());
        assertEquals(1, Source.AFTER_ALL.get());
        assertEquals(1, Source.BEFORE_INVOCATION.get());
        assertEquals(1, Source.AFTER_INVOCATION.get());
        assertEquals(1, Source.BEFORE_EACH.get());
        assertEquals(1, Source.AFTER_EACH.get());
        assertEquals(1, RunResource.CLOSED.get());
    }

    private static void assertSuccessful(Run run, int count) {
        String tree = run.tree(Fixture.class.getName());
        assertFalse(tree.contains("✘"), tree);
        assertEquals(count, run.leaves().size(), tree);
        assertEquals(List.of(), run.violations);
    }

    @ComparisonTest(source = Source.class)
    @ParameterizedClass
    @ValueSource(ints = { 7, 8 })
    @SuppressWarnings({"JUnitMalformedDeclaration", "NewClassNamingConvention", "resource"})
    static class Fixture {
        @Parameter
        @SuppressWarnings("unused") // Assigned by Jupiter.
        int value;

        private final Argument constructed;

        Fixture(Argument argument) {
            this.constructed = argument;
        }

        @BeforeEach
        void beforeEach(Argument argument) {
            assertSame(constructed, argument);
        }

        @Test
        void plain(Argument argument, Endpoint endpoint, Backend variant, TestInfo info) {
            assertSame(constructed, argument);
            assertSame(variant, argument.variant());
            assertSame(variant, endpoint.variant());
            assertEquals(info.getDisplayName(), variant.testName());
            assertEquals(variant == Backend.DIRECT, variant.isOracle());
            assertFalse(argument.resource().isClosed);
        }

        @ParameterizedTest
        @ValueSource(ints = { 1, 2 })
        @ComparisonArguments(1)
        void parameterized(int number, Argument argument, Endpoint endpoint, Backend variant, TestInfo info) {
            plain(argument, endpoint, variant, info);
            argument.resource().use(value);
        }
    }

    record Argument(Backend variant, Resource resource) {
    }

    record Endpoint(Backend variant) {
    }

    enum Backend implements Variant {
        DIRECT {
            @Override
            public boolean isOracle() {
                return true;
            }
        },
        PROXY {
            @Override
            public String testName() {
                return "via proxy";
            }
        }
    }

    static class Source implements ComparisonSource<Backend>, BeforeAllCallback, AfterAllCallback,
            BeforeClassTemplateInvocationCallback, AfterClassTemplateInvocationCallback,
            BeforeEachCallback, AfterEachCallback {
        private static final Namespace NAMESPACE = Namespace.create(Source.class);
        static final AtomicInteger ARGUMENTS = new AtomicInteger();
        static final AtomicInteger ENDPOINT_CLAIMS = new AtomicInteger();
        static final AtomicInteger BEFORE_ALL = new AtomicInteger();
        static final AtomicInteger AFTER_ALL = new AtomicInteger();
        static final AtomicInteger BEFORE_INVOCATION = new AtomicInteger();
        static final AtomicInteger AFTER_INVOCATION = new AtomicInteger();
        static final AtomicInteger BEFORE_EACH = new AtomicInteger();
        static final AtomicInteger AFTER_EACH = new AtomicInteger();
        private volatile boolean started;

        static void reset() {
            ARGUMENTS.set(0);
            ENDPOINT_CLAIMS.set(0);
            BEFORE_ALL.set(0);
            AFTER_ALL.set(0);
            BEFORE_INVOCATION.set(0);
            AFTER_INVOCATION.set(0);
            BEFORE_EACH.set(0);
            AFTER_EACH.set(0);
            Resource.OPENED.set(0);
            Resource.CLOSED.set(0);
            RunResource.CLOSED.set(0);
        }

        @Override
        @SuppressWarnings("resource") // Jupiter closes the resource with the request store.
        public void beforeAll(ExtensionContext context) {
            assertFalse(started);
            started = true;
            BEFORE_ALL.incrementAndGet();
            context.getStore(StoreScope.EXECUTION_REQUEST, NAMESPACE)
                    .computeIfAbsent(RunResource.class, key -> new RunResource(), RunResource.class);
        }

        @Override
        public void afterAll(ExtensionContext context) {
            assertTrue(started);
            AFTER_ALL.incrementAndGet();
        }

        @Override
        public void beforeClassTemplateInvocation(ExtensionContext context) {
            BEFORE_INVOCATION.incrementAndGet();
        }

        @Override
        public void afterClassTemplateInvocation(ExtensionContext context) {
            AFTER_INVOCATION.incrementAndGet();
        }

        @Override
        public void beforeEach(ExtensionContext context) {
            assertTrue(started);
            assertInstanceOf(Backend.class, ComparisonContext.variant(context).orElseThrow());
            BEFORE_EACH.incrementAndGet();
        }

        @Override
        public void afterEach(ExtensionContext context) {
            AFTER_EACH.incrementAndGet();
        }

        @Override
        public Class<Backend> variantType() {
            return Backend.class;
        }

        @Override
        public List<ParameterResolver> parameterResolvers(Backend variant) {
            assertTrue(started);
            return List.of(new TypeBasedParameterResolver<Argument>() {
                @Override
                @SuppressWarnings("resource") // Jupiter closes the resource with the class store.
                public Argument resolveParameter(ParameterContext parameter, ExtensionContext context) {
                    var classStore = ComparisonContext.classContext(context).getStore(NAMESPACE);
                    var resource = classStore.computeIfAbsent(Resource.class, key -> new Resource(), Resource.class);
                    return context.getStore(NAMESPACE).computeIfAbsent(Argument.class, key -> {
                        ARGUMENTS.incrementAndGet();
                        return new Argument(variant, resource);
                    }, Argument.class);
                }
            }, new ParameterResolver() {
                @Override
                public boolean supportsParameter(ParameterContext parameter, ExtensionContext context) {
                    if (parameter.getParameter().getType() != Endpoint.class) {
                        return false;
                    }
                    ENDPOINT_CLAIMS.incrementAndGet();
                    return true;
                }

                @Override
                public Endpoint resolveParameter(ParameterContext parameter, ExtensionContext context) {
                    return new Endpoint(variant);
                }
            });
        }
    }

    static class RunResource implements AutoCloseable {
        static final AtomicInteger CLOSED = new AtomicInteger();

        @Override
        public void close() {
            CLOSED.incrementAndGet();
        }
    }

    static class Resource implements AutoCloseable {
        static final AtomicInteger OPENED = new AtomicInteger();
        static final AtomicInteger CLOSED = new AtomicInteger();

        private boolean isClosed;
        private @Nullable Integer classArgument;

        Resource() {
            OPENED.incrementAndGet();
        }

        void use(int value) {
            if (classArgument == null) {
                classArgument = value;
            }
            assertEquals(classArgument.intValue(), value);
        }

        @Override
        public void close() {
            assertFalse(isClosed);
            isClosed = true;
            CLOSED.incrementAndGet();
        }
    }
}
