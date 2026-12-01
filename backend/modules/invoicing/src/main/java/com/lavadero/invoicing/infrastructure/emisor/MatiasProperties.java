package com.lavadero.invoicing.infrastructure.emisor;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MATIAS API ({@code lavadero.facturacion.matias}). {@code token} = Personal Access Token del
 * sandbox; NUNCA en el repo (variable LAVADERO_FACTURACION_MATIAS_TOKEN).
 */
@ConfigurationProperties(prefix = "lavadero.facturacion.matias")
public record MatiasProperties(String baseUrl, String token, int timeoutSegundos) {

  public MatiasProperties {
    baseUrl =
        baseUrl == null || baseUrl.isBlank()
            ? "https://sandbox-api.matias-api.com/api/ubl2.1"
            : baseUrl;
    timeoutSegundos = timeoutSegundos <= 0 ? 30 : timeoutSegundos;
  }
}
