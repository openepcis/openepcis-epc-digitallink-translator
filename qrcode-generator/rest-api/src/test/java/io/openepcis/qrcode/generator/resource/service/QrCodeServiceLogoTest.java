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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.openepcis.qrcode.generator.QrCodeConfig;
import io.openepcis.qrcode.generator.QrCodeGenerator;
import io.openepcis.qrcode.generator.resource.params.QrCodeGenerationParams;
import jakarta.ws.rs.BadRequestException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A logo on an allowed host that cannot be loaded is the caller's to fix: 400, not 500.
 */
class QrCodeServiceLogoTest {

    private HttpServer server;

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void missingLogoIsABadRequest() throws Exception {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.start();
        final QrCodeService service = new QrCodeService();
        service.qrCodeGenerator = new QrCodeGenerator();
        service.objectMapper = new ObjectMapper();
        // The local test server is not on an allowed https host; the policy has its own test.
        service.logoSourcePolicy = new LogoSourcePolicy() {
            @Override
            public void check(final String logoResourceUrl) {
            }
        };
        service.cacheEnabled = false;
        service.cacheMaximumWeightBytes = 1024;
        service.cacheExpireAfterWrite = Duration.ofMinutes(1);
        service.initCache();

        final String logo = "http://127.0.0.1:" + server.getAddress().getPort() + "/missing.png";
        final QrCodeConfig config = QrCodeConfig.builder().data("https://openepcis.io").logoResourceUrl(logo).logoScale(0.2f).build();
        final BadRequestException e = assertThrows(BadRequestException.class,
                () -> service.generate(new QrCodeGenerationParams(), config).await().atMost(Duration.ofSeconds(10)));
        assertTrue(e.getMessage().contains("HTTP 404"), e.getMessage());
    }
}
