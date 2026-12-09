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

import java.util.Arrays;

/**
 * The GS1 alphanumeric check character pair (linter {@code csumalpha} of the GS1 Barcode Syntax
 * Dictionary), as carried by AI 8013 (GMN).
 *
 * <p>The data characters are valued by their position in CSET 82, weighted by ascending primes
 * from the right, summed modulo 1021; the 10-bit result is split into two 5-bit halves which
 * index CSET 32. CSET 82 contains {@code I} and {@code O}, CSET 32 does not, and the smallest
 * prime weights the rightmost data character.
 */
public final class CheckCharacterPair {

    /** The longest value, pair included, the algorithm is defined for. */
    public static final int MAX_LENGTH = 99;

    private static final String CSET_32 = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String CSET_82 =
            "!\"%&'()*+,-./0123456789:;<=>?ABCDEFGHIJKLMNOPQRSTUVWXYZ_abcdefghijklmnopqrstuvwxyz";
    private static final int[] CSET_82_VALUES = new int[128];
    private static final int[] PRIMES = firstPrimes(MAX_LENGTH - 2);

    static {
        Arrays.fill(CSET_82_VALUES, -1);
        for (int i = 0; i < CSET_82.length(); i++) {
            CSET_82_VALUES[CSET_82.charAt(i)] = i;
        }
    }

    private CheckCharacterPair() {
    }

    /**
     * The check character pair for the given data characters.
     *
     * @param data the value without its pair, at most {@value #MAX_LENGTH} - 2 characters of CSET 82
     * @return the two check characters
     * @throws IllegalArgumentException when the data is too long or holds a character outside CSET 82
     */
    public static String of(final String data) {
        if (data == null || data.length() > PRIMES.length) {
            throw new IllegalArgumentException("data must be at most " + PRIMES.length + " characters");
        }
        final int invalid = firstInvalidPosition(data, data.length());
        if (invalid >= 0) {
            throw new IllegalArgumentException("character outside CSET 82 at position " + (invalid + 1));
        }
        return compute(data, data.length());
    }

    /** Whether the last two characters of the value are the correct pair for the characters before them. */
    public static boolean isValid(final String value) {
        return problem(value, "value") == null;
    }

    /** What is wrong with the pair of the value, worded with the given name of the element, or null when it is right. */
    static String problem(final String value, final String elementName) {
        if (value == null || value.length() < 2) {
            return String.format("%s is too short to carry a check character pair: %s", elementName, value);
        }
        if (value.length() > MAX_LENGTH) {
            return String.format("%s is too long for the check character pair algorithm (max %d): %s", elementName, MAX_LENGTH, value);
        }
        final int dataLength = value.length() - 2;
        final int invalid = firstInvalidPosition(value, dataLength);
        if (invalid >= 0) {
            return String.format("%s contains a character outside CSET 82 ('%s' at position %d): %s",
                    elementName, value.charAt(invalid), invalid + 1, value);
        }
        final String expected = compute(value, dataLength);
        final String actual = value.substring(dataLength);
        if (!expected.equals(actual)) {
            return String.format("%s has invalid check character pair: expected \"%s\" but found \"%s\" in %s",
                    elementName, expected, actual, value);
        }
        return null;
    }

    private static int firstInvalidPosition(final String value, final int dataLength) {
        for (int pos = 0; pos < dataLength; pos++) {
            final char c = value.charAt(pos);
            if (c >= CSET_82_VALUES.length || CSET_82_VALUES[c] < 0) {
                return pos;
            }
        }
        return -1;
    }

    private static String compute(final String value, final int dataLength) {
        long sum = 0;
        for (int pos = 0; pos < dataLength; pos++) {
            sum += (long) CSET_82_VALUES[value.charAt(pos)] * PRIMES[dataLength - 1 - pos];
        }
        final int checksum = (int) (sum % 1021);
        return "" + CSET_32.charAt(checksum >> 5) + CSET_32.charAt(checksum & 31);
    }

    private static int[] firstPrimes(final int count) {
        final int[] primes = new int[count];
        int found = 0;
        for (int candidate = 2; found < count; candidate++) {
            boolean prime = true;
            for (int i = 0; i < found && primes[i] * primes[i] <= candidate; i++) {
                if (candidate % primes[i] == 0) {
                    prime = false;
                    break;
                }
            }
            if (prime) {
                primes[found++] = candidate;
            }
        }
        return primes;
    }
}
