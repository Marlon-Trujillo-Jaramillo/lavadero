package com.lavadero.assistant.eval;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.mock.http.client.MockClientHttpResponse;

final class GrabacionInterceptor implements ClientHttpRequestInterceptor {

  private static final int MAXIMO_REINTENTOS = 5;
  private static final long ESPERA_PREDETERMINADA_MS = 10_000;

  private final ModoEval modo;
  private final Path directorio;
  private final Dormidor dormidor;
  private final Set<Integer> codigosReintentables;
  private long esperasMs;
  private IllegalStateException fallo;

  GrabacionInterceptor(ModoEval modo, Path directorio) {
    this(modo, directorio, Thread::sleep);
  }

  GrabacionInterceptor(ModoEval modo, Path directorio, Dormidor dormidor) {
    this(modo, directorio, dormidor, Set.of(429));
  }

  /** Reintenta con los códigos dados (por ejemplo 429 y 503). */
  GrabacionInterceptor(
      ModoEval modo, Path directorio, Dormidor dormidor, Set<Integer> codigosReintentables) {
    this.modo = modo;
    this.directorio = directorio;
    this.dormidor = dormidor;
    this.codigosReintentables = codigosReintentables;
  }

  @Override
  public ClientHttpResponse intercept(
      HttpRequest request, byte[] body, ClientHttpRequestExecution execution) throws IOException {
    Path archivo = directorio.resolve(sha256(body) + ".json");
    if (modo == ModoEval.REPRODUCIR) {
      if (!Files.exists(archivo)) {
        fallo =
            new IllegalStateException(
                "Falta grabación: regraba con scripts/eval-asistente.sh --grabar");
        throw fallo;
      }
      MockClientHttpResponse respuesta =
          new MockClientHttpResponse(Files.readAllBytes(archivo), HttpStatus.OK);
      respuesta.getHeaders().setContentType(MediaType.APPLICATION_JSON);
      return respuesta;
    }

    ClientHttpResponse respuesta = null;
    try {
      for (int reintentos = 0; ; reintentos++) {
        respuesta = execution.execute(request, body);
        if (!codigosReintentables.contains(respuesta.getStatusCode().value())
            || reintentos == MAXIMO_REINTENTOS) {
          break;
        }
        long espera = esperaMs(respuesta.getHeaders());
        respuesta.close();
        respuesta = null;
        dormir(espera);
      }

      byte[] cuerpo = respuesta.getBody().readAllBytes();
      if (modo == ModoEval.GRABAR && respuesta.getStatusCode().is2xxSuccessful()) {
        Files.createDirectories(directorio);
        Files.write(archivo, cuerpo);
      }
      MockClientHttpResponse copia = new MockClientHttpResponse(cuerpo, respuesta.getStatusCode());
      copia.getHeaders().putAll(respuesta.getHeaders());
      return copia;
    } finally {
      if (respuesta != null) {
        respuesta.close();
      }
    }
  }

  long esperasMs() {
    return esperasMs;
  }

  void verificar() {
    if (fallo != null) {
      throw fallo;
    }
  }

  static String sha256(byte[] cuerpo) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(cuerpo));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 no está disponible", e);
    }
  }

  private static long esperaMs(HttpHeaders headers) {
    String retryAfter = headers.getFirst(HttpHeaders.RETRY_AFTER);
    if (retryAfter == null) {
      return ESPERA_PREDETERMINADA_MS;
    }
    try {
      return Math.max(0, Long.parseLong(retryAfter)) * 1_000;
    } catch (NumberFormatException e) {
      return ESPERA_PREDETERMINADA_MS;
    }
  }

  private void dormir(long millis) throws IOException {
    esperasMs += millis;
    try {
      dormidor.dormir(millis);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new IOException("Interrumpido durante la espera por cuota del modelo", e);
    }
  }

  @FunctionalInterface
  interface Dormidor {
    void dormir(long millis) throws InterruptedException;
  }
}
