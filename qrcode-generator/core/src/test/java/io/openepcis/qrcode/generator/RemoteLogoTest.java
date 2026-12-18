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
package io.openepcis.qrcode.generator;

import com.sun.net.httpserver.HttpServer;
import io.openepcis.qrcode.generator.exception.LogoUnavailableException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * A logo named by an http(s) address comes from that host only, and only up to a size limit.
 */
class RemoteLogoTest {

    private HttpServer server;
    private String base;

    @BeforeEach
    void start() throws Exception {
        final byte[] png;
        try (InputStream in = Objects.requireNonNull(getClass().getClassLoader().getResourceAsStream("images/Logo.png"))) {
            png = in.readAllBytes();
        }
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/logo.png", exchange -> {
            exchange.sendResponseHeaders(200, png.length);
            exchange.getResponseBody().write(png);
            exchange.close();
        });
        server.createContext("/moved.png", exchange -> {
            exchange.getResponseHeaders().add("Location", base + "/logo.png");
            exchange.sendResponseHeaders(302, -1);
            exchange.close();
        });
        server.createContext("/huge.png", exchange -> {
            exchange.sendResponseHeaders(200, 0);
            exchange.getResponseBody().write(new byte[3 * 1024 * 1024]);
            exchange.close();
        });
        server.createContext("/page.html", exchange -> {
            final byte[] html = "<html></html>".getBytes();
            exchange.sendResponseHeaders(200, html.length);
            exchange.getResponseBody().write(html);
            exchange.close();
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private static QrCodeConfig withLogo(final String url) {
        return QrCodeConfig.builder().data("https://www.example.com").logoResourceUrl(url).logoScale(0.2f).build();
    }

    @Test
    void loadsLogo() {
        assertDoesNotThrow(() -> new QrCodeGenerator().generateQRCode(withLogo(base + "/logo.png")));
    }

    @Test
    void doesNotFollowRedirects() {
        assertThrows(LogoUnavailableException.class, () -> new QrCodeGenerator().generateQRCode(withLogo(base + "/moved.png")));
    }

    @Test
    void reportsAMissingLogo() {
        assertThrows(LogoUnavailableException.class, () -> new QrCodeGenerator().generateQRCode(withLogo(base + "/missing.png")));
    }

    @Test
    void reportsALogoThatIsNotAnImage() {
        assertThrows(LogoUnavailableException.class, () -> new QrCodeGenerator().generateQRCode(withLogo(base + "/page.html")));
    }

    @Test
    void refusesLogosAboveTheSizeLimit() {
        assertThrows(LogoUnavailableException.class, () -> new QrCodeGenerator().generateQRCode(withLogo(base + "/huge.png")));
    }
}
