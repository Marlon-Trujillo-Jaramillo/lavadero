package com.lavadero.scheduling.interfaces.rest;

import com.lavadero.scheduling.application.usecase.ObtenerNegocioPublicoUseCase;
import com.lavadero.scheduling.interfaces.rest.dto.NegocioPublicoResponse;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * Web pública del negocio (spec 020, Fase 1). Sin sesión: la ruta está en los GET públicos de
 * {@code SecurityConfig} y limitada por IP en {@code RateLimitFilter}.
 */
@RestController
public class NegocioPublicoController {

  private final ObtenerNegocioPublicoUseCase obtenerNegocioPublico;

  public NegocioPublicoController(ObtenerNegocioPublicoUseCase obtenerNegocioPublico) {
    this.obtenerNegocioPublico = obtenerNegocioPublico;
  }

  /** Cambia poco (servicios y precios): se puede guardar en caché unos minutos. */
  @GetMapping("/api/v1/publico/negocios/{slug}")
  public ResponseEntity<NegocioPublicoResponse> negocio(@PathVariable String slug) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
        .body(NegocioPublicoResponse.from(obtenerNegocioPublico.execute(slug)));
  }
}
