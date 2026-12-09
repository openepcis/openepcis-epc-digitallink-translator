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
import java.util.Optional;

/**
 * The outcome of validating one identifier: what it was read as, and everything found.
 *
 * <p>Producing a result never throws for bad input; a broken identifier is a result with
 * errors, not an exception.
 *
 * @param identifier the input, unchanged
 * @param form       how the input was read
 * @param elements   the AIs and values found in it, in order; empty when it could not be read
 * @param findings   errors first in detection order, then warnings
 */
public record ValidationResult(String identifier, IdentifierForm form, List<Element> elements, List<Finding> findings) {

    public ValidationResult {
        elements = elements == null ? List.of() : List.copyOf(elements);
        findings = findings == null ? List.of() : List.copyOf(findings);
    }

    /** True when there is no finding of severity {@link Severity#ERROR}. Warnings do not make an identifier invalid. */
    public boolean isValid() {
        return findings.stream().noneMatch(Finding::isError);
    }

    public List<Finding> errors() {
        return findings.stream().filter(Finding::isError).toList();
    }

    public List<Finding> warnings() {
        return findings.stream().filter(Finding::isWarning).toList();
    }

    public boolean hasWarnings() {
        return findings.stream().anyMatch(Finding::isWarning);
    }

    public boolean has(final FindingCode code) {
        return findings.stream().anyMatch(f -> f.code() == code);
    }

    public Optional<Finding> first(final FindingCode code) {
        return findings.stream().filter(f -> f.code() == code).findFirst();
    }
}
