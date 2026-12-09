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
package io.openepcis.identifiers.validator.findings;

import io.openepcis.core.exception.ValidationException;

import java.util.Objects;

/**
 * The {@link ValidationException} of {@code ValidatorFactory.validateIdentifier(...)} when the rule
 * engine answered: its message is the first error, {@link #getResult()} has all of it.
 */
public class IdentifierValidationException extends ValidationException implements ValidationFindings {

    private static final long serialVersionUID = 1L;

    private final transient ValidationResult result;

    public IdentifierValidationException(final String message, final ValidationResult result) {
        super(message);
        this.result = Objects.requireNonNull(result, "result");
    }

    public IdentifierValidationException(final String message, final Throwable cause, final ValidationResult result) {
        super(message, cause);
        this.result = Objects.requireNonNull(result, "result");
    }

    @Override
    public ValidationResult getResult() {
        return result;
    }
}
