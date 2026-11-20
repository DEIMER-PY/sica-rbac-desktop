package com.acme.sica.arquitectura;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Verificación automática de la arquitectura: MVC en la presentación + núcleo hexagonal (puertos y adaptadores).
 *
 * <pre>
 *  Adaptadores de entrada            Núcleo (dominio + casos de uso)             Adaptadores de salida
 *  controller/ view/ (JavaFX)  ──►  service/ acceso/ security/ events/  ──►  repository/ (puertos)
 *  gateway/ (HTTP móvil)       ──►  model/ exception/ report(puerto)         ◄── repository/jdbc (MySQL)
 *                                                                            ◄── report/*Exporter (PDF/CSV)
 *  config/AppContext = raíz de composición: el único lugar que conoce todas las piezas concretas.
 * </pre>
 */
@AnalyzeClasses(packages = "com.acme.sica", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    private static final String[] NUCLEO = {
            "com.acme.sica.model..", "com.acme.sica.exception..", "com.acme.sica.service..",
            "com.acme.sica.acceso..", "com.acme.sica.security..", "com.acme.sica.events.."};

    @ArchTest
    static final ArchRule nucleo_no_conoce_ui_ni_sql = noClasses().that().resideInAnyPackage(NUCLEO)
            .should().dependOnClassesThat().resideInAnyPackage(
                    "javafx..", "java.sql..", "com.acme.sica.repository.jdbc..", "com.acme.sica.controller..",
                    "com.acme.sica.view..", "com.acme.sica.config..", "com.acme.sica.gateway..", "com.sun.net.httpserver..")
            .because("el núcleo hexagonal solo depende de puertos (interfaces); la tecnología vive en los adaptadores");

    @ArchTest
    static final ArchRule modelo_puro = classes().that().resideInAPackage("com.acme.sica.model..")
            .should().onlyDependOnClassesThat().resideInAnyPackage("com.acme.sica.model..", "com.acme.sica.exception..", "java..")
            .because("las entidades del dominio no dependen de frameworks");

    @ArchTest
    static final ArchRule puertos_son_interfaces = classes().that().resideInAPackage("com.acme.sica.repository")
            .and().haveSimpleNameNotEndingWith("Test")
            .should().beInterfaces()
            .because("el paquete repository define los puertos de salida");

    @ArchTest
    static final ArchRule controladores_usan_servicios = noClasses().that().resideInAnyPackage(
                    "com.acme.sica.controller..", "com.acme.sica.view..", "com.acme.sica.gateway..")
            .should().dependOnClassesThat().resideInAnyPackage("com.acme.sica.repository..", "com.acme.sica.service.impl..")
            .because("MVC: los adaptadores de entrada solo hablan con las interfaces de servicio (pasan por el Proxy RBAC)");

    @ArchTest
    static final ArchRule adaptador_jdbc_no_sube = noClasses().that().resideInAPackage("com.acme.sica.repository.jdbc..")
            .should().dependOnClassesThat().resideInAnyPackage(
                    "com.acme.sica.service..", "com.acme.sica.controller..", "com.acme.sica.view..", "javafx..")
            .because("el adaptador de persistencia no conoce la lógica de negocio ni la UI");

    @ArchTest
    static final ArchRule implementaciones_ocultas = classes().that().resideInAPackage("com.acme.sica.service.impl..")
            .should().onlyBeAccessed().byAnyPackage("com.acme.sica.service.impl..", "com.acme.sica.config..")
            .because("solo la raíz de composición instancia implementaciones concretas (DIP)");

    @ArchTest
    static final ArchRule sin_ciclos = slices().matching("com.acme.sica.(*)..").should().beFreeOfCycles()
            .ignoreDependency(com.tngtech.archunit.base.DescribedPredicate.alwaysTrue(),
                    com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage("com.acme.sica.model.."));
}
