package com.lavadero.scheduling.application.usecase;

import com.lavadero.scheduling.application.command.HorariosLibresQuery;
import com.lavadero.shared.application.exception.ValidationException;
import com.lavadero.tenant.application.dto.SucursalDto;
import com.lavadero.tenant.application.dto.TenantResumenDto;
import com.lavadero.tenant.application.usecase.ListarSucursalesUseCase;
import com.lavadero.tenant.application.usecase.ObtenerTenantPorSlugUseCase;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * Horarios libres de un negocio para la web del cliente, sin sesión (spec 026): la sucursal
 * principal (la primera), un servicio y un día entre hoy y 13 días después (hora de Colombia). La
 * respuesta son solo instantes: nada de personas.
 *
 * <p>Sin {@code @Transactional} a propósito, como {@link ObtenerNegocioPublicoUseCase}: cada caso
 * de uso de lectura abre su transacción con el tenant fijado aquí.
 */
@Service
public class ObtenerHorariosLibresPublicosUseCase {

  static final int DIAS_ADELANTE = 13;

  private final ObtenerTenantPorSlugUseCase obtenerTenantPorSlug;
  private final ListarSucursalesUseCase listarSucursales;
  private final BuscarHorariosLibresUseCase buscarHorariosLibres;
  private final Clock reloj;

  public ObtenerHorariosLibresPublicosUseCase(
      ObtenerTenantPorSlugUseCase obtenerTenantPorSlug,
      ListarSucursalesUseCase listarSucursales,
      BuscarHorariosLibresUseCase buscarHorariosLibres,
      Clock reloj) {
    this.obtenerTenantPorSlug = obtenerTenantPorSlug;
    this.listarSucursales = listarSucursales;
    this.buscarHorariosLibres = buscarHorariosLibres;
    this.reloj = reloj;
  }

  public List<Instant> execute(String slug, UUID servicioId, LocalDate fecha) {
    NegocioPublico.exigirSlugValido(slug);
    LocalDate hoy = LocalDate.now(reloj.withZone(BuscarHorariosLibresUseCase.ZONA));
    if (fecha == null || fecha.isBefore(hoy) || fecha.isAfter(hoy.plusDays(DIAS_ADELANTE))) {
      throw new ValidationException(
          "La fecha debe estar entre hoy y %d días después".formatted(DIAS_ADELANTE));
    }
    TenantResumenDto negocio = obtenerTenantPorSlug.execute(slug);
    return NegocioPublico.conTenant(
        negocio.id(),
        () -> {
          List<SucursalDto> sucursales = listarSucursales.execute(null);
          if (sucursales.isEmpty()) {
            return List.of();
          }
          return buscarHorariosLibres.execute(
              new HorariosLibresQuery(sucursales.getFirst().id(), servicioId, fecha));
        });
  }
}
