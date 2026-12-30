package com.lavadero.assistant.application.usecase;

import com.lavadero.assistant.application.port.RedactorRespuestas;
import com.lavadero.assistant.application.port.RedactorRespuestas.RespuestaConCitas;
import com.lavadero.assistant.domain.model.FragmentoRecuperado;
import com.lavadero.assistant.domain.model.OrdenesAlAsistente;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Recupera, redacta y cita (spec 029). El modelo solo puede usar los fragmentos recuperados y debe
 * decir cuáles usó (ninguno = los fragmentos no responden y se abstiene); si cita uno que no
 * recibió o se pasa de largo, se le pide una vez más y si tampoco sirve se responde con el mejor
 * fragmento tal cual. Los títulos de la fuente salen de la base, nunca del modelo. Si nada sirve,
 * se abstiene: nunca inventa.
 */
@Component
public class RespondedorPreguntas implements ResponderPregunta {

  static final int RESPUESTA_MAX = 600;
  static final String SIN_INFORMACION =
      "Qué pena, no tengo esa información. Escríbele directamente al negocio y con gusto te responden.";

  private final BuscarConocimientoUseCase buscar;
  private final RedactorRespuestas redactor;

  public RespondedorPreguntas(BuscarConocimientoUseCase buscar, RedactorRespuestas redactor) {
    this.buscar = buscar;
    this.redactor = redactor;
  }

  @Override
  public String responder(String pregunta, boolean conIa) {
    List<FragmentoRecuperado> fragmentos = buscar.execute(pregunta);
    if (fragmentos.isEmpty()) {
      return SIN_INFORMACION;
    }
    // Una pregunta que le da órdenes a la IA no llega al modelo: se responde con el fragmento.
    if (conIa && !OrdenesAlAsistente.contiene(pregunta)) {
      Optional<String> redactada = redactada(pregunta, fragmentos);
      if (redactada.isPresent()) {
        return redactada.get();
      }
    }
    return extractiva(fragmentos.get(0));
  }

  private Optional<String> redactada(String pregunta, List<FragmentoRecuperado> fragmentos) {
    List<String> textos = fragmentos.stream().map(FragmentoRecuperado::texto).toList();
    List<String> errores = List.of();
    for (int intento = 0; intento < 2; intento++) {
      Optional<RespuestaConCitas> respuesta = redactor.redactar(pregunta, textos, errores);
      if (respuesta.isEmpty()) {
        return Optional.empty();
      }
      if (respuesta.get().fuentes() != null && respuesta.get().fuentes().isEmpty()) {
        // El modelo leyó los fragmentos y dice que no responden: segunda línea de abstención.
        return Optional.of(SIN_INFORMACION);
      }
      errores = errores(respuesta.get(), fragmentos.size());
      if (errores.isEmpty()) {
        return Optional.of(conFuentes(respuesta.get(), fragmentos));
      }
    }
    return Optional.empty();
  }

  /** Por qué la respuesta no sirve (vacía = sirve). */
  public static List<String> errores(RespuestaConCitas r, int recibidos) {
    List<String> errores = new ArrayList<>();
    if (r.respuesta() == null || r.respuesta().isBlank()) {
      errores.add("La respuesta está vacía.");
    } else if (r.respuesta().strip().length() > RESPUESTA_MAX) {
      errores.add("La respuesta pasa de " + RESPUESTA_MAX + " caracteres.");
    }
    if (r.fuentes() == null) {
      errores.add("Falta \"fuentes\".");
    } else if (r.fuentes().stream().anyMatch(n -> n == null || n < 1 || n > recibidos)) {
      errores.add("Las fuentes deben ser números entre 1 y " + recibidos + ".");
    }
    return errores;
  }

  private static String conFuentes(RespuestaConCitas r, List<FragmentoRecuperado> fragmentos) {
    Set<String> titulos = new LinkedHashSet<>();
    r.fuentes().forEach(n -> titulos.add(fragmentos.get(n - 1).titulo()));
    return r.respuesta().strip() + "\n\nFuente: " + String.join(", ", titulos);
  }

  static String extractiva(FragmentoRecuperado f) {
    return "Según «" + f.titulo() + "»: " + f.texto();
  }
}
