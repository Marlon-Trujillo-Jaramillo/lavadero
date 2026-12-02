package com.lavadero.assistant.infrastructure.ia;

import com.lavadero.assistant.application.port.FirmaTurnos;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * HMAC-SHA256 de (cliente, texto) con una llave aleatoria por proceso: no hay secreto que
 * configurar. Al reiniciar el backend las firmas viejas dejan de valer y esos turnos se descartan
 * (el asistente pierde el contexto de esa conversación, nada más).
 */
@Component
class FirmaTurnosHmac implements FirmaTurnos {

  private static final String ALGORITMO = "HmacSHA256";

  private final SecretKeySpec llave;

  FirmaTurnosHmac() {
    byte[] bytes = new byte[32];
    new SecureRandom().nextBytes(bytes);
    this.llave = new SecretKeySpec(bytes, ALGORITMO);
  }

  @Override
  public String firmar(UUID clienteId, String texto) {
    return Base64.getUrlEncoder().withoutPadding().encodeToString(hmac(clienteId, texto));
  }

  @Override
  public boolean esValida(UUID clienteId, String texto, String firma) {
    if (firma == null || firma.isBlank()) {
      return false;
    }
    try {
      return MessageDigest.isEqual(hmac(clienteId, texto), Base64.getUrlDecoder().decode(firma));
    } catch (IllegalArgumentException e) {
      return false;
    }
  }

  private byte[] hmac(UUID clienteId, String texto) {
    try {
      Mac mac = Mac.getInstance(ALGORITMO);
      mac.init(llave);
      String contenido = clienteId + "\n" + (texto == null ? "" : texto.strip());
      return mac.doFinal(contenido.getBytes(StandardCharsets.UTF_8));
    } catch (GeneralSecurityException e) {
      throw new IllegalStateException("HmacSHA256 no disponible", e);
    }
  }
}
