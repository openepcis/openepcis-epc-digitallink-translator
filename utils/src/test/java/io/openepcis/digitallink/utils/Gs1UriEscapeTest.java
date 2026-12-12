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
package io.openepcis.digitallink.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class Gs1UriEscapeTest {

  // GS1 Digital Link URI Syntax 1.2: the symbols that must be percent-encoded, and the double quote
  private static final String DL_ENCODED = "#/%&+,!()*':;<=>?\"";
  // EPC TDS Table I.3.1-1: the symbols the URN escapes (CSET 82, and # of CSET 39)
  private static final String URN_ESCAPED = "\"%&/<>?#";

  static Stream<Arguments> set82() {
    final String set82 = "!\"%&'()*+,-./0123456789:;<=>?ABCDEFGHIJKLMNOPQRSTUVWXYZ_abcdefghijklmnopqrstuvwxyz";
    return IntStream.range(0, set82.length()).mapToObj(i -> Arguments.of(set82.charAt(i)));
  }

  @ParameterizedTest
  @MethodSource("set82")
  void everyCharacterOfSet82(final char c) {
    final String raw = String.valueOf(c);
    final String triplet = String.format("%%%02X", (int) c);
    final String dl = DL_ENCODED.indexOf(c) >= 0 ? triplet : raw;
    final String urn = URN_ESCAPED.indexOf(c) >= 0 ? triplet : raw;

    assertEquals(dl, Gs1UriEscape.toDigitalLinkValue(urn));
    assertEquals(urn, Gs1UriEscape.toUrnValue(dl));
    // a Digital Link value is read the same, encoded, raw where the URI allows it, or in lower-case hex
    assertEquals(urn, Gs1UriEscape.toUrnValue(triplet));
    assertEquals(urn, Gs1UriEscape.toUrnValue(triplet.toLowerCase()));
    assertEquals(raw, Gs1UriEscape.decode(urn));
    assertEquals(raw, Gs1UriEscape.decodeAll(dl));
  }

  @Test
  void decodingIsOnePass() {
    assertEquals("%2F", Gs1UriEscape.decode("%252F"));
    assertEquals("%21", Gs1UriEscape.decodeAll("%2521"));
    assertEquals("A%2521", Gs1UriEscape.toUrnValue("A%2521"));
    assertEquals("A%2521", Gs1UriEscape.toDigitalLinkValue("A%2521"));
  }

  @Test
  void aBrokenTripletStaysAndIsEscaped() {
    assertEquals("A%", Gs1UriEscape.decodeAll("A%"));
    assertEquals("A%2", Gs1UriEscape.decodeAll("A%2"));
    assertEquals("A%25", Gs1UriEscape.toUrnValue("A%"));
    assertEquals("A%25G1", Gs1UriEscape.toUrnValue("A%G1"));
  }

  @Test
  void onlyValuesOfTheLinkChange() {
    assertEquals("https://id.gs1.org/01/09521234000006/21/A%21B?17=271231&linkType=gs1:pip",
        Gs1UriEscape.toDigitalLinkForm("https://id.gs1.org/01/09521234000006/21/A!B?17=271231&linkType=gs1:pip"));
    assertEquals("https://example.com/shop/01/09521234000006/21/A!B",
        Gs1UriEscape.toUrnForm("https://example.com/shop/01/09521234000006/21/A%21B"));
    assertEquals("https://id.gs1.org/414/9521234000004/254/A%2FB",
        Gs1UriEscape.toUrnForm("https://id.gs1.org/414/9521234000004/254/A%2fB"));
  }

  @Test
  void bothFormsAreStable() {
    final String dl = "https://id.gs1.org/01/09521234000006/21/%21%22%25%26%27%28%29%2A%2B%2C-.%2F%3A%3B%3C%3D%3E%3F_";
    assertEquals(dl, Gs1UriEscape.toDigitalLinkForm(dl));
    final String urnForm = Gs1UriEscape.toUrnForm(dl);
    assertEquals(urnForm, Gs1UriEscape.toUrnForm(urnForm));
    assertEquals(dl, Gs1UriEscape.toDigitalLinkForm(urnForm));
  }

  @Test
  void rawCharactersInAUrnAreEscaped() {
    assertEquals("urn:epc:id:sgtin:234567.1890123.%2F19:;%3C=%3E%3FAZ_az",
        Gs1UriEscape.escapeRawInUrn("urn:epc:id:sgtin:234567.1890123./19:;<=>?AZ_az"));
    assertEquals("urn:epc:id:sgtin:234567.1890123.A%2FB", Gs1UriEscape.escapeRawInUrn("urn:epc:id:sgtin:234567.1890123.A%2FB"));
  }

    @org.junit.jupiter.api.Test
    void nonAsciiRoundTripsAsUtf8() {
        final String dl = "https://id.gs1.org/01/09521234000013/21/A%C3%A9%F0%9F%93%A6";
        org.junit.jupiter.api.Assertions.assertEquals("A\u00e9\uD83D\uDCE6", Gs1UriEscape.decodeAll("A%C3%A9%F0%9F%93%A6"));
        org.junit.jupiter.api.Assertions.assertEquals(dl, Gs1UriEscape.toDigitalLinkForm(dl));
        org.junit.jupiter.api.Assertions.assertEquals(dl, Gs1UriEscape.toDigitalLinkForm(Gs1UriEscape.toDigitalLinkForm(dl)));
    }

    @org.junit.jupiter.api.Test
    void invalidUtf8StaysAsWritten() {
        org.junit.jupiter.api.Assertions.assertEquals("A%C3B", Gs1UriEscape.decodeAll("A%C3B"));
        org.junit.jupiter.api.Assertions.assertEquals("A%FFB", Gs1UriEscape.decodeAll("A%FFB"));
    }
}
