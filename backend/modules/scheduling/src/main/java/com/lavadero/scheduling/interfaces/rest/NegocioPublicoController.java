package com.lavadero.scheduling.interfaces.rest;

import com.lavadero.scheduling.application.usecase.ObtenerHorariosLibresPublicosUseCase;
import com.lavadero.scheduling.application.usecase.ObtenerNegocioPublicoUseCase;
import com.lavadero.scheduling.interfaces.rest.dto.NegocioPublicoResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Web pública del negocio (spec 020, Fase 1). Sin sesión: la ruta está en los GET públicos de
 * {@code SecurityConfig} y limitada por IP en {@code RateLimitFilter}.
 */
@RestController
public class NegocioPublicoController {

  private final ObtenerNegocioPublicoUseCase obtenerNegocioPublico;
  private final ObtenerHorariosLibresPublicosUseCase obtenerHorariosLibres;

  public NegocioPublicoController(
      ObtenerNegocioPublicoUseCase obtenerNegocioPublico,
      ObtenerHorariosLibresPublicosUseCase obtenerHorariosLibres) {
    this.obtenerNegocioPublico = obtenerNegocioPublico;
    this.obtenerHorariosLibres = obtenerHorariosLibres;
  }

  /** Cambia poco (servicios y precios): se puede guardar en caché unos minutos. */
  @GetMapping("/api/v1/publico/negocios/{slug}")
  public ResponseEntity<NegocioPublicoResponse> negocio(@PathVariable String slug) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic())
        .body(NegocioPublicoResponse.from(obtenerNegocioPublico.execute(slug)));
  }

  /**
   * Horarios libres de la sucursal principal (spec 026). {@code fecha} es un día de Colombia
   * (yyyy-MM-dd) entre hoy y 13 días después. Cambia con cada reserva: caché de un minuto.
   */
  @GetMapping("/api/v1/publico/negocios/{slug}/horarios-libres")
  public ResponseEntity<List<Instant>> horariosLibres(
      @PathVariable String slug, @RequestParam UUID servicioId, @RequestParam LocalDate fecha) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.maxAge(Duration.ofMinutes(1)).cachePublic())
        .body(obtenerHorariosLibres.execute(slug, servicioId, fecha));
  }
}
