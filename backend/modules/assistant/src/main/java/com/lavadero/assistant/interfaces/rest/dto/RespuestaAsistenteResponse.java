package com.lavadero.assistant.interfaces.rest.dto;

import com.lavadero.assistant.application.dto.RespuestaAsistenteDto;

/** {@code firma}: el cliente la devuelve con este turno en el historial del siguiente mensaje. */
public record RespuestaAsistenteResponse(String texto, String motor, String firma) {

  public static RespuestaAsistenteResponse from(RespuestaAsistenteDto dto) {
    return new RespuestaAsistenteResponse(dto.texto(), dto.motor(), dto.firma());
  }
}
