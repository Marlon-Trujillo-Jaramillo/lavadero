/*
 * Bounded context: asistente conversacional (com.lavadero.assistant). Responde mensajes de un
 * cliente (simulador del panel hoy, WhatsApp después) usando SOLO la capa `application` de
 * scheduling/catalog/tenant-management como "herramientas": la IA nunca toca la base de datos y
 * cada acción pasa por las mismas reglas, validaciones y RLS que el resto del API.
 *
 * La conversación no se guarda (el cliente manda el historial). Sí guarda la base de conocimiento
 * de cada negocio (spec 029: documentos y fragmentos con pgvector, con RLS). Ningún módulo depende
 * de este (ver LayeredArchitectureTest): quitarlo del build no rompe a nadie.
 */

plugins {
    id("lavadero.module-conventions")
}

dependencies {
    api(project(":shared-kernel"))
    implementation(project(":modules:tenant-management"))
    implementation(project(":modules:catalog"))
    implementation(project(":modules:scheduling"))
    implementation(project(":modules:inventory"))
    implementation(project(":contracts"))

    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    // Validador del SQL que escribe el modelo (spec 030). Apache-2.0 / LGPL-2.1.
    implementation("com.github.jsqlparser:jsqlparser:5.4")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.testcontainers:postgresql")
    testImplementation("org.yaml:snakeyaml")
    // Todas las migraciones que arrastra scheduling (usuario, inventario), igual que sus pruebas.
    testRuntimeOnly(project(":modules:identity-access"))
}

tasks.named<Test>("test") {
    useJUnitPlatform {
        excludeTags("eval-en-vivo")
    }
    // Informe de las evals de recuperación (spec 029): -Peval.conocimiento.reporte=<archivo.md>
    providers.gradleProperty("eval.conocimiento.reporte").orNull?.let {
        systemProperty("eval.conocimiento.reporte", it)
        outputs.upToDateWhen { false }
    }
}

tasks.register<Test>("evalAsistente") {
    useJUnitPlatform {
        includeTags("eval-en-vivo")
    }
    listOf("eval.modo", "eval.etiqueta", "eval.precioEntrada", "eval.precioSalida", "eval.conocimiento.respuestas", "eval.ejemplos", "eval.motor").forEach { nombre ->
        providers.gradleProperty(nombre).orNull?.let { systemProperty(nombre, it) }
    }
    outputs.upToDateWhen { false }
}
