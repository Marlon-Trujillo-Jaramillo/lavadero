/*
 * Bounded context: facturación electrónica DIAN (com.lavadero.invoicing). Ver
 * docs/specs/018-facturacion-electronica.md. Usa la capa `application` de scheduling (reservas
 * completadas), catalog (nombre del servicio) y tenant-management (sucursales). Sus dos tablas
 * (V28) llevan tenant_id con RLS. Ningún módulo depende de este.
 */

plugins {
    id("lavadero.module-conventions")
}

dependencies {
    api(project(":shared-kernel"))
    implementation(project(":contracts"))
    implementation(project(":modules:tenant-management"))
    implementation(project(":modules:catalog"))
    implementation(project(":modules:scheduling"))

    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.flywaydb:flyway-core")
    implementation("org.flywaydb:flyway-database-postgresql")
    runtimeOnly("org.postgresql:postgresql")

    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.testcontainers:junit-jupiter")
    testImplementation("org.testcontainers:postgresql")
    // Migraciones de los demás módulos (factura tiene FK a reserva, sucursal y tenant).
    testRuntimeOnly(project(":modules:identity-access"))
}
