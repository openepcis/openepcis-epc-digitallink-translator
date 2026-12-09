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
 * The documents a {@link Finding} may cite. A finding names a source only when the rule
 * behind it was read from that document; rules that are a convention of this library
 * (for example which Digital Link shapes have an EPC URN counterpart here) cite nothing.
 */
public final class Sources {

    /** The data file every AI format, check, pairing and Digital Link role in this module is read from. */
    public static final String SYNTAX_DICTIONARY = "GS1 Barcode Syntax Dictionary, release 2026-01-27";

    /** Data attributes of a Digital Link URI, and the exclusion of AI 03 and AI 8014. */
    public static final String DIGITAL_LINK_URI_SYNTAX_4_10 = "GS1 Digital Link URI Syntax 1.7.0, section 4.10";

    /** Scope of the Master UDI-DI restricted application (MtO GTIN, HIDRI). */
    public static final String GENERAL_SPECIFICATIONS_2_6_17 = "GS1 General Specifications, section 2.6.17";

    /** Invalid pairs of element strings (GSCN 25-306). */
    public static final String GENERAL_SPECIFICATIONS_4_13_1 = "GS1 General Specifications, section 4.13.1 (GSCN 25-306)";

    private Sources() {
    }
}
