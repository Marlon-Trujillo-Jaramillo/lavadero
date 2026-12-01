package com.lavadero.assistant.interfaces.rest;

import com.lavadero.assistant.application.command.ResponderMensajeCommand;
import com.lavadero.assistant.application.usecase.ResponderMensajeUseCase;
import com.lavadero.assistant.domain.model.MensajeChat;
import com.lavadero.assistant.interfaces.rest.dto.MensajeAsistenteRequest;
import com.lavadero.assistant.interfaces.rest.dto.MensajeChatRequest;
import com.lavadero.assistant.interfaces.rest.dto.RespuestaAsistenteResponse;
import com.lavadero.assistant.interfaces.rest.dto.SimuladorAsistenteRequest;
import com.lavadero.shared.security.PrincipalAutenticado;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AsistenteController {

  private final ResponderMensajeUseCase responderMensajeUseCase;

  public AsistenteController(ResponderMensajeUseCase responderMensajeUseCase) {
    this.responderMensajeUseCase = responderMensajeUseCase;
  }

  /** El cliente le escribe al asistente; actúa a su nombre (id del JWT, nunca del cuerpo). */
  @PostMapping("/api/v1/asistente/mensajes")
  @PreAuthorize("hasRole('CLIENTE')")
  public RespuestaAsistenteResponse mensaje(
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @Valid @RequestBody MensajeAsistenteRequest request) {
    return RespuestaAsistenteResponse.from(
        responderMensajeUseCase.execute(
            new ResponderMensajeCommand(
                principal.usuarioId(), historial(request.historial()), request.mensaje(), false)));
  }

  /**
   * Simulador del panel: el dueño prueba el asistente como si fuera uno de sus clientes (el caso de
   * uso verifica que lo sea). Solo ADMIN_TENANT: el asistente reserva en la sucursal principal, y
   * un ADMIN_SUCURSAL solo opera la suya.
   */
  @PostMapping("/api/v1/asistente/simulador")
  @PreAuthorize("hasRole('ADMIN_TENANT')")
  public RespuestaAsistenteResponse simulador(
      @Valid @RequestBody SimuladorAsistenteRequest request) {
    return RespuestaAsistenteResponse.from(
        responderMensajeUseCase.execute(
            new ResponderMensajeCommand(
                request.clienteId(), historial(request.historial()), request.mensaje(), true)));
  }

  private static List<MensajeChat> historial(List<MensajeChatRequest> historial) {
    return historial == null
        ? List.of()
        : historial.stream().map(MensajeChatRequest::toDomain).toList();
  }
}
