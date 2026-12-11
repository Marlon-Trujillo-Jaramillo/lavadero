package com.lavadero.assistant.interfaces.rest;

import com.lavadero.assistant.application.command.PreguntarNegocioCommand;
import com.lavadero.assistant.application.usecase.PreguntarNegocioUseCase;
import com.lavadero.assistant.interfaces.rest.dto.PreguntaNegocioRequest;
import com.lavadero.assistant.interfaces.rest.dto.RespuestaNegocioResponse;
import com.lavadero.shared.security.AlcanceSucursal;
import com.lavadero.shared.security.PrincipalAutenticado;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** El dueño (o el admin de una sucursal) le pregunta a su negocio (spec 031). */
@RestController
public class NegocioController {

  private final PreguntarNegocioUseCase preguntar;

  public NegocioController(PreguntarNegocioUseCase preguntar) {
    this.preguntar = preguntar;
  }

  @PostMapping("/api/v1/asistente/negocio")
  @PreAuthorize("hasAnyRole('ADMIN_SUCURSAL','ADMIN_TENANT')")
  public RespuestaNegocioResponse preguntar(
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @Valid @RequestBody PreguntaNegocioRequest request) {
    return RespuestaNegocioResponse.de(
        preguntar.execute(
            new PreguntarNegocioCommand(
                principal.usuarioId(),
                AlcanceSucursal.de(principal),
                request.pregunta().strip())));
  }
}
