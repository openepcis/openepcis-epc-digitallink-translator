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
package io.openepcis.identifiers.validator.gs1.dictionary;

import java.util.List;

/**
 * One GS1 Application Identifier as the GS1 Barcode Syntax Dictionary defines it.
 *
 * @param ai                  the AI, digits only
 * @param title               the data title ({@code GTIN}, {@code BATCH/LOT})
 * @param fixedLength         dictionary flag {@code *}: pre-defined length, needs no FNC1 separator
 * @param dlAttribute         dictionary flag {@code ?}: permitted as a Digital Link data attribute
 * @param components          the parts of the value, in order
 * @param required            every {@code req=} of the entry; each is a list of alternatives, each alternative
 *                            a group of AI patterns that must all be present ({@code 01+21})
 * @param excluded            AI patterns ({@code 394n}) this AI must not be paired with
 * @param dlQualifierSequences {@code null} unless the AI is a Digital Link primary key; then the alternative
 *                            ordered qualifier sequences (empty when the key takes no qualifier)
 */
public record AiSpec(
        String ai,
        String title,
        boolean fixedLength,
        boolean dlAttribute,
        List<AiComponent> components,
        List<List<List<String>>> required,
        List<String> excluded,
        List<List<String>> dlQualifierSequences) {

    public boolean isDigitalLinkPrimaryKey() {
        return dlQualifierSequences != null;
    }

    /** Every qualifier AI this key accepts, over all alternatives. */
    public List<String> qualifiers() {
        return dlQualifierSequences == null
                ? List.of()
                : dlQualifierSequences.stream().flatMap(List::stream).distinct().toList();
    }

    public int minLength() {
        return components.stream().filter(c -> !c.optional()).mapToInt(AiComponent::min).sum();
    }

    public int maxLength() {
        return components.stream().mapToInt(AiComponent::max).sum();
    }
}
