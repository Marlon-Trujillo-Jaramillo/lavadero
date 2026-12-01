package com.lavadero.invoicing.infrastructure.emisor;

import com.lavadero.invoicing.application.port.EmisorFacturas;
import com.lavadero.invoicing.application.port.ResultadoEmision;
import com.lavadero.invoicing.application.port.SolicitudEmision;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Emisor de la demo y del desarrollo sin credenciales: acepta toda factura y le da un "CUFE" con la
 * misma forma que el real (SHA-384 en hexadecimal) calculado con sus datos. No envía nada a la
 * DIAN: el panel lo dice ("simulado") para que nadie lo confunda con una factura real.
 */
@Component
@ConditionalOnProperty(
    prefix = "lavadero.facturacion",
    name = "proveedor",
    havingValue = "simulado",
    matchIfMissing = true)
public class EmisorSimulado implements EmisorFacturas {

  @Override
  public ResultadoEmision emitir(SolicitudEmision s) {
    String semilla =
        String.join(
            "|",
            s.prefijo() + s.numero(),
            s.fecha().toString(),
            s.totales().total().monto().toPlainString(),
            s.nitEmisor());
    return ResultadoEmision.aceptada(sha384(semilla), null);
  }

  @Override
  public String nombre() {
    return "simulado";
  }

  private static String sha384(String texto) {
    try {
      byte[] hash =
          MessageDigest.getInstance("SHA-384").digest(texto.getBytes(StandardCharsets.UTF_8));
      return HexFormat.of().formatHex(hash);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-384 no disponible", e);
    }
  }
}
