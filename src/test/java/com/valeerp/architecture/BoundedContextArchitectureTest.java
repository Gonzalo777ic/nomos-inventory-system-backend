package com.valeerp.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/** Dependencias permitidas entre los contextos de valeerp-inventory. */
class BoundedContextArchitectureTest {

    private static final String ROOT = "com.valeerp.";
    private static final List<String> CONTEXTS = List.of("catalog", "inventory", "procurement", "mrp", "production");
    private static final List<String> INFRASTRUCTURE = List.of("kernel", "integration", "outbox", "audit", "notification");
    private static final List<String> COMPOSITION = List.of("search", "dashboard", "paging", "collaboration", "demo");
    private static final String[] CATALOG_PUBLISHED = {pkg("catalog.model"), pkg("catalog.repository")};

    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("com.valeerp");
    }

    @Test
    void kernelDoesNotDependOnAnyOtherPackage() {
        String[] others = Stream.of(CONTEXTS, INFRASTRUCTURE, COMPOSITION).flatMap(List::stream)
                .filter(name -> !name.equals("kernel")).map(BoundedContextArchitectureTest::pkg).toArray(String[]::new);
        check(noClasses().that().resideInAPackage(pkg("kernel")).should().dependOnClassesThat().resideInAnyPackage(others));
    }

    @Test
    void infrastructureDoesNotDependOnContexts() {
        check(noClasses().that().resideInAnyPackage(pkgs(INFRASTRUCTURE))
                .should().dependOnClassesThat().resideInAnyPackage(pkgs(concat(CONTEXTS, COMPOSITION))));
    }

    @Test
    void integrationContractsOnlyUseTheKernel() {
        String[] others = Stream.of(CONTEXTS, INFRASTRUCTURE, COMPOSITION).flatMap(List::stream)
                .filter(name -> !name.equals("kernel") && !name.equals("integration"))
                .map(BoundedContextArchitectureTest::pkg).toArray(String[]::new);
        check(noClasses().that().resideInAPackage(pkg("integration")).should().dependOnClassesThat().resideInAnyPackage(others));
    }

    @Test
    void contextsDoNotDependOnCompositionModules() {
        check(noClasses().that().resideInAnyPackage(pkgs(CONTEXTS))
                .should().dependOnClassesThat().resideInAnyPackage(pkgs(COMPOSITION)));
    }

    @Test
    void catalogDoesNotDependOnOtherContexts() {
        forbid("catalog", "inventory", "procurement", "mrp", "production");
    }

    @Test
    void inventoryDoesNotDependOnDownstreamContexts() {
        forbid("inventory", "procurement", "mrp", "production");
    }

    @Test
    void procurementDoesNotDependOnInventoryOrManufacturing() {
        forbid("procurement", "inventory", "mrp", "production");
    }

    @Test
    void manufacturingDoesNotDependOnInventoryOrProcurement() {
        forbid("mrp", "inventory", "procurement", "production");
        forbid("production", "inventory", "procurement");
    }

    @Test
    void otherContextsOnlyUseThePublishedCatalogModel() {
        check(noClasses().that().resideInAnyPackage(pkg("inventory"), pkg("procurement"), pkg("mrp"), pkg("production"))
                .should().dependOnClassesThat(resideInAnyPackage(pkg("catalog"))
                        .and(not(resideInAnyPackage(CATALOG_PUBLISHED)))));
    }

    @Test
    void catalogModelDoesNotDependOnCatalogServices() {
        check(noClasses().that().resideInAnyPackage(CATALOG_PUBLISHED)
                .should().dependOnClassesThat(resideInAnyPackage(pkg("catalog"))
                        .and(not(resideInAnyPackage(CATALOG_PUBLISHED)))));
    }

    @Test
    void topLevelPackagesAreFreeOfCycles() {
        check(slices().matching(ROOT + "(*)..").should().beFreeOfCycles());
    }

    private static void forbid(String source, String... targets) {
        check(noClasses().that().resideInAPackage(pkg(source))
                .should().dependOnClassesThat().resideInAnyPackage(pkgs(Arrays.asList(targets))));
    }

    private static void check(ArchRule rule) {
        rule.check(classes);
    }

    private static String pkg(String name) {
        return ROOT + name + "..";
    }

    private static String[] pkgs(List<String> names) {
        return names.stream().map(BoundedContextArchitectureTest::pkg).toArray(String[]::new);
    }

    private static List<String> concat(List<String> first, List<String> second) {
        return Stream.concat(first.stream(), second.stream()).toList();
    }
}
