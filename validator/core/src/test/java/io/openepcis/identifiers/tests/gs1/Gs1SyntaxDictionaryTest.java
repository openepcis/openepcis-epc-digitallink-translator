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
package io.openepcis.identifiers.tests.gs1;

import io.openepcis.identifiers.validator.gs1.dictionary.AiSpec;
import io.openepcis.identifiers.validator.gs1.dictionary.Gs1SyntaxDictionary;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The bundled GS1 Barcode Syntax Dictionary is read as GS1 wrote it. */
class Gs1SyntaxDictionaryTest {

    private final Gs1SyntaxDictionary dictionary = Gs1SyntaxDictionary.bundled();

    @Test
    void releaseIsTheOneTheSourcesName() {
        assertEquals("2026-01-27", dictionary.release());
        assertTrue(io.openepcis.identifiers.validator.findings.Sources.SYNTAX_DICTIONARY.endsWith(dictionary.release()));
    }

    @Test
    void theSixteenDigitalLinkPrimaryKeys() {
        assertEquals(Set.of("00", "01", "253", "255", "401", "402", "414", "415", "417",
                "8003", "8004", "8006", "8010", "8013", "8017", "8018"), dictionary.digitalLinkPrimaryKeys());
    }

    @Test
    void gtin() {
        final AiSpec gtin = dictionary.find("01").orElseThrow();
        assertEquals("GTIN", gtin.title());
        assertTrue(gtin.fixedLength());
        assertTrue(gtin.dlAttribute());
        assertEquals(14, gtin.minLength());
        assertEquals(14, gtin.maxLength());
        assertEquals(List.of("csum", "gcppos2"), gtin.components().get(0).linters());
        assertEquals(2, gtin.components().get(0).gcpPosition());
        assertEquals(List.of(List.of("22", "10", "21"), List.of("235")), gtin.dlQualifierSequences());
        assertEquals(List.of("255", "37"), gtin.excluded());
    }

    @Test
    void madeToOrderGtinAndHidriHaveNoDigitalLinkRole() {
        for (final String ai : List.of("03", "8014")) {
            final AiSpec spec = dictionary.find(ai).orElseThrow();
            assertFalse(spec.isDigitalLinkPrimaryKey(), ai);
            assertFalse(spec.dlAttribute(), ai);
            assertFalse(dictionary.digitalLinkQualifiers().contains(ai), ai);
        }
        assertEquals(List.of("01", "02", "37"), dictionary.find("03").orElseThrow().excluded());
    }

    @Test
    void optionalComponentsAndVariableLengths() {
        final AiSpec grai = dictionary.find("8003").orElseThrow();
        assertEquals(3, grai.components().size());
        assertEquals(List.of("zero"), grai.components().get(0).linters());
        assertTrue(grai.components().get(2).optional());
        assertEquals(14, grai.minLength());
        assertEquals(30, grai.maxLength());
        final AiSpec lot = dictionary.find("10").orElseThrow();
        assertEquals(1, lot.minLength());
        assertEquals(20, lot.maxLength());
        assertFalse(lot.fixedLength());
    }

    @Test
    void rangesAndRequirements() {
        assertTrue(dictionary.contains("3100") && dictionary.contains("3105") && !dictionary.contains("3106"));
        assertTrue(dictionary.contains("91") && dictionary.contains("99"));
        assertFalse(dictionary.contains("05"));
        assertNull(dictionary.find("410").orElseThrow().dlQualifierSequences());
        // req=01+21 style groups survive: IMEI needs GTIN and serial together
        assertEquals(List.of(List.of(List.of("01", "21"))), dictionary.find("8040").orElseThrow().required());
        assertEquals(List.of(List.of(List.of("8020"))), dictionary.find("415").orElseThrow().required());
    }

    @Test
    void patterns() {
        assertTrue(Gs1SyntaxDictionary.matches("310n", "3103"));
        assertTrue(Gs1SyntaxDictionary.matches("35nn", "3599"));
        assertFalse(Gs1SyntaxDictionary.matches("310n", "3113"));
        assertFalse(Gs1SyntaxDictionary.matches("37", "370"));
    }

    @Test
    void aDictionaryOfOnesOwnCanBeRead() throws Exception {
        final Gs1SyntaxDictionary own = Gs1SyntaxDictionary.parse(new StringReader(
                "# Release: 2099-01-01\n\n01  *?  N14,csum,gcppos2  dlpkey=10  # GTIN\n10  ?  X..20  req=01  # LOT\n"));
        assertEquals("2099-01-01", own.release());
        assertEquals(Set.of("01"), own.digitalLinkPrimaryKeys());
        assertEquals(Set.of("10"), own.digitalLinkQualifiers());
    }
}
