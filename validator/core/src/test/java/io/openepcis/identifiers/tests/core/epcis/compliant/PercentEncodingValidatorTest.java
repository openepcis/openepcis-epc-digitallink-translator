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
package io.openepcis.identifiers.tests.core.epcis.compliant;

import io.openepcis.identifiers.tests.core.epcis.ApplicationIdentifierValidationTestUtil;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * A Digital Link percent-encoded as GS1 Digital Link URI Syntax 1.2 requires is valid, and its
 * value is measured in characters, not in escapes. The URN of the same key, with the escapes of
 * EPC TDS, is valid too.
 */
class PercentEncodingValidatorTest {

    private static final String H1_DL = "%21%22%25%26%27%28%29%2A%2B%2C";
    private static final String H2_DL = "-.%2F%3A%3B%3C%3D%3E%3F_";

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "https://id.gs1.org/01/12345678901231/21/{H1}{H2}|6",
        "https://id.gs1.org/8003/043847837483703{H1}|6",
        "https://id.gs1.org/8003/043847837483703{H2}|6",
        "https://id.gs1.org/8004/7324878{H1}{H2}|6",
        "https://id.gs1.org/253/1247575784846{H1}|6",
        "https://id.gs1.org/414/4374736473640/254/{H1}{H2}|12",
        "https://id.gs1.org/8006/646734858938493844/21/{H1}{H2}|6",
        "https://id.gs1.org/01/57875874837438/235/{H1}{H2}|6",
        "https://id.gs1.org/401/4849304738473{H1}|8",
        "https://id.gs1.org/01/12345678901231/10/{H1}{H2}|6",
        "https://id.gs1.org/8010/061414111111111111111-A%23%2F/8011/1234|7",
    })
    void encodedDigitalLinkIsValid(final String template, final int gcpLength) {
        ApplicationIdentifierValidationTestUtil.assertValid(template.replace("{H1}", H1_DL).replace("{H2}", H2_DL), gcpLength);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "https://id.gs1.org/01/12345678901231/21/%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F|6",
        "urn:epc:id:sgtin:234567.1890123.%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F%2F|0",
        "https://id.gs1.org/8003/0438478374837031234567890%2F%2F%2F%2F%2F|6",
        "urn:epc:id:grai:438478.374837.31234567890%2F%2F%2F%2F%2F|0",
    })
    void escapesCountAsOneCharacter(final String identifier, final int gcpLength) {
        if (gcpLength == 0) {
            ApplicationIdentifierValidationTestUtil.assertValid(identifier);
        } else {
            ApplicationIdentifierValidationTestUtil.assertValid(identifier, gcpLength);
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "https://id.gs1.org/01/12345678901231/21/%21%21%21%21%21%21%21%21%21%21%21%21%21%21%21%21%21%21%21%21%21|6",
        "https://id.gs1.org/8003/0438478374837031234567890%2F%2F%2F%2F%2F%2F|6",
    })
    void tooLongOnceDecoded(final String identifier, final int gcpLength) {
        ApplicationIdentifierValidationTestUtil.assertInvalid(identifier, gcpLength);
    }
}
