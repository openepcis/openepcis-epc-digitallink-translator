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
package io.openepcis.identifiers.validator.deployment;

import io.openepcis.identifiers.validator.findings.Finding;
import io.openepcis.identifiers.validator.findings.FindingCode;
import io.openepcis.identifiers.validator.findings.Severity;
import io.openepcis.identifiers.validator.findings.ValidationResult;
import io.openepcis.identifiers.validator.findings.Element;
import io.openepcis.identifiers.validator.findings.ElementRole;
import io.openepcis.identifiers.validator.findings.IdentifierForm;
import io.openepcis.identifiers.validator.runtime.ValidatorFactoryProducer;
import io.quarkus.arc.deployment.AdditionalBeanBuildItem;
import io.quarkus.deployment.annotations.BuildStep;
import io.quarkus.deployment.builditem.FeatureBuildItem;
import io.quarkus.deployment.builditem.nativeimage.NativeImageResourceBuildItem;
import io.quarkus.deployment.builditem.nativeimage.ReflectiveClassBuildItem;

public class ValidatorFactoryProcessor {

    private static final String FEATURE = "openepcis-digital-link-validator";

    @BuildStep
    FeatureBuildItem feature() {
        return new FeatureBuildItem(FEATURE);
    }

    @BuildStep
    AdditionalBeanBuildItem buildValidatorFactory() {
        return AdditionalBeanBuildItem.unremovableOf(ValidatorFactoryProducer.class);
    }

    /**
     * The rule engine behind {@code ValidatorFactory.analyzeIdentifier} reads the GS1 Barcode Syntax
     * Dictionary from the class path; a native image has to be told to keep it.
     */
    @BuildStep
    NativeImageResourceBuildItem syntaxDictionary() {
        return new NativeImageResourceBuildItem("io/openepcis/identifiers/validator/gs1/gs1-syntax-dictionary.txt");
    }

    /**
     * A {@link ValidationResult} is what an application hands out as JSON; register it and
     * what it is made of for reflection, so that this works in a native image as well.
     */
    @BuildStep
    ReflectiveClassBuildItem validationResult() {
        return ReflectiveClassBuildItem.builder(
                        ValidationResult.class, Finding.class, FindingCode.class, Severity.class,
                        Element.class, ElementRole.class, IdentifierForm.class)
                .methods().fields().build();
    }
}
