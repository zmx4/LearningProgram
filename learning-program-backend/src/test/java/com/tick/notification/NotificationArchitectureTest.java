package com.tick.notification;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

class NotificationArchitectureTest {
    @Test
    void onlyTheWriterApiIsSharedWithOtherModules() {
        JavaClasses application = new ClassFileImporter()
                .withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("com.tick");

        classes().that().resideInAPackage("com.tick.notification..")
                .and().resideOutsideOfPackage("com.tick.notification.api..")
                .should().onlyHaveDependentClassesThat().resideInAPackage("com.tick.notification..")
                .check(application);
        classes().that().resideInAPackage("com.tick.notification.api..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "com.tick.notification.api..")
                .check(application);
        classes().that().resideInAPackage("com.tick.notification..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("com.tick.notification..",
                        "com.tick.entity", "java..", "lombok", "org.springframework..",
                        "com.baomidou..", "org.apache.ibatis..")
                .check(application);
    }
}
