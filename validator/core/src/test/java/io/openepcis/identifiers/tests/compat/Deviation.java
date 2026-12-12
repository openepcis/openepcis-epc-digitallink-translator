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

import io.openepcis.identifiers.validator.findings.FindingCode;
import io.openepcis.identifiers.validator.findings.ValidationResult;
import io.openepcis.identifiers.validator.findings.ElementRole;
import io.openepcis.identifiers.validator.findings.IdentifierForm;

import java.util.Set;
import java.util.function.BiPredicate;

/**
 * The reasons for which the rule engine ({@code ValidatorFactory.analyzeIdentifier}) may answer
 * differently from the original API ({@code ValidatorFactory.validateIdentifier}) on the
 * same input. Every row of the corpus on which the two disagree must fall under one of
 * these, and the reason must demonstrably apply to it; anything else fails the build.
 *
 * <p>The same list, with its justification, is in {@code validator/CAPABILITIES.md}.
 */
enum Deviation {

    // ---- the engine accepts what the original API refuses --------------------------------
    /** A GS1 element string: a form the original API does not read at all. */
    ELEMENT_STRING_IS_READ(true, (c, r) -> r.form() == IdentifierForm.ELEMENT_STRING),
    /** http/https in capitals: a URI scheme is case-insensitive. */
    URI_SCHEME_CASE(true, (c, r) -> r.form() == IdentifierForm.DIGITAL_LINK && !c.identifier().startsWith("http")),
    /** The original API cannot validate a Digital Link URI without a GCP length; the engine does not need one. */
    GCP_LENGTH_NOT_REQUIRED(true, (c, r) -> r.form() == IdentifierForm.DIGITAL_LINK && c.gcpLength() == null),
    /** A GCP length that does not fit the key is a warning, not an error: the identifier is not at fault. */
    GCP_FIT_IS_A_WARNING(true, (c, r) -> r.has(FindingCode.GCP_PREFIX_INVALID)),
    /** Data attributes in the query string the original API has no validator for; valid by the dictionary, a warning in EPCIS mode. */
    QUERY_ATTRIBUTES_ARE_READ(true, (c, r) -> r.elements().stream().anyMatch(e -> e.role() == ElementRole.DATA_ATTRIBUTE)),
    /** Query parameters that are no GS1 AI (linkType), which the original API takes for part of the value or refuses. */
    OTHER_QUERY_PARAMETERS(true, (c, r) -> r.form() == IdentifierForm.DIGITAL_LINK && c.identifier().contains("?")),
    /** A key qualifier the dictionary allows and the original API does not know (414 or 8004 with 7040, 415 with 8020, 8017/8018 with 8019). */
    DICTIONARY_QUALIFIER(true, (c, r) -> r.elements().stream()
            .anyMatch(e -> e.role() == ElementRole.KEY_QUALIFIER && Set.of("7040", "8019", "8020").contains(e.ai()))),

    // ---- the engine refuses what the original API accepts --------------------------------
    /** A content rule of the dictionary the original API does not apply: leading zero of a GRAI, piece of total, no zero prefix. */
    VALUE_FORMAT(false, (c, r) -> r.has(FindingCode.AI_VALUE_FORMAT)),
    /** A check digit the original API does not verify for this key. */
    CHECK_DIGIT(false, (c, r) -> r.has(FindingCode.CHECK_DIGIT_INVALID)),
    /** Qualifiers out of order, repeated, mixed or not belonging to the key. */
    QUALIFIER_RULES(false, (c, r) -> r.has(FindingCode.DL_QUALIFIER_ORDER) || r.has(FindingCode.DL_QUALIFIER_NOT_ALLOWED)
            || r.has(FindingCode.AI_PAIR_EXCLUDED)),
    /** An empty field in an EPC URN. */
    URN_EMPTY_FIELD(false, (c, r) -> r.form() == IdentifierForm.EPC_URN && c.identifier().contains("..")),
    /**
     * Reserved characters written literally instead of percent-encoded: a stray {@code %}, or
     * {@code /}, {@code ?}, {@code #} inside a value of a Digital Link URI.
     */
    PERCENT_ENCODING(false, (c, r) -> r.has(FindingCode.DL_MALFORMED_URI) || r.has(FindingCode.DL_NO_PRIMARY_KEY)
            || r.has(FindingCode.URN_MALFORMED)),
    /** Accepted by the original API in EPCIS mode only because a pattern is loose; it has no EPC form. */
    EPC_FORM(false, (c, r) -> r.has(FindingCode.EPCIS_NOT_AN_EPC_FORM));

    private final boolean engineAccepts;
    private final BiPredicate<Corpus.Case, ValidationResult> applies;

    Deviation(final boolean engineAccepts, final BiPredicate<Corpus.Case, ValidationResult> applies) {
        this.engineAccepts = engineAccepts;
        this.applies = applies;
    }

    boolean applies(final Corpus.Case input, final ValidationResult result) {
        return result.isValid() == engineAccepts && applies.test(input, result);
    }

    /** The first reason that applies, or {@code null} when the disagreement is unexplained. */
    static Deviation of(final Corpus.Case input, final ValidationResult result) {
        for (final Deviation deviation : values()) {
            if (deviation.applies(input, result)) {
                return deviation;
            }
        }
        return null;
    }
}
