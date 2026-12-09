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

import io.openepcis.identifiers.validator.ValidationContext;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The options of a validation are what they were: three settings, their defaults, value semantics and text form. */
class ValidationContextTest {

    @Test
    void defaults() {
        final ValidationContext context = ValidationContext.defaultContext();
        assertTrue(context.isEpcisCompliant());
        assertTrue(context.isValidateCheckDigit());
        assertNull(context.getGcpLength());
        assertEquals(context, ValidationContext.builder().build());
    }

    @Test
    void builderSetsEachOption() {
        final ValidationContext context = ValidationContext.builder().epcisCompliant(false).validateCheckDigit(false).gcpLength(7).build();
        assertEquals(false, context.isEpcisCompliant());
        assertEquals(false, context.isValidateCheckDigit());
        assertEquals(7, context.getGcpLength());
    }

    @Test
    void valueSemanticsAndTextForm() {
        final ValidationContext a = ValidationContext.builder().gcpLength(7).build();
        final ValidationContext b = ValidationContext.builder().gcpLength(7).build();
        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertNotEquals(a, ValidationContext.builder().gcpLength(8).build());
        assertNotEquals(a, ValidationContext.builder().gcpLength(7).epcisCompliant(false).build());
        assertEquals("ValidationContext(epcisCompliant=true, validateCheckDigit=true, gcpLength=7)", a.toString());
        assertEquals("ValidationContext(epcisCompliant=true, validateCheckDigit=true, gcpLength=null)",
                ValidationContext.defaultContext().toString());
    }
}
