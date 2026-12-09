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

/** The syntaxes a GS1 identifier can arrive in. */
public enum IdentifierForm {
    /** {@code https://id.gs1.org/01/09521000002159/21/A1} */
    DIGITAL_LINK,
    /** {@code urn:epc:id:sgtin:9521000.000215.A1}, also {@code urn:epc:idpat:} and {@code urn:epc:class:} */
    EPC_URN,
    /** {@code (01)09521000002159(21)A1}, or the same without brackets and FNC1 (GS) as separator */
    ELEMENT_STRING,
    UNRECOGNIZED
}
