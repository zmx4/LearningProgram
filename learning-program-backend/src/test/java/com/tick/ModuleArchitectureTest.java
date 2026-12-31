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
    @ValueSource(strings = {"notification", "identity", "incentive", "assessment", "course", "resource", "discussion",
            "group", "ranking", "admin"})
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
    void legacyLayersStayEmpty() {
        classes().should().resideOutsideOfPackages("com.tick.controller..", "com.tick.service..",
                "com.tick.mapper..", "com.tick.entity..")
                .check(APPLICATION);
    }

    @Test
    void businessDependenciesFollowTheModulePlan() {
        classes().that().resideInAPackage("com.tick.notification..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("com.tick.notification..",
                        "com.tick.web", "java..", "lombok", "org.springframework..",
                        "com.baomidou..", "org.apache.ibatis..")
                .check(APPLICATION);
        checkDependencies("identity", "com.tick.identity..", "com.tick.web", "com.tick.audit..",
                "com.tick.exception..", "com.tick.security.password..", "com.tick.mail..", "com.tick.storage..",
                "com.tick.ratelimit..", "com.tick.utils..", "com.tick.notification.api..");
        checkDependencies("incentive", "com.tick.incentive..", "com.tick.web", "com.tick.contracts..",
                "com.tick.monitor..");
        checkDependencies("assessment", "com.tick.assessment..", "com.tick.web", "com.tick.contracts..");
        checkDependencies("course", "com.tick.course..", "com.tick.web", "com.tick.contracts..",
                "com.tick.assessment.api..", "com.tick.incentive.api..", "com.tick.monitor..");
        checkDependencies("resource", "com.tick.resource..", "com.tick.web", "com.tick.contracts..",
                "com.tick.identity.api..", "com.tick.storage..");
        checkDependencies("discussion", "com.tick.discussion..", "com.tick.web", "com.tick.exception..",
                "com.tick.identity.api..", "com.tick.notification.api..");
        checkDependencies("group", "com.tick.group..", "com.tick.web", "com.tick.contracts..",
                "com.tick.audit..", "com.tick.monitor..", "com.tick.exception..",
                "com.tick.identity.api..", "com.tick.assessment.api..", "com.tick.course.api..",
                "com.tick.resource.api..", "com.tick.incentive.api..", "com.tick.notification.api..");
        checkDependencies("ranking", "com.tick.ranking..", "com.tick.web", "com.tick.group.api..");
        checkDependencies("admin", "com.tick.admin..", "com.tick.web", "com.tick.identity.api..",
                "com.tick.notification.api..", "com.tick.assessment.api..", "com.tick.ai..",
                "com.tick.audit..", "com.tick.ratelimit..", "com.tick.exception..");
    }

    private static void checkDependencies(String module, String... allowed) {
        classes().that().resideInAPackage("com.tick." + module + "..")
                .should().onlyDependOnClassesThat(resideOutsideOfPackage("com.tick..")
                        .or(resideInAnyPackage(allowed)))
                .check(APPLICATION);
    }

    @Test
    void sharedEventsStayIndependent() {
        classes().that().resideInAPackage("com.tick.contracts..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "com.tick.contracts..")
                .check(APPLICATION);
    }
}
