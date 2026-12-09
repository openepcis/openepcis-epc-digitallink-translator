/*
 * Copyright 2022-2026 benelog GmbH & Co. KG
 *
 *     Licensed under the Apache License, Version 2.0 (the "License");
 *     you may not use this file except in compliance with the License.
 *     You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *     Unless required by applicable law or agreed to in writing, software
 *     distributed under the License is distributed on an "AS IS" BASIS,
 *     WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *     See the License for the specific language governing permissions and
 *     limitations under the License.
 */
package io.openepcis.identifiers.tests.compat;

import io.openepcis.digitallink.toolkit.GS1DigitalLinkNormalizer;
import io.openepcis.digitallink.utils.DefaultGCPLengthProvider;
import io.openepcis.identifiers.validator.ValidationContext;
import io.openepcis.identifiers.validator.ValidatorFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The original API must answer exactly as it did before the findings API was added: the
 * same boolean, the same exception class, the same exception message, character for
 * character.
 *
 * <p>The expectations in {@code /compat/legacy-golden*.tsv} and
 * {@code /compat/legacy-api-surface.txt} were recorded from the code as it was before this
 * work (commit 4ea2678) and are not to be regenerated. A failure here means a caller of
 * {@code validateIdentifier} would see a difference.
 *
 * <p>The rows of variant {@code URL} use the GCP length the bundled prefix list resolves;
 * they would also notice a change of that list, which is outside this module.
 */
class LegacyApiCompatibilityTest {

    private static final ValidatorFactory FACTORY =
            new ValidatorFactory(new GS1DigitalLinkNormalizer(), DefaultGCPLengthProvider.getInstance());

    static Stream<Corpus.Row> stringApi() {
        return Corpus.read(Corpus.LEGACY_GOLDEN).stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stringApi")
    void validateIdentifierAnswersAsBefore(final Corpus.Row row) {
        String outcome;
        try {
            outcome = String.valueOf(FACTORY.validateIdentifier(row.input().identifier(), row.input().context()));
        } catch (RuntimeException e) {
            outcome = Corpus.describe(e);
        }
        assertEquals(row.columns()[0], outcome, () -> "original API changed its answer for " + row.input());
    }

    /** One row of the URL golden file. Columns: variant, epcisCompliant, validateCheckDigit, gcpLength, identifier, outcome. */
    record UrlRow(String[] c) {
        @Override
        public String toString() {
            return String.join(" ", Arrays.copyOf(c, 5));
        }
    }

    static Stream<UrlRow> urlApi() throws IOException {
        final List<UrlRow> rows = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                LegacyApiCompatibilityTest.class.getResourceAsStream(Corpus.LEGACY_GOLDEN_URL), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.isEmpty()) {
                    rows.add(new UrlRow(line.split("\t", -1)));
                }
            }
        }
        return rows.stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("urlApi")
    @SuppressWarnings("removal")
    void urlAndDeprecatedOverloadsAnswerAsBefore(final UrlRow row) {
        final String[] c = row.c();
        String outcome;
        try {
            if ("DEPRECATED_INT".equals(c[0])) {
                outcome = String.valueOf(FACTORY.validateIdentifier(c[4], Integer.parseInt(c[3])));
            } else {
                final URL url = URI.create(c[4]).toURL();
                if ("URL".equals(c[0])) {
                    outcome = "returns " + FACTORY.validateIdentifier(url);
                } else {
                    final ValidationContext.ValidationContextBuilder context = ValidationContext.builder()
                            .epcisCompliant(Boolean.parseBoolean(c[1]))
                            .validateCheckDigit(Boolean.parseBoolean(c[2]));
                    if (!"-".equals(c[3])) {
                        context.gcpLength(Integer.parseInt(c[3]));
                    }
                    outcome = "returns " + FACTORY.validateIdentifier(url, context.build());
                }
            }
        } catch (Exception e) {
            outcome = "throws " + e.getClass().getName() + ": " + e.getMessage()
                    + (e.getCause() == null ? "" : " | cause " + e.getCause().getClass().getName() + ": " + e.getCause().getMessage());
        }
        assertEquals(c[5], Corpus.escape(outcome), () -> "original API changed its answer for " + row);
    }

    /** Every public and protected type, constructor, method and field that existed is still there, unchanged. */
    @Test
    void nothingWasRemovedFromThePublicApi() throws Exception {
        final List<String> before = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getClass().getResourceAsStream("/compat/legacy-api-surface.txt"), StandardCharsets.UTF_8))) {
            reader.lines().filter(line -> !line.isEmpty()).forEach(before::add);
        }
        final Set<String> now = new TreeSet<>();
        for (final String line : before) {
            if (line.startsWith("type ")) {
                final String rest = line.substring(line.indexOf("io.openepcis"));
                final String name = rest.contains(" ") ? rest.substring(0, rest.indexOf(' ')) : rest;
                describe(Class.forName(name, false, getClass().getClassLoader()), now);
            }
        }
        final List<String> missing = before.stream().filter(line -> !now.contains(line)).toList();
        assertTrue(missing.isEmpty(), () -> "removed or changed in the public API:\n" + String.join("\n", missing));
        assertTrue(before.size() >= 159, "the recorded API surface is incomplete");
    }

    /**
     * What goes is marked for removal, and only that: the per-key validators, their interface and
     * helpers, and the {@code int} overload that was deprecated before. {@code validateIdentifier} stays.
     */
    @Test
    void theOriginalApiIsDeprecatedForRemovalAndNothingElse() throws Exception {
        final Set<String> deprecated = new TreeSet<>();
        final Set<String> types = new TreeSet<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                getClass().getResourceAsStream("/compat/legacy-api-surface.txt"), StandardCharsets.UTF_8))) {
            reader.lines().filter(line -> line.startsWith("type ")).forEach(line -> {
                final String rest = line.substring(line.indexOf("io.openepcis"));
                types.add(rest.contains(" ") ? rest.substring(0, rest.indexOf(' ')) : rest);
            });
        }
        for (final String name : types) {
            final Class<?> c = Class.forName(name, false, getClass().getClassLoader());
            final Deprecated onType = c.getAnnotation(Deprecated.class);
            if (onType != null) {
                deprecated.add(name + " since " + onType.since() + (onType.forRemoval() ? " forRemoval" : ""));
            }
            for (final Method m : c.getDeclaredMethods()) {
                final Deprecated onMethod = m.getAnnotation(Deprecated.class);
                if (onMethod != null && visible(m.getModifiers()) && !m.isSynthetic()) {
                    deprecated.add(c.getName() + "." + m.getName() + "(" + params(m.getParameterTypes()) + ") since "
                            + onMethod.since() + (onMethod.forRemoval() ? " forRemoval" : ""));
                }
            }
        }

        final Set<String> expected = new TreeSet<>();
        final String factory = "io.openepcis.identifiers.validator.ValidatorFactory.validateIdentifier";
        // the only entry point that goes: deprecated before this work, with the version it was given then
        expected.add(factory + "(java.lang.String,int) since 1.0.0 forRemoval");
        expected.add("io.openepcis.identifiers.validator.core.ApplicationIdentifierValidator since 0.9.7 forRemoval");
        for (final String name : types) {
            if (name.startsWith("io.openepcis.identifiers.validator.core.epcis.")) {
                expected.add(name + " since 0.9.7 forRemoval");
            }
        }
        // internal to the original API, or replaced by a type of the engine
        expected.add("io.openepcis.identifiers.validator.core.Matcher since 0.9.7 forRemoval");
        expected.add("io.openepcis.identifiers.validator.core.PatternValidator since 0.9.7 forRemoval");
        expected.add("io.openepcis.identifiers.validator.core.util.CheckDigitValidator since 0.9.7 forRemoval");
        expected.add("io.openepcis.identifiers.validator.core.util.CheckCharacterPairValidator since 0.9.7 forRemoval");
        assertEquals(28, expected.size(), "the int overload, the interface, 22 per-key validators and four helpers");
        assertEquals(String.join("\n", expected), String.join("\n", deprecated));

        // validateIdentifier stays, and so does everything a caller of it or of analyzeIdentifier(...) touches
        for (final Method m : ValidatorFactory.class.getDeclaredMethods()) {
            final boolean intOverload = m.getName().equals("validateIdentifier") && m.getParameterCount() == 2
                    && m.getParameterTypes()[1] == int.class;
            if (Modifier.isPublic(m.getModifiers()) && !intOverload) {
                assertNull(m.getAnnotation(Deprecated.class), () -> m + " stays and must not be deprecated");
            }
        }
        assertEquals(4, Arrays.stream(ValidatorFactory.class.getDeclaredMethods())
                .filter(m -> m.getName().equals("validateIdentifier") && Modifier.isPublic(m.getModifiers())).count());
        // what stays: the context both APIs take, and everything the engine is made of
        assertNull(ValidationContext.class.getAnnotation(Deprecated.class));
        assertNull(io.openepcis.identifiers.validator.gs1.CheckCharacterPair.class.getAnnotation(Deprecated.class));
        assertNull(io.openepcis.digitallink.utils.Gs1CheckDigit.class.getAnnotation(Deprecated.class));
        // in the utils module, used by the per-key validators only
        final Deprecated escape = Class.forName("io.openepcis.digitallink.utils.Gs1UriEscape").getAnnotation(Deprecated.class);
        assertTrue(escape != null && escape.forRemoval() && "0.9.7".equals(escape.since()));
        assertEquals(2, Arrays.stream(ValidatorFactory.class.getDeclaredMethods())
                .filter(m -> m.getName().equals("analyzeIdentifier") && Modifier.isPublic(m.getModifiers())).count());
    }

    private static void describe(final Class<?> c, final Set<String> out) {
        out.add("type " + Modifier.toString(c.getModifiers() & ~Modifier.STATIC) + " " + c.getName()
                + (c.getSuperclass() != null && c.getSuperclass() != Object.class ? " extends " + c.getSuperclass().getName() : "")
                + (c.getInterfaces().length > 0
                ? " implements " + Arrays.stream(c.getInterfaces()).map(Class::getName).sorted().collect(Collectors.joining(","))
                : ""));
        for (final Constructor<?> k : c.getDeclaredConstructors()) {
            if (visible(k.getModifiers())) {
                out.add("ctor " + c.getName() + "(" + params(k.getParameterTypes()) + ")");
            }
        }
        for (final Method m : c.getDeclaredMethods()) {
            if (visible(m.getModifiers()) && !m.isSynthetic()) {
                out.add("method " + (Modifier.isStatic(m.getModifiers()) ? "static " : "") + m.getReturnType().getName() + " "
                        + c.getName() + "." + m.getName() + "(" + params(m.getParameterTypes()) + ")");
            }
        }
        for (final Field f : c.getDeclaredFields()) {
            if (visible(f.getModifiers()) && !f.isSynthetic()) {
                out.add("field " + (Modifier.isStatic(f.getModifiers()) ? "static " : "") + f.getType().getName() + " "
                        + c.getName() + "." + f.getName());
            }
        }
    }

    private static boolean visible(final int modifiers) {
        return Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers);
    }

    private static String params(final Class<?>[] types) {
        return Arrays.stream(types).map(Class::getName).collect(Collectors.joining(","));
    }
}
