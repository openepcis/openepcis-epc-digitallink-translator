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

/**
 * One AI with its value, as read from an identifier of any form.
 *
 * @param ai    the Application Identifier, digits only
 * @param value the value in plain form: percent-encoding and URN escapes resolved
 * @param role  where in the identifier it stood
 */
public record Element(String ai, String value, ElementRole role) {
}
