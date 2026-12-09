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

import java.util.Optional;

/**
 * Carried by the exceptions {@code ValidatorFactory.validateIdentifier(...)} throws when the rule
 * engine answered: the full result behind the one message an exception has room for.
 *
 * <p>The exceptions themselves keep their types, {@code ValidationException} and
 * {@code UnsupportedGS1IdentifierException}, so existing {@code catch} clauses keep working. To get
 * at the findings use {@link #of(Throwable)}, which also looks at the causes and answers empty for
 * an exception of the per-key validators, which has none:
 *
 * <pre>{@code
 * try {
 *     validatorFactory.validateIdentifier(identifier, context);
 * } catch (ValidationException e) {
 *     ValidationFindings.of(e).ifPresent(result -> log(result.errors().get(0).code()));
 * }
 * }</pre>
 */
public interface ValidationFindings {

    /** Everything the rule engine found, not only the error the exception message words. */
    ValidationResult getResult();

    /** The first error, the one the exception message words. */
    default Finding getFinding() {
        return getResult().errors().get(0);
    }

    /** The code of the first error. */
    default FindingCode getCode() {
        return getFinding().code();
    }

    /** The result carried by the exception or by one of its causes; empty when none carries one. */
    static Optional<ValidationResult> of(final Throwable thrown) {
        Throwable t = thrown;
        for (int depth = 0; t != null && depth < 16; depth++, t = t.getCause()) {
            if (t instanceof ValidationFindings carrier) {
                return Optional.of(carrier.getResult());
            }
        }
        return Optional.empty();
    }
}
