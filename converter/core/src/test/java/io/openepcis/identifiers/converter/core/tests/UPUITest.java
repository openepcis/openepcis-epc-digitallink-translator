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

import io.openepcis.core.exception.ValidationException;
import io.openepcis.identifiers.converter.Converter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class UPUITest {

  private Converter converter;

  @BeforeEach
  void before() throws Exception {
    converter = new Converter();
  }

  @Test
  void UPUI() throws ValidationException {

    // UPUI with less than 14 digit
    String upui = "urn:epc:id:upui:234567.189012.1111";
    TestIdentifiers.toDigitalLink(upui);

    // UPUI with invalid characters
    upui = "urn:epc:id:upui:234567.189012A.1111";
    TestIdentifiers.toDigitalLink(upui);

    // UPUI with more than 14 digits
    upui = "urn:epc:id:upui:234567.18901234.1111";
    TestIdentifiers.toDigitalLink(upui);

    // UPUI without serial number
    upui = "urn:epc:id:upui:234567.18901234";
    TestIdentifiers.toDigitalLink(upui);

    // Valid UPUI
    assertEquals("https://id.gs1.org/01/12345678901231/235/1111ANC", converter.toURI("urn:epc:id:upui:234567.1890123.1111ANC"));
    assertEquals("https://id.gs1.org/01/78574584574857/235/%21%22%25%26%27%28%29%2A%2B%2C-.%2F", converter.toURI("urn:epc:id:upui:857458457485.7.!\"%&'()*+,-./"));
    assertEquals("https://id.gs1.org/01/57875874837438/235/19%3A%3B%3C%3D%3E%3FAZ_az", converter.toURI("urn:epc:id:upui:787587.5483743.19:;<=>?AZ_az"));
    assertEquals("https://id.gs1.org/01/78578348384737/235/8398439", converter.toURI("urn:epc:id:upui:857834.7838473.8398439"));

    // UPUI with percent encoded characters
    assertEquals("https://id.gs1.org/01/78578348384737/235/51qIgY%29%3C%26Jp3%2Aj7%27SDB",
            converter.toURI("urn:epc:id:upui:8578348.738473.51qIgY)%3C%26Jp3*j7'SDB"));
    assertEquals("https://id.gs1.org/01/57875874837438/235/51qIgY%29%253C%2526Jp3%2Aj7%27SDB%253C%252",
            converter.toURI("urn:epc:id:upui:7875874.583743.51qIgY)%253C%2526Jp3*j7'SDB%253C%252"));

    // UPUI URI with less than 14 digits
    upui = "https://id.gs1.org/01/1234567890123/235/1111ANC";
    TestIdentifiers.toURN(upui, 10);

    // UPUI URI with invalid characters
    upui = "https://id.gs1.org/01/1234567890123A/235/1111ANC";
    TestIdentifiers.toURN(upui, 10);

    // UPUI URI without serial numbers
    upui = "https://id.gs1.org/01/12345678901231/235/";
    TestIdentifiers.toURN(upui, 10);

    // UPUI with invalid GCP Lenghth
    upui = "https://id.gs1.org/01/12345678901231/235/1111ANC";
    TestIdentifiers.toURN(upui, 13);

    // Valid UPUI
    assertEquals(
        "urn:epc:id:upui:234567.1890123.1111ANC",
        converter.toURN("https://id.gs1.org/01/12345678901231/235/1111ANC", 6).get("asURN"));
    assertEquals(
        "urn:epc:id:upui:234567.1890123.1111ANC",
        converter
            .toURN("https://maps.google.com.in.de.00/12/01/12345678901231/235/1111ANC", 6)
            .get("asURN"));
    assertEquals(
        "urn:epc:id:upui:857458457485.7.!\"%&'()*+,-./",
        converter
            .toURN("https://id.gs1.org/01/78574584574857/235/!\"%&'()*+,-./", 12)
            .get("asURN"));
    assertEquals(
        "urn:epc:id:upui:787587.5483743.19:;%3C=%3E%3FAZ_az",
        converter.toURN("https://id.gs1.org/01/57875874837438/235/19:;<=>?AZ_az", 6).get("asURN"));
    assertEquals(
        "urn:epc:id:upui:93594438.84737.8398439",
        converter.toURN("https://id.gs1.org/01/89359443847373/235/8398439").get("asURN"));
    assertEquals(
        "urn:epc:id:upui:351152.9532635.0230293",
        converter.toURN("https://id.gs1.org/01/93511525326356/235/0230293").get("asURN"));

    // UPUI with percent encoded characters
    assertEquals(
            "urn:epc:id:upui:8578348.738473.51qIgY)%3C%26Jp3*j7'SDB",
            converter.toURN("https://id.gs1.org/01/78578348384737/235/51qIgY)%3C%26Jp3*j7'SDB", 7).get("asURN"));
    assertEquals(
            "urn:epc:id:upui:7875874.583743.51qIgY)%253C%2526Jp3*j7'SDB%253C%252",
            converter.toURN("https://id.gs1.org/01/57875874837438/235/51qIgY)%253C%2526Jp3*j7'SDB%253C%252", 7).get("asURN"));
  }
}
