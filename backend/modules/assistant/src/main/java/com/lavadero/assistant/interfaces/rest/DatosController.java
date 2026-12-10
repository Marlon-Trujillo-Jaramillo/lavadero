package com.lavadero.assistant.interfaces.rest;

import com.lavadero.assistant.application.command.PreguntarDatosCommand;
import com.lavadero.assistant.application.dto.RespuestaDatosDto;
import com.lavadero.assistant.application.usecase.PreguntarDatosUseCase;
import com.lavadero.assistant.interfaces.rest.dto.PreguntaDatosRequest;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.PrincipalAutenticado;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** El dueño (o el admin de una sucursal) le pregunta a sus números (spec 030). */
@RestController
public class DatosController {

  private final PreguntarDatosUseCase preguntar;

  public DatosController(PreguntarDatosUseCase preguntar) {
    this.preguntar = preguntar;
  }

  @PostMapping("/api/v1/asistente/datos/preguntas")
  @PreAuthorize("hasAnyRole('ADMIN_SUCURSAL','ADMIN_TENANT')")
  public RespuestaDatosDto preguntar(
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @Valid @RequestBody PreguntaDatosRequest request) {
    return preguntar.execute(
        new PreguntarDatosCommand(
            principal.usuarioId(), AlcanceSucursal.de(principal), request.pregunta().strip()));
  }
}
