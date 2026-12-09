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
package io.openepcis.identifiers.validator.gs1;

import io.openepcis.core.exception.ValidationException;
import io.openepcis.identifiers.validator.core.util.CheckCharacterPairValidator;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The check character pair of the rule engine against the vectors of GS1's reference linter
 * {@code csumalpha}, and against the original {@link CheckCharacterPairValidator} on the same
 * values: same verdict, same words. This is what lets the original class go later.
 */
@SuppressWarnings("removal") // compares with the original helper on purpose
class CheckCharacterPairTest {

    private static final String[] VALID = {
            "22", "!22", "!!22",
            "1987654Ad4X4bL5ttr2310c2K",
            "12345678901234567890123NT",
            "12345_ABCDEFGHIJKLMCP",
            "12345_NOPQRSTUVWXYZDN",
            "12345_abcdefghijklmN3",
            "12345_nopqrstuvwxyzP2",
            "12345_!\"%&'()*+,-./LC",
            "12345_0123456789:;<=>?62",
            "7907665Bm8v2AB", "97850l6KZm0yCD", "225803106GSpEF", "149512464PM+GH",
            "62577B8fRG7HJK", "515942070CYxLM", "390800494sP6NP", "386830132uO+QR",
            "53395376X1:nST", "957813138Sb6UV", "530790no0qOgWX", "62185314IvwmYZ",
            "23956qk1&dB!23", "794394895ic045", "57453Uq3qA<H67", "0881063PhHvY89",
            "00000!HV",
            "99999zzzzzzzzzzzzzzzzzzT2",
            "12345678901234567890123456789012345678901234567890"
                    + "12345678901234567890123456789012345678901234567HA",
            "zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzz"
                    + "zzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzzUA"
    };

    private static final String[] INVALID = {
            "33", "1987654Ad4X4bL5ttr2310cXK", "1987654Ad4X4bL5ttr2310c2X",
            "12345678901234567890123 T", "12345678901234567890123N ",
            " 2345678901234567890123NT", "123456789 1234567890123NT", "1234567890123456789012 NT",
            "", "2", "12345éNT",
            // 100 characters: one more than the algorithm is defined for
            "1".repeat(98) + "22"
    };

    @Test
    void acceptsTheReferenceVectors() {
        for (final String value : VALID) {
            assertTrue(CheckCharacterPair.isValid(value), value);
            assertNull(CheckCharacterPair.problem(value, "GMN"), value);
            assertEquals(value.substring(value.length() - 2), CheckCharacterPair.of(value.substring(0, value.length() - 2)), value);
        }
    }

    @Test
    void agreesWithTheOriginalValidatorInVerdictAndWords() {
        for (final String[] values : new String[][]{VALID, INVALID}) {
            for (final String value : values) {
                String original = null;
                try {
                    CheckCharacterPairValidator.validate(value, "GMN");
                } catch (ValidationException e) {
                    original = e.getMessage();
                }
                assertEquals(original, CheckCharacterPair.problem(value, "GMN"), value);
            }
        }
        assertFalse(CheckCharacterPair.isValid(null));
        assertThrows(ValidationException.class, () -> CheckCharacterPairValidator.validate(null, "GMN"));
        for (final String value : INVALID) {
            assertFalse(CheckCharacterPair.isValid(value), value);
        }
    }

    @Test
    void computingRefusesWhatCannotCarryAPair() {
        assertThrows(IllegalArgumentException.class, () -> CheckCharacterPair.of(null));
        assertThrows(IllegalArgumentException.class, () -> CheckCharacterPair.of("12 34"));
        assertThrows(IllegalArgumentException.class, () -> CheckCharacterPair.of("1".repeat(98)));
        assertEquals("22", CheckCharacterPair.of(""));
    }
}
