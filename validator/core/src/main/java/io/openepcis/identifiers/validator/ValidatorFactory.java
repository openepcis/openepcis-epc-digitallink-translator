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
package io.openepcis.identifiers.validator;


import io.openepcis.core.exception.UnsupportedGS1IdentifierException;
import io.openepcis.core.exception.ValidationException;
import io.openepcis.digitallink.toolkit.GS1DigitalLinkNormalizer;
import io.openepcis.digitallink.utils.DefaultGCPLengthProvider;
import io.openepcis.identifiers.validator.core.ApplicationIdentifierValidator;
import io.openepcis.identifiers.validator.core.epcis.compliant.*;
import io.openepcis.identifiers.validator.core.epcis.noncompliant.GTINCPVValidator;
import io.openepcis.identifiers.validator.core.epcis.noncompliant.GTINLotSerialExpiryValidator;
import io.openepcis.identifiers.validator.core.epcis.noncompliant.GTINWeightAmountBestBeforeValidator;
import io.openepcis.identifiers.validator.core.epcis.noncompliant.GTINWeightValidator;
import io.openepcis.identifiers.validator.core.epcis.noncompliant.GMNValidator;
import io.openepcis.identifiers.validator.core.epcis.noncompliant.PartyRoleGlnValidator;
import io.openepcis.identifiers.validator.findings.ValidationResult;
import io.openepcis.identifiers.validator.gs1.Gs1IdentifierValidator;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Factory class for managing GS1 Application Identifier validators.
 *
 * <p>This class initializes and holds a collection of validator implementations. It provides a
 * method to validate a given identifier by delegating the validation process to the appropriate
 * validator class.
 *
 * <p>Two ways to ask:
 * <ul>
 *   <li>{@code validateIdentifier(...)}: the original API. Answers {@code true} or throws; its results,
 *       exceptions and messages are frozen and come from the per-key validators registered here.</li>
 *   <li>{@code validate(...)}: answers with a {@link ValidationResult} that says why, as findings with
 *       stable codes and a severity, and never throws for bad input. It is evaluated by the rule
 *       engine {@link Gs1IdentifierValidator} on the GS1 Barcode Syntax Dictionary and also reads
 *       GS1 element strings.</li>
 * </ul>
 * The two are independent: neither changes what the other answers. Where they differ, and why, is
 * listed in {@code validator/CAPABILITIES.md}.
 */
public class ValidatorFactory {
    // Collection of all available validators.
    private final Set<ApplicationIdentifierValidator> validators;
    private final GS1DigitalLinkNormalizer gs1DigitalLinkNormalizer;
    private final DefaultGCPLengthProvider gcpLengthProvider;

    /** The rule engine behind {@code validate(...)}; created on first use, so the original API never loads it. */
    private static final class Engine {
        private static final Gs1IdentifierValidator INSTANCE =
                Gs1IdentifierValidator.tolerating(Gs1IdentifierValidator.PARTY_GLN_KEYS);
    }

    public ValidatorFactory(GS1DigitalLinkNormalizer gs1DigitalLinkNormalizer, DefaultGCPLengthProvider gcpLengthProvider) {
        this.validators = new LinkedHashSet<>();
        this.gs1DigitalLinkNormalizer = gs1DigitalLinkNormalizer;
        this.gcpLengthProvider = gcpLengthProvider;
        initializeValidators();
    }

    // Initializes all known GS1 identifier validators.
    private void initializeValidators() {
        // Validators not compliant with EPCIS but compliant with GS1 Digital Link
        this.validators.add(new GTINWeightAmountBestBeforeValidator());
        this.validators.add(new GTINLotSerialExpiryValidator());
        this.validators.add(new GTINCPVValidator());
        this.validators.add(new GTINWeightValidator());
        // Party-role GLNs (410, 411, 412, 413, 415): Digital-Link-only, no EPCIS URN form
        this.validators.add(new PartyRoleGlnValidator());
        // GMN (8013): Digital-Link-only, check character pair instead of a check digit
        this.validators.add(new GMNValidator());

        // Initialize all well known EPC validator implementations which are compliant with EPCIS
        this.validators.add(new CPIValidator());
        this.validators.add(new GCNValidator());
        this.validators.add(new GDTIValidator());
        this.validators.add(new GIAIValidator());
        this.validators.add(new GINCValidator());
        this.validators.add(new GRAIValidator());
        this.validators.add(new GSINValidator());
        this.validators.add(new GSRNPValidator());
        this.validators.add(new GSRNValidator());
        this.validators.add(new ITIPValidator());
        this.validators.add(new PGLNValidator());
        this.validators.add(new SGLNValidator());
        this.validators.add(new SSCCValidator());
        this.validators.add(new LGTINValidator());
        this.validators.add(new UPUIValidator());
        this.validators.add(new SGTINValidator());
    }


    /**
     * Validate a GS1 identifier string using the provided options.
     *
     * @param identifier        the raw GS1 identifier to validate (URN or Digital Link URI)
     * @param validationContext the validation flags:
     *                          epcisCompliant    – enforce EPCIS-compliant if true
     *                          validateCheckDigit– perform check-digit verification if true
     *                          gcpLength         – non-null for URI mode, null for URN mode
     * @return true if the identifier passes all checks in the first matching validator;
     * false if that validator’s validate method returns false
     * @throws UnsupportedGS1IdentifierException if no registered validator supports this identifier under the
     *                                           given epcisCompliant setting
     */
    public boolean validateIdentifier(final String identifier,
                                      final ValidationContext validationContext) {
        // Iterate through all registered validators and check if they support the identifier.
        for (final ApplicationIdentifierValidator validator : validators) {
            if (validator.supportsValidation(identifier, validationContext.isEpcisCompliant())) {
                return validator.validate(identifier, validationContext);
            }
        }

        // If no validator supports the identifier, throw an exception.
        throw new UnsupportedGS1IdentifierException(String.format("Identifier did not match any GS1 identifiers format: %s", identifier));
    }


    /**
     * Validate GS1 identifier from Digital Link URI using default ValidationContext.
     */
    public URL validateIdentifier(final URL digitalLink) throws MalformedURLException {
        final URL normalizedUrl = gs1DigitalLinkNormalizer.normalize(digitalLink);
        final String normalizedIdentifier = normalizedUrl.toString();
        final ValidationContext contextWithGcp = ValidationContext.builder()
                .gcpLength(gcpLengthProvider.getGcpLength(normalizedIdentifier))
                .build();

        if (validateIdentifier(normalizedIdentifier, contextWithGcp)) {
            return normalizedUrl;
        }

        throw new UnsupportedGS1IdentifierException("Identifier did not match any GS1 identifier format: " + digitalLink);
    }

    /**
     * Validate GS1 identifier from Digital Link URI using custom ValidationContext.
     */
    public URL validateIdentifier(final URL digitalLink,
                                  final ValidationContext context) {
        try {
            final URL normalizedUrl = gs1DigitalLinkNormalizer.normalize(digitalLink);
            final String normalizedIdentifier = normalizedUrl.toString();

            if (validateIdentifier(normalizedIdentifier, context)) {
                return normalizedUrl;
            }

            throw new UnsupportedGS1IdentifierException("Identifier did not match any GS1 identifier format: " + digitalLink);
        } catch (Exception e) {
            throw new ValidationException("Invalid GS1 Digital Link URI: " + digitalLink, e);
        }

    }

    /**
     * Validate a GS1 identifier string using the provided options.
     *
     * @param identifier the raw GS1 identifier to validate (URN or Digital Link URI)
     * @param gcpLength  GCP length
     * @return true if the identifier passes all checks in the first matching validator;
     * false if that validator’s validate method returns false
     * @throws UnsupportedGS1IdentifierException if no registered validator supports this identifier under the
     *                                           given epcisCompliant setting
     */
    @Deprecated(forRemoval = true, since = "1.0.0")
    public boolean validateIdentifier(final String identifier, final int gcpLength) {
        return validateIdentifier(identifier, ValidationContext.builder().gcpLength(gcpLength).build());
    }

    /**
     * Validate a GS1 identifier and say why: a GS1 Digital Link URI, an EPC URN or a GS1 element string.
     *
     * <p>Uses {@link ValidationContext#defaultContext()}: the identifier is judged as an EPCIS identifier
     * and check digits are verified. No GCP length is needed.
     *
     * @return the findings; {@link ValidationResult#isValid()} is true when none of them is an error
     */
    public ValidationResult validate(final String identifier) {
        return Engine.INSTANCE.validate(identifier, ValidationContext.defaultContext());
    }

    /**
     * Validate a GS1 identifier and say why, using the provided options.
     *
     * <p>Unlike {@link #validateIdentifier(String, ValidationContext)} this never throws for a bad
     * identifier and does not need a GCP length for a Digital Link URI; when one is given it is checked.
     * The party GLNs 410 to 413 in key position of a Digital Link URI, which are no primary key by the
     * GS1 Barcode Syntax Dictionary but have always been validated here, are reported as a warning
     * (and need {@code epcisCompliant(false)}, as before). For the strict reading use
     * {@link Gs1IdentifierValidator#strict()}.
     *
     * @param identifier        a GS1 Digital Link URI, an EPC URN or a GS1 element string
     * @param validationContext the validation flags; {@code null} means the defaults
     * @return the findings; {@link ValidationResult#isValid()} is true when none of them is an error
     */
    public ValidationResult validate(final String identifier, final ValidationContext validationContext) {
        return Engine.INSTANCE.validate(identifier, validationContext);
    }
}
