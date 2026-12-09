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
package io.openepcis.identifiers.validator.gs1;

import io.openepcis.core.exception.ValidationException;
import io.openepcis.digitallink.utils.Gs1CheckDigit;
import io.openepcis.identifiers.validator.ValidationContext;
import io.openepcis.identifiers.validator.core.util.CheckCharacterPairValidator;
import io.openepcis.identifiers.validator.findings.Element;
import io.openepcis.identifiers.validator.findings.ElementRole;
import io.openepcis.identifiers.validator.findings.Finding;
import io.openepcis.identifiers.validator.findings.FindingCode;
import io.openepcis.identifiers.validator.findings.IdentifierForm;
import io.openepcis.identifiers.validator.findings.Severity;
import io.openepcis.identifiers.validator.findings.Sources;
import io.openepcis.identifiers.validator.findings.ValidationResult;
import io.openepcis.identifiers.validator.gs1.dictionary.AiComponent;
import io.openepcis.identifiers.validator.gs1.dictionary.AiSpec;
import io.openepcis.identifiers.validator.gs1.dictionary.Gs1SyntaxDictionary;
import io.openepcis.identifiers.validator.gs1.parse.IdentifierParser;
import io.openepcis.identifiers.validator.gs1.parse.ParsedIdentifier;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The rule engine: validates a GS1 identifier in any of its forms against the GS1 Barcode
 * Syntax Dictionary and reports everything it finds as {@link Finding}s.
 *
 * <p>One path for every input: {@link IdentifierParser} reduces a Digital Link URI, an EPC
 * URN or an element string to AIs with plain values, and the same rules then apply to all
 * of them: the format of each value, check digits, AI pairings, the roles an AI may take
 * in a Digital Link URI, the GCP length a caller supplies and, when asked for, whether the
 * identifier has an EPC form.
 *
 * <p>Instances are immutable and thread-safe. Validation never throws for bad input.
 */
public final class Gs1IdentifierValidator {

    /**
     * Party GLNs that are no Digital Link primary key in the Syntax Dictionary but which
     * {@code ValidatorFactory} has always validated as one ({@code PartyRoleGlnValidator}).
     */
    public static final Set<String> PARTY_GLN_KEYS = Set.of("410", "411", "412", "413");

    /**
     * The shapes of a Digital Link URI that have an EPC URN counterpart in this library:
     * primary key AI to the qualifier lists it may carry.
     */
    private static final Map<String, List<List<String>>> EPC_FORMS = Map.ofEntries(
            Map.entry("00", List.of(List.of())),
            Map.entry("01", List.of(List.of(), List.of("21"), List.of("10"), List.of("235"))),
            Map.entry("253", List.of(List.of())),
            Map.entry("255", List.of(List.of())),
            Map.entry("401", List.of(List.of())),
            Map.entry("402", List.of(List.of())),
            Map.entry("414", List.of(List.of(), List.of("254"))),
            Map.entry("417", List.of(List.of())),
            Map.entry("8003", List.of(List.of())),
            Map.entry("8004", List.of(List.of())),
            Map.entry("8006", List.of(List.of(), List.of("21"))),
            Map.entry("8010", List.of(List.of(), List.of("8011"))),
            Map.entry("8017", List.of(List.of())),
            Map.entry("8018", List.of(List.of())));

    private static final String MUDI_NOT_IN_DL = " is defined for the Master UDI-DI (M-UDI-DI) restricted application "
            + "and is not permitted in a GS1 Digital Link URI, neither as key nor as data attribute.";

    private static final Map<String, String> MUDI_MESSAGES = Map.of(
            "03", "AI 03 (Made-to-Order GTIN)" + MUDI_NOT_IN_DL
                    + " Scope: EU MDR registration in EUDAMED of highly individualised devices, i.e. contact lenses, "
                    + "spectacle frames, spectacle lenses and ready-to-wear reading spectacles. The MtO GTIN is the MUDI-DI "
                    + "and is used together with a compound key element such as lot (10) or serial (21); it is carried as "
                    + "element string (03) in a barcode, e.g. GS1 DataMatrix. Invalid pairs: the same GTIN value with AI 01 "
                    + "and AI 03, and AI 03 with 02, 235, 7240 or 8006. A Made-to-Stock item keeps its GTIN with AI 01 "
                    + "(https://id.gs1.org/01/...).",
            "8014", "AI 8014 (HIDRI, Highly Individualised Device Registration Identifier)" + MUDI_NOT_IN_DL
                    + " HIDRI is the MUDI-DI for EUDAMED registration of Made-to-Stock contact lenses, spectacle frames, "
                    + "spectacle lenses and ready-to-wear reading spectacles and never identifies a trade item; the item "
                    + "itself keeps its GTIN with AI 01.");

    private final Gs1SyntaxDictionary dictionary;
    private final IdentifierParser parser;
    private final Set<String> toleratedPrimaryKeys;

    private Gs1IdentifierValidator(final Gs1SyntaxDictionary dictionary, final Set<String> toleratedPrimaryKeys) {
        this.dictionary = dictionary;
        this.parser = new IdentifierParser(dictionary);
        this.toleratedPrimaryKeys = Set.copyOf(toleratedPrimaryKeys);
    }

    /** By the book: only the Digital Link primary keys of the Syntax Dictionary are accepted as key. */
    public static Gs1IdentifierValidator strict() {
        return new Gs1IdentifierValidator(Gs1SyntaxDictionary.bundled(), Set.of());
    }

    /**
     * As {@link #strict()}, but the AIs in {@code toleratedPrimaryKeys} in key position of a
     * Digital Link URI are reported as a warning instead of an error.
     */
    public static Gs1IdentifierValidator tolerating(final Set<String> toleratedPrimaryKeys) {
        return new Gs1IdentifierValidator(Gs1SyntaxDictionary.bundled(), toleratedPrimaryKeys);
    }

    /** As {@link #tolerating(Set)}, on a dictionary of the caller's choice, e.g. a newer release. */
    public static Gs1IdentifierValidator of(final Gs1SyntaxDictionary dictionary, final Set<String> toleratedPrimaryKeys) {
        return new Gs1IdentifierValidator(dictionary, toleratedPrimaryKeys);
    }

    public Gs1SyntaxDictionary dictionary() {
        return dictionary;
    }

    /** Validates with {@link ValidationContext#defaultContext()}: as an EPCIS identifier, check digits included. */
    public ValidationResult validate(final String identifier) {
        return validate(identifier, ValidationContext.defaultContext());
    }

    /**
     * Validates one identifier.
     *
     * @param context {@code epcisCompliant}: also require an EPC form and warn about data attributes;
     *                {@code validateCheckDigit}: verify check digits and check character pairs;
     *                {@code gcpLength}: optional, and when given it must be 6 to 12 and fit the key
     *                (it is not needed to judge validity and is ignored for EPC URNs, which carry
     *                their company prefix themselves)
     */
    public ValidationResult validate(final String identifier, final ValidationContext context) {
        final ValidationContext ctx = context == null ? ValidationContext.defaultContext() : context;
        final ParsedIdentifier parsed = parser.parse(identifier);
        final List<Finding> findings = new ArrayList<>(parsed.findings());

        if (!parsed.elements().isEmpty()) {
            for (final Element element : parsed.elements()) {
                checkValue(element, ctx, findings);
            }
            if (parsed.form() == IdentifierForm.DIGITAL_LINK) {
                checkDigitalLinkRoles(parsed, ctx, findings);
            }
            checkPairings(parsed, findings);
            if (parsed.form() != IdentifierForm.EPC_URN) {
                checkCompanyPrefix(parsed, ctx, findings);
            }
            if (ctx.isEpcisCompliant()) {
                checkEpcForm(parsed, findings);
            }
        }

        findings.sort(Comparator.comparing(Finding::severity));
        return new ValidationResult(identifier, parsed.form(), parsed.elements(), findings);
    }

    // ------------------------------------------------------------------ one AI and its value

    private void checkValue(final Element element, final ValidationContext ctx, final List<Finding> findings) {
        final Optional<AiSpec> found = dictionary.find(element.ai());
        if (found.isEmpty()) {
            findings.add(Finding.error(FindingCode.AI_UNKNOWN, element.ai(),
                    "\"" + element.ai() + "\" is not a GS1 Application Identifier.", Sources.SYNTAX_DICTIONARY));
            return;
        }
        final AiSpec spec = found.get();
        final String value = element.value();
        final String name = name(spec);

        if (value.length() < spec.minLength() || value.length() > spec.maxLength()) {
            findings.add(Finding.error(FindingCode.AI_VALUE_LENGTH, spec.ai(),
                    name + " takes " + lengthText(spec) + ", found " + value.length() + ": \"" + value + "\".",
                    Sources.SYNTAX_DICTIONARY));
            return;
        }

        int offset = 0;
        for (final AiComponent component : spec.components()) {
            if (offset >= value.length()) {
                break; // only optional components can be left, the length was checked above
            }
            final String part = value.substring(offset, Math.min(value.length(), offset + component.max()));
            offset += part.length();

            final int bad = firstCharOutside(component, part);
            if (bad >= 0) {
                findings.add(Finding.error(FindingCode.AI_VALUE_CHARSET, spec.ai(),
                        name + ": character '" + part.charAt(bad) + "' is not allowed, expected " + component.typeName()
                                + " in \"" + part + "\".", Sources.SYNTAX_DICTIONARY));
                return;
            }
            if (part.length() < component.min()) {
                findings.add(Finding.error(FindingCode.AI_VALUE_LENGTH, spec.ai(),
                        name + " takes " + lengthText(spec) + ", found " + value.length() + ": \"" + value + "\".",
                        Sources.SYNTAX_DICTIONARY));
                return;
            }
            for (final String linter : component.linters()) {
                if (Linters.CHECK_DIGIT.equals(linter)) {
                    if (ctx.isValidateCheckDigit() && !Gs1CheckDigit.isValid(part)) {
                        findings.add(Finding.error(FindingCode.CHECK_DIGIT_INVALID, spec.ai(),
                                name + " has an invalid check digit: expected "
                                        + Gs1CheckDigit.of(part.substring(0, part.length() - 1)) + " but found "
                                        + part.charAt(part.length() - 1) + " in \"" + part + "\".", Sources.SYNTAX_DICTIONARY));
                    }
                } else if (Linters.CHECK_CHARACTER_PAIR.equals(linter)) {
                    if (part.length() < 2) {
                        findings.add(Finding.error(FindingCode.AI_VALUE_LENGTH, spec.ai(),
                                name + " ends in a check character pair and cannot be shorter than that: \"" + part + "\".",
                                Sources.SYNTAX_DICTIONARY));
                    } else if (ctx.isValidateCheckDigit()) {
                        try {
                            CheckCharacterPairValidator.validate(part, name);
                        } catch (ValidationException e) {
                            findings.add(Finding.error(FindingCode.CHECK_CHARACTER_PAIR_INVALID, spec.ai(), e.getMessage() + ".",
                                    Sources.SYNTAX_DICTIONARY));
                        }
                    }
                } else {
                    final String problem = Linters.check(linter, part);
                    if (problem != null) {
                        findings.add(Finding.error(FindingCode.AI_VALUE_FORMAT, spec.ai(),
                                name + ": \"" + part + "\" " + problem + ".", Sources.SYNTAX_DICTIONARY));
                    }
                }
            }
        }
    }

    private static int firstCharOutside(final AiComponent component, final String part) {
        for (int i = 0; i < part.length(); i++) {
            if (!component.accepts(part.charAt(i))) {
                return i;
            }
        }
        return -1;
    }

    private static String name(final AiSpec spec) {
        return "AI " + spec.ai() + (spec.title().isEmpty() ? "" : " (" + spec.title() + ")");
    }

    private static String lengthText(final AiSpec spec) {
        return spec.minLength() == spec.maxLength()
                ? spec.minLength() + " characters"
                : spec.minLength() + " to " + spec.maxLength() + " characters";
    }

    // ------------------------------------------------------------------ roles in a Digital Link URI

    private void checkDigitalLinkRoles(final ParsedIdentifier parsed, final ValidationContext ctx, final List<Finding> findings) {
        AiSpec key = null;
        final List<String> qualifiers = new ArrayList<>();

        for (final Element element : parsed.elements()) {
            final AiSpec spec = dictionary.find(element.ai()).orElse(null);
            if (spec == null) {
                if (element.role() == ElementRole.KEY_QUALIFIER) {
                    qualifiers.add(element.ai());
                }
                continue; // reported as AI_UNKNOWN
            }
            switch (element.role()) {
                case PRIMARY_KEY -> {
                    key = spec;
                    if (spec.isDigitalLinkPrimaryKey()) {
                        break;
                    }
                    if (hasNoDigitalLinkRole(spec)) {
                        findings.add(notPermitted(spec));
                    } else {
                        final boolean tolerated = toleratedPrimaryKeys.contains(spec.ai());
                        findings.add(new Finding(FindingCode.DL_NOT_A_PRIMARY_KEY,
                                tolerated ? Severity.WARNING : Severity.ERROR,
                                name(spec) + " is not a GS1 Digital Link primary key; the primary keys are "
                                        + String.join(", ", dictionary.digitalLinkPrimaryKeys()) + "."
                                        + (tolerated ? " It is accepted here as a key for compatibility." : ""),
                                spec.ai(), List.of(Sources.SYNTAX_DICTIONARY)));
                    }
                }
                case KEY_QUALIFIER -> {
                    qualifiers.add(spec.ai());
                    if (key != null && key.qualifiers().contains(spec.ai())) {
                        break;
                    }
                    if (hasNoDigitalLinkRole(spec)) {
                        findings.add(notPermitted(spec));
                    } else {
                        findings.add(Finding.error(FindingCode.DL_QUALIFIER_NOT_ALLOWED, spec.ai(),
                                name(spec) + " is not a key qualifier of " + (key == null ? "the key" : name(key))
                                        + (key == null || key.qualifiers().isEmpty()
                                        ? ", which takes no qualifier in the path."
                                        : "; it takes " + describeSequences(key) + "."),
                                Sources.SYNTAX_DICTIONARY));
                    }
                }
                case DATA_ATTRIBUTE -> {
                    if (spec.dlAttribute()) {
                        break;
                    }
                    if (hasNoDigitalLinkRole(spec)) {
                        findings.add(notPermitted(spec));
                    } else {
                        findings.add(Finding.error(FindingCode.DL_ATTRIBUTE_NOT_PERMITTED, spec.ai(),
                                name(spec) + " is not permitted as a data attribute in the query string of a GS1 Digital Link URI"
                                        + (dictionary.digitalLinkQualifiers().contains(spec.ai())
                                        ? "; it is a key qualifier and belongs in the path." : "."),
                                Sources.SYNTAX_DICTIONARY));
                    }
                }
                default -> { }
            }
        }

        if (key != null && key.isDigitalLinkPrimaryKey() && qualifiers.size() > 0
                && qualifiers.stream().allMatch(key.qualifiers()::contains)
                && key.dlQualifierSequences().stream().noneMatch(sequence -> isSubsequence(qualifiers, sequence))) {
            findings.add(Finding.error(FindingCode.DL_QUALIFIER_ORDER, key.ai(),
                    "The key qualifiers /" + String.join("/", qualifiers) + "/ of " + name(key)
                            + " are repeated, out of order or mixed; it takes " + describeSequences(key) + ".",
                    Sources.SYNTAX_DICTIONARY));
        }
    }

    private boolean hasNoDigitalLinkRole(final AiSpec spec) {
        return !spec.isDigitalLinkPrimaryKey() && !spec.dlAttribute() && !dictionary.digitalLinkQualifiers().contains(spec.ai());
    }

    private Finding notPermitted(final AiSpec spec) {
        final String mudi = MUDI_MESSAGES.get(spec.ai());
        if (mudi != null) {
            return Finding.error(FindingCode.DL_AI_NOT_PERMITTED, spec.ai(), mudi,
                    Sources.DIGITAL_LINK_URI_SYNTAX_4_10, Sources.GENERAL_SPECIFICATIONS_2_6_17,
                    Sources.GENERAL_SPECIFICATIONS_4_13_1, Sources.SYNTAX_DICTIONARY);
        }
        return Finding.error(FindingCode.DL_AI_NOT_PERMITTED, spec.ai(),
                name(spec) + " has no place in a GS1 Digital Link URI: it is neither a primary key, a key qualifier "
                        + "nor permitted as a data attribute.", Sources.SYNTAX_DICTIONARY);
    }

    private static String describeSequences(final AiSpec key) {
        return key.dlQualifierSequences().stream()
                .map(sequence -> "/" + String.join("/", sequence) + "/")
                .collect(Collectors.joining(" or ", "optional qualifiers in the order ", ""));
    }

    private static boolean isSubsequence(final List<String> actual, final List<String> allowed) {
        int next = 0;
        for (final String ai : actual) {
            while (next < allowed.size() && !allowed.get(next).equals(ai)) {
                next++;
            }
            if (next == allowed.size()) {
                return false;
            }
            next++;
        }
        return true;
    }

    // ------------------------------------------------------------------ AIs in combination

    private void checkPairings(final ParsedIdentifier parsed, final List<Finding> findings) {
        final List<String> present = parsed.elements().stream().map(Element::ai).toList();
        final Set<String> reported = new HashSet<>();

        for (final Element element : parsed.elements()) {
            final AiSpec spec = dictionary.find(element.ai()).orElse(null);
            if (spec == null) {
                continue;
            }
            for (final String pattern : spec.excluded()) {
                for (final String other : present) {
                    // an AI is not exclusive of itself even if it matches a pattern
                    if (!other.equals(spec.ai()) && Gs1SyntaxDictionary.matches(pattern, other)
                            && reported.add(spec.ai().compareTo(other) < 0 ? spec.ai() + "+" + other : other + "+" + spec.ai())) {
                        findings.add(Finding.error(FindingCode.AI_PAIR_EXCLUDED, spec.ai(),
                                name(spec) + " must not be used together with AI " + other + ".", Sources.SYNTAX_DICTIONARY));
                    }
                }
            }
            for (final List<List<String>> requirement : spec.required()) {
                final boolean met = requirement.stream().anyMatch(group -> group.stream()
                        .allMatch(pattern -> present.stream().anyMatch(ai -> Gs1SyntaxDictionary.matches(pattern, ai))));
                final boolean rejected = findings.stream().anyMatch(f -> f.isError() && spec.ai().equals(f.ai()));
                if (!met && !rejected && reported.add("req:" + spec.ai())) {
                    findings.add(Finding.warning(FindingCode.AI_REQUIRED_ASSOCIATION_MISSING, spec.ai(),
                            name(spec) + " is only meaningful together with AI "
                                    + requirement.stream().map(group -> String.join(" and ", group)).collect(Collectors.joining(", or "))
                                    + ", which this identifier does not carry. The association may be met by other data on the same item.",
                            Sources.SYNTAX_DICTIONARY));
                }
            }
        }
    }

    // ------------------------------------------------------------------ GCP length supplied by the caller

    private void checkCompanyPrefix(final ParsedIdentifier parsed, final ValidationContext ctx, final List<Finding> findings) {
        final Integer gcpLength = ctx.getGcpLength();
        if (gcpLength == null) {
            return;
        }
        if (gcpLength < 6 || gcpLength > 12) {
            findings.add(Finding.error(FindingCode.GCP_LENGTH_OUT_OF_RANGE, null,
                    "A GS1 Company Prefix is 6 to 12 digits long, the GCP length supplied is " + gcpLength + "."));
            return;
        }
        // the key is the first element that holds a company prefix
        for (final Element element : parsed.elements()) {
            final AiSpec spec = dictionary.find(element.ai()).orElse(null);
            if (spec == null || element.role() == ElementRole.DATA_ATTRIBUTE) {
                continue;
            }
            int offset = 0;
            for (final AiComponent component : spec.components()) {
                final int position = component.gcpPosition();
                if (position > 0) {
                    final int start = offset + position - 1;
                    final int end = start + gcpLength;
                    final String value = element.value();
                    if (end > value.length() || !value.substring(start, end).chars().allMatch(c -> c >= '0' && c <= '9')) {
                        findings.add(Finding.warning(FindingCode.GCP_PREFIX_INVALID, spec.ai(),
                                name(spec) + ": \"" + value + "\" does not hold a numeric GS1 Company Prefix of the supplied length "
                                        + gcpLength + ". The identifier itself is not affected; check the GCP length."));
                    }
                    return;
                }
                offset += component.max();
            }
        }
    }

    // ------------------------------------------------------------------ EPCIS

    private void checkEpcForm(final ParsedIdentifier parsed, final List<Finding> findings) {
        switch (parsed.form()) {
            case ELEMENT_STRING -> findings.add(Finding.error(FindingCode.EPCIS_NOT_AN_EPC_FORM, null,
                    "An element string is not an EPCIS identifier; EPCIS takes a GS1 Digital Link URI or an EPC URN."));
            case DIGITAL_LINK -> {
                final List<Element> path = parsed.elements().stream().filter(e -> e.role() != ElementRole.DATA_ATTRIBUTE).toList();
                if (!path.isEmpty()) {
                    final String key = path.get(0).ai();
                    final List<String> qualifiers = path.stream().skip(1).map(Element::ai).toList();
                    final List<List<String>> forms = EPC_FORMS.get(key);
                    final boolean keyRejected = findings.stream().anyMatch(f -> f.isError() && key.equals(f.ai())
                            && (f.code() == FindingCode.DL_NOT_A_PRIMARY_KEY || f.code() == FindingCode.DL_AI_NOT_PERMITTED
                            || f.code() == FindingCode.AI_UNKNOWN));
                    if (!keyRejected && (forms == null || !forms.contains(qualifiers))) {
                        findings.add(Finding.error(FindingCode.EPCIS_NOT_AN_EPC_FORM, key,
                                "/" + key + "/" + (qualifiers.isEmpty() ? "" : "../" + String.join("/../", qualifiers) + "/")
                                        + " has no EPC form and cannot be used as an EPCIS identifier"
                                        + (forms == null ? "." : "; with AI " + key + " EPCIS takes "
                                        + forms.stream().map(f -> f.isEmpty() ? "no qualifier" : "/" + String.join("/", f) + "/")
                                        .collect(Collectors.joining(", ")) + ".")));
                    }
                }
                final List<String> attributes = parsed.elements().stream()
                        .filter(e -> e.role() == ElementRole.DATA_ATTRIBUTE).map(Element::ai).toList();
                if (!attributes.isEmpty() && findings.stream().noneMatch(Finding::isError)) {
                    findings.add(Finding.warning(FindingCode.DL_QUERY_DATA_ATTRIBUTES, null,
                            "The query string carries GS1 data attributes (AI " + String.join(", ", attributes)
                                    + "). A Digital Link may carry them, but they are not part of the identifier: in EPCIS "
                                    + "(epcList, parentID, childEPCs, epcClass) use " + parsed.base()
                                    + " and record the attributes as ILMD or master data.",
                            Sources.DIGITAL_LINK_URI_SYNTAX_4_10));
                }
                if (hasOtherQueryParameters(parsed) && findings.stream().noneMatch(Finding::isError)) {
                    findings.add(Finding.warning(FindingCode.DL_QUERY_PARAMETERS, null,
                            "The query string carries parameters that are not part of the identifier; in EPCIS use "
                                    + parsed.base() + "."));
                }
            }
            default -> { }
        }
    }

    /** Whether the query string of a Digital Link URI holds parameters that are no GS1 AI, such as linkType. */
    private static boolean hasOtherQueryParameters(final ParsedIdentifier parsed) {
        final String rest = parsed.identifier().substring(parsed.base().length());
        if (!rest.startsWith("?")) {
            return false;
        }
        final int fragment = rest.indexOf('#');
        final String query = rest.substring(1, fragment < 0 ? rest.length() : fragment);
        for (final String pair : query.split("&")) {
            final String name = pair.contains("=") ? pair.substring(0, pair.indexOf('=')) : pair;
            if (!name.isEmpty() && !name.matches("\\d{2,4}")) {
                return true;
            }
        }
        return false;
    }
}
