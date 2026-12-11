package com.lavadero.assistant.interfaces.rest.dto;

import com.lavadero.assistant.application.dto.RespuestaNegocioDto;
import java.util.List;

/** Lo que ve el panel: sin el conteo de rechazos ni los tokens, que son para las evals. */
public record RespuestaNegocioResponse(
    String texto, List<String> areas, String motor, boolean fueraDeAlcance) {

  public static RespuestaNegocioResponse de(RespuestaNegocioDto dto) {
    return new RespuestaNegocioResponse(
        dto.texto(), dto.areas(), dto.motor(), dto.fueraDeAlcance());
  }
}
