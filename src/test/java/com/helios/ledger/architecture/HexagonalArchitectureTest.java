package com.helios.ledger.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Fitness functions for the architecture. A rule you cannot enforce in CI is a comment, and comments
 * do not survive the third sprint.
 */
class HexagonalArchitectureTest {

    private static JavaClasses classes;

    @BeforeAll
    static void importModel() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.helios.ledger");
    }

    @Test
    @DisplayName("the domain model is free of frameworks")
    void domainIsFrameworkFree() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "org.springframework..", "jakarta..", "tools.jackson..", "io.micrometer..",
                        "org.hibernate..", "org.slf4j..")
                .because("domain rules must be provable with plain JUnit and must not follow framework upgrades");

        rule.check(classes);
    }

    @Test
    @DisplayName("the domain does not know about the layers around it")
    void domainDoesNotDependOnOuterLayers() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..domain..")
                .should().dependOnClassesThat().resideInAnyPackage("..application..", "..adapter..", "..config..")
                .because("dependencies point inwards only");

        rule.check(classes);
    }

    @Test
    @DisplayName("the application layer never imports an adapter")
    void applicationDoesNotDependOnAdapters() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..application..")
                .should().dependOnClassesThat().resideInAnyPackage("..adapter..", "..config..")
                .because("use cases are driven by ports, not by HTTP or JPA");

        rule.check(classes);
    }

    @Test
    @DisplayName("inbound adapters never reach into outbound adapters")
    void inboundAdaptersDoNotTouchOutboundAdapters() {
        ArchRule rule = noClasses()
                .that().resideInAPackage("..adapter.in..")
                .should().dependOnClassesThat().resideInAPackage("..adapter.out..")
                .because("a controller talks to a use case, never to a repository or a relay");

        rule.check(classes);
    }

    @Test
    @DisplayName("persistence entities never leak into the application layer")
    void entitiesStayInThePersistenceAdapter() {
        ArchRule rule = noClasses()
                .that().resideOutsideOfPackage("..adapter.out.persistence..")
                .should().dependOnClassesThat().resideInAPackage("..adapter.out.persistence..")
                .because("the JPA model is an implementation detail of one adapter");

        rule.check(classes);
    }

    @Test
    @DisplayName("controllers are the only Spring MVC types")
    void controllersLiveInTheWebAdapter() {
        ArchRule rule = classes()
                .that().areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
                .should().resideInAPackage("..adapter.in.web..")
                .because("HTTP concerns stay at the edge of the application");

        rule.check(classes);
    }

    @Test
    @DisplayName("transactional boundaries live in the application services")
    void transactionalBoundaryIsInTheApplicationLayer() {
        ArchRule rule = classes()
                .that().areAnnotatedWith(org.springframework.transaction.annotation.Transactional.class)
                .should().resideInAPackage("..application.service..")
                .because("a transaction is a use-case concern: adapters must not open their own");

        rule.check(classes);
    }
}
