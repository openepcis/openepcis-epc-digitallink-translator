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
package io.openepcis.identifiers.validator.core.epcis.compliant;

import io.openepcis.core.exception.ValidationException;
import io.openepcis.identifiers.validator.ValidationContext;
import io.openepcis.identifiers.validator.core.ApplicationIdentifierValidator;
import io.openepcis.identifiers.validator.core.Matcher;
import io.openepcis.identifiers.validator.core.util.CheckDigitValidator;

import java.util.ArrayList;
import java.util.List;

import static io.openepcis.constants.ApplicationIdentifierConstants.GSIN_AI_URI_PREFIX;
import static io.openepcis.constants.ApplicationIdentifierConstants.GSIN_AI_URN_PREFIX;

/**
 * @deprecated since 0.9.7, for removal in the next major version: the per-key validators are replaced by the
 * rule engine. Use {@code ValidatorFactory.validateIdentifier(...)}, which stays, or
 * {@link io.openepcis.identifiers.validator.ValidatorFactory#analyzeIdentifier(String, io.openepcis.identifiers.validator.ValidationContext)}
 * for the findings (code, severity, message); see {@code validator/MIGRATION.md}.
 */
@Deprecated(since = "0.9.7", forRemoval = true)
@SuppressWarnings("removal") // implements the interface that goes with it
public class GSINValidator implements ApplicationIdentifierValidator {

    private static final List<Matcher> URN_MATCHERS = new ArrayList<>();
    private static final List<Matcher> URI_MATCHERS = new ArrayList<>();

    static {
        // GSIN Instance EPC URN identifier validation rules
        URN_MATCHERS.add(
                new Matcher(
                        "urn:epc:id:gsin:.*",
                        "Invalid GSIN, GSIN should start with \"urn:epc:id:gsin:\" (Ex: urn:epc:id:gsin:123456.7890123456). Please check the provided URN: %s"));
        URN_MATCHERS.add(
                new Matcher(
                        "urn:epc:id:gsin:[0-9]{6,12}.*",
                        "Invalid GSIN, GSIN should consist of GCP with 6-12 digits (Ex: urn:epc:id:gsin:123456.7890123456). Please check the provided URN: %s"));
        URN_MATCHERS.add(
                new Matcher(
                        "urn:epc:id:gsin:[0-9]{6,12}\\.[0-9]{4,10}",
                        "Invalid GSIN, GSIN should consist of 17 digits with GCP 6-12 digits (Ex: urn:epc:id:gsin:123456.7890123456). Please check the provided URN: %s") {

                    @Override
                    public void validate(final String urn) throws ValidationException {
                        super.validate(urn);

                        final String gsin =
                                urn.substring(urn.indexOf(GSIN_AI_URN_PREFIX) + GSIN_AI_URN_PREFIX.length(), urn.indexOf("."))
                                        + urn.substring(urn.indexOf(".") + 1);

                        if (gsin.length() != 16 || gsin.matches(".*\\D.*")) {
                            throw new ValidationException(
                                    String.format(
                                            "Invalid GSIN, GSIN should consist of 17 digits (Ex: urn:epc:id:gsin:123456.7890123456). Please check the provided URN: %s", urn));
                        }
                    }
                });

        // GCN Instance EPC Digital Link URI identifier validation rules
        URI_MATCHERS.add(
                new Matcher(
                        "(http|https)://.*",
                        "Invalid GSIN, GSIN should start with Domain name (Ex: https://id.gs1.org/402/12345607890123456). Please check the URI: %s"));
        URI_MATCHERS.add(
                new Matcher(
                        "(http|https)://.*./402/[0-9]{17}",
                        "Invalid GSIN, GSIN should consist of 17 digits (Ex: https://id.gs1.org/402/12345607890123456). Please check the URI: %s") {

                    @Override
                    public void validate(final String uri, final int gcpLength) throws ValidationException {
                        super.validate(uri);

                        // Check the provided GCP Length is between 6 and 12 digits
                        if (!(gcpLength >= 6 && gcpLength <= 12)) {
                            throw new ValidationException(String.format("GCP Length should be between 6-12 digits. Please check the provided GCP Length: %s", gcpLength));
                        }
                    }

                    @Override
                    public void validate(final String uri, final ValidationContext validationContext) throws ValidationException {
                        validate(uri, validationContext.getGcpLength());

                        if (!validationContext.isValidateCheckDigit()) {
                            return;
                        }

                        CheckDigitValidator.validateGSIN(uri);
                    }
                });
    }

    @Override
    public boolean supportsValidation(final String identifier) {
        // For URN identifier check if identifier contains the specific GSIN URN part: ":gsin:
        if (identifier.contains(GSIN_AI_URN_PREFIX)) {
            return true;
        }

        // For URI identifier check if identifier contains "/8010/" (with or without "/402/")
        return identifier.contains(GSIN_AI_URI_PREFIX);
    }

    @Override
    public boolean supportsValidation(final String identifier, final boolean isEpcisCompliant) {
        // As its already EPCIS compliant, return the result of the supportsValidation method
        return supportsValidation(identifier);
    }

    /**
     * Validate without gcpLength. This method is intended for URN validations.
     */
    @Override
    public boolean validate(final String identifier, final ValidationContext validationContext) throws ValidationException {
        // Determine identifier type directly from the provided identifier
        boolean isUrn = identifier.contains(GSIN_AI_URN_PREFIX);

        // Select the correct matcher list based on identifier type and level.
        List<Matcher> matchers;

        if (isUrn) {
            // Choose the appropriate URN matchers based on whether it's a class-level URN.
            matchers = URN_MATCHERS;
        } else {
            // For Digital Link URIs, ensure a valid GCP length is provided.
            if (validationContext.getGcpLength() == null) {
                throw new ValidationException("Digital Link URI detected. Use validate(String, int) to validate Digital Link URIs with a GCP length.");
            }
            matchers = URI_MATCHERS;
        }

        // Iterate over the chosen matchers and validate the identifier.
        for (Matcher m : matchers) {
            if (isUrn) {
                m.validate(identifier);
            } else {
                m.validate(identifier, validationContext);
            }
        }

        return true;
    }
}
