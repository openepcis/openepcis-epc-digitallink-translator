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
package io.openepcis.identifiers.tests.compat;

import io.openepcis.core.exception.UnsupportedGS1IdentifierException;
import io.openepcis.core.exception.ValidationException;
import io.openepcis.digitallink.toolkit.GS1DigitalLinkNormalizer;
import io.openepcis.digitallink.utils.DefaultGCPLengthProvider;
import io.openepcis.identifiers.validator.ValidationContext;
import io.openepcis.identifiers.validator.ValidatorFactory;
import io.openepcis.identifiers.validator.findings.FindingCode;
import io.openepcis.identifiers.validator.findings.IdentifierForm;
import io.openepcis.identifiers.validator.findings.ValidationFindings;
import io.openepcis.identifiers.validator.findings.ValidationResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.net.URI;
import java.net.URL;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The opt-in {@link ValidatorFactory#usingRuleEngine()}: {@code validateIdentifier(...)} answered
 * by the rule engine, as it will be by default from the next release on, with the findings
 * carried by the exception.
 *
 * <p>That the option is off by default, and that a factory without it answers as before, is what
 * {@link LegacyApiCompatibilityTest} proves on the whole corpus.
 */
class RuleEngineOptionTest {

    private static final ValidatorFactory ORIGINAL =
            new ValidatorFactory(new GS1DigitalLinkNormalizer(), DefaultGCPLengthProvider.getInstance());
    private static final ValidatorFactory ENGINE = ORIGINAL.usingRuleEngine();

    static Stream<Corpus.Row> rows() {
        return Corpus.read(Corpus.ENGINE_EXPECTED).stream();
    }

    /** On every corpus row: true exactly when the engine finds no error, otherwise its first error as the exception. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("rows")
    void validateIdentifierFollowsTheEngine(final Corpus.Row row) {
        final ValidationResult result = ORIGINAL.analyzeIdentifier(row.input().identifier(), row.input().context());
        if (result.isValid()) {
            assertTrue(ENGINE.validateIdentifier(row.input().identifier(), row.input().context()));
            return;
        }
        final ValidationException e = assertThrows(ValidationException.class,
                () -> ENGINE.validateIdentifier(row.input().identifier(), row.input().context()));
        assertEquals(result.errors().get(0).message(), e.getMessage());
        assertEquals(result.form() == IdentifierForm.UNRECOGNIZED, e instanceof UnsupportedGS1IdentifierException);
        // the exception carries everything the engine found
        final ValidationFindings carried = assertInstanceOf(ValidationFindings.class, e);
        assertEquals(result, carried.getResult());
        assertEquals(result.errors().get(0), carried.getFinding());
        assertEquals(result.errors().get(0).code(), carried.getCode());
        assertEquals(Optional.of(result), ValidationFindings.of(e));
    }

    @Test
    void theOptionIsOffUnlessAskedFor() {
        assertFalse(ORIGINAL.isUsingRuleEngine());
        assertTrue(ENGINE.isUsingRuleEngine());
        assertNotSame(ORIGINAL, ENGINE);
        // asking for the option does not change the factory it was asked on
        assertFalse(ORIGINAL.isUsingRuleEngine());
    }

    /** An input the two decide differently, so the test would notice if the option did nothing. */
    @Test
    void theTwoFactoriesAnswerDifferentlyWhereTheEngineDiffers() {
        final String lowerBeforeHigherQualifier = "https://id.gs1.org/01/09521000002159/21/S1/10/L1";
        final ValidationContext context = ValidationContext.builder().epcisCompliant(false).gcpLength(7).build();
        final boolean original = answers(ORIGINAL, lowerBeforeHigherQualifier, context);
        final boolean engine = answers(ENGINE, lowerBeforeHigherQualifier, context);
        assertEquals(ORIGINAL.analyzeIdentifier(lowerBeforeHigherQualifier, context).isValid(), engine);
        assertTrue(original != engine, "expected a row on which the original API and the engine differ");
    }

    @Test
    void warningsDoNotThrow() {
        final String withAttribute = "https://id.gs1.org/01/09521000002159/21/S1?17=301231";
        final ValidationResult result = ORIGINAL.analyzeIdentifier(withAttribute);
        assertTrue(result.isValid() && result.hasWarnings(), () -> String.valueOf(result.findings()));
        assertTrue(ENGINE.validateIdentifier(withAttribute, ValidationContext.defaultContext()));
    }

    @Test
    void urlOverloadsReturnTheNormalisedUrlOrWrapTheFirstError() throws Exception {
        final URL good = URI.create("https://example.com/shop/01/09521000002159/21/S1").toURL();
        final ValidationContext context = ValidationContext.builder().epcisCompliant(false).gcpLength(7).build();
        assertEquals(ORIGINAL.validateIdentifier(good, context), ENGINE.validateIdentifier(good, context));
        assertEquals(ORIGINAL.validateIdentifier(good), ENGINE.validateIdentifier(good));

        final URL badCheckDigit = URI.create("https://id.gs1.org/01/09521000002150").toURL();
        final ValidationException e = assertThrows(ValidationException.class, () -> ENGINE.validateIdentifier(badCheckDigit, context));
        assertEquals("Invalid GS1 Digital Link URI: " + badCheckDigit, e.getMessage());
        final ValidationException cause = assertInstanceOf(ValidationException.class, e.getCause());
        assertEquals(ORIGINAL.analyzeIdentifier(badCheckDigit.toString(), context).errors().get(0).message(), cause.getMessage());
        // the wrapping exception and its cause both lead to the findings
        assertEquals(FindingCode.CHECK_DIGIT_INVALID, assertInstanceOf(ValidationFindings.class, e).getCode());
        assertEquals(FindingCode.CHECK_DIGIT_INVALID, ValidationFindings.of(cause).orElseThrow().errors().get(0).code());
    }

    /** On the default path nothing changes: plain exceptions of the same classes, no findings attached. */
    @Test
    void theDefaultPathThrowsWhatItAlwaysThrew() throws Exception {
        final ValidationContext context = ValidationContext.builder().epcisCompliant(false).gcpLength(7).build();
        final ValidationException plain = assertThrows(ValidationException.class,
                () -> ORIGINAL.validateIdentifier("https://id.gs1.org/01/09521000002150", context));
        assertEquals(ValidationException.class, plain.getClass());
        assertTrue(ValidationFindings.of(plain).isEmpty());

        final ValidationException unsupported = assertThrows(ValidationException.class,
                () -> ORIGINAL.validateIdentifier("not an identifier", context));
        assertEquals(UnsupportedGS1IdentifierException.class, unsupported.getClass());
        assertTrue(ValidationFindings.of(unsupported).isEmpty());

        final URL badCheckDigit = URI.create("https://id.gs1.org/01/09521000002150").toURL();
        final ValidationException wrapped = assertThrows(ValidationException.class, () -> ORIGINAL.validateIdentifier(badCheckDigit, context));
        assertEquals(ValidationException.class, wrapped.getClass());
        assertTrue(ValidationFindings.of(wrapped).isEmpty());
        assertTrue(ValidationFindings.of(null).isEmpty());
    }

    @Test
    void unrecognisedInputIsStillAnUnsupportedIdentifier() {
        final UnsupportedGS1IdentifierException e = assertThrows(UnsupportedGS1IdentifierException.class,
                () -> ENGINE.validateIdentifier("not an identifier", ValidationContext.defaultContext()));
        assertEquals(FindingCode.IDENTIFIER_FORM_UNRECOGNIZED, assertInstanceOf(ValidationFindings.class, e).getCode());
    }

    @Test
    @SuppressWarnings("removal")
    void theIntOverloadFollowsTheEngineToo() {
        assertTrue(ENGINE.validateIdentifier("https://id.gs1.org/00/095210000000000018", 7)
                == ORIGINAL.analyzeIdentifier("https://id.gs1.org/00/095210000000000018", ValidationContext.builder().gcpLength(7).build()).isValid());
    }

    private static boolean answers(final ValidatorFactory factory, final String identifier, final ValidationContext context) {
        try {
            return factory.validateIdentifier(identifier, context);
        } catch (ValidationException e) {
            return false;
        }
    }
}
