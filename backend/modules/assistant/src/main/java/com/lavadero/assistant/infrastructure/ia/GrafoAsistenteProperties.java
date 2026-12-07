package com.lavadero.assistant.infrastructure.ia;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Conexión al grafo del asistente; URL o token vacíos lo deshabilitan. */
@ConfigurationProperties("lavadero.asistente.grafo")
public record GrafoAsistenteProperties(String url, String token, int timeoutSegundos) {

  public GrafoAsistenteProperties {
    url = url == null ? "" : url;
    token = token == null ? "" : token;
    timeoutSegundos = timeoutSegundos <= 0 ? 6 : timeoutSegundos;
  }

  public boolean configurado() {
    return !url.isBlank() && !token.isBlank();
  }
}
