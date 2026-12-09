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

import io.openepcis.digitallink.utils.Gs1CheckDigit;
import io.openepcis.identifiers.validator.findings.Finding;
import io.openepcis.identifiers.validator.findings.FindingCode;
import io.openepcis.identifiers.validator.findings.Element;
import io.openepcis.identifiers.validator.findings.ElementRole;
import io.openepcis.identifiers.validator.findings.IdentifierForm;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.Map.entry;

/**
 * Reads an EPC URN and rebuilds the GS1 element values it stands for, so that the same
 * rules apply as to a Digital Link URI or an element string.
 *
 * <p>Known are the pure identity URNs {@code urn:epc:id:} of the schemes sgtin, sscc, sgln,
 * grai, giai, gsrn, gsrnp, gdti, cpi, sgcn, ginc, gsin, itip, upui and pgln, the class URN
 * {@code urn:epc:class:lgtin:} and the pattern URNs {@code urn:epc:idpat:} with {@code *}
 * for the serial of sgtin, grai, gdti, sgcn, cpi and itip.
 *
 * <p>A URN carries the company prefix and the rest of a key as separate fields and no check
 * digit; the key is put together here and its check digit computed.
 */
public final class EpcUrnParser {

    private static final Pattern URN = Pattern.compile("urn:epc:(id|idpat|class):([a-z]+):(.*)", Pattern.DOTALL);
    private static final Pattern DIGITS = Pattern.compile("\\d*");

    /** How the fields of a scheme turn into AIs. */
    private enum Layout {
        /** gcp.indicator+itemref -> GTIN-14: indicator first, check digit last. */
        GTIN,
        /** gcp.extension+serialref -> SSCC: extension digit first, check digit last. */
        SSCC,
        /** gcp.reference -> numeric key with check digit. */
        NUMERIC,
        /** gcp.reference -> key without check digit, reference of any permitted character. */
        ALPHANUMERIC
    }

    /**
     * @param fields     number of dot-separated fields after the scheme
     * @param keyAi      AI of the key
     * @param keyDigits  digits of company prefix and reference together, 0 when the length varies
     * @param layout     how the key is put together
     * @param keyPrefix  literal put before the key (the leading 0 of a GRAI)
     * @param serial     what the field after the reference is: NONE, an own AI, or APPENDED to the key value
     * @param serialAi   AI of the serial when it is an own AI
     * @param optionalSerial the serial field may be missing (sgln)
     * @param pattern    {@code urn:epc:idpat:} with {@code *} as serial is known for this scheme
     */
    private record Scheme(int fields, String keyAi, int keyDigits, Layout layout, String keyPrefix,
                          Serial serial, String serialAi, boolean optionalSerial, boolean pattern) {
    }

    private enum Serial { NONE, OWN_AI, APPENDED }

    private static final Map<String, Scheme> ID_SCHEMES = Map.ofEntries(
            entry("sgtin", new Scheme(3, "01", 13, Layout.GTIN, "", Serial.OWN_AI, "21", false, true)),
            entry("sscc", new Scheme(2, "00", 17, Layout.SSCC, "", Serial.NONE, null, false, false)),
            entry("sgln", new Scheme(3, "414", 12, Layout.NUMERIC, "", Serial.OWN_AI, "254", false, false)),
            entry("grai", new Scheme(3, "8003", 12, Layout.NUMERIC, "0", Serial.APPENDED, null, false, true)),
            entry("giai", new Scheme(2, "8004", 0, Layout.ALPHANUMERIC, "", Serial.NONE, null, false, false)),
            entry("gsrn", new Scheme(2, "8018", 17, Layout.NUMERIC, "", Serial.NONE, null, false, false)),
            entry("gsrnp", new Scheme(2, "8017", 17, Layout.NUMERIC, "", Serial.NONE, null, false, false)),
            entry("gdti", new Scheme(3, "253", 12, Layout.NUMERIC, "", Serial.APPENDED, null, false, true)),
            entry("cpi", new Scheme(3, "8010", 0, Layout.ALPHANUMERIC, "", Serial.OWN_AI, "8011", false, true)),
            entry("sgcn", new Scheme(3, "255", 12, Layout.NUMERIC, "", Serial.APPENDED, null, false, true)),
            entry("ginc", new Scheme(2, "401", 0, Layout.ALPHANUMERIC, "", Serial.NONE, null, false, false)),
            entry("gsin", new Scheme(2, "402", 16, Layout.NUMERIC, "", Serial.NONE, null, false, false)),
            entry("itip", new Scheme(5, "8006", 13, Layout.GTIN, "", Serial.OWN_AI, "21", false, true)),
            entry("upui", new Scheme(3, "01", 13, Layout.GTIN, "", Serial.OWN_AI, "235", false, false)),
            entry("pgln", new Scheme(2, "417", 12, Layout.NUMERIC, "", Serial.NONE, null, false, false)));

    private static final Scheme LGTIN = new Scheme(3, "01", 13, Layout.GTIN, "", Serial.OWN_AI, "10", false, false);

    /** The EPC schemes this parser knows for {@code urn:epc:id:}. */
    public static java.util.Set<String> identitySchemes() {
        return ID_SCHEMES.keySet();
    }

    public ParsedIdentifier parse(final String identifier) {
        final Matcher urn = URN.matcher(identifier);
        if (!urn.matches()) {
            return failed(identifier, null, FindingCode.URN_SCHEME_UNSUPPORTED,
                    "Not an EPC URN this validator knows: expected urn:epc:id:<scheme>:..., urn:epc:idpat:<scheme>:... or urn:epc:class:lgtin:... Got: " + identifier);
        }
        final String kind = urn.group(1);
        final String name = urn.group(2);
        final Scheme scheme = "class".equals(kind) ? ("lgtin".equals(name) ? LGTIN : null) : ID_SCHEMES.get(name);
        if (scheme == null || ("idpat".equals(kind) && !scheme.pattern())) {
            return failed(identifier, name, FindingCode.URN_SCHEME_UNSUPPORTED,
                    "No EPC scheme \"" + name + "\" for urn:epc:" + kind + ": in this validator. Got: " + identifier);
        }
        final boolean pattern = "idpat".equals(kind);

        final List<String> fields = new ArrayList<>(List.of(urn.group(3).split("\\.", scheme.fields())));
        if (fields.size() == scheme.fields() - 1 && scheme.optionalSerial()) {
            fields.add(null);
        }
        if (fields.size() != scheme.fields()) {
            return failed(identifier, name, FindingCode.URN_MALFORMED,
                    "An EPC URN of scheme " + name + " has " + scheme.fields() + " fields separated by dots, found "
                            + fields.size() + " in: " + identifier);
        }

        final String gcp = fields.get(0);
        if (gcp.length() < 6 || gcp.length() > 12 || !DIGITS.matcher(gcp).matches()) {
            return failed(identifier, name, FindingCode.URN_GCP_INVALID,
                    "The GS1 Company Prefix of an EPC URN is 6 to 12 digits, found \"" + gcp + "\" in: " + identifier);
        }

        final String reference = fields.get(1);
        final StringBuilder key = new StringBuilder(scheme.keyPrefix());
        if (scheme.layout() == Layout.ALPHANUMERIC) {
            final String plain = unescape(reference);
            if (plain == null) {
                return failed(identifier, name, FindingCode.URN_MALFORMED, "Broken escape in \"" + reference + "\" of: " + identifier);
            }
            if (plain.isEmpty()) {
                return failed(identifier, name, FindingCode.URN_MALFORMED,
                        "The field after the company prefix is empty in: " + identifier);
            }
            key.append(gcp).append(plain);
        } else {
            if (!DIGITS.matcher(reference).matches() || gcp.length() + reference.length() != scheme.keyDigits()) {
                return failed(identifier, name, FindingCode.URN_KEY_LENGTH,
                        "Company prefix and the field after it must be numeric and " + scheme.keyDigits()
                                + " digits together for scheme " + name + ", found " + gcp.length() + " + " + reference.length()
                                + " in: " + identifier);
            }
            final String body = switch (scheme.layout()) {
                case GTIN, SSCC -> {
                    if (reference.isEmpty()) {
                        yield null;
                    }
                    yield reference.charAt(0) + gcp + reference.substring(1);
                }
                default -> gcp + reference;
            };
            if (body == null) {
                return failed(identifier, name, FindingCode.URN_KEY_LENGTH,
                        "The field after the company prefix must hold at least the leading indicator or extension digit in: " + identifier);
            }
            // the check digit covers the literal prefix as well (a leading zero does not change it)
            key.append(body).append(Gs1CheckDigit.of(scheme.keyPrefix() + body));
        }

        final List<Element> elements = new ArrayList<>();
        final List<Finding> findings = new ArrayList<>();
        int next = 2;
        if ("itip".equals(name)) {
            // piece and total are part of the AI 8006 value
            key.append(fields.get(2)).append(fields.get(3));
            next = 4;
        }

        String serial = scheme.serial() == Serial.NONE ? null : fields.get(next);
        if (scheme.serial() != Serial.NONE) {
            if (pattern) {
                if (!"*".equals(serial)) {
                    return failed(identifier, name, FindingCode.URN_MALFORMED,
                            "A pattern URN urn:epc:idpat:" + name + ": ends in .* in place of the serial, found \"" + serial + "\" in: " + identifier);
                }
                serial = null;
            } else if (serial != null) {
                final String plain = unescape(serial);
                if (plain == null) {
                    return failed(identifier, name, FindingCode.URN_MALFORMED, "Broken escape in \"" + serial + "\" of: " + identifier);
                }
                serial = plain;
            }
        }

        if (scheme.serial() == Serial.APPENDED && serial != null) {
            key.append(serial);
        }
        elements.add(new Element(scheme.keyAi(), key.toString(), ElementRole.PRIMARY_KEY));
        if (scheme.serial() == Serial.OWN_AI && serial != null) {
            // an SGLN without extension is written with extension 0
            if (!("sgln".equals(name) && "0".equals(serial))) {
                elements.add(new Element(scheme.serialAi(), serial, ElementRole.KEY_QUALIFIER));
            }
        }
        return new ParsedIdentifier(identifier, IdentifierForm.EPC_URN, elements, findings, name, identifier);
    }

    private static ParsedIdentifier failed(final String identifier, final String scheme, final FindingCode code, final String message) {
        return new ParsedIdentifier(identifier, IdentifierForm.EPC_URN, List.of(), List.of(Finding.error(code, null, message)), scheme, identifier);
    }

    /** Resolves the {@code %XX} escapes of a URN field; {@code null} when one is broken. */
    private static String unescape(final String field) {
        return DigitalLinkParser.percentDecode(field);
    }
}
