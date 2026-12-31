package com.tick;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideOutsideOfPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

class ModuleArchitectureTest {
    private static final JavaClasses APPLICATION = new ClassFileImporter()
            .withImportOption(new ImportOption.DoNotIncludeTests())
            .importPackages("com.tick");

    @ParameterizedTest
    @ValueSource(strings = {"notification", "identity", "incentive"})
    void otherModulesCanOnlyUseThePublicApi(String module) {
        String root = "com.tick." + module;
        classes().that().resideInAPackage(root + "..")
                .and().resideOutsideOfPackage(root + ".api..")
                .should().onlyHaveDependentClassesThat().resideInAPackage(root + "..")
                .check(APPLICATION);
        classes().that().resideInAPackage(root + ".api..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", root + ".api..")
                .check(APPLICATION);
    }

    @Test
    void businessDependenciesFollowTheModulePlan() {
        classes().that().resideInAPackage("com.tick.notification..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("com.tick.notification..",
                        "com.tick.entity", "java..", "lombok", "org.springframework..",
                        "com.baomidou..", "org.apache.ibatis..")
                .check(APPLICATION);
        checkDependencies("identity", "com.tick.identity..", "com.tick.entity", "com.tick.audit..",
                "com.tick.exception..", "com.tick.security.password..", "com.tick.mail..", "com.tick.storage..",
                "com.tick.ratelimit..", "com.tick.utils..", "com.tick.notification.api..");
        checkDependencies("incentive", "com.tick.incentive..", "com.tick.entity", "com.tick.contracts..",
                "com.tick.monitor..");
        checkDependencies("admin", "com.tick.admin..", "com.tick.entity", "com.tick.identity.api..",
                "com.tick.notification.api..");
    }

    private static void checkDependencies(String module, String... allowed) {
        classes().that().resideInAPackage("com.tick." + module + "..")
                .should().onlyDependOnClassesThat(resideOutsideOfPackage("com.tick..")
                        .or(resideInAnyPackage(allowed)))
                .check(APPLICATION);
    }

    @Test
    void sharedEventsStayIndependentAndGroupEventsStayPrivate() {
        classes().that().resideInAPackage("com.tick.contracts..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "com.tick.contracts..")
                .check(APPLICATION);
        classes().that().resideInAPackage("com.tick.group.internal.event..")
                .should().onlyHaveDependentClassesThat(resideInAnyPackage("com.tick.group..")
                        .or(com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo(
                                com.tick.service.impl.GroupTaskServiceImpl.class)))
                .check(APPLICATION);
    }
}
