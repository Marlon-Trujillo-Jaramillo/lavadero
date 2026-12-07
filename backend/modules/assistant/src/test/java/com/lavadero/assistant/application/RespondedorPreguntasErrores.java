package com.lavadero.assistant.application;

import com.lavadero.assistant.application.port.RedactorRespuestas.RespuestaConCitas;
import com.lavadero.assistant.application.usecase.RespondedorPreguntas;
import java.util.List;

/** Acceso de prueba a la validación de citas. */
final class RespondedorPreguntasErrores {

  private RespondedorPreguntasErrores() {}

  static List<String> de(RespuestaConCitas r, int recibidos) {
    return RespondedorPreguntas.errores(r, recibidos);
  }
}
