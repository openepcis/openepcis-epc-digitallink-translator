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
package io.openepcis.identifiers.validator.gs1;

import io.openepcis.identifiers.validator.gs1.dictionary.AiComponent;
import io.openepcis.identifiers.validator.gs1.dictionary.AiSpec;
import io.openepcis.identifiers.validator.gs1.dictionary.Gs1SyntaxDictionary;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The content checks of the dictionary this library implements, and an account of those it does not. */
class LintersTest {

    /** A new dictionary release with a linter nobody has looked at must not pass silently. */
    @Test
    void everyLinterOfTheDictionaryIsAccountedFor() {
        final Set<String> unknown = new TreeSet<>();
        for (final AiSpec spec : Gs1SyntaxDictionary.bundled().all()) {
            for (final AiComponent component : spec.components()) {
                for (final String linter : component.linters()) {
                    final boolean known = Linters.isImplemented(linter)
                            || Linters.NOT_EVALUATED.contains(linter)
                            || Linters.CHECK_DIGIT.equals(linter)
                            || Linters.CHECK_CHARACTER_PAIR.equals(linter)
                            || linter.startsWith("gcppos");
                    if (!known) {
                        unknown.add(linter);
                    }
                }
            }
        }
        assertEquals(Set.of(), unknown);
    }

    @Test
    void dates() {
        assertNull(Linters.check("yymmdd", "271231"));
        assertNull(Linters.check("yymmdd", "240229"));
        assertNotNull(Linters.check("yymmdd", "230229"));
        assertNotNull(Linters.check("yymmdd", "271300"));
        assertNotNull(Linters.check("yymmdd", "271200"), "day 00 only where the dictionary says yymmd0");
        assertNull(Linters.check("yymmd0", "271200"));
        assertNotNull(Linters.check("yymmd0", "270031"));
        assertNotNull(Linters.check("yymmd0", "270431"));
        assertNull(Linters.check("yyyymmdd", "20240229"));
        assertNotNull(Linters.check("yyyymmdd", "19000229"));
        assertNull(Linters.check("hhmi", "2359"));
        assertNotNull(Linters.check("hhmi", "2460"));
    }

    @Test
    void contentRules() {
        assertNull(Linters.check("zero", "0"));
        assertNotNull(Linters.check("zero", "1"));
        assertNull(Linters.check("pieceoftotal", "0102"));
        assertNotNull(Linters.check("pieceoftotal", "0201"));
        assertNotNull(Linters.check("pieceoftotal", "0002"));
        assertNotNull(Linters.check("pieceoftotal", "0100"));
        assertNull(Linters.check("nozeroprefix", "123"));
        assertNull(Linters.check("nozeroprefix", "0"));
        assertNotNull(Linters.check("nozeroprefix", "0123"));
        assertNull(Linters.check("hasnondigit", "12A"));
        assertNotNull(Linters.check("hasnondigit", "123"));
        assertNull(Linters.check("iso3166", "999"), "a linter that is not evaluated finds nothing");
    }
}
