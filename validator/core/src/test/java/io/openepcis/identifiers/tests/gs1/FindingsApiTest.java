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
package io.openepcis.identifiers.tests.gs1;

import io.openepcis.digitallink.toolkit.GS1DigitalLinkNormalizer;
import io.openepcis.digitallink.utils.DefaultGCPLengthProvider;
import io.openepcis.identifiers.validator.ValidationContext;
import io.openepcis.identifiers.validator.ValidatorFactory;
import io.openepcis.identifiers.validator.findings.Finding;
import io.openepcis.identifiers.validator.findings.FindingCode;
import io.openepcis.identifiers.validator.findings.Severity;
import io.openepcis.identifiers.validator.findings.Sources;
import io.openepcis.identifiers.validator.findings.ValidationResult;
import io.openepcis.identifiers.validator.findings.Element;
import io.openepcis.identifiers.validator.findings.ElementRole;
import io.openepcis.identifiers.validator.gs1.Gs1IdentifierValidator;
import io.openepcis.identifiers.validator.findings.IdentifierForm;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static io.openepcis.identifiers.validator.findings.FindingCode.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** {@code ValidatorFactory.analyzeIdentifier}: reasons and warnings with stable codes, for every form of identifier. */
class FindingsApiTest {

    private static final ValidatorFactory FACTORY =
            new ValidatorFactory(new GS1DigitalLinkNormalizer(), DefaultGCPLengthProvider.getInstance());

    private static final ValidationContext NOT_EPCIS = ValidationContext.builder().epcisCompliant(false).build();

    private static ValidationResult validate(final String identifier) {
        return FACTORY.analyzeIdentifier(identifier);
    }

    private static void assertCodes(final ValidationResult result, final FindingCode... codes) {
        assertEquals(List.of(codes), result.findings().stream().map(Finding::code).toList(), () -> result.findings().toString());
    }

    // ------------------------------------------------------------------ the codes are a contract

    @Test
    void codesAreStable() {
        assertEquals(List.of(
                        "IDENTIFIER_BLANK", "IDENTIFIER_FORM_UNRECOGNIZED",
                        "DL_MALFORMED_URI", "DL_NO_PRIMARY_KEY", "DL_NOT_A_PRIMARY_KEY", "DL_AI_NOT_PERMITTED",
                        "DL_ATTRIBUTE_NOT_PERMITTED", "DL_QUALIFIER_NOT_ALLOWED", "DL_QUALIFIER_ORDER",
                        "DL_QUERY_DATA_ATTRIBUTES", "DL_QUERY_PARAMETERS",
                        "URN_SCHEME_UNSUPPORTED", "URN_MALFORMED", "URN_GCP_INVALID", "URN_KEY_LENGTH",
                        "ELEMENT_STRING_MALFORMED",
                        "AI_UNKNOWN", "AI_VALUE_LENGTH", "AI_VALUE_CHARSET", "AI_VALUE_FORMAT",
                        "CHECK_DIGIT_INVALID", "CHECK_CHARACTER_PAIR_INVALID",
                        "AI_PAIR_EXCLUDED", "AI_REQUIRED_ASSOCIATION_MISSING",
                        "GCP_LENGTH_OUT_OF_RANGE", "GCP_PREFIX_INVALID",
                        "EPCIS_NOT_AN_EPC_FORM"),
                Arrays.stream(FindingCode.values()).map(Enum::name).toList(),
                "a finding code was renamed, removed or reordered; callers branch on these");
        assertEquals(List.of("ERROR", "WARNING"), Arrays.stream(Severity.values()).map(Enum::name).toList());
    }

    @Test
    void sourcesAreOnlyTheDocumentsNamedInSources() {
        final Set<String> allowed = Set.of(Sources.SYNTAX_DICTIONARY, Sources.DIGITAL_LINK_URI_SYNTAX_4_10,
                Sources.GENERAL_SPECIFICATIONS_2_6_17, Sources.GENERAL_SPECIFICATIONS_4_13_1);
        for (final String identifier : List.of(
                "https://id.gs1.org/03/09521000002159", "https://id.gs1.org/8014/952100000A1B2C3",
                "https://id.gs1.org/02/09521000002159", "https://id.gs1.org/01/09521000002159/10/LOT1?242=123&17=271231",
                "https://id.gs1.org/01/09521000002150/21/A/10/B?21=1&99=x", "urn:epc:id:sgtin:95210.1.2", "(01)1(99)", "nonsense")) {
            for (final Finding finding : validate(identifier).findings()) {
                assertTrue(allowed.containsAll(finding.sources()), () -> finding.toString());
                assertFalse(finding.message().isBlank());
            }
        }
    }

    @Test
    void badInputIsAResultNeverAnException() {
        assertCodes(FACTORY.analyzeIdentifier(null), IDENTIFIER_BLANK);
        assertCodes(validate("   "), IDENTIFIER_BLANK);
        assertCodes(validate("hello"), IDENTIFIER_FORM_UNRECOGNIZED);
        assertCodes(validate("ftp://id.gs1.org/01/09521000002159"), IDENTIFIER_FORM_UNRECOGNIZED);
        assertCodes(validate("https://"), DL_MALFORMED_URI);
        assertCodes(validate("https://id.gs1.org/01/0952100000 2159"), DL_MALFORMED_URI);
        assertCodes(validate("https://id.gs1.org/"), DL_NO_PRIMARY_KEY);
        assertCodes(validate("https://id.gs1.org/01"), DL_NO_PRIMARY_KEY);
        assertCodes(validate("urn:epc:id:"), URN_SCHEME_UNSUPPORTED);
        assertCodes(validate("(01"), ELEMENT_STRING_MALFORMED);
        assertFalse(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159", null).has(IDENTIFIER_BLANK), "a null context means the defaults");
    }

    @Test
    void errorsComeBeforeWarnings() {
        final ValidationResult result = FACTORY.analyzeIdentifier("https://id.gs1.org/415/9521890340332", NOT_EPCIS);
        assertCodes(result, CHECK_DIGIT_INVALID);
        final ValidationResult ok = FACTORY.analyzeIdentifier("https://id.gs1.org/415/9521890340331", NOT_EPCIS);
        assertTrue(ok.isValid());
        assertCodes(ok, AI_REQUIRED_ASSOCIATION_MISSING);
        assertEquals(Severity.WARNING, ok.findings().get(0).severity());
        assertTrue(ok.hasWarnings());
        assertEquals(1, ok.warnings().size());
        assertTrue(ok.errors().isEmpty());
    }

    // ------------------------------------------------------------------ Digital Link: the key

    @Test
    void aValidDigitalLinkHasNoFindingsAndIsTakenApart() {
        final ValidationResult result = validate("https://id.gs1.org/01/09521000002159/21/A1");
        assertTrue(result.isValid());
        assertCodes(result);
        assertEquals(IdentifierForm.DIGITAL_LINK, result.form());
        assertEquals(List.of(
                new Element("01", "09521000002159", ElementRole.PRIMARY_KEY),
                new Element("21", "A1", ElementRole.KEY_QUALIFIER)), result.elements());
    }

    @Test
    void madeToOrderGtinIsNotPermittedInADigitalLinkAndSaysWhy() {
        final ValidationResult result = validate("https://id.gs1.org/03/09521000002159");
        assertFalse(result.isValid());
        final Finding finding = result.first(DL_AI_NOT_PERMITTED).orElseThrow();
        assertEquals("03", finding.ai());
        assertEquals(Severity.ERROR, finding.severity());
        assertTrue(finding.message().startsWith("AI 03 (Made-to-Order GTIN)"), finding.message());
        assertTrue(finding.message().contains("not permitted in a GS1 Digital Link URI"), finding.message());
        assertTrue(finding.message().contains("contact lenses"), finding.message());
        assertTrue(finding.message().contains("02, 235, 7240 or 8006"), finding.message());
        assertEquals(List.of(Sources.DIGITAL_LINK_URI_SYNTAX_4_10, Sources.GENERAL_SPECIFICATIONS_2_6_17,
                Sources.GENERAL_SPECIFICATIONS_4_13_1, Sources.SYNTAX_DICTIONARY), finding.sources());
    }

    @Test
    void hidriIsNotPermittedEither() {
        final Finding finding = validate("https://id.gs1.org/8014/952100000A1B2UJ").first(DL_AI_NOT_PERMITTED).orElseThrow();
        assertTrue(finding.message().startsWith("AI 8014 (HIDRI"), finding.message());
        assertTrue(finding.message().contains("never identifies a trade item"), finding.message());
    }

    @Test
    void madeToOrderGtinAndHidriAreNotPermittedAsDataAttributeEither() {
        final ValidationResult mto = validate("https://id.gs1.org/01/09521000002159?03=09521000002159");
        assertFalse(mto.isValid());
        assertEquals("03", mto.first(DL_AI_NOT_PERMITTED).orElseThrow().ai());
        assertTrue(mto.has(AI_PAIR_EXCLUDED), "01 and 03 exclude each other");
        assertFalse(mto.has(DL_QUERY_DATA_ATTRIBUTES), "the warning is for links that are otherwise valid");

        final ValidationResult hidri = validate("https://id.gs1.org/01/09521000002159?8014=952100000A1B2UJ");
        assertFalse(hidri.isValid());
        assertEquals("8014", hidri.first(DL_AI_NOT_PERMITTED).orElseThrow().ai());
    }

    @Test
    void anotherAiInKeyPositionNamesThePrimaryKeys() {
        final ValidationResult result = validate("https://id.gs1.org/02/09521000002159");
        assertFalse(result.isValid());
        final Finding finding = result.first(DL_NOT_A_PRIMARY_KEY).orElseThrow();
        assertTrue(finding.message().startsWith("AI 02 (CONTENT) is not a GS1 Digital Link primary key"), finding.message());
        assertTrue(finding.message().contains("00, 01, 253, 255, 401, 402, 414, 415, 417, 8003, 8004, 8006, 8010, 8013, 8017, 8018"), finding.message());
        assertEquals(List.of(Sources.SYNTAX_DICTIONARY), finding.sources());
    }

    @Test
    void anUnknownAiIsNamed() {
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/05/123", NOT_EPCIS), AI_UNKNOWN);
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159/9999/1", NOT_EPCIS), AI_UNKNOWN);
    }

    @Test
    void aCustomPathBeforeTheKeyIsNoObstacle() {
        assertTrue(validate("https://example.com/shop/8003/09521234007005").isValid());
        final ValidationResult result = validate("https://example.com/shop/2024/01/09521000002159/21/A1");
        assertTrue(result.isValid());
        assertEquals("01", result.elements().get(0).ai());
        assertTrue(validate("HTTPS://ID.GS1.ORG/01/09521000002159").isValid(), "a URI scheme is case-insensitive");
    }

    @Test
    void partyGlnsAsKeyAreAWarningHereAndAnErrorByTheBook() {
        final ValidationResult tolerant = FACTORY.analyzeIdentifier("https://id.gs1.org/410/9521890340331", NOT_EPCIS);
        assertTrue(tolerant.isValid());
        assertEquals(Severity.WARNING, tolerant.first(DL_NOT_A_PRIMARY_KEY).orElseThrow().severity());

        final ValidationResult strict = Gs1IdentifierValidator.strict().validate("https://id.gs1.org/410/9521890340331", NOT_EPCIS);
        assertFalse(strict.isValid());
        assertEquals(Severity.ERROR, strict.first(DL_NOT_A_PRIMARY_KEY).orElseThrow().severity());

        assertTrue(Gs1IdentifierValidator.strict().validate("https://id.gs1.org/415/9521890340331/8020/REF1", NOT_EPCIS).isValid(),
                "415 is a primary key in its own right");
    }

    // ------------------------------------------------------------------ Digital Link: qualifiers and attributes

    @Test
    void qualifiersFollowTheOrderOfTheDictionary() {
        assertTrue(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159/22/2A/10/LOT1/21/A1", NOT_EPCIS).isValid());
        assertTrue(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159/22/2A/21/A1", NOT_EPCIS).isValid());
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159/21/A1/10/LOT1", NOT_EPCIS), DL_QUALIFIER_ORDER);
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159/10/L1/10/L2", NOT_EPCIS), DL_QUALIFIER_ORDER);
        assertTrue(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159/10/LOT1/235/TPX1", NOT_EPCIS).has(DL_QUALIFIER_ORDER),
                "alternative sequences must not be mixed");
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/414/9521890340331/21/A1", NOT_EPCIS), DL_QUALIFIER_NOT_ALLOWED);
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/00/095212345678901235/10/L", NOT_EPCIS), DL_QUALIFIER_NOT_ALLOWED);
    }

    @Test
    void aKeyQualifierInTheQueryStringIsNotADataAttribute() {
        final ValidationResult result = FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159?21=A1", NOT_EPCIS);
        assertCodes(result, DL_ATTRIBUTE_NOT_PERMITTED);
        assertTrue(result.findings().get(0).message().contains("belongs in the path"));
    }

    @Test
    void dataAttributesAreAWarningForAnEpcisIdentifierAndNameTheBareIdentifier() {
        final ValidationResult result = validate("https://id.gs1.org/01/09521000002159/10/LOT1?242=123&17=271231");
        assertTrue(result.isValid());
        assertCodes(result, DL_QUERY_DATA_ATTRIBUTES);
        final Finding warning = result.findings().get(0);
        assertEquals(Severity.WARNING, warning.severity());
        assertTrue(warning.message().contains("AI 242, 17"), warning.message());
        assertTrue(warning.message().contains("use https://id.gs1.org/01/09521000002159/10/LOT1 "), warning.message());
        assertEquals(List.of(Sources.DIGITAL_LINK_URI_SYNTAX_4_10), warning.sources());
        assertEquals(ElementRole.DATA_ATTRIBUTE, result.elements().get(2).role());

        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159/10/LOT1?242=123&17=271231", NOT_EPCIS));
    }

    @Test
    void otherQueryParametersAreNoDataAttributes() {
        assertCodes(validate("https://id.gs1.org/01/09521000002159"));
        assertCodes(validate("https://id.gs1.org/01/09521000002159?linkType=all"), DL_QUERY_PARAMETERS);
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159?linkType=all", NOT_EPCIS));
    }

    @Test
    void dataAttributeValuesAreValidatedToo() {
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159?17=271331", NOT_EPCIS), AI_VALUE_FORMAT);
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159?17=2712", NOT_EPCIS), AI_VALUE_LENGTH);
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159?3103=00019A", NOT_EPCIS), AI_VALUE_CHARSET);
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002159?17=271200", NOT_EPCIS));
    }

    @Test
    void valuesArePercentDecodedBeforeTheyAreJudged() {
        final ValidationResult result = validate("https://id.gs1.org/01/09521000002159/21/A%2FB%22C");
        assertTrue(result.isValid());
        assertEquals("A/B\"C", result.elements().get(1).value());
        assertCodes(validate("https://id.gs1.org/01/09521000002159/21/A%ZZ"), DL_MALFORMED_URI);
        assertCodes(validate("https://id.gs1.org/01/09521000002159/21/A%7EB"), AI_VALUE_CHARSET);
    }

    // ------------------------------------------------------------------ check digits, GCP, EPCIS

    @Test
    void checkDigitIsNamedWithExpectedAndFound() {
        final Finding finding = validate("https://id.gs1.org/01/09521000002150").first(CHECK_DIGIT_INVALID).orElseThrow();
        assertEquals("01", finding.ai());
        assertTrue(finding.message().contains("expected 9 but found 0"), finding.message());
        assertTrue(FACTORY.analyzeIdentifier("https://id.gs1.org/01/09521000002150",
                ValidationContext.builder().validateCheckDigit(false).build()).isValid());
        assertCodes(validate("https://id.gs1.org/8017/952123456789012342"), CHECK_DIGIT_INVALID);
        assertCodes(validate("https://id.gs1.org/8006/095210000021500102"), CHECK_DIGIT_INVALID);
    }

    @Test
    void gcpLengthIsOptionalAndCheckedWhenGiven() {
        assertTrue(validate("https://id.gs1.org/8004/9521234ASSET1").isValid());
        final ValidationContext.ValidationContextBuilder context = ValidationContext.builder();
        assertTrue(FACTORY.analyzeIdentifier("https://id.gs1.org/8004/9521234ASSET1", context.gcpLength(7).build()).isValid());
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/8004/9521234ASSET1", context.gcpLength(5).build()), GCP_LENGTH_OUT_OF_RANGE);
        assertCodes(FACTORY.analyzeIdentifier("https://id.gs1.org/8004/9521234ASSET1", context.gcpLength(13).build()), GCP_LENGTH_OUT_OF_RANGE);
        final ValidationResult misfit = FACTORY.analyzeIdentifier("https://id.gs1.org/8004/9521234ASSET1", context.gcpLength(10).build());
        assertTrue(misfit.isValid(), "the identifier is not at fault for a GCP length that does not fit");
        assertCodes(misfit, GCP_PREFIX_INVALID);
        assertTrue(FACTORY.analyzeIdentifier("urn:epc:id:sgtin:9521000.000215.A1", context.gcpLength(5).build()).isValid(),
                "an EPC URN carries its company prefix itself");
    }

    @Test
    void anEpcisIdentifierNeedsAnEpcForm() {
        assertCodes(validate("https://id.gs1.org/8013/1987654Ad4X4bL5ttr2310c2K"), EPCIS_NOT_AN_EPC_FORM);
        assertCodes(validate("https://id.gs1.org/01/09521000002159/22/2A"), EPCIS_NOT_AN_EPC_FORM);
        assertCodes(validate("https://id.gs1.org/01/09521000002159/10/LOT1/21/A1"), EPCIS_NOT_AN_EPC_FORM);
        assertCodes(validate("(01)09521000002159(21)A1"), EPCIS_NOT_AN_EPC_FORM);
        for (final String epc : List.of(
                "https://id.gs1.org/01/09521000002159", "https://id.gs1.org/01/09521000002159/21/A1",
                "https://id.gs1.org/01/09521000002159/10/LOT1", "https://id.gs1.org/01/09521000002159/235/TPX1",
                "https://id.gs1.org/00/095212345678901235", "https://id.gs1.org/414/9521890340331/254/EXT1",
                "https://id.gs1.org/417/9521890340331", "https://id.gs1.org/8003/09521234007005X1",
                "https://id.gs1.org/8004/9521234ASSET1", "https://id.gs1.org/8006/095210000021590102/21/A1",
                "https://id.gs1.org/8010/9521234PART-1/8011/123", "https://id.gs1.org/8017/952123456789012345",
                "https://id.gs1.org/8018/952123456789012345", "https://id.gs1.org/253/9521234000013DOC1",
                "https://id.gs1.org/255/952123400001312345", "https://id.gs1.org/401/9521234CONSIGN1",
                "https://id.gs1.org/402/95212340000000013")) {
            assertCodes(validate(epc));
        }
    }

    // ------------------------------------------------------------------ EPC URN

    @Test
    void anEpcUrnIsRebuiltIntoItsElementsWithTheCheckDigit() {
        assertEquals(List.of(new Element("01", "09521000002159", ElementRole.PRIMARY_KEY), new Element("21", "A1", ElementRole.KEY_QUALIFIER)),
                validate("urn:epc:id:sgtin:9521000.000215.A1").elements());
        assertEquals(List.of(new Element("01", "09521000002159", ElementRole.PRIMARY_KEY)),
                validate("urn:epc:idpat:sgtin:9521000.000215.*").elements());
        assertEquals(List.of(new Element("01", "09521000002159", ElementRole.PRIMARY_KEY), new Element("10", "LOT1", ElementRole.KEY_QUALIFIER)),
                validate("urn:epc:class:lgtin:9521000.000215.LOT1").elements());
        assertEquals("095212345678901235", validate("urn:epc:id:sscc:9521234.0567890123").elements().get(0).value());
        assertEquals("09521234007005X1", validate("urn:epc:id:grai:9521234.00700.X1").elements().get(0).value());
        assertEquals(List.of(new Element("414", "9521890340331", ElementRole.PRIMARY_KEY)),
                validate("urn:epc:id:sgln:9521890.34033.0").elements(), "extension 0 means no extension");
        assertEquals("254", validate("urn:epc:id:sgln:9521890.34033.EXT1").elements().get(1).ai());
        assertEquals("095210000021590102", validate("urn:epc:id:itip:9521000.000215.01.02.A1").elements().get(0).value());
        assertEquals("9521234PART-1", validate("urn:epc:id:cpi:9521234.PART-1.123").elements().get(0).value());
        assertEquals("A/B", validate("urn:epc:id:sgtin:9521000.000215.A%2FB").elements().get(1).value());
        assertEquals(IdentifierForm.EPC_URN, validate("urn:epc:id:sgtin:9521000.000215.A1").form());
    }

    @Test
    void epcUrnProblemsHaveTheirOwnCodes() {
        assertCodes(validate("urn:epc:id:sgtin:95210.00000215.A1"), URN_GCP_INVALID);
        assertCodes(validate("urn:epc:id:sgtin:9521000.00021.A1"), URN_KEY_LENGTH);
        assertCodes(validate("urn:epc:id:sgtin:9521000.000215"), URN_MALFORMED);
        assertCodes(validate("urn:epc:id:sgln:9521890.34033"), URN_MALFORMED);
        assertCodes(validate("urn:epc:id:gmn:9521234.X"), URN_SCHEME_UNSUPPORTED);
        assertCodes(validate("urn:epc:idpat:sscc:9521234.*"), URN_SCHEME_UNSUPPORTED);
        assertCodes(validate("urn:epc:class:sgtin:9521000.000215.A1"), URN_SCHEME_UNSUPPORTED);
        assertCodes(validate("urn:epcglobal:cbv:bizstep:shipping"), URN_SCHEME_UNSUPPORTED);
        assertCodes(validate("urn:epc:id:sgtin:9521000.000215.ABCDEFGHIJKLMNOPQRSTU"), AI_VALUE_LENGTH);
        assertCodes(validate("urn:epc:id:itip:9521000.000215.02.01.A1"), AI_VALUE_FORMAT);
        assertCodes(validate("urn:epc:id:cpi:9521234.PART-1.0123"), AI_VALUE_FORMAT);
    }

    // ------------------------------------------------------------------ element strings

    @Test
    void elementStringsAreReadBracketedAndUnbracketed() {
        final List<Element> expected = List.of(
                new Element("01", "09521000002159", ElementRole.ELEMENT),
                new Element("10", "LOT1", ElementRole.ELEMENT),
                new Element("17", "271231", ElementRole.ELEMENT));
        for (final String form : List.of(
                "(01)09521000002159(10)LOT1(17)271231",
                "010952100000215910LOT1\u001D17271231",
                "]d2010952100000215910LOT1\u001D17271231",
                "0109521000002159172712311" + "0LOT1")) {
            final ValidationResult result = FACTORY.analyzeIdentifier(form, NOT_EPCIS);
            assertEquals(IdentifierForm.ELEMENT_STRING, result.form(), form);
            assertTrue(result.isValid(), () -> form + " " + result.findings());
            assertEquals(Set.copyOf(expected), Set.copyOf(result.elements()), form);
        }
    }

    @Test
    void elementStringRules() {
        assertCodes(FACTORY.analyzeIdentifier("(01)09521000002150", NOT_EPCIS), CHECK_DIGIT_INVALID);
        assertCodes(FACTORY.analyzeIdentifier("(01)09521000002159(03)09521000002159", NOT_EPCIS), AI_PAIR_EXCLUDED);
        assertCodes(FACTORY.analyzeIdentifier("(03)09521000002159(21)A1", NOT_EPCIS));
        assertCodes(FACTORY.analyzeIdentifier("(21)A1", NOT_EPCIS), AI_REQUIRED_ASSOCIATION_MISSING);
        assertCodes(FACTORY.analyzeIdentifier("(01)09521000002159(05)1", NOT_EPCIS), AI_UNKNOWN);
        // without the separator the next AI is swallowed by the value of variable length before it
        assertEquals("LOT117271231", FACTORY.analyzeIdentifier("010952100000215910LOT1" + "17271231", NOT_EPCIS).elements().get(1).value());
        assertCodes(FACTORY.analyzeIdentifier("0109521000002159\u001D0512", NOT_EPCIS), ELEMENT_STRING_MALFORMED);
        assertCodes(FACTORY.analyzeIdentifier("09521000002159", NOT_EPCIS), IDENTIFIER_FORM_UNRECOGNIZED);
        assertNotNull(FACTORY.analyzeIdentifier("(8014)952100000A1B2UJ(01)09521000002159", NOT_EPCIS));
    }
}
