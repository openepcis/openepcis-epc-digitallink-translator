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
package io.openepcis.identifiers.validator.core;

import io.openepcis.core.exception.ValidationException;

/**
 * @deprecated since 0.9.7, for removal in the next major version. No replacement: unused, a leftover of the per-key
 * validators, see {@code validator/MIGRATION.md}.
 */
@Deprecated(since = "0.9.7", forRemoval = true)
public interface PatternValidator {

  // Validate the URN against each of the Pattern populated in urnPatterns()
  void validateURN(final String urn) throws ValidationException;

  // Validate the Web URI against each of the Pattern populated in dluriPatterns()
  void validateURI(final String uri, final int GCPLength) throws ValidationException;
}
