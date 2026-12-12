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
package io.openepcis.digitallink.utils;

import org.apache.commons.lang3.StringUtils;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * @deprecated since 0.9.7, for removal in the next major version. No replacement: only the per-key validators use it; {@code ValidatorFactory.analyzeIdentifier(...)} decodes
 * percent-encoding itself.
 */
@Deprecated(since = "0.9.7", forRemoval = true)
public class Gs1UriEscape {
    // EPC TDS "URI Form" triplets that each stand for ONE logical character. It contains both:
    //   CSET-82 (X): " % & / < > ?   ->  %22 %25 %26 %2F %3C %3E %3F
    //   CPI    (Y): # /             ->  %23 %2F
    private static final Map<String, String> ESCAPES = Map.of("%22", "\"", "%23", "#", "%25", "%", "%26", "&", "%2F", "/", "%3C", "<", "%3E", ">", "%3F", "?");

    // Collapse escape triplets to logical characters, in one pass: "%252F" is "%2F", not "/"
    public static String decode(final String value) {
        // if the value is blank or does not contain any escape triplets, return it as-is
        if (StringUtils.isBlank(value) || !value.contains("%")) {
            return value;
        }
        final StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            final char c = value.charAt(i);
            if (c == '%' && i + 2 < value.length()) {
                final String logical = ESCAPES.get(value.substring(i, i + 3).toUpperCase());
                if (logical != null) {
                    out.append(logical);
                    i += 2;
                    continue;
                }
            }
            out.append(c);
        }
        return out.toString();
    }

    /**
     * The identifier with its values as characters, for validation and length checks: an EPC URN
     * with its TDS triplets collapsed, a Digital Link with every percent-encoding decoded.
     */
    public static String forValidation(final String identifier, final boolean isUrn) {
        return isUrn ? decode(identifier) : decodeAll(identifier);
    }

    /**
     * A value as it stands in an EPC URN, from the value as it stands in a GS1 Digital Link:
     * every percent-encoded character is decoded, then the characters EPC TDS Table I.3.1-1
     * escapes in the URI form are escaped again: {@code " % & / < > ?} and the {@code #} of the
     * CPI set. {@code A%21B} and {@code A!B} both give {@code A!B}; {@code A%2FB} gives {@code A%2FB}.
     */
    public static String toUrnValue(final String dlValue) {
        if (StringUtils.isEmpty(dlValue)) {
            return dlValue;
        }
        final String raw = decodeAll(dlValue);
        final StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            final char c = raw.charAt(i);
            if (URN_ESCAPED.indexOf(c) >= 0) {
                appendTriplet(out, c);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    /**
     * A value as it stands in a GS1 Digital Link, from the value as it stands in an EPC URN: the
     * TDS escape triplets are collapsed, then every character other than a letter, a digit,
     * {@code -}, {@code .} and {@code _} is percent-encoded with upper-case hex, as GS1 Digital
     * Link URI Syntax 1.2 requires for {@code # / % & + , ! ( ) * ' : ; < = > ?} and the double quote.
     */
    public static String toDigitalLinkValue(final String urnValue) {
        if (StringUtils.isEmpty(urnValue)) {
            return urnValue;
        }
        final String raw = decode(urnValue);
        final StringBuilder out = new StringBuilder(raw.length());
        raw.codePoints().forEach(cp -> {
            if (cp < 0x80 && isDigitalLinkPlain((char) cp)) {
                out.append((char) cp);
            } else if (cp < 0x80) {
                appendTriplet(out, (char) cp);
            } else {
                for (final byte b : new String(Character.toChars(cp)).getBytes(StandardCharsets.UTF_8)) {
                    appendTriplet(out, (char) (b & 0xFF));
                }
            }
        });
        return out.toString();
    }

    /**
     * The Digital Link with every key and qualifier value written as GS1 Digital Link URI Syntax
     * requires ({@link #toDigitalLinkValue}). Values already percent-encoded stay as they are.
     */
    public static String toDigitalLinkForm(final String dlUri) {
        return mapPathValues(dlUri, v -> toDigitalLinkValue(toUrnValue(v)));
    }

    /**
     * The Digital Link with every key and qualifier value written as it stands in an EPC URN
     * ({@link #toUrnValue}): the form the converters copy into the URN.
     */
    public static String toUrnForm(final String dlUri) {
        return mapPathValues(dlUri, Gs1UriEscape::toUrnValue);
    }

    /**
     * Raw characters an EPC URN escapes, written as TDS triplets. Characters that never stand
     * in an EPC URN structurally, so a URN that carries them raw is made readable without
     * changing what it names.
     */
    public static String escapeRawInUrn(final String urn) {
        if (StringUtils.isEmpty(urn)) {
            return urn;
        }
        final StringBuilder out = new StringBuilder(urn.length());
        for (int i = 0; i < urn.length(); i++) {
            final char c = urn.charAt(i);
            if (c != '%' && URN_ESCAPED.indexOf(c) >= 0) {
                appendTriplet(out, c);
            } else {
                out.append(c);
            }
        }
        return out.toString();
    }

    // Applies the mapping to the value segments of the path: walking back from the end, every
    // segment that follows a numeric AI segment. A query string and anything before the first
    // AI (scheme, host, a path prefix) stay as they are, as does the path in front of a value
    // that breaks the pairing (a raw "/" inside a value).
    private static String mapPathValues(final String dlUri, final UnaryOperator<String> mapping) {
        if (StringUtils.isEmpty(dlUri)) {
            return dlUri;
        }
        final int schemeEnd = dlUri.indexOf("://");
        final int pathStart = schemeEnd < 0 ? -1 : dlUri.indexOf('/', schemeEnd + 3);
        if (pathStart < 0) {
            return dlUri;
        }
        // A "?" opens the query string only when a key=value pair follows; a raw "?" in a value,
        // which the Digital Link syntax forbids but older senders write, stays part of the path
        final int questionMark = dlUri.indexOf('?', pathStart);
        final int queryStart = questionMark >= 0 && dlUri.indexOf('=', questionMark) >= 0 ? questionMark : -1;
        final String path = queryStart < 0 ? dlUri.substring(pathStart) : dlUri.substring(pathStart, queryStart);
        final String rest = queryStart < 0 ? "" : dlUri.substring(queryStart);
        final String[] segments = path.split("/", -1);
        for (int i = segments.length - 1; i >= 2; i -= 2) {
            if (!AI.matcher(segments[i - 1]).matches() || segments[i].isEmpty()) {
                break;
            }
            segments[i] = mapping.apply(segments[i]);
        }
        return dlUri.substring(0, pathStart) + String.join("/", segments) + rest;
    }

    private static boolean isDigitalLinkPlain(final char c) {
        return (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '.' || c == '_';
    }

    private static void appendTriplet(final StringBuilder out, final char c) {
        out.append('%').append(HEX.charAt((c >> 4) & 0xF)).append(HEX.charAt(c & 0xF));
    }

    private static final String HEX = "0123456789ABCDEF";

    // EPC TDS Table I.3.1-1: the characters the URI form escapes (CSET-82 and the # of CPI)
    private static final String URN_ESCAPED = "\"%&/<>?#";

    private static final Pattern AI = Pattern.compile("\\d{2,4}");

    // Decode ANY %XX triplet: the reading of a GS1 Digital Link value, where every character may be
    // percent-encoded. A run of triplets is read as UTF-8 (RFC 3986 2.5), the encoding
    // toDigitalLinkValue writes, so decoding and encoding are inverse also outside the GS1 set 82.
    // A run that is not valid UTF-8 stays as written. EPC URNs use only the TDS triplets ({@link #decode}).
    public static String decodeAll(final String value) {
        if (StringUtils.isBlank(value) || !value.contains("%")) {
            return value;
        }
        final StringBuilder out = new StringBuilder(value.length());
        int i = 0;
        while (i < value.length()) {
            if (isTriplet(value, i)) {
                final int start = i;
                final java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                while (isTriplet(value, i)) {
                    bytes.write(Integer.parseInt(value.substring(i + 1, i + 3), 16));
                    i += 3;
                }
                try {
                    out.append(StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
                        .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
                        .decode(java.nio.ByteBuffer.wrap(bytes.toByteArray())));
                } catch (java.nio.charset.CharacterCodingException e) {
                    out.append(value, start, i);
                }
            } else {
                out.append(value.charAt(i++));
            }
        }
        return out.toString();
    }

    private static boolean isTriplet(final String value, final int i) {
        return i + 2 < value.length() && value.charAt(i) == '%' && isHex(value.charAt(i + 1)) && isHex(value.charAt(i + 2));
    }

    // True for a hexadecimal digit (both cases), used to recognise a %XX triplet
    private static boolean isHex(final char c) {
        return (c >= '0' && c <= '9') || (c >= 'A' && c <= 'F') || (c >= 'a' && c <= 'f');
    }

    private Gs1UriEscape() {
    }
}
