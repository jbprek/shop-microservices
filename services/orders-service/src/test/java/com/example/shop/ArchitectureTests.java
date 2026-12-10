package com.example.shop;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import org.jmolecules.archunit.JMoleculesArchitectureRules;
import org.jmolecules.archunit.JMoleculesArchitectureRules.VerificationDepth;
import org.jmolecules.archunit.JMoleculesDddRules;
import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * Architecture rules of this service. The same file exists in every service; see docs/developer-guide.md.
 */
class ArchitectureTests {

	static final JavaClasses classes = new ClassFileImporter()
			.withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
			.importPackages("com.example.shop");

	/** Primary side speaks DTOs only; secondary side may use domain types; the core never depends on adapters. */
	@Test
	void followsHexagonalArchitecture() {
		JMoleculesArchitectureRules.ensureHexagonal(VerificationDepth.SEMI_STRICT).check(classes);
	}

	@Test
	void followsDddBuildingBlockRules() {
		JMoleculesDddRules.all().check(classes);
	}

	@Test
	void domainIsFreeOfFrameworks() {

		noClasses().that().resideInAPackage("..domain..")
				.should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "jakarta.persistence..",
						"org.apache.kafka..", "tools.jackson..", "io.swagger..")
				.check(classes);
	}

	@Test
	void kafkaIsConfinedToMessagingAdapters() {

		noClasses().that().resideOutsideOfPackage("..adapter..messaging..")
				.should().dependOnClassesThat().resideInAnyPackage("org.springframework.kafka..", "org.apache.kafka..")
				.because("only messaging adapters talk to Kafka; the core publishes events via Spring's event publisher")
				.check(classes);
	}

	@Test
	void openApiIsConfinedToWebAdapters() {

		noClasses().that().resideOutsideOfPackage("..web..")
				.should().dependOnClassesThat().resideInAnyPackage("io.swagger..", "org.springdoc..")
				.check(classes);
	}
}
