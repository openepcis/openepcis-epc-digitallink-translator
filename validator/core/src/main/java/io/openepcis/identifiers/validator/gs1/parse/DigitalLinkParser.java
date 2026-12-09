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
import io.openepcis.identifiers.validator.gs1.dictionary.Gs1SyntaxDictionary;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads an uncompressed GS1 Digital Link URI: an optional custom path, then the primary
 * key and its value, then key qualifiers in pairs, then data attributes in the query.
 *
 * <p>The primary key is the rightmost path segment that is a Digital Link primary key and
 * leaves an even number of segments behind it, so a custom path such as
 * {@code /shop/2024/01/09521000002159} is no obstacle. Where no primary key is found, the
 * leftmost AI-like segment in such a position is taken as the attempted key, so that the
 * rules can say what is wrong with it.
 */
public final class DigitalLinkParser {

    private static final Pattern URI = Pattern.compile("(?i)(https?)://([^/?#]+)(/[^?#]*)?(\\?[^#]*)?(#.*)?");
    private static final Pattern AI = Pattern.compile("\\d{2,4}");

    private final Gs1SyntaxDictionary dictionary;

    public DigitalLinkParser(final Gs1SyntaxDictionary dictionary) {
        this.dictionary = dictionary;
    }

    public static boolean looksLikeDigitalLink(final String identifier) {
        return identifier.regionMatches(true, 0, "http://", 0, 7) || identifier.regionMatches(true, 0, "https://", 0, 8);
    }

    public ParsedIdentifier parse(final String identifier) {
        final Matcher uri = URI.matcher(identifier);
        if (!uri.matches() || identifier.chars().anyMatch(c -> c <= ' ' || c == 0x7F)) {
            return ParsedIdentifier.failed(identifier, IdentifierForm.DIGITAL_LINK,
                    Finding.error(FindingCode.DL_MALFORMED_URI, null,
                            "Not a well-formed http(s) URI: " + identifier));
        }
        final String path = uri.group(3) == null ? "" : uri.group(3);
        final String query = uri.group(4) == null ? "" : uri.group(4).substring(1);
        final String base = identifier.substring(0, uri.start(4) >= 0 ? uri.start(4) : (uri.start(5) >= 0 ? uri.start(5) : identifier.length()));

        final List<Finding> findings = new ArrayList<>();
        final List<Element> elements = new ArrayList<>();

        final String[] segments = path.isEmpty() ? new String[0] : path.substring(1).split("/", -1);
        final int key = keyIndex(segments);
        if (key < 0) {
            findings.add(Finding.error(FindingCode.DL_NO_PRIMARY_KEY, null,
                    "The path holds no GS1 primary key followed by its value (expected e.g. /01/09521000002159): " + identifier));
        } else {
            for (int i = key; i + 1 < segments.length; i += 2) {
                final String value = percentDecode(segments[i + 1]);
                if (value == null) {
                    findings.add(Finding.error(FindingCode.DL_MALFORMED_URI, segments[i],
                            "Broken percent-encoding in the value of AI " + segments[i] + ": " + segments[i + 1]));
                    continue;
                }
                elements.add(new Element(segments[i], value, i == key ? ElementRole.PRIMARY_KEY : ElementRole.KEY_QUALIFIER));
            }
        }

        if (!query.isEmpty()) {
            for (final String pair : query.split("&")) {
                final int eq = pair.indexOf('=');
                final String name = eq < 0 ? pair : pair.substring(0, eq);
                if (!AI.matcher(name).matches()) {
                    continue; // linkType and other non-GS1 parameters are none of our business
                }
                final String raw = eq < 0 ? "" : pair.substring(eq + 1);
                final String value = percentDecode(raw);
                if (value == null) {
                    findings.add(Finding.error(FindingCode.DL_MALFORMED_URI, name,
                            "Broken percent-encoding in the value of AI " + name + ": " + raw));
                    continue;
                }
                elements.add(new Element(name, value, ElementRole.DATA_ATTRIBUTE));
            }
        }
        return new ParsedIdentifier(identifier, IdentifierForm.DIGITAL_LINK, elements, findings, null, base);
    }

    /** Index of the segment holding the primary key AI, or -1. */
    private int keyIndex(final String[] segments) {
        for (int i = segments.length - 2; i >= 0; i--) {
            if ((segments.length - i) % 2 == 0 && dictionary.digitalLinkPrimaryKeys().contains(segments[i])) {
                return i;
            }
        }
        for (int i = 0; i + 1 < segments.length; i++) {
            if ((segments.length - i) % 2 == 0 && AI.matcher(segments[i]).matches()) {
                return i;
            }
        }
        return -1;
    }

    /** Resolves {@code %XX} as UTF-8; {@code null} when an escape is broken. A plus sign stays a plus sign. */
    static String percentDecode(final String text) {
        if (text.indexOf('%') < 0) {
            return text;
        }
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream(text.length());
        for (int i = 0; i < text.length(); i++) {
            final char c = text.charAt(i);
            if (c != '%') {
                final byte[] encoded = String.valueOf(c).getBytes(StandardCharsets.UTF_8);
                bytes.write(encoded, 0, encoded.length);
                continue;
            }
            if (i + 2 >= text.length()) {
                return null;
            }
            final int high = Character.digit(text.charAt(i + 1), 16);
            final int low = Character.digit(text.charAt(i + 2), 16);
            if (high < 0 || low < 0) {
                return null;
            }
            bytes.write((high << 4) | low);
            i += 2;
        }
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
