package com.lavadero.assistant.infrastructure.negocio;

import com.lavadero.assistant.application.port.FotosNegocio;
import com.lavadero.assistant.application.usecase.HerramientasLavadero;
import com.lavadero.assistant.domain.model.AreaNegocio;
import com.lavadero.assistant.domain.model.FilaAgenda;
import com.lavadero.assistant.domain.model.FilaCobro;
import com.lavadero.assistant.domain.model.FilaInventario;
import com.lavadero.assistant.domain.model.FotoNegocio;
import com.lavadero.assistant.domain.model.OrdenesAlAsistente;
import com.lavadero.catalog.application.dto.ServicioDto;
import com.lavadero.contracts.invoicing.ServiciosPorFacturar;
import com.lavadero.inventory.application.command.InventarioQuery;
import com.lavadero.inventory.application.dto.InsumoConStockDto;
import com.lavadero.inventory.application.usecase.ListarInventarioUseCase;
import com.lavadero.scheduling.application.command.AgendaDiaQuery;
import com.lavadero.scheduling.application.dto.ReservaDto;
import com.lavadero.scheduling.application.usecase.ListarAgendaDelDiaUseCase;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.tenant.application.dto.SucursalDto;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Arma la foto de cada área con los casos de uso que ya existen (spec 031): mismo alcance de
 * sucursal y mismo RLS que el resto del API. Nunca copia datos personales (cliente, teléfono,
 * placa, empleado) y recorta los nombres que parecen órdenes al asistente.
 *
 * <p>Sin {@code @Transactional} propio: cada caso de uso abre el suyo, de solo lectura.
 */
@Component
public class FotosNegocioCasosDeUso implements FotosNegocio {

  static final String NOMBRE_OMITIDO = "(nombre omitido: parece una orden)";

  private static final ZoneId ZONA = ZoneId.of("America/Bogota");
  private static final int MAX_AGENDA = 60;
  private static final int MAX_FILAS = 50;
  private static final int DIAS_POR_FACTURAR = 30;

  private final HerramientasLavadero herramientas;
  private final ListarAgendaDelDiaUseCase agenda;
  private final ListarInventarioUseCase inventario;

  /** Opcional: sin el módulo de facturación en el build, el área de cobros queda vacía. */
  private final ObjectProvider<ServiciosPorFacturar> porFacturar;

  private final Clock reloj;

  public FotosNegocioCasosDeUso(
      HerramientasLavadero herramientas,
      ListarAgendaDelDiaUseCase agenda,
      ListarInventarioUseCase inventario,
      ObjectProvider<ServiciosPorFacturar> porFacturar,
      Clock reloj) {
    this.herramientas = herramientas;
    this.agenda = agenda;
    this.inventario = inventario;
    this.porFacturar = porFacturar;
    this.reloj = reloj;
  }

  @Override
  public FotoNegocio armar(Set<AreaNegocio> areas, AlcanceSucursal alcance) {
    // Primero el alcance: sin sucursal asignada lanza ForbiddenException antes de leer nada.
    UUID propia = alcance.esRestringido() ? alcance.resolverFiltro(null) : null;
    List<SucursalDto> sucursales = List.of();
    if (areas.contains(AreaNegocio.AGENDA) || areas.contains(AreaNegocio.INVENTARIO)) {
      sucursales =
          herramientas.sucursales().stream()
              .filter(s -> propia == null || propia.equals(s.id()))
              .toList();
    }

    List<FilaAgenda> filasAgenda = List.of();
    int totalAgenda = 0;
    if (areas.contains(AreaNegocio.AGENDA)) {
      List<FilaAgenda> todas = filasAgenda(sucursales, alcance);
      totalAgenda = todas.size();
      filasAgenda = conIds(todas.stream().limit(MAX_AGENDA).toList(), "a");
    }
    List<FilaInventario> filasInventario = List.of();
    int totalInventario = 0;
    if (areas.contains(AreaNegocio.INVENTARIO)) {
      List<FilaInventario> todas = filasInventario(sucursales, alcance);
      totalInventario = todas.size();
      filasInventario = conIds(todas.stream().limit(MAX_FILAS).toList(), "i");
    }
    List<FilaCobro> filasCobros = List.of();
    int totalCobros = 0;
    BigDecimal sumaCobros = BigDecimal.ZERO;
    if (areas.contains(AreaNegocio.COBROS)) {
      List<FilaCobro> todas = filasCobros(alcance);
      totalCobros = todas.size();
      sumaCobros = todas.stream().map(FilaCobro::total).reduce(BigDecimal.ZERO, BigDecimal::add);
      filasCobros = conIds(todas.stream().limit(MAX_FILAS).toList(), "c");
    }
    return new FotoNegocio(
        filasAgenda,
        totalAgenda,
        filasInventario,
        totalInventario,
        filasCobros,
        totalCobros,
        sumaCobros);
  }

  private List<FilaAgenda> filasAgenda(List<SucursalDto> sucursales, AlcanceSucursal alcance) {
    LocalDate hoy = LocalDate.now(reloj.withZone(ZONA));
    Instant desde = hoy.atStartOfDay(ZONA).toInstant();
    Instant hasta = hoy.plusDays(2).atStartOfDay(ZONA).toInstant();
    Map<UUID, String> servicios =
        herramientas.servicios().stream()
            .collect(Collectors.toMap(ServicioDto::id, s -> nombreSeguro(s.nombre()), (a, b) -> a));
    List<FilaAgenda> filas = new ArrayList<>();
    for (SucursalDto sucursal : sucursales) {
      for (ReservaDto r :
          agenda.execute(new AgendaDiaQuery(sucursal.id(), desde, hasta, alcance))) {
        ZonedDateTime inicio = r.fechaHoraInicio().atZone(ZONA);
        filas.add(
            new FilaAgenda(
                null,
                inicio.toLocalDate().equals(hoy) ? "hoy" : "mañana",
                inicio.toLocalDate(),
                inicio.toLocalTime().withSecond(0).withNano(0),
                servicios.getOrDefault(r.servicioId(), "Servicio"),
                r.estado(),
                nombreSeguro(sucursal.nombre())));
      }
    }
    filas.sort(Comparator.comparing(FilaAgenda::fecha).thenComparing(FilaAgenda::hora));
    return filas;
  }

  private List<FilaInventario> filasInventario(
      List<SucursalDto> sucursales, AlcanceSucursal alcance) {
    List<FilaInventario> filas = new ArrayList<>();
    for (SucursalDto sucursal : sucursales) {
      for (InsumoConStockDto i :
          inventario.execute(new InventarioQuery(sucursal.id(), null, alcance))) {
        filas.add(
            new FilaInventario(
                null,
                nombreSeguro(i.nombre()),
                i.cantidad(),
                i.minimo(),
                i.unidad(),
                i.bajoMinimo()));
      }
    }
    filas.sort(
        Comparator.comparing((FilaInventario f) -> !f.bajoMinimo())
            .thenComparing(FilaInventario::insumo));
    return filas;
  }

  private List<FilaCobro> filasCobros(AlcanceSucursal alcance) {
    ServiciosPorFacturar servicios = porFacturar.getIfAvailable();
    if (servicios == null) {
      return List.of();
    }
    return servicios.listar(alcance, DIAS_POR_FACTURAR).stream()
        .map(
            r ->
                new FilaCobro(
                    null,
                    r.fecha().atZone(ZONA).toLocalDate(),
                    nombreSeguro(r.servicio()),
                    r.precio()))
        .sorted(Comparator.comparing(FilaCobro::fecha))
        .toList();
  }

  /** Un nombre que parece una orden al modelo no llega a la foto (también lo usan las evals). */
  public static String nombreSeguro(String texto) {
    return OrdenesAlAsistente.contiene(texto) ? NOMBRE_OMITIDO : texto;
  }

  /** Ids cortos y estables (a1, i2, c3) en el orden final de cada lista. */
  @SuppressWarnings("unchecked")
  private static <T> List<T> conIds(List<T> filas, String prefijo) {
    List<T> con = new ArrayList<>();
    for (int n = 0; n < filas.size(); n++) {
      String id = prefijo + (n + 1);
      Object fila = filas.get(n);
      con.add(
          (T)
              switch (fila) {
                case FilaAgenda a ->
                    new FilaAgenda(
                        id, a.dia(), a.fecha(), a.hora(), a.servicio(), a.estado(), a.sucursal());
                case FilaInventario i ->
                    new FilaInventario(
                        id, i.insumo(), i.cantidad(), i.minimo(), i.unidad(), i.bajoMinimo());
                case FilaCobro c -> new FilaCobro(id, c.fecha(), c.servicio(), c.total());
                default -> throw new IllegalArgumentException("fila desconocida");
              });
    }
    return con;
  }
}
