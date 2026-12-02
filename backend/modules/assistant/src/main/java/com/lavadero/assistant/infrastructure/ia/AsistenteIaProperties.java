package com.lavadero.assistant.infrastructure.ia;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Modelo de lenguaje del asistente ({@code lavadero.asistente.ia}). Cualquier API compatible con
 * OpenAI (chat completions + tools); por defecto Groq con un modelo abierto en su capa gratuita.
 * {@code apiKey} vacía = IA apagada: responde solo el motor de reglas (falla cerrado, como Wompi).
 */
@ConfigurationProperties(prefix = "lavadero.asistente.ia")
public record AsistenteIaProperties(
    String baseUrl,
    String apiKey,
    String modelo,
    int timeoutSegundos,
    int maxPorMinuto,
    int maxPorUsuario) {

  public AsistenteIaProperties {
    baseUrl = baseUrl == null || baseUrl.isBlank() ? "https://api.groq.com/openai/v1" : baseUrl;
    modelo = modelo == null || modelo.isBlank() ? "openai/gpt-oss-120b" : modelo;
    timeoutSegundos = timeoutSegundos <= 0 ? 20 : timeoutSegundos;
    maxPorMinuto = maxPorMinuto <= 0 ? 20 : maxPorMinuto;
    maxPorUsuario = maxPorUsuario <= 0 ? 5 : maxPorUsuario;
  }

  public boolean configurada() {
    return apiKey != null && !apiKey.isBlank();
  }
}
