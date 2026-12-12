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
package io.openepcis.identifiers.converter.core.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import io.openepcis.core.exception.ValidationException;
import io.openepcis.identifiers.converter.Converter;
import io.openepcis.identifiers.converter.constants.ConstantDigitalLinkTranslatorInfo;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Every symbol of the 82-character set, in both directions: the URN carries the escape triplets
 * of EPC TDS Table I.3.1-1, the Digital Link the percent-encoding of GS1 Digital Link URI Syntax
 * 1.2. Written out by hand, so the expectations do not come from the code under test.
 */
class PercentEncodingTest {

  // The symbols of CSET 82, in two halves of ten so that short serials take them too
  private static final String H1_URN = "!%22%25%26'()*+,";
  private static final String H1_DL = "%21%22%25%26%27%28%29%2A%2B%2C";
  private static final String H2_URN = "-.%2F:;%3C=%3E%3F_";
  private static final String H2_DL = "-.%2F%3A%3B%3C%3D%3E%3F_";
  private static final String ALL_URN = H1_URN + H2_URN;
  private static final String ALL_DL = H1_DL + H2_DL;

  private final Converter converter = new Converter();

  static Stream<Arguments> instanceLevel() {
    return Stream.of(
        Arguments.of("urn:epc:id:sgtin:234567.1890123." + ALL_URN, "https://id.gs1.org/01/12345678901231/21/" + ALL_DL, 6),
        Arguments.of("urn:epc:id:grai:438478.374837.3" + H1_URN, "https://id.gs1.org/8003/04384783748370" + "3" + H1_DL, 6),
        Arguments.of("urn:epc:id:grai:438478.374837.3" + H2_URN, "https://id.gs1.org/8003/04384783748370" + "3" + H2_DL, 6),
        Arguments.of("urn:epc:id:giai:732487.8" + ALL_URN, "https://id.gs1.org/8004/7324878" + ALL_DL, 6),
        Arguments.of("urn:epc:id:gdti:124757.578484." + H1_URN, "https://id.gs1.org/253/1247575784846" + H1_DL, 6),
        Arguments.of("urn:epc:id:gdti:124757.578484." + H2_URN, "https://id.gs1.org/253/1247575784846" + H2_DL, 6),
        Arguments.of("urn:epc:id:sgln:437473647364.." + ALL_URN, "https://id.gs1.org/414/4374736473640/254/" + ALL_DL, 12),
        Arguments.of("urn:epc:id:itip:467348.6589384.38.44." + ALL_URN, "https://id.gs1.org/8006/646734858938493844/21/" + ALL_DL, 6),
        Arguments.of("urn:epc:id:upui:787587.5483743." + ALL_URN, "https://id.gs1.org/01/57875874837438/235/" + ALL_DL, 6),
        Arguments.of("urn:epc:id:ginc:48493047.38473" + H1_URN, "https://id.gs1.org/401/4849304738473" + H1_DL, 8),
        Arguments.of("urn:epc:id:ginc:48493047.38473" + H2_URN, "https://id.gs1.org/401/4849304738473" + H2_DL, 8),
        // CPI takes CSET 39: of its symbols only # and / are escaped, - stays
        Arguments.of("urn:epc:id:cpi:0614141.11111111111111-A%23%2F.1234", "https://id.gs1.org/8010/061414111111111111111-A%23%2F/8011/1234", 7));
  }

  @ParameterizedTest
  @MethodSource("instanceLevel")
  void urnToDigitalLink(final String urn, final String dl, final int gcpLength) {
    assertEquals(dl, converter.toURI(urn));
  }

  @ParameterizedTest
  @MethodSource("instanceLevel")
  void digitalLinkToUrn(final String urn, final String dl, final int gcpLength) {
    final Map<String, String> result = converter.toURN(dl, gcpLength);
    assertEquals(urn, result.get(ConstantDigitalLinkTranslatorInfo.AS_URN));
    assertEquals(dl, result.get(ConstantDigitalLinkTranslatorInfo.CANONICAL_DL));
    assertEquals(dl, result.get(ConstantDigitalLinkTranslatorInfo.AS_CAPTURED));
  }

  @ParameterizedTest
  @MethodSource("instanceLevel")
  void lowerCaseHexReadsTheSame(final String urn, final String dl, final int gcpLength) {
    final String lower = lowerHex(dl);
    final Map<String, String> result = converter.toURN(lower, gcpLength);
    assertEquals(urn, result.get(ConstantDigitalLinkTranslatorInfo.AS_URN));
    assertEquals(dl, result.get(ConstantDigitalLinkTranslatorInfo.CANONICAL_DL));
    assertEquals(lower, result.get(ConstantDigitalLinkTranslatorInfo.AS_CAPTURED));
  }

  @ParameterizedTest
  @MethodSource("instanceLevel")
  void roundTrips(final String urn, final String dl, final int gcpLength) {
    assertEquals(urn, converter.toURN(converter.toURI(urn), gcpLength).get(ConstantDigitalLinkTranslatorInfo.AS_URN));
    assertEquals(dl, converter.toURI(converter.toURN(dl, gcpLength).get(ConstantDigitalLinkTranslatorInfo.AS_URN)));
  }

  @Test
  void gcpLookupReadsEncodedLinks() {
    // 9521 is a GS1 test prefix with a 7-digit company prefix in the GS1 length table
    final String urn = "urn:epc:id:sgtin:9521234.000000." + ALL_URN;
    final String dl = "https://id.gs1.org/01/09521234000006/21/" + ALL_DL;
    assertEquals(urn, converter.toURN(dl).get(ConstantDigitalLinkTranslatorInfo.AS_URN));
    assertEquals(urn, converter.toURN(lowerHex(dl)).get(ConstantDigitalLinkTranslatorInfo.AS_URN));
    final Map<String, String> async = converter.toURNAsync(dl).toCompletableFuture().join();
    assertEquals(urn, async.get(ConstantDigitalLinkTranslatorInfo.AS_URN));
    assertEquals(dl, async.get(ConstantDigitalLinkTranslatorInfo.CANONICAL_DL));
    assertEquals(dl, async.get(ConstantDigitalLinkTranslatorInfo.AS_CAPTURED));
    assertEquals(dl, converter.toURI(urn));
  }

  @Test
  void classLevelLot() {
    final String urn = "urn:epc:class:lgtin:234567.1890123." + ALL_URN;
    final String dl = "https://id.gs1.org/01/12345678901231/10/" + ALL_DL;
    assertEquals(dl, converter.toURIForClassLevelIdentifier(urn));
    final Map<String, String> result = converter.toURNForClassLevelIdentifier(dl, 6);
    assertEquals(urn, result.get(ConstantDigitalLinkTranslatorInfo.AS_URN));
    assertEquals(dl, result.get(ConstantDigitalLinkTranslatorInfo.CANONICAL_DL));
    assertEquals(urn, converter.toURNForClassLevelIdentifier(lowerHex(dl), 6).get(ConstantDigitalLinkTranslatorInfo.AS_URN));
  }

  @Test
  void symbolsTheDigitalLinkMayCarryRawAreReadAsEncoded() {
    // ! ' ( ) * + , : ; = are legal in a URI path: a sender that leaves them raw names the same serial
    final String raw = "https://id.gs1.org/01/12345678901231/21/A!'()*+,:;=B";
    final String encoded = "https://id.gs1.org/01/12345678901231/21/A%21%27%28%29%2A%2B%2C%3A%3B%3DB";
    final Map<String, String> fromRaw = converter.toURN(raw, 6);
    assertEquals("urn:epc:id:sgtin:234567.1890123.A!'()*+,:;=B", fromRaw.get(ConstantDigitalLinkTranslatorInfo.AS_URN));
    assertEquals(encoded, fromRaw.get(ConstantDigitalLinkTranslatorInfo.CANONICAL_DL));
    assertEquals(raw, fromRaw.get(ConstantDigitalLinkTranslatorInfo.AS_CAPTURED));
    assertEquals(fromRaw.get(ConstantDigitalLinkTranslatorInfo.AS_URN), converter.toURN(encoded, 6).get(ConstantDigitalLinkTranslatorInfo.AS_URN));
  }

  @Test
  void lengthIsCountedInCharacters() {
    // 20 characters, 60 once encoded: the longest serial AI 21 takes
    final String twenty = "%2F".repeat(20);
    assertEquals("urn:epc:id:sgtin:234567.1890123." + twenty,
        converter.toURN("https://id.gs1.org/01/12345678901231/21/" + twenty, 6).get(ConstantDigitalLinkTranslatorInfo.AS_URN));
    assertEquals("https://id.gs1.org/01/12345678901231/21/" + twenty, converter.toURI("urn:epc:id:sgtin:234567.1890123." + twenty));
    // 21 characters are one too many, in either form
    assertThrows(ValidationException.class, () -> converter.toURN("https://id.gs1.org/01/12345678901231/21/" + "%21".repeat(21), 6));
    assertThrows(ValidationException.class, () -> converter.toURI("urn:epc:id:sgtin:234567.1890123." + "%2F".repeat(21)));
  }

  @Test
  void anEncodedPercentStaysOneCharacter() {
    // %2521 is the three characters "%21", not "!"
    assertEquals("urn:epc:id:sgtin:234567.1890123.A%2521",
        converter.toURN("https://id.gs1.org/01/12345678901231/21/A%2521", 6).get(ConstantDigitalLinkTranslatorInfo.AS_URN));
    assertEquals("https://id.gs1.org/01/12345678901231/21/A%2521", converter.toURI("urn:epc:id:sgtin:234567.1890123.A%2521"));
  }

  @Test
  void aCustomDomainKeepsItsPathPrefix() {
    final Map<String, String> result =
        converter.toURN("https://example.com/shop/01/12345678901231/21/A%2FB", 6);
    assertEquals("urn:epc:id:sgtin:234567.1890123.A%2FB", result.get(ConstantDigitalLinkTranslatorInfo.AS_URN));
    assertEquals("https://id.gs1.org/01/12345678901231/21/A%2FB", result.get(ConstantDigitalLinkTranslatorInfo.CANONICAL_DL));
  }

  private static String lowerHex(final String dl) {
    final StringBuilder out = new StringBuilder(dl);
    for (int i = out.indexOf("%"); i >= 0 && i + 2 < out.length(); i = out.indexOf("%", i + 1)) {
      out.setCharAt(i + 1, Character.toLowerCase(out.charAt(i + 1)));
      out.setCharAt(i + 2, Character.toLowerCase(out.charAt(i + 2)));
    }
    return out.toString();
  }
}
