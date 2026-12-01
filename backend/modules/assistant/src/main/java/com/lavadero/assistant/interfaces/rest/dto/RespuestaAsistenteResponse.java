package com.lavadero.assistant.interfaces.rest.dto;

import com.lavadero.assistant.application.dto.RespuestaAsistenteDto;

public record RespuestaAsistenteResponse(String texto, String motor) {

  public static RespuestaAsistenteResponse from(RespuestaAsistenteDto dto) {
    return new RespuestaAsistenteResponse(dto.texto(), dto.motor());
  }
}
