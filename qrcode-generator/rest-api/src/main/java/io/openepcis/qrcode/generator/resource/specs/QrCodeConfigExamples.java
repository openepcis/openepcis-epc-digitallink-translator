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
package io.openepcis.qrcode.generator.resource.specs;

/**
 * Request bodies for the examples of {@link QrCodeGeneratorApi#generate}.
 *
 * <p>They are inline values of the annotation, not references to {@code components/examples}:
 * every service that serves this API (the QR code generator and the Digital Link resolver)
 * then publishes complete examples, without a filter of its own to add them.
 */
final class QrCodeConfigExamples {

    static final String OPENEPCIS_THEME = """
            {
              "data": "https://openepcis.io",
              "mimeType": "image/jpeg",
              "qrWidth": 300,
              "qrHeight": 300,
              "margin": 3,
              "backgroundColor": {
                "red": 255,
                "green": 255,
                "blue": 255,
                "alpha": 255
              },
              "gradientStart": {
                "red": 59,
                "green": 130,
                "blue": 246,
                "alpha": 255
              },
              "gradientEnd": {
                "red": 59,
                "green": 130,
                "blue": 246,
                "alpha": 255
              },
              "useRadialGradient": true,
              "drawFinderGradient": true,
              "moduleShape": "CIRCLE",
              "displayLabel": "OpenEPCIS Theme Sample QR",
              "displayLabelFontColor": {
                "red": 59,
                "green": 130,
                "blue": 246,
                "alpha": 255
              },
              "logoScale": 0.2
            }
            """;

    static final String GS1_THEME = """
            {
              "data": "https://ref.gs1.org/standards/epcis/artefacts",
              "mimeType": "image/png",
              "qrWidth": 512,
              "qrHeight": 512,
              "margin": 2,
              "backgroundColor": {
                "red": 0,
                "green": 44,
                "blue": 108,
                "alpha": 255
              },
              "gradientStart": {
                "red": 242,
                "green": 99,
                "blue": 52,
                "alpha": 255
              },
              "gradientEnd": {
                "red": 242,
                "green": 99,
                "blue": 52,
                "alpha": 255
              },
              "finderColor": {
                "red": 242,
                "green": 99,
                "blue": 52,
                "alpha": 255
              },
              "moduleShape": "ROUNDED_RECT",
              "displayLabel": "GS1 Theme Sample QR",
              "displayLabelFontColor": {
                "red": 242,
                "green": 99,
                "blue": 52,
                "alpha": 255
              }
            }
            """;

    static final String SHADOW_GRADIENT = """
            {
              "data": "https://openepcis.io",
              "qrWidth": 500,
              "qrHeight": 500,
              "gradientStart": {
                "red": 255,
                "green": 165,
                "blue": 0,
                "alpha": 255
              },
              "gradientEnd": {
                "red": 255,
                "green": 99,
                "blue": 71,
                "alpha": 255
              },
              "useRadialGradient": true,
              "moduleShape": "STAR",
              "drawShadows": true,
              "shadowOffsetPct": 0.15,
              "shadowColor": {
                "red": 0,
                "green": 0,
                "blue": 0,
                "alpha": 70
              },
              "displayLabel": "OpenEPCIS Custom QR",
              "displayLabelFontColor": {
                "red": 255,
                "green": 69,
                "blue": 0,
                "alpha": 255
              }
            }
            """;

    static final String MINIMAL_MONOCHROME = """
            {
              "data": "https://openepcis.io",
              "backgroundColor": {
                "red": 34,
                "green": 34,
                "blue": 34,
                "alpha": 255
              },
              "gradientStart": {
                "red": 220,
                "green": 220,
                "blue": 220,
                "alpha": 255
              },
              "gradientEnd": {
                "red": 180,
                "green": 180,
                "blue": 180,
                "alpha": 255
              },
              "logoResourceUrl": "https://monochrome.io/logo.png",
              "logoScale": 0.25,
              "moduleShape": "DIAMOND",
              "displayLabel": "OpenEPCIS Custom QR",
              "displayLabelFontColor": {
                "red": 255,
                "green": 255,
                "blue": 255,
                "alpha": 255
              }
            }
            """;

    private QrCodeConfigExamples() {}
}
