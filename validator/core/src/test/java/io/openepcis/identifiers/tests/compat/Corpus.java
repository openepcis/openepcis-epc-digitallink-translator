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

import io.openepcis.identifiers.validator.ValidationContext;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The compatibility corpus: every identifier the original test suite asserts on, each
 * with the context it is asserted in, plus the cases added with the findings API.
 *
 * <p>{@code /compat/legacy-golden.tsv} holds, per row, what the original API answered
 * before the rule engine existed. It was recorded once from the unchanged code of the
 * commit this work started from and is never regenerated: it is the contract.
 */
final class Corpus {

    static final String LEGACY_GOLDEN = "/compat/legacy-golden.tsv";
    static final String ENGINE_EXPECTED = "/compat/engine-expected.tsv";
    static final String LEGACY_GOLDEN_URL = "/compat/legacy-golden-url.tsv";

    /** One identifier in one context. Columns: epcisCompliant, validateCheckDigit, gcpLength or "-", identifier. */
    record Case(boolean epcisCompliant, boolean validateCheckDigit, Integer gcpLength, String identifier) {

        ValidationContext context() {
            return ValidationContext.builder()
                    .epcisCompliant(epcisCompliant)
                    .validateCheckDigit(validateCheckDigit)
                    .gcpLength(gcpLength)
                    .build();
        }

        String key() {
            return epcisCompliant + "\t" + validateCheckDigit + "\t" + (gcpLength == null ? "-" : gcpLength) + "\t" + identifier;
        }

        @Override
        public String toString() {
            return "[epcis=" + epcisCompliant + " checkDigit=" + validateCheckDigit + " gcp=" + gcpLength + "] " + identifier;
        }
    }

    /** A corpus row with the remaining columns of its file. */
    record Row(Case input, String[] columns) {
    }

    private Corpus() {
    }

    static List<Row> read(final String resource) {
        final List<Row> rows = new ArrayList<>();
        try (InputStream in = Corpus.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalStateException("missing test resource " + resource);
            }
            final BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    continue;
                }
                final String[] c = line.split("\t", -1);
                final Case input = new Case(Boolean.parseBoolean(c[0]), Boolean.parseBoolean(c[1]),
                        "-".equals(c[2]) ? null : Integer.valueOf(c[2]), c[3]);
                final String[] rest = new String[c.length - 4];
                System.arraycopy(c, 4, rest, 0, rest.length);
                rows.add(new Row(input, rest));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return rows;
    }

    /** How an outcome of the original API is written in the golden file. */
    static String describe(final Throwable e) {
        return escape("throws " + e.getClass().getName() + ": " + e.getMessage());
    }

    static String escape(final String text) {
        return text.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t").replace("\r", "\\r");
    }
}
