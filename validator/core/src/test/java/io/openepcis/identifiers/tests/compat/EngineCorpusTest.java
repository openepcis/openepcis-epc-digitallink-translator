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
import io.openepcis.identifiers.validator.findings.ValidationResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The original API and the rule engine on the same inputs.
 *
 * <p>For every row of the corpus the engine must (1) answer what
 * {@code /compat/engine-expected.tsv} records, down to the finding codes, and (2) agree
 * with the original API on valid or invalid, unless the disagreement falls under one of the
 * reasons in {@link Deviation} and that reason demonstrably applies to the row.
 */
class EngineCorpusTest {

    private static final ValidatorFactory FACTORY =
            new ValidatorFactory(new GS1DigitalLinkNormalizer(), DefaultGCPLengthProvider.getInstance());

    private static final Map<String, Boolean> LEGACY_VALID = new HashMap<>();

    static {
        for (final Corpus.Row row : Corpus.read(Corpus.LEGACY_GOLDEN)) {
            LEGACY_VALID.put(row.input().key(), "true".equals(row.columns()[0]));
        }
    }

    static Stream<Corpus.Row> rows() {
        return Corpus.read(Corpus.ENGINE_EXPECTED).stream();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rows")
    void engineAnswersAsRecordedAndEveryDisagreementHasAReason(final Corpus.Row row) {
        final Boolean legacyValid = LEGACY_VALID.get(row.input().key());
        assertTrue(legacyValid != null, () -> "row is not in the legacy golden file: " + row.input());

        final ValidationResult result = FACTORY.analyzeIdentifier(row.input().identifier(), row.input().context());
        // throws when the two disagree without a reason
        final String actual = CorpusTool.expected(row.input(), result, legacyValid);
        assertEquals(String.join("\t", row.columns()), actual, () -> "engine changed its answer for " + row.input() + ": " + result.findings());

        if (result.isValid() == legacyValid) {
            assertEquals("-", row.columns()[3], "no reason to record where both agree");
        } else {
            assertTrue(Deviation.valueOf(row.columns()[3]).applies(row.input(), result),
                    () -> "the recorded reason does not apply to " + row.input());
        }
    }

    /** Both files cover the same rows, so nothing of the original corpus escapes the comparison. */
    @Test
    void theEngineIsComparedOnEveryRowOfTheLegacyCorpus() {
        final List<Corpus.Row> engine = Corpus.read(Corpus.ENGINE_EXPECTED);
        assertEquals(LEGACY_VALID.size(), engine.size());
        assertTrue(engine.stream().allMatch(row -> LEGACY_VALID.containsKey(row.input().key())));
        assertTrue(engine.size() >= 1900, "the corpus shrank");
    }

    /** The agreement in numbers; fails when it drops, so a new disagreement cannot slip in as "just another deviation". */
    @Test
    void agreementDoesNotDrop() {
        final Map<Deviation, Integer> byReason = new EnumMap<>(Deviation.class);
        int agree = 0;
        for (final Corpus.Row row : Corpus.read(Corpus.ENGINE_EXPECTED)) {
            if ("-".equals(row.columns()[3])) {
                agree++;
            } else {
                byReason.merge(Deviation.valueOf(row.columns()[3]), 1, Integer::sum);
            }
        }
        System.out.println("[corpus] original API and rule engine agree on " + agree + " rows, differ by reason: " + byReason);
        assertTrue(agree >= AGREEING_ROWS, "agreement dropped to " + agree);
    }

    /** Rows on which both answer the same today. */
    private static final int AGREEING_ROWS = 1584;
}
