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

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.BadRequestException;
import org.apache.commons.lang3.StringUtils;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Decides which {@code logoResourceUrl} a caller may send. Allowed are the logos the service
 * ships, named by file name as {@code /qr/design-presets} lists them, and HTTPS addresses on
 * the configured hosts. Anything else (other hosts, plain HTTP, file paths, {@code file:} URLs)
 * is refused, so a request cannot make the service read local files or reach other hosts.
 */
@ApplicationScoped
public class LogoSourcePolicy {

    private static final Pattern BUNDLED_NAME = Pattern.compile("[A-Za-z0-9][A-Za-z0-9._-]*");

    // An entry "example.com" allows that host, "*.example.com" every host below it.
    @ConfigProperty(name = "openepcis.qr.logo.allowed-hosts",
            defaultValue = "benelog.com,*.benelog.com,openepcis.io,*.openepcis.io,openepcis.org,*.openepcis.org")
    List<String> allowedHosts;

    public void check(final String logoResourceUrl) {
        if (StringUtils.isBlank(logoResourceUrl)) {
            return;
        }
        if (BUNDLED_NAME.matcher(logoResourceUrl).matches() && !logoResourceUrl.contains("..")) {
            if (LogoSourcePolicy.class.getClassLoader().getResource(logoResourceUrl) != null) {
                return;
            }
            throw refused(logoResourceUrl, "no bundled logo has this name");
        }
        final URI uri;
        try {
            uri = new URI(logoResourceUrl);
        } catch (URISyntaxException e) {
            throw refused(logoResourceUrl, "not a valid URL");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getRawUserInfo() != null) {
            throw refused(logoResourceUrl, "only https addresses are accepted");
        }
        final String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (allowedHosts.stream().map(h -> h.trim().toLowerCase(Locale.ROOT)).noneMatch(h -> matches(h, host))) {
            throw refused(logoResourceUrl, "the host is not one of " + String.join(", ", allowedHosts));
        }
    }

    private static boolean matches(final String pattern, final String host) {
        return pattern.startsWith("*.") ? host.endsWith(pattern.substring(1)) : host.equals(pattern);
    }

    private static BadRequestException refused(final String logoResourceUrl, final String reason) {
        return new BadRequestException("logoResourceUrl " + logoResourceUrl + " is not accepted: " + reason
                + ". Use a bundled logo from /qr/design-presets or an https address on an allowed host.");
    }
}
