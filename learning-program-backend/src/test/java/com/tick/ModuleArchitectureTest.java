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
    @ValueSource(strings = {"notification", "identity", "incentive", "assessment", "course", "resource", "discussion"})
    void otherModulesCanOnlyUseThePublicApi(String module) {
        String root = "com.tick." + module;
        classes().that().resideInAPackage(root + "..")
                .and().resideOutsideOfPackage(root + ".api..")
                .should().onlyHaveDependentClassesThat().resideInAPackage(root + "..")
                .check(APPLICATION);
        // 模块可以暂不对外暴露接口（如 discussion），此时 api 规则没有可检查的类
        classes().that().resideInAPackage(root + ".api..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", root + ".api..")
                .allowEmptyShould(true)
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
        checkDependencies("assessment", "com.tick.assessment..", "com.tick.entity", "com.tick.contracts..");
        checkDependencies("course", "com.tick.course..", "com.tick.entity", "com.tick.contracts..",
                "com.tick.assessment.api..", "com.tick.incentive.api..", "com.tick.monitor..");
        checkDependencies("resource", "com.tick.resource..", "com.tick.entity", "com.tick.contracts..",
                "com.tick.identity.api..", "com.tick.storage..");
        checkDependencies("discussion", "com.tick.discussion..", "com.tick.entity", "com.tick.exception..",
                "com.tick.identity.api..", "com.tick.notification.api..");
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
