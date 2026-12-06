package com.lavadero.scheduling.application.usecase;

import com.lavadero.catalog.application.usecase.BuscarServiciosActivosUseCase;
import com.lavadero.scheduling.application.dto.NegocioPublicoDto;
import com.lavadero.shared.application.UseCase;
import com.lavadero.shared.application.exception.NotFoundException;
import com.lavadero.shared.security.TenantContext;
import com.lavadero.tenant.application.dto.TenantResumenDto;
import com.lavadero.tenant.application.usecase.ListarSucursalesUseCase;
import com.lavadero.tenant.application.usecase.ObtenerTenantPorSlugUseCase;
import java.time.LocalTime;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Datos públicos de un negocio por su slug, para la web del cliente (spec 020, Fase 1).
 *
 * <p>Endpoint sin sesión: nadie fijó el tenant. Se resuelve el slug (solo negocios activos) y se
 * fija el tenant de ESE negocio mientras se leen servicios y sucursales, así que las lecturas pasan
 * por la RLS de siempre y no pueden traer filas de otro tenant. Al terminar se deja el contexto
 * como estaba (si quien llama tenía sesión en otro negocio, no queda mezclado).
 *
 * <p>Sin {@code @Transactional} a propósito: cada caso de uso de lectura abre la suya y {@code
 * TenantAwareTransactionAspect} toma el tenant fijado aquí al empezarla.
 */
@Service
public class ObtenerNegocioPublicoUseCase implements UseCase<String, NegocioPublicoDto> {

  /** Mismo formato que los slugs que se crean: no se consulta la base con basura. */
  private static final Pattern SLUG = Pattern.compile("[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?");

  private final ObtenerTenantPorSlugUseCase obtenerTenantPorSlug;
  private final BuscarServiciosActivosUseCase buscarServiciosActivos;
  private final ListarSucursalesUseCase listarSucursales;
  private final String apertura;
  private final String cierre;

  public ObtenerNegocioPublicoUseCase(
      ObtenerTenantPorSlugUseCase obtenerTenantPorSlug,
      BuscarServiciosActivosUseCase buscarServiciosActivos,
      ListarSucursalesUseCase listarSucursales,
      @Value("${lavadero.agenda.apertura:08:00}") String apertura,
      @Value("${lavadero.agenda.cierre:18:00}") String cierre) {
    this.obtenerTenantPorSlug = obtenerTenantPorSlug;
    this.buscarServiciosActivos = buscarServiciosActivos;
    this.listarSucursales = listarSucursales;
    this.apertura = LocalTime.parse(apertura).toString();
    this.cierre = LocalTime.parse(cierre).toString();
  }

  @Override
  public NegocioPublicoDto execute(String slug) {
    if (slug == null || !SLUG.matcher(slug).matches()) {
      throw NotFoundException.de("Negocio", slug);
    }
    TenantResumenDto negocio = obtenerTenantPorSlug.execute(slug);
    Optional<UUID> anterior = TenantContext.get();
    TenantContext.set(negocio.id());
    try {
      var servicios =
          buscarServiciosActivos.execute(null).stream()
              .map(
                  s ->
                      new NegocioPublicoDto.Servicio(
                          s.id(),
                          s.nombre(),
                          s.descripcion(),
                          s.duracionEstimadaMinutos(),
                          s.precio(),
                          s.moneda()))
              .toList();
      var sucursales =
          listarSucursales.execute(null).stream()
              .map(s -> new NegocioPublicoDto.Sucursal(s.nombre(), s.direccion()))
              .toList();
      return new NegocioPublicoDto(
          negocio.slug(),
          negocio.nombre(),
          negocio.vertical(),
          apertura,
          cierre,
          servicios,
          sucursales);
    } finally {
      anterior.ifPresentOrElse(TenantContext::set, TenantContext::clear);
    }
  }
}
