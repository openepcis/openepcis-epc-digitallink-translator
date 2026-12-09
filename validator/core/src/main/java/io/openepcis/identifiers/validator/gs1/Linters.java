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

import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The content checks ("linters") the GS1 Barcode Syntax Dictionary attaches to the
 * components of an AI, as far as this library implements them. Each takes the text of one
 * component, already checked for length and character set, and returns what is wrong with
 * it or {@code null}.
 *
 * <p>The check digit ({@code csum}) and the check character pair ({@code csumalpha}) are
 * handled by the engine, because they can be switched off. {@code gcppos1} and
 * {@code gcppos2} mark where the company prefix sits and are used with the GCP length a
 * caller supplies. Linters that need code lists (ISO 3166, ISO 4217, IBAN, coupon codes
 * and the like) are not evaluated: see {@link #NOT_EVALUATED}.
 */
final class Linters {

    static final String CHECK_DIGIT = "csum";
    static final String CHECK_CHARACTER_PAIR = "csumalpha";

    private static final Map<String, Function<String, String>> IMPLEMENTED = Map.ofEntries(
            Map.entry("zero", v -> v.chars().allMatch(c -> c == '0') ? null : "must be 0"),
            Map.entry("nonzero", v -> v.chars().allMatch(c -> c == '0') ? "must not be zero" : null),
            Map.entry("hasnondigit", v -> v.chars().allMatch(Character::isDigit) ? "must contain at least one character that is not a digit" : null),
            Map.entry("nozeroprefix", v -> v.length() > 1 && v.charAt(0) == '0' ? "must not start with a zero" : null),
            Map.entry("yesno", v -> v.equals("0") || v.equals("1") ? null : "must be 0 or 1"),
            Map.entry("pieceoftotal", Linters::pieceOfTotal),
            Map.entry("yymmdd", v -> date(v, 0, false)),
            Map.entry("yymmd0", v -> date(v, 0, true)),
            Map.entry("yyyymmdd", v -> date(v, 2, false)),
            Map.entry("hh", v -> range(v, 0, 23, "hour")),
            Map.entry("mi", v -> range(v, 0, 59, "minute")),
            Map.entry("ss", v -> range(v, 0, 59, "second")),
            Map.entry("hhmi", v -> v.length() != 4 ? "must be HHMM" : first(range(v.substring(0, 2), 0, 23, "hour"), range(v.substring(2), 0, 59, "minute"))));

    /** Dictionary linters this library knows of but does not evaluate. */
    static final Set<String> NOT_EVALUATED = Set.of(
            "iso3166", "iso3166999", "iso3166alpha2", "iso4217", "iso5218", "iban", "couponcode", "couponposoffer",
            "latitude", "longitude", "mediatype", "packagetype", "winding", "importeridx", "posinseqslash", "pcenc", "hyphen");

    private Linters() {
    }

    static boolean isImplemented(final String linter) {
        return IMPLEMENTED.containsKey(linter);
    }

    /** What is wrong with {@code value} by this linter, or {@code null}. Unknown linters find nothing. */
    static String check(final String linter, final String value) {
        final Function<String, String> check = IMPLEMENTED.get(linter);
        return check == null ? null : check.apply(value);
    }

    private static String pieceOfTotal(final String v) {
        if (v.length() % 2 != 0 || !v.chars().allMatch(Character::isDigit)) {
            return "must be piece number and total count of equal length";
        }
        final int piece = Integer.parseInt(v.substring(0, v.length() / 2));
        final int total = Integer.parseInt(v.substring(v.length() / 2));
        if (piece == 0) {
            return "piece number must not be zero";
        }
        if (total == 0) {
            return "total count must not be zero";
        }
        return piece > total ? "piece number " + piece + " exceeds total count " + total : null;
    }

    private static String date(final String v, final int centuryDigits, final boolean dayMayBeZero) {
        if (v.length() != 6 + centuryDigits || !v.chars().allMatch(Character::isDigit)) {
            return "must be a date of " + (6 + centuryDigits) + " digits";
        }
        final int year = Integer.parseInt(v.substring(0, 2 + centuryDigits));
        final int month = Integer.parseInt(v.substring(2 + centuryDigits, 4 + centuryDigits));
        final int day = Integer.parseInt(v.substring(4 + centuryDigits));
        if (month < 1 || month > 12) {
            return "month " + v.substring(2 + centuryDigits, 4 + centuryDigits) + " is not a month";
        }
        if (day == 0) {
            return dayMayBeZero ? null : "day must not be 00";
        }
        // a two-digit year divisible by 4 is a leap year in every century it can stand for here
        final boolean leap = centuryDigits == 0 ? year % 4 == 0 : java.time.Year.isLeap(year);
        final int days = java.time.Month.of(month).length(leap);
        return day > days ? "day " + day + " does not exist in month " + month : null;
    }

    private static String range(final String v, final int min, final int max, final String what) {
        if (v.isEmpty() || !v.chars().allMatch(Character::isDigit)) {
            return what + " must be numeric";
        }
        final int n = Integer.parseInt(v);
        return n < min || n > max ? what + " " + v + " is out of range" : null;
    }

    private static String first(final String a, final String b) {
        return a != null ? a : b;
    }
}
