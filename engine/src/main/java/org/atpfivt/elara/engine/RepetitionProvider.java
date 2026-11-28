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
package org.atpfivt.elara.engine;

import static org.junit.jupiter.api.extension.ConditionEvaluationResult.disabled;
import static org.junit.jupiter.api.extension.ConditionEvaluationResult.enabled;
import static org.junit.platform.commons.support.AnnotationSupport.findAnnotation;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.RepetitionInfo;
import org.junit.jupiter.api.extension.ClassTemplateInvocationContext;
import org.junit.jupiter.api.extension.ClassTemplateInvocationContextProvider;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.Extension;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.api.extension.TestWatcher;

/**
 * Invokes a {@link Repetitions} class once per repetition, as Jupiter's own {@code RepeatedTestExtension} invokes a
 * {@code @RepeatedTest} method: each repetition is named by the user's pattern, resolves {@link RepetitionInfo}
 * parameters, and the failure threshold is counted separately for every implementation (every leaf method).
 */
final class RepetitionProvider implements ClassTemplateInvocationContextProvider {

    @Override
    public boolean supportsClassTemplate(ExtensionContext context) {
        return findAnnotation(context.getTestClass(), Repetitions.class).isPresent();
    }

    @Override
    public Stream<RepetitionContext> provideClassTemplateInvocationContexts(ExtensionContext context) {
        Repetitions repetitions = findAnnotation(context.getRequiredTestClass(), Repetitions.class).orElseThrow();
        // the generated class is named after the user's method
        String displayName = context.getDisplayName();
        Map<String, AtomicInteger> failures = new ConcurrentHashMap<>();
        return IntStream.rangeClosed(1, repetitions.value())
                .mapToObj(current -> new RepetitionContext(current, repetitions, displayName, failures));
    }

    /** One repetition: an invocation of the generated class. */
    record RepetitionContext(int current, Repetitions repetitions, String displayName,
            Map<String, AtomicInteger> failures) implements ClassTemplateInvocationContext {

        @Override
        public String getDisplayName(int invocationIndex) {
            return repetitions.name()
                    .replace(RepeatedTest.DISPLAY_NAME_PLACEHOLDER, displayName)
                    .replace(RepeatedTest.CURRENT_REPETITION_PLACEHOLDER, String.valueOf(current))
                    .replace(RepeatedTest.TOTAL_REPETITIONS_PLACEHOLDER, String.valueOf(repetitions.value()));
        }

        @Override
        public List<Extension> getAdditionalExtensions() {
            return List.of(new RepetitionExtension(this));
        }
    }

    /**
     * Registered on every repetition. The failures are counted per leaf method, so that an implementation that keeps
     * failing is skipped once it reaches the threshold while the others go on.
     */
    private record RepetitionExtension(RepetitionContext repetition)
            implements ParameterResolver, TestWatcher, ExecutionCondition {

        @Override
        public ExtensionContextScope getTestInstantiationExtensionContextScope(ExtensionContext rootContext) {
            // The user's constructor may take a RepetitionInfo too: resolve it in the scope of the test method.
            return ExtensionContextScope.TEST_METHOD;
        }

        @Override
        public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
            return parameterContext.getParameter().getType() == RepetitionInfo.class;
        }

        @Override
        public RepetitionInfo resolveParameter(ParameterContext parameterContext, ExtensionContext extensionContext) {
            return new Info(repetition, failures(extensionContext));
        }

        @Override
        public void testFailed(ExtensionContext context, @Nullable Throwable cause) {
            failures(context).incrementAndGet();
        }

        @Override
        public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
            int threshold = repetition.repetitions().failureThreshold();
            if (context.getTestMethod().isPresent() && failures(context).get() >= threshold) {
                return disabled("Failure threshold [" + threshold + "] exceeded");
            }
            return enabled("Failure threshold not exceeded");
        }

        /** The failure count of the implementation whose leaf method the context belongs to. */
        private AtomicInteger failures(ExtensionContext context) {
            String leaf = context.getTestMethod().map(Method::getName).orElse("");
            return repetition.failures().computeIfAbsent(leaf, key -> new AtomicInteger());
        }
    }

    /** {@link RepetitionInfo} of one implementation in one repetition. */
    private record Info(RepetitionContext repetition, AtomicInteger failures) implements RepetitionInfo {

        @Override
        public int getCurrentRepetition() {
            return repetition.current();
        }

        @Override
        public int getTotalRepetitions() {
            return repetition.repetitions().value();
        }

        @Override
        public int getFailureCount() {
            return failures.get();
        }

        @Override
        public int getFailureThreshold() {
            return repetition.repetitions().failureThreshold();
        }
    }
}
