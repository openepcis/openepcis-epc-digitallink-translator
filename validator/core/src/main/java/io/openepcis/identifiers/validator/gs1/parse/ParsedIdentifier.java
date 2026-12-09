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
package io.openepcis.identifiers.validator.gs1.parse;

import io.openepcis.identifiers.validator.findings.Finding;
import io.openepcis.identifiers.validator.findings.Element;
import io.openepcis.identifiers.validator.findings.IdentifierForm;

import java.util.List;

/**
 * An identifier of any form, reduced to the one model every rule works on: a list of AIs
 * with their plain values.
 *
 * @param identifier the input, unchanged
 * @param form       the syntax it was read as
 * @param elements   AIs and values in the order they stood
 * @param findings   what the parser itself had to object to
 * @param epcScheme  for an EPC URN the scheme name ({@code sgtin}), otherwise {@code null}
 * @param base       for a Digital Link URI the URI without query string and fragment, otherwise the input
 */
public record ParsedIdentifier(
        String identifier,
        IdentifierForm form,
        List<Element> elements,
        List<Finding> findings,
        String epcScheme,
        String base) {

    public ParsedIdentifier {
        elements = List.copyOf(elements);
        findings = List.copyOf(findings);
    }

    static ParsedIdentifier failed(final String identifier, final IdentifierForm form, final Finding finding) {
        return new ParsedIdentifier(identifier, form, List.of(), List.of(finding), null, identifier);
    }
}
