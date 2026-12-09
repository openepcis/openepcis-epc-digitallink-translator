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
import io.openepcis.identifiers.validator.findings.FindingCode;
import io.openepcis.identifiers.validator.findings.ValidationResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The capability inventory in {@code validator/CAPABILITIES.md}, item by item, against both
 * implementations: each example in {@code /compat/capabilities.tsv} is put to the original
 * API ({@code validateIdentifier}) and to the rule engine ({@code validate}), and each must
 * answer what the inventory says.
 *
 * <p>Where the two are meant to answer differently (the engine needs no GCP length, a GCP
 * length that does not fit is a warning) the example says so in its two expectation
 * columns, and the inventory explains it.
 */
@SuppressWarnings("removal") // tests the original API, which stays until it is removed
class CapabilityParityTest {

    private static final ValidatorFactory FACTORY =
            new ValidatorFactory(new GS1DigitalLinkNormalizer(), DefaultGCPLengthProvider.getInstance());

    /** One example. {@code engine} is VALID, INVALID, VALID:CODE or INVALID:CODE. */
    record Example(String capability, boolean legacyValid, String engine, ValidationContext context, String identifier) {
        @Override
        public String toString() {
            return capability + " " + identifier + " " + context;
        }
    }

    static List<Example> examples() throws IOException {
        final List<Example> examples = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                CapabilityParityTest.class.getResourceAsStream("/compat/capabilities.tsv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                final String[] c = line.split("\t", -1);
                examples.add(new Example(c[0], "VALID".equals(c[1]), c[2],
                        ValidationContext.builder()
                                .epcisCompliant(Boolean.parseBoolean(c[3]))
                                .validateCheckDigit(Boolean.parseBoolean(c[4]))
                                .gcpLength("-".equals(c[5]) ? null : Integer.valueOf(c[5]))
                                .build(),
                        c[6]));
            }
        }
        return examples;
    }

    static Stream<Example> exampleStream() throws IOException {
        return examples().stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("exampleStream")
    void originalApiHasTheCapability(final Example example) {
        boolean valid;
        try {
            valid = FACTORY.validateIdentifier(example.identifier(), example.context());
        } catch (RuntimeException e) {
            valid = false;
        }
        assertEquals(example.legacyValid(), valid, () -> "original API on " + example);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("exampleStream")
    void ruleEngineHasTheCapability(final Example example) {
        final ValidationResult result = FACTORY.validate(example.identifier(), example.context());
        final String[] expected = example.engine().split(":");
        assertEquals("VALID".equals(expected[0]), result.isValid(), () -> "rule engine on " + example + ": " + result.findings());
        if (expected.length > 1) {
            assertTrue(result.has(FindingCode.valueOf(expected[1])),
                    () -> "rule engine on " + example + " should report " + expected[1] + ": " + result.findings());
        }
    }

    /**
     * The inventory and the examples cover each other: every item of the inventory either has
     * examples here or names the test class that proves it, and no example belongs to an item
     * the inventory does not list.
     */
    @Test
    void everyItemOfTheInventoryIsTested() throws Exception {
        final Set<String> withExamples = new TreeSet<>();
        for (final Example example : examples()) {
            withExamples.add(example.capability());
        }

        final Pattern item = Pattern.compile("^\\|\\s*([A-Z]+-\\d+)\\s*\\|.*\\|\\s*([^|]+?)\\s*\\|\\s*$");
        final Set<String> listed = new TreeSet<>();
        final List<String> problems = new ArrayList<>();
        for (final String line : Files.readAllLines(inventory())) {
            final Matcher m = item.matcher(line);
            if (!m.matches()) {
                continue;
            }
            final String id = m.group(1);
            final String provedBy = m.group(2);
            listed.add(id);
            if (provedBy.contains("capabilities.tsv")) {
                if (!withExamples.contains(id)) {
                    problems.add(id + " claims examples in capabilities.tsv but has none");
                }
            } else {
                final Matcher test = Pattern.compile("`(\\w+Test)`").matcher(provedBy);
                boolean found = false;
                while (test.find()) {
                    found = true;
                    if (!testClassExists(test.group(1))) {
                        problems.add(id + " names a test class that does not exist: " + test.group(1));
                    }
                }
                if (!found) {
                    problems.add(id + " names no test");
                }
            }
        }
        for (final String id : withExamples) {
            if (!listed.contains(id)) {
                problems.add(id + " has examples but is not in the inventory");
            }
        }
        for (final Deviation deviation : Deviation.values()) {
            if (Files.readString(inventory()).indexOf("`" + deviation.name() + "`") < 0) {
                problems.add("deviation " + deviation.name() + " is not explained in the inventory");
            }
        }
        assertTrue(problems.isEmpty(), () -> String.join("\n", problems));
        assertTrue(listed.size() >= 50, "the inventory lost items: " + listed.size());
    }

    private static boolean testClassExists(final String simpleName) {
        for (final String pkg : List.of(
                "io.openepcis.identifiers.tests.compat.",
                "io.openepcis.identifiers.tests.gs1.",
                "io.openepcis.identifiers.tests.core.util.",
                "io.openepcis.identifiers.tests.core.epcis.compliant.",
                "io.openepcis.identifiers.tests.core.epcis.noncompliant.")) {
            try {
                Class.forName(pkg + simpleName);
                return true;
            } catch (ClassNotFoundException e) {
                // next package
            }
        }
        // tests of the Quarkus extension live in another module
        return Files.exists(repositoryFile("validator/quarkus/deployment/src/test/java/io/openepcis/identifiers/validator/deployment/" + simpleName + ".java"));
    }

    private static Path inventory() {
        return repositoryFile("validator/CAPABILITIES.md");
    }

    /** Finds a file of the repository from wherever the build runs the tests. */
    private static Path repositoryFile(final String relative) {
        Path dir = Path.of("").toAbsolutePath();
        while (dir != null) {
            if (Files.exists(dir.resolve(relative))) {
                return dir.resolve(relative);
            }
            dir = dir.getParent();
        }
        return Path.of(relative);
    }
}
