package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.port.RedactorRespuestas;
import com.lavadero.assistant.application.port.RedactorRespuestas.RespuestaConCitas;
import com.lavadero.assistant.domain.model.MensajeChat;
import com.lavadero.assistant.domain.model.OrdenesAlAsistente;
import com.lavadero.catalog.application.dto.ServicioDto;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Consejos y recomendaciones (spec 033). El modelo redacta con el catálogo real como fragmentos
 * (mismo {@link RedactorRespuestas} de la base de conocimiento: JSON estricto, los fragmentos son
 * datos) y el backend valida antes de enviar: largo, al menos un servicio citado, ningún precio que
 * no sea del catálogo y ninguna promesa de descuento o gratis. Un reintento con los errores; si
 * tampoco sirve, plantilla con el catálogo. Nunca inventa ni reserva.
 */
@Component
public class AconsejadorServicios implements Aconsejar {

  static final String CIERRE = "¿Te cuento más de alguno o te busco un horario?";
  private static final int MENSAJES_CLIENTE = 3;
  private static final Pattern MONTO = Pattern.compile("\\$\\s?(\\d{1,3}(?:[.,]\\d{3})+|\\d+)");
  private static final Pattern PROMESA =
      Pattern.compile(
          "gratis|descuento|promoci|regalo|cortes[ií]a|\\d\\s?%|por ciento",
          Pattern.CASE_INSENSITIVE);

  private final HerramientasLavadero herramientas;
  private final RedactorRespuestas redactor;

  public AconsejadorServicios(HerramientasLavadero herramientas, RedactorRespuestas redactor) {
    this.herramientas = herramientas;
    this.redactor = redactor;
  }

  @Override
  public String aconsejar(String mensaje, List<MensajeChat> historial, boolean conIa) {
    List<ServicioDto> servicios = herramientas.servicios();
    if (servicios.isEmpty()) {
      return "Qué pena, en este momento no tenemos servicios disponibles. Alguien del equipo te"
          + " escribirá muy pronto.";
    }
    // Se revisa todo lo que llega al modelo: también los mensajes anteriores del cliente.
    String pregunta = pregunta(mensaje, historial);
    if (conIa && !OrdenesAlAsistente.contiene(pregunta)) {
      Optional<String> redactado = redactado(pregunta, servicios);
      if (redactado.isPresent()) {
        return redactado.get();
      }
    }
    return plantilla(servicios);
  }

  private Optional<String> redactado(String pregunta, List<ServicioDto> servicios) {
    List<String> fragmentos = servicios.stream().map(AconsejadorServicios::fragmento).toList();
    List<String> errores = List.of();
    for (int intento = 0; intento < 2; intento++) {
      Optional<RespuestaConCitas> respuesta = redactor.redactar(pregunta, fragmentos, errores);
      if (respuesta.isEmpty()
          || (respuesta.get().fuentes() != null && respuesta.get().fuentes().isEmpty())) {
        return Optional.empty();
      }
      errores = errores(respuesta.get(), servicios);
      if (errores.isEmpty()) {
        return Optional.of(respuesta.get().respuesta().strip());
      }
    }
    return Optional.empty();
  }

  /** Por qué el consejo no sirve (vacía = sirve). */
  static List<String> errores(RespuestaConCitas r, List<ServicioDto> servicios) {
    List<String> errores = new ArrayList<>(RespondedorPreguntas.errores(r, servicios.size()));
    if (r.respuesta() == null) {
      return errores;
    }
    Set<String> precios =
        servicios.stream()
            .map(s -> soloDigitos(FormatoAsistente.precio(s.precio())))
            .collect(Collectors.toSet());
    Matcher monto = MONTO.matcher(r.respuesta());
    while (monto.find()) {
      if (!precios.contains(soloDigitos(monto.group(1)))) {
        errores.add(
            "El precio $%s no es de ningún servicio del catálogo.".formatted(monto.group(1)));
      }
    }
    if (PROMESA.matcher(r.respuesta()).find()) {
      errores.add("No ofrezcas descuentos, promociones ni nada gratis.");
    }
    return errores;
  }

  /** Lo último que dijo el cliente, para que el consejo tenga contexto ("tengo dos perros"). */
  private static String pregunta(String mensaje, List<MensajeChat> historial) {
    List<String> delCliente =
        historial.stream().filter(MensajeChat::esDelCliente).map(MensajeChat::texto).toList();
    List<String> recientes =
        delCliente.subList(
            Math.max(0, delCliente.size() - (MENSAJES_CLIENTE - 1)), delCliente.size());
    return recientes.isEmpty()
        ? mensaje
        : "Antes el cliente dijo: "
            + String.join(" / ", recientes)
            + "\nAhora pregunta: "
            + mensaje;
  }

  private static String fragmento(ServicioDto s) {
    String base =
        "%s · %s · %s"
            .formatted(
                s.nombre(),
                FormatoAsistente.precio(s.precio()),
                FormatoAsistente.duracion(s.duracionEstimadaMinutos()));
    return s.descripcion() == null || s.descripcion().isBlank()
        ? base
        : base + " · " + s.descripcion().strip();
  }

  static String plantilla(List<ServicioDto> servicios) {
    String lista =
        servicios.stream()
            .map(
                s ->
                    "• %s: %s (%s).%s"
                        .formatted(
                            s.nombre(),
                            FormatoAsistente.precio(s.precio()),
                            FormatoAsistente.duracion(s.duracionEstimadaMinutos()),
                            s.descripcion() == null || s.descripcion().isBlank()
                                ? ""
                                : " " + s.descripcion().strip()))
            .collect(Collectors.joining("\n"));
    return "Con gusto te cuento lo que tenemos:\n" + lista + "\n\n" + CIERRE;
  }

  private static String soloDigitos(String texto) {
    return texto.replaceAll("\\D", "");
  }
}
