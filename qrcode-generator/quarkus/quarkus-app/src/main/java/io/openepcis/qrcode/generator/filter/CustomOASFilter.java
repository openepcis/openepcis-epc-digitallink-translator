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
package io.openepcis.qrcode.generator.filter;

import io.openepcis.qrcode.generator.util.QrCodeConstants;
import io.quarkus.runtime.annotations.RegisterForReflection;
import org.eclipse.microprofile.openapi.OASFactory;
import org.eclipse.microprofile.openapi.OASFilter;
import org.eclipse.microprofile.openapi.models.Operation;
import org.eclipse.microprofile.openapi.models.media.Content;
import org.eclipse.microprofile.openapi.models.responses.APIResponse;
import org.eclipse.microprofile.openapi.models.responses.APIResponses;

/**
 * Lists the image types the QR code endpoints can return.
 */
@RegisterForReflection
public class CustomOASFilter implements OASFilter {

    // Dynamically add the ACCEPT_HEADER values to @Produces of POST/GET endpoints from QrCodeGeneratorResource
    @Override
    public Operation filterOperation(final Operation operation) {
        if (operation.getOperationId().equalsIgnoreCase("generateQrCode") || operation.getOperationId().equalsIgnoreCase("getQrCode")) {
            // Get all responses for the API endpoint
            final APIResponses responses = operation.getResponses();

            // If null then return and do nothing
            if (responses == null) {
                return operation;
            }

            // Remove the auto‐generated 200 response
            responses.removeAPIResponse("200");

            // Create a new 200 response from scratch
            final APIResponse okResponse = OASFactory.createAPIResponse().description("OK — generated QR code image successfully.");
            responses.addAPIResponse("200", okResponse);

            // Attach dynamic MIME types
            final Content content = OASFactory.createContent();
            okResponse.setContent(content);

            // For each MIME type, add a MediaType entry
            for (String mime : QrCodeConstants.ACCEPT_HEADER) {
                content.addMediaType(mime, OASFactory.createMediaType());
            }
        }
        return operation;
    }
}
