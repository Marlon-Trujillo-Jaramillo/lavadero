package com.lavadero.identity.interfaces.rest;

import com.lavadero.identity.application.command.ActualizarContactoClienteCommand;
import com.lavadero.identity.application.usecase.ActualizarContactoClienteUseCase;
import com.lavadero.identity.application.usecase.ObtenerContactoClienteUseCase;
import com.lavadero.identity.interfaces.rest.dto.ActualizarContactoRequest;
import com.lavadero.identity.interfaces.rest.dto.ContactoClienteResponse;
import com.lavadero.shared.security.PrincipalAutenticado;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Celular y consentimiento de WhatsApp del propio cliente (spec 015, fase 2). Siempre opera sobre
 * el usuario del JWT: no hay id en la ruta, así que un cliente no puede tocar a otro.
 */
@RestController
public class ContactoClienteController {

  private final ObtenerContactoClienteUseCase obtenerContactoClienteUseCase;
  private final ActualizarContactoClienteUseCase actualizarContactoClienteUseCase;

  public ContactoClienteController(
      ObtenerContactoClienteUseCase obtenerContactoClienteUseCase,
      ActualizarContactoClienteUseCase actualizarContactoClienteUseCase) {
    this.obtenerContactoClienteUseCase = obtenerContactoClienteUseCase;
    this.actualizarContactoClienteUseCase = actualizarContactoClienteUseCase;
  }

  @GetMapping("/api/v1/clientes/me/contacto")
  @PreAuthorize("hasRole('CLIENTE')")
  public ContactoClienteResponse obtener(@AuthenticationPrincipal PrincipalAutenticado principal) {
    return ContactoClienteResponse.from(
        obtenerContactoClienteUseCase.execute(principal.usuarioId()));
  }

  @PutMapping("/api/v1/clientes/me/contacto")
  @PreAuthorize("hasRole('CLIENTE')")
  public ContactoClienteResponse actualizar(
      @AuthenticationPrincipal PrincipalAutenticado principal,
      @Valid @RequestBody ActualizarContactoRequest request) {
    return ContactoClienteResponse.from(
        actualizarContactoClienteUseCase.execute(
            new ActualizarContactoClienteCommand(
                principal.usuarioId(), request.telefono(), request.aceptaWhatsapp())));
  }
}
