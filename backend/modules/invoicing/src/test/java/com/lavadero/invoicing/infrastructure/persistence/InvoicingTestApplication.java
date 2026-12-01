package com.lavadero.invoicing.infrastructure.persistence;

import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Contexto mínimo para los tests de persistencia de facturación (solo sus adaptadores). */
@SpringBootApplication(scanBasePackages = "com.lavadero.invoicing.infrastructure.persistence")
public class InvoicingTestApplication {}
