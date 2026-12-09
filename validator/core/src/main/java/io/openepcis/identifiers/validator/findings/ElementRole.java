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

/** Where in the identifier an AI was found. */
public enum ElementRole {
    /** The key of a Digital Link URI or of an EPC URN. */
    PRIMARY_KEY,
    /** A path qualifier of a Digital Link URI (lot, serial, ...) or the serial part of an EPC URN. */
    KEY_QUALIFIER,
    /** A query string parameter of a Digital Link URI. */
    DATA_ATTRIBUTE,
    /** An element of an element string, where position carries no role. */
    ELEMENT
}
