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
package io.openepcis.identifiers.converter.core;

import io.openepcis.core.exception.ValidationException;
import io.openepcis.digitallink.utils.DefaultGCPLengthProvider;
import io.openepcis.identifiers.converter.constants.ConstantDigitalLinkTranslatorInfo;
import io.openepcis.identifiers.converter.util.ConverterUtil;
import io.openepcis.identifiers.converter.util.DigitalLinkQualifiers;
import io.openepcis.identifiers.validator.core.epcis.compliant.SGTINValidator;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletionStage;
import java.util.regex.Pattern;

import static io.openepcis.constants.ApplicationIdentifierConstants.*;
import static io.openepcis.constants.EPCIS.GS1_IDENTIFIER_DOMAIN;

// Still validates with the deprecated per-key validator, so that messages stay as they are;
// the move to the rule engine is planned in validator/MIGRATION.md (phase 2).
@SuppressWarnings("removal")
public class SGTINConverter implements Converter {
  private static final SGTINValidator SGTIN_VALIDATOR = new SGTINValidator();
  private boolean isClassLevel;

  public SGTINConverter() {
    super();
  }

  public SGTINConverter(boolean isClassLevel) {
    this.isClassLevel = isClassLevel;
  }

  // Check if the provided URN is SGTIN
  public boolean supportsDigitalLinkURI(final String urn) {
    return urn.contains(SGTIN_AI_URN_PREFIX);
  }

  // Check if the provided DL URI is SGTIN
  public boolean supportsURN(final String dlURI) {
    if (isClassLevel) {
      return Pattern.compile("(?=.*/01/)(?!.*/10/)").matcher(dlURI).find();
    } else {
      return Pattern.compile("(?=.*/01/)(?=.*/21/)").matcher(dlURI).find();
    }
  }

  // Convert to SGTIN Digital Link URI
  public String convertToDigitalLink(final String urn) throws ValidationException {
    try {
      // Validate the URN to check if they match the SGTIN syntax
      SGTIN_VALIDATOR.validate(urn);

      final String gcp =
          urn.charAt(urn.indexOf('.') + 1)
              + urn.substring(
                  urn.indexOf(SGTIN_AI_URN_PREFIX) + SGTIN_AI_URN_PREFIX.length(), urn.indexOf('.'));
      String sgtin =
          gcp + urn.substring(urn.indexOf('.') + 2, urn.indexOf(".", urn.indexOf(".") + 1));
      sgtin = sgtin.substring(0, 13) + ConverterUtil.checksum(sgtin.substring(0, 13));

      if (isClassLevel) {
        sgtin = GS1_IDENTIFIER_DOMAIN + SGTIN_AI_URI_PREFIX + sgtin;
      } else {
        final String serialNumber = urn.substring(urn.indexOf(".", urn.indexOf(".") + 1) + 1);
        sgtin =
            GS1_IDENTIFIER_DOMAIN + SGTIN_AI_URI_PREFIX + sgtin + SGTIN_AI_URI_SERIAL_PREFIX + serialNumber;
      }
      return sgtin;
    } catch (Exception exception) {
      throw new ValidationException(
          "Exception occurred during the conversion of SGTIN identifier from URN to digital link WebURI,\nPlease check the provided identifier : "
              + urn
              + "\n"
              + exception.getMessage());
    }
  }

  /**
   * The Digital Link as the SGTIN rules read it: at instance level a lot segment
   * ({@code /10/{lot}}) is cut out first, because an SGTIN is GTIN + serial and the
   * lot is an attribute of the instance, not part of its identity. The plain form is
   * what the validator and the parsing below were written for; the captured URI and
   * the lot are put back into the result by {@link #withCaptured}.
   */
  private String normalized(final String dlURI) {
    // The consumer product variant (/22/) never reaches an EPC: cut it out at both
    // levels. At instance level the lot goes too — an SGTIN is GTIN + serial.
    final String withoutCpv = DigitalLinkQualifiers.withoutSegment(dlURI, CPV_AI_URI_PREFIX);
    return isClassLevel ? withoutCpv : DigitalLinkQualifiers.withoutSegment(withoutCpv, LGTIN_AI_BATCH_LOT_PREFIX);
  }

  /** Report the URI as captured and its lot and variant attributes on a result built from the normalized form. */
  private static Map<String, String> withCaptured(final Map<String, String> result, final String dlURI) {
    result.put(ConstantDigitalLinkTranslatorInfo.AS_CAPTURED, dlURI);
    final String lot = DigitalLinkQualifiers.segmentValue(dlURI, LGTIN_AI_BATCH_LOT_PREFIX);
    if (lot != null) {
      result.put(ConstantDigitalLinkTranslatorInfo.LOT, lot);
    }
    final String cpv = DigitalLinkQualifiers.segmentValue(dlURI, CPV_AI_URI_PREFIX);
    if (cpv != null) {
      result.put(ConstantDigitalLinkTranslatorInfo.CPV, cpv);
    }
    return result;
  }

  // Convert to SGTIN URN
  public Map<String, String> convertToURN(final String dlURI, final int gcpLength)
      throws ValidationException {
    try {
      final String plain = normalized(dlURI);
      String sgtin;

      // Validate the URN to check if they match the SGTIN syntax
      if (isClassLevel) {
        sgtin = plain.substring(plain.indexOf(SGTIN_AI_URI_PREFIX) + SGTIN_AI_URI_PREFIX.length());
        SGTIN_VALIDATOR.validate(plain, gcpLength);
      } else {
        sgtin =
            plain.substring(
                plain.indexOf(SGTIN_AI_URI_PREFIX) + SGTIN_AI_URI_PREFIX.length(),
                plain.indexOf(SGTIN_AI_URI_SERIAL_PREFIX));
        SGTIN_VALIDATOR.validate(plain, gcpLength);
      }

      return withCaptured(getEPCMap(plain, gcpLength, sgtin), dlURI);
    } catch (Exception exception) {
      throw new ValidationException(
          "Exception occurred during the conversion of SGTIN identifier from digital link WebURI to URN,\nPlease check the provided identifier : "
              + dlURI
              + ConstantDigitalLinkTranslatorInfo.GCP_LENGTH
              + gcpLength
              + "\n"
              + exception.getMessage());
    }
  }

  private Map<String, String> getEPCMap(
      final String dlURI, final int gcpLength, final String sgtin) {
    final Map<String, String> buildURN = new HashMap<>();
    String asURN;

    try {
      final String sgtinUrn =
          sgtin.substring(1, gcpLength + 1)
              + "."
              + sgtin.charAt(0)
              + sgtin.substring(gcpLength + 1, sgtin.length() - 1);

      if (isClassLevel) {
        asURN = "urn:epc:idpat:sgtin:" + sgtinUrn + ".*";
      } else {
        final String serial =
            dlURI.substring(dlURI.indexOf(SGTIN_AI_URI_SERIAL_PREFIX) + SGTIN_AI_URI_SERIAL_PREFIX.length());
        asURN = "urn:epc:id:sgtin:" + sgtinUrn + "." + serial;
        buildURN.put(ConstantDigitalLinkTranslatorInfo.SERIAL, serial);
      }

      // If dlURI contains GS1 domain then captured and canonical are same
      if (dlURI.contains(GS1_IDENTIFIER_DOMAIN)) {
        buildURN.put(ConstantDigitalLinkTranslatorInfo.CANONICAL_DL, dlURI);
      } else {
        // If dlURI does not contain GS1 domain then canonicalDL is based on GS1 domain
        final String canonicalDL =
            dlURI.replace(dlURI.substring(0, dlURI.indexOf(SGTIN_AI_URI_PREFIX)), GS1_IDENTIFIER_DOMAIN);
        buildURN.put(ConstantDigitalLinkTranslatorInfo.CANONICAL_DL, canonicalDL);
      }

      buildURN.put(ConstantDigitalLinkTranslatorInfo.AS_CAPTURED, dlURI);
      buildURN.put(ConstantDigitalLinkTranslatorInfo.AS_URN, asURN);
      buildURN.put("gtin", sgtin);
    } catch (Exception exception) {
      throw new ValidationException(
          "The conversion of the SGTIN identifier from digital link WebURI to URN when creating the URN map encountered an error,\nPlease check the provided identifier : "
              + dlURI
              + ConstantDigitalLinkTranslatorInfo.GCP_LENGTH
              + gcpLength
              + "\n"
              + exception.getMessage());
    }

    // After generating the URN validate it again and ensure GCP validates
    SGTIN_VALIDATOR.validate(asURN);

    return buildURN;
  }

  // Convert to SGTIN URN
  public Map<String, String> convertToURN(final String dlURI) throws ValidationException {
    int gcpLength = 0;

    try {
      final String plain = normalized(dlURI);
      String sgtin;
      if (isClassLevel) {
        sgtin = plain.substring(plain.indexOf(SGTIN_AI_URI_PREFIX) + SGTIN_AI_URI_PREFIX.length());
      } else {
        sgtin =
            plain.substring(
                plain.indexOf(SGTIN_AI_URI_PREFIX) + SGTIN_AI_URI_PREFIX.length(),
                plain.indexOf(SGTIN_AI_URI_SERIAL_PREFIX));
      }

      gcpLength = DefaultGCPLengthProvider.getInstance().getGcpLength(plain, sgtin, SGTIN_AI_URI_PREFIX);

      // Validate the URN to check if they match the SGTIN syntax
      SGTIN_VALIDATOR.validate(plain, gcpLength);

      return withCaptured(getEPCMap(plain, gcpLength, sgtin), dlURI);
    } catch (Exception exception) {
      throw new ValidationException(
          "Exception occurred during the conversion of SGTIN identifier from digital link WebURI to URN,\nPlease check the provided identifier : "
              + dlURI
              + ConstantDigitalLinkTranslatorInfo.GCP_LENGTH
              + gcpLength
              + "\n"
              + exception.getMessage());
    }
  }

  @Override
  public CompletionStage<Map<String, String>> convertToURNAsync(final String dlURI) {
    final String plain = normalized(dlURI);
    final String sgtin;
    if (isClassLevel) {
      sgtin = plain.substring(plain.indexOf(SGTIN_AI_URI_PREFIX) + SGTIN_AI_URI_PREFIX.length());
    } else {
      sgtin = plain.substring(
          plain.indexOf(SGTIN_AI_URI_PREFIX) + SGTIN_AI_URI_PREFIX.length(),
          plain.indexOf(SGTIN_AI_URI_SERIAL_PREFIX));
    }

    return DefaultGCPLengthProvider.getInstance()
        .getGcpLengthAsync(plain, sgtin, SGTIN_AI_URI_PREFIX)
        .thenApply(gcpLength -> {
          SGTIN_VALIDATOR.validate(plain, gcpLength);
          return withCaptured(getEPCMap(plain, gcpLength, sgtin), dlURI);
        });
  }
}
