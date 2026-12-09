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
package io.openepcis.identifiers.validator.deployment;

import io.openepcis.digitallink.utils.DefaultGCPLengthProvider;
import io.openepcis.identifiers.validator.ValidationContext;
import io.openepcis.identifiers.validator.ValidatorFactory;
import io.openepcis.identifiers.validator.findings.FindingCode;
import io.openepcis.identifiers.validator.findings.ValidationResult;
import io.quarkus.test.QuarkusUnitTest;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Inject;
import org.jboss.shrinkwrap.api.ShrinkWrap;
import org.jboss.shrinkwrap.api.spec.JavaArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The extension in a running Quarkus application: {@code ValidatorFactory} is injectable
 * without the application declaring it, and both of its APIs answer.
 */
@SuppressWarnings("removal") // also calls the original API on the injected bean
class ValidatorExtensionTest {

    /** What an application brings along: the GCP length provider the producer asks for. */
    @ApplicationScoped
    public static class Collaborators {
        @Produces
        DefaultGCPLengthProvider gcpLengthProvider() {
            return DefaultGCPLengthProvider.getInstance();
        }
    }

    @RegisterExtension
    static final QuarkusUnitTest APPLICATION = new QuarkusUnitTest()
            .setArchiveProducer(() -> ShrinkWrap.create(JavaArchive.class).addClass(Collaborators.class));

    @Inject
    ValidatorFactory validatorFactory;

    @Test
    void theOriginalApiAnswers() {
        final ValidationContext context = ValidationContext.builder().gcpLength(7).build();
        assertTrue(validatorFactory.validateIdentifier("https://id.gs1.org/01/09521000002159/21/A1", context));
        assertTrue(validatorFactory.validateIdentifier("urn:epc:id:sgtin:9521000.000215.A1", ValidationContext.defaultContext()));
        assertThrows(RuntimeException.class,
                () -> validatorFactory.validateIdentifier("https://id.gs1.org/01/09521000002150", context));
    }

    @Test
    void theFindingsApiAnswers() {
        assertTrue(validatorFactory.validate("https://id.gs1.org/01/09521000002159/21/A1").isValid());
        final ValidationResult result = validatorFactory.validate("https://id.gs1.org/03/09521000002159");
        assertFalse(result.isValid());
        assertTrue(result.has(FindingCode.DL_AI_NOT_PERMITTED));
    }
}
