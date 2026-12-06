package com.lavadero.scheduling.interfaces.rest.dto;

import com.lavadero.scheduling.application.dto.ProfesionalDto;
import java.util.UUID;

public record ProfesionalResponse(UUID id, String nombre) {

  public static ProfesionalResponse from(ProfesionalDto dto) {
    return new ProfesionalResponse(dto.id(), dto.nombre());
  }
}
