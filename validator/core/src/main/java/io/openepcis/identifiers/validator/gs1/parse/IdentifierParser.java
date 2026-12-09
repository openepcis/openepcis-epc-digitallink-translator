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
import io.openepcis.identifiers.validator.findings.FindingCode;
import io.openepcis.identifiers.validator.findings.IdentifierForm;
import io.openepcis.identifiers.validator.gs1.dictionary.Gs1SyntaxDictionary;

/**
 * The one way in: recognises the syntax of an identifier and hands it to the parser for
 * that syntax. Whatever the syntax, the outcome is the same {@link ParsedIdentifier}.
 */
public final class IdentifierParser {

    private final DigitalLinkParser digitalLinkParser;
    private final EpcUrnParser epcUrnParser;
    private final ElementStringParser elementStringParser;

    public IdentifierParser(final Gs1SyntaxDictionary dictionary) {
        this.digitalLinkParser = new DigitalLinkParser(dictionary);
        this.epcUrnParser = new EpcUrnParser();
        this.elementStringParser = new ElementStringParser(dictionary);
    }

    public ParsedIdentifier parse(final String identifier) {
        if (identifier == null || identifier.isBlank()) {
            return ParsedIdentifier.failed(identifier, IdentifierForm.UNRECOGNIZED,
                    Finding.error(FindingCode.IDENTIFIER_BLANK, null, "No identifier given."));
        }
        if (DigitalLinkParser.looksLikeDigitalLink(identifier)) {
            return digitalLinkParser.parse(identifier);
        }
        if (identifier.regionMatches(true, 0, "urn:", 0, 4)) {
            return epcUrnParser.parse(identifier);
        }
        if (ElementStringParser.looksLikeElementString(identifier)) {
            return elementStringParser.parse(identifier);
        }
        return unrecognized(identifier);
    }

    static ParsedIdentifier unrecognized(final String identifier) {
        return ParsedIdentifier.failed(identifier, IdentifierForm.UNRECOGNIZED,
                Finding.error(FindingCode.IDENTIFIER_FORM_UNRECOGNIZED, null,
                        "Not a GS1 identifier in a known form: expected a GS1 Digital Link URI (https://id.gs1.org/01/...), "
                                + "an EPC URN (urn:epc:id:...) or a GS1 element string ((01)...). Got: " + identifier));
    }
}
