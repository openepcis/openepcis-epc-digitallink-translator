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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.openepcis.qrcode.generator.resource.QrCodeGeneratorResource;
import io.smallrye.openapi.api.SmallRyeOpenAPI;
import org.jboss.jandex.Index;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The examples of POST /qr/generate must reach every service that serves this API. A
 * reference to {@code components/examples} only resolves where a filter adds the component,
 * so the resolver published four dangling references.
 */
class QrCodeGeneratorApiOpenApiTest {

    @Test
    void generateExamplesAreCompleteRequestBodies() throws Exception {
        final String json = SmallRyeOpenAPI.builder()
                .withIndex(Index.of(QrCodeGeneratorApi.class, QrCodeGeneratorResource.class))
                .enableModelReader(false)
                .enableStandardStaticFiles(false)
                .enableStandardFilter(false)
                .build()
                .toJSON();

        assertFalse(json.contains("#/components/examples/"), "no example may point to a component");

        final JsonNode examples = new ObjectMapper().readTree(json)
                .at("/paths/~1qr~1generate/post/requestBody/content/application~1json/examples");
        assertEquals(List.of("OpenEPCIS Theme", "GS1 Theme", "Shadow Gradient", "Minimal MonoChrome"),
                List.copyOf(iterable(examples.fieldNames())));
        examples.forEach(example -> {
            final JsonNode value = example.get("value");
            assertNotNull(value, example.toString());
            assertTrue(value.isObject(), "value must be the JSON body, not a string: " + value);
            assertTrue(value.path("data").isTextual(), value.toString());
            // Trying an example must not make the service fetch a logo from someone else's host.
            final JsonNode logo = value.path("logoResourceUrl");
            assertTrue(logo.isMissingNode() || !logo.asText().contains(":"), "logo must be a bundled file: " + logo);
        });
    }

    private static <T> List<T> iterable(final java.util.Iterator<T> it) {
        final java.util.ArrayList<T> list = new java.util.ArrayList<>();
        it.forEachRemaining(list::add);
        return list;
    }
}
