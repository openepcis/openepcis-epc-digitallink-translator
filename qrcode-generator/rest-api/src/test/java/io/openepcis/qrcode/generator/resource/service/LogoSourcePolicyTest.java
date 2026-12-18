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
package io.openepcis.qrcode.generator.resource.service;

import jakarta.ws.rs.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LogoSourcePolicyTest {

    private final LogoSourcePolicy policy = new LogoSourcePolicy();

    @BeforeEach
    void setUp() {
        policy.allowedHosts = List.of("benelog.com", "*.benelog.com", "openepcis.io", "*.openepcis.io", "openepcis.org", "*.openepcis.org");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "openepcis-logo.png",
            "gs1-logo.png",
            "https://benelog.com/logo.png",
            "https://www.benelog.com/logo.png",
            "https://openepcis.io/img/logo.png",
            "https://ref.openepcis.org/logo.png",
            "HTTPS://OpenEPCIS.io/logo.png",
    })
    void accepts(final String logo) {
        assertDoesNotThrow(() -> policy.check(logo));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://monochrome.io/logo.png",
            "https://evilbenelog.com/logo.png",
            "https://benelog.com.example.org/logo.png",
            "https://user@benelog.com/logo.png",
            "http://benelog.com/logo.png",
            "http://10.0.0.1/logo.png",
            "file:///etc/passwd",
            "/etc/passwd",
            "../../etc/passwd",
            "jar:file:/app/lib/x.jar!/openepcis-logo.png",
            "missing-logo.png",
    })
    void refuses(final String logo) {
        assertThrows(BadRequestException.class, () -> policy.check(logo));
    }
}
