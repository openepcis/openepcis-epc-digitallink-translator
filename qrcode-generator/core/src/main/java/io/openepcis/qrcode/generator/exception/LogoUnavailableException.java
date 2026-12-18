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
package io.openepcis.qrcode.generator.exception;

import io.quarkus.runtime.annotations.RegisterForReflection;

import java.io.Serial;

/**
 * The logo the configuration names cannot be loaded: not found, not answering in time, too
 * large, or not an image. The request has to name a different logo; the generator itself is fine.
 */
@RegisterForReflection
public class LogoUnavailableException extends QrCodeGeneratorException {

    @Serial
    private static final long serialVersionUID = 1L;

    public LogoUnavailableException(final String message) {
        super(message);
    }

    public LogoUnavailableException(final String message, final Throwable cause) {
        super(message, cause);
    }
}
