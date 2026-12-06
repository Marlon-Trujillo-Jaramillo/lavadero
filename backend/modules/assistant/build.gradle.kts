/*
 * Bounded context: asistente conversacional (com.lavadero.assistant). Responde mensajes de un
 * cliente (simulador del panel hoy, WhatsApp después) usando SOLO la capa `application` de
 * scheduling/catalog/tenant-management como "herramientas": la IA nunca toca la base de datos y
 * cada acción pasa por las mismas reglas, validaciones y RLS que el resto del API.
 *
 * Sin tablas propias: la conversación viaja en cada petición (el cliente manda el historial), así
 * que no hay datos nuevos que aislar por tenant. Ningún módulo depende de este (ver
 * LayeredArchitectureTest): quitarlo del build no rompe a nadie.
 */

plugins {
    id("lavadero.module-conventions")
}

dependencies {
    api(project(":shared-kernel"))
    implementation(project(":modules:tenant-management"))
    implementation(project(":modules:catalog"))
    implementation(project(":modules:scheduling"))

    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-validation")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
}

tasks.named<Test>("test") {
    useJUnitPlatform {
        excludeTags("eval-en-vivo")
    }
}

tasks.register<Test>("evalAsistente") {
    useJUnitPlatform {
        includeTags("eval-en-vivo")
    }
    listOf("eval.modo", "eval.etiqueta", "eval.precioEntrada", "eval.precioSalida").forEach { nombre ->
        providers.gradleProperty(nombre).orNull?.let { systemProperty(nombre, it) }
    }
    outputs.upToDateWhen { false }
}
