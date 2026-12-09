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
 * One component of an AI's data field, as the GS1 Barcode Syntax Dictionary writes it
 * ({@code N14,csum,gcppos2} or {@code [X..17]}).
 *
 * @param type     {@code N} numeric, {@code X} CSET 82, {@code Y} CSET 39, {@code Z} base64url
 * @param min      shortest length
 * @param max      longest length
 * @param optional written in square brackets: may be absent altogether
 * @param linters  names of the content checks the dictionary attaches to the component
 */
public record AiComponent(char type, int min, int max, boolean optional, List<String> linters) {

    public AiComponent {
        linters = List.copyOf(linters);
    }

    /** The GS1 Company Prefix starts at this 1-based position of the component, or 0 when it holds none. */
    public int gcpPosition() {
        for (final String linter : linters) {
            if (linter.startsWith("gcppos")) {
                return Integer.parseInt(linter.substring("gcppos".length()));
            }
        }
        return 0;
    }

    /** Whether {@code c} belongs to the character set of this component. */
    public boolean accepts(final char c) {
        return switch (type) {
            case 'N' -> c >= '0' && c <= '9';
            case 'X' -> CSET_82.indexOf(c) >= 0;
            case 'Y' -> CSET_39.indexOf(c) >= 0;
            case 'Z' -> CSET_64.indexOf(c) >= 0;
            default -> false;
        };
    }

    public String typeName() {
        return switch (type) {
            case 'N' -> "digits";
            case 'X' -> "GS1 AI encodable character set 82";
            case 'Y' -> "GS1 AI encodable character set 39";
            case 'Z' -> "base64url characters";
            default -> String.valueOf(type);
        };
    }

    private static final String CSET_82 =
            "!\"%&'()*+,-./0123456789:;<=>?ABCDEFGHIJKLMNOPQRSTUVWXYZ_abcdefghijklmnopqrstuvwxyz";
    private static final String CSET_39 = "#-/0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String CSET_64 =
            "-0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ_abcdefghijklmnopqrstuvwxyz=";
}
