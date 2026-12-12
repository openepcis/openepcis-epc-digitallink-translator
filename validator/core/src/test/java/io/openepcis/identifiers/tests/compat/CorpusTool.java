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
import io.openepcis.identifiers.validator.ValidatorFactory;
import io.openepcis.identifiers.validator.findings.Finding;
import io.openepcis.identifiers.validator.findings.ValidationResult;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Rewrites {@code engine-expected.tsv} from what the rule engine answers today, row for row
 * of {@code legacy-golden.tsv}. Run it after a deliberate change of the engine and review
 * the diff; it refuses to write when a disagreement with the original API has no reason in
 * {@link Deviation}.
 *
 * <pre>java ... io.openepcis.identifiers.tests.compat.CorpusTool validator/core/src/test/resources/compat/engine-expected.tsv</pre>
 *
 * It never touches {@code legacy-golden.tsv}.
 */
public final class CorpusTool {

    private CorpusTool() {
    }

    public static void main(final String[] args) throws IOException {
        final ValidatorFactory factory = new ValidatorFactory(new GS1DigitalLinkNormalizer(), DefaultGCPLengthProvider.getInstance());
        final List<String> lines = new ArrayList<>();
        for (final Corpus.Row row : Corpus.read(Corpus.LEGACY_GOLDEN)) {
            final ValidationResult result = factory.analyzeIdentifier(row.input().identifier(), row.input().context());
            lines.add(row.input().key() + "\t" + expected(row.input(), result, "true".equals(row.columns()[0])));
        }
        Files.write(Path.of(args[0]), lines);
        System.out.println(lines.size() + " rows written to " + args[0]);
    }

    /** Columns: VALID or INVALID, error codes, warning codes, reason for disagreeing with the original API or "-". */
    static String expected(final Corpus.Case input, final ValidationResult result, final boolean legacyValid) {
        String deviation = "-";
        if (result.isValid() != legacyValid) {
            final Deviation reason = Deviation.of(input, result);
            if (reason == null) {
                throw new IllegalStateException("Unexplained disagreement with the original API (original says "
                        + (legacyValid ? "valid" : "invalid") + ") on " + input + ": " + result.findings());
            }
            deviation = reason.name();
        }
        return (result.isValid() ? "VALID" : "INVALID")
                + "\t" + codes(result.errors())
                + "\t" + codes(result.warnings())
                + "\t" + deviation;
    }

    private static String codes(final List<Finding> findings) {
        return findings.isEmpty() ? "-" : findings.stream().map(f -> f.code().name()).distinct().collect(Collectors.joining(","));
    }
}
