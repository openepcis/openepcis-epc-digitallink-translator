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
package io.openepcis.identifiers.validator.findings;

/**
 * The stable machine codes of validation findings. Callers branch on these, never on the
 * message text. A code is never renamed or reused; new ones may be added.
 */
public enum FindingCode {

    // --- input as a whole ---------------------------------------------------------------
    /** Nothing to validate: null or blank. */
    IDENTIFIER_BLANK,
    /** Neither a Digital Link URI, an EPC URN nor a GS1 element string. */
    IDENTIFIER_FORM_UNRECOGNIZED,

    // --- GS1 Digital Link URI -----------------------------------------------------------
    /** Not parseable as an http(s) URI, or a path/query part is broken (e.g. bad percent-encoding). */
    DL_MALFORMED_URI,
    /** The path holds no AI/value pair at all. */
    DL_NO_PRIMARY_KEY,
    /** The AI in key position is not a Digital Link primary key. */
    DL_NOT_A_PRIMARY_KEY,
    /** The AI has no place in a Digital Link URI, neither as key, key qualifier nor data attribute. */
    DL_AI_NOT_PERMITTED,
    /** The AI is not permitted as a data attribute (query string), e.g. a key qualifier that belongs in the path. */
    DL_ATTRIBUTE_NOT_PERMITTED,
    /** The AI is not a key qualifier of this primary key. */
    DL_QUALIFIER_NOT_ALLOWED,
    /** Key qualifiers are repeated, out of order, or mix alternative sequences. */
    DL_QUALIFIER_ORDER,
    /** Valid link, but the query string carries GS1 data attributes, which are not part of an EPCIS identifier. */
    DL_QUERY_DATA_ATTRIBUTES,
    /** Valid link, but the query string carries other parameters (linkType and the like), which are not part of an EPCIS identifier. */
    DL_QUERY_PARAMETERS,

    // --- EPC URN ------------------------------------------------------------------------
    /** An {@code urn:epc:} URN of a scheme, or a form of a scheme, this validator does not know. */
    URN_SCHEME_UNSUPPORTED,
    /** Wrong number of fields, an empty field, or a broken escape. */
    URN_MALFORMED,
    /** The company prefix is not 6 to 12 digits. */
    URN_GCP_INVALID,
    /** Company prefix and reference do not add up to the length of the key, or the reference is not numeric. */
    URN_KEY_LENGTH,

    // --- GS1 element string -------------------------------------------------------------
    /** The element string cannot be split into AIs and values. */
    ELEMENT_STRING_MALFORMED,

    // --- one AI and its value -----------------------------------------------------------
    /** The AI is not in the GS1 Barcode Syntax Dictionary. */
    AI_UNKNOWN,
    /** The value is shorter or longer than the AI allows. */
    AI_VALUE_LENGTH,
    /** The value holds a character outside the character set of the AI. */
    AI_VALUE_CHARSET,
    /** The value breaks a content rule of the AI (a date, a leading zero, piece-of-total and the like). */
    AI_VALUE_FORMAT,
    /** The GS1 mod-10 check digit is wrong. */
    CHECK_DIGIT_INVALID,
    /** The check character pair (GMN, HIDRI) is wrong. */
    CHECK_CHARACTER_PAIR_INVALID,

    // --- AIs in combination -------------------------------------------------------------
    /** Two AIs that must not be used together. */
    AI_PAIR_EXCLUDED,
    /** An AI that is only meaningful together with another AI, which is absent from this identifier. */
    AI_REQUIRED_ASSOCIATION_MISSING,

    // --- GS1 Company Prefix length supplied by the caller -------------------------------
    /** The supplied GCP length is not between 6 and 12. */
    GCP_LENGTH_OUT_OF_RANGE,
    /** Warning: the key is shorter than the supplied GCP length, or not numeric where its company prefix would sit. */
    GCP_PREFIX_INVALID,

    // --- EPCIS --------------------------------------------------------------------------
    /** A valid GS1 identifier that has no EPC form and therefore cannot be used as an EPCIS identifier. */
    EPCIS_NOT_AN_EPC_FORM
}
