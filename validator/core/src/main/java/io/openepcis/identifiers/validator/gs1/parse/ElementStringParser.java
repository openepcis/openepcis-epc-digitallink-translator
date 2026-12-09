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
import io.openepcis.identifiers.validator.findings.Element;
import io.openepcis.identifiers.validator.findings.ElementRole;
import io.openepcis.identifiers.validator.findings.IdentifierForm;
import io.openepcis.identifiers.validator.gs1.dictionary.AiSpec;
import io.openepcis.identifiers.validator.gs1.dictionary.Gs1SyntaxDictionary;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a GS1 element string, in either of its two written forms:
 * <ul>
 *   <li>bracketed, as printed in human readable interpretation: {@code (01)09521000002159(21)A1}</li>
 *   <li>unbracketed, as a scanner delivers it: {@code 010952100000215921A1}, with the FNC1
 *       separator as GS (0x1D) after a value of variable length, optionally preceded by a
 *       symbology identifier ({@code ]d2}, {@code ]C1}, {@code ]Q3}, {@code ]e0})</li>
 * </ul>
 */
public final class ElementStringParser {

    private static final char GS = 0x1D;
    private static final Pattern BRACKETED_AI = Pattern.compile("\\((\\d{2,4})\\)");
    private static final Pattern SYMBOLOGY_IDENTIFIER = Pattern.compile("^][A-Za-z][0-9A-Za-z]");

    private final Gs1SyntaxDictionary dictionary;

    public ElementStringParser(final Gs1SyntaxDictionary dictionary) {
        this.dictionary = dictionary;
    }

    public static boolean looksLikeElementString(final String identifier) {
        final char first = identifier.charAt(0);
        return first == '(' || first == ']' || first == GS || (first >= '0' && first <= '9');
    }

    public ParsedIdentifier parse(final String identifier) {
        return identifier.charAt(0) == '(' ? parseBracketed(identifier) : parseUnbracketed(identifier);
    }

    private ParsedIdentifier parseBracketed(final String identifier) {
        final List<Element> elements = new ArrayList<>();
        final Matcher ai = BRACKETED_AI.matcher(identifier);
        String current = null;
        int valueStart = 0;
        while (ai.find()) {
            if (current == null && ai.start() != 0) {
                break;
            }
            if (current != null) {
                elements.add(new Element(current, identifier.substring(valueStart, ai.start()), ElementRole.ELEMENT));
            }
            current = ai.group(1);
            valueStart = ai.end();
        }
        if (current == null) {
            return ParsedIdentifier.failed(identifier, IdentifierForm.ELEMENT_STRING,
                    Finding.error(FindingCode.ELEMENT_STRING_MALFORMED, null,
                            "Not a bracketed element string: expected (AI)value, e.g. (01)09521000002159. Got: " + identifier));
        }
        elements.add(new Element(current, identifier.substring(valueStart), ElementRole.ELEMENT));
        return new ParsedIdentifier(identifier, IdentifierForm.ELEMENT_STRING, elements, List.of(), null, identifier);
    }

    private ParsedIdentifier parseUnbracketed(final String identifier) {
        String rest = identifier;
        final Matcher symbology = SYMBOLOGY_IDENTIFIER.matcher(rest);
        if (symbology.find()) {
            rest = rest.substring(symbology.end());
        }
        if (!rest.isEmpty() && rest.charAt(0) == GS) {
            rest = rest.substring(1);
        }
        final List<Element> elements = new ArrayList<>();
        final List<Finding> findings = new ArrayList<>();
        while (!rest.isEmpty()) {
            final Optional<AiSpec> spec = leadingAi(rest);
            if (spec.isEmpty()) {
                if (elements.isEmpty()) {
                    return IdentifierParser.unrecognized(identifier);
                }
                findings.add(Finding.error(FindingCode.ELEMENT_STRING_MALFORMED, null,
                        "No known AI at \"" + abbreviate(rest) + "\". A value of variable length must be closed by the FNC1 separator (GS, 0x1D) before the next AI."));
                break;
            }
            rest = rest.substring(spec.get().ai().length());
            final int separator = rest.indexOf(GS);
            int end = separator < 0 ? rest.length() : separator;
            if (spec.get().fixedLength()) {
                end = Math.min(end, spec.get().maxLength());
            }
            elements.add(new Element(spec.get().ai(), rest.substring(0, end), ElementRole.ELEMENT));
            rest = rest.substring(end);
            if (!rest.isEmpty() && rest.charAt(0) == GS) {
                rest = rest.substring(1);
            }
        }
        if (elements.isEmpty()) {
            return IdentifierParser.unrecognized(identifier);
        }
        return new ParsedIdentifier(identifier, IdentifierForm.ELEMENT_STRING, elements, findings, null, identifier);
    }

    /** No AI is a prefix of another, so the first prefix of 2, 3 or 4 digits the dictionary knows is the AI. */
    private Optional<AiSpec> leadingAi(final String text) {
        for (int length = 2; length <= 4 && length <= text.length(); length++) {
            final Optional<AiSpec> spec = dictionary.find(text.substring(0, length));
            if (spec.isPresent()) {
                return spec;
            }
        }
        return Optional.empty();
    }

    private static String abbreviate(final String text) {
        return text.length() <= 24 ? text : text.substring(0, 24) + "...";
    }
}
