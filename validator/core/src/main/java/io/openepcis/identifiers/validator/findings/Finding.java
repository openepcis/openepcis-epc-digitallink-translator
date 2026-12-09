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

import java.util.List;
import java.util.Objects;

/**
 * One thing the validator has to say about an identifier.
 *
 * @param code     stable machine code; branch on this
 * @param severity {@link Severity#ERROR} makes the identifier invalid, {@link Severity#WARNING} does not
 * @param message  English text for a human reader; wording may change between releases
 * @param ai       the Application Identifier the finding is about, or {@code null} when it concerns the whole identifier
 * @param sources  the documents the rule was read from (see {@link Sources}); empty when the rule is a convention of this library
 */
public record Finding(FindingCode code, Severity severity, String message, String ai, List<String> sources) {

    public Finding {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(message, "message");
        sources = sources == null ? List.of() : List.copyOf(sources);
    }

    public static Finding error(final FindingCode code, final String ai, final String message, final String... sources) {
        return new Finding(code, Severity.ERROR, message, ai, List.of(sources));
    }

    public static Finding warning(final FindingCode code, final String ai, final String message, final String... sources) {
        return new Finding(code, Severity.WARNING, message, ai, List.of(sources));
    }

    public boolean isError() {
        return severity == Severity.ERROR;
    }

    public boolean isWarning() {
        return severity == Severity.WARNING;
    }
}
