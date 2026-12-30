package com.lavadero.bootstrap.web;

import com.lavadero.messaging.ActividadReciente;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Anota como actividad las peticiones a la API; los pings a /actuator no cuentan (spec 034). */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ActividadFilter extends OncePerRequestFilter {

  private final ActividadReciente actividad;

  public ActividadFilter(ActividadReciente actividad) {
    this.actividad = actividad;
  }

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !request.getRequestURI().startsWith("/api/");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    actividad.registrar();
    chain.doFilter(request, response);
  }
}
