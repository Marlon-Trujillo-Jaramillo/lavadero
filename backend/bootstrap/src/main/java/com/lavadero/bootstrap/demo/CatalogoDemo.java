package com.lavadero.bootstrap.demo;

import java.util.List;

/**
 * Catálogo de un vertical para el generador del demo: servicios con su receta, insumos, tareas del
 * checklist (vacías si el negocio no las usa), textos de incidencias y si los clientes tienen
 * vehículos. {@link #LAVADERO} reproduce exactamente los datos de siempre del demo del lavadero.
 */
public record CatalogoDemo(
    List<Plantilla> servicios,
    boolean ultimoDescontinuado,
    List<Insumo> insumos,
    int insumoConteo,
    List<String> tareas,
    boolean conVehiculos,
    Selector selector,
    Textos textos) {

  public record Insumo(
      String nombre, String unidad, String costo, int minimo, int inicial, int lote) {}

  public record Ingrediente(int insumo, int cantidad) {}

  public record Plantilla(
      String nombre, String descripcion, int minutos, int precio, List<Ingrediente> receta) {}

  /** Elige el servicio (índice) según el tipo de vehículo (null sin vehículos) y un sorteo 0-99. */
  @FunctionalInterface
  public interface Selector {
    int elegir(String tipoVehiculo, int sorteo);
  }

  /** Textos de negocio: incidencias y gastos de mantenimiento. */
  public record Textos(
      String categoriaCompletada1,
      String incidenciaCompletada1,
      String incidenciaCompletada2,
      String incidenciaCancelada,
      String categoriaLibre,
      String incidenciaLibre,
      String mantenimiento1,
      String mantenimiento2) {}

  private static final List<Insumo> INSUMOS_LAVADERO =
      List.of(
          new Insumo("Shampoo para autos", "ML", "12.0000", 3000, 15000, 20000),
          new Insumo("Cera líquida", "ML", "45.0000", 1500, 3000, 5000),
          new Insumo("Desengrasante", "ML", "9.0000", 3000, 6000, 10000),
          new Insumo("Silicona para llantas", "ML", "30.0000", 1500, 6000, 4000),
          new Insumo("Limpiador de tapicería", "ML", "26.0000", 2000, 4000, 5000),
          new Insumo("Paños desechables", "UNIDAD", "350.0000", 100, 600, 600),
          new Insumo("Aromatizante", "UNIDAD", "1800.0000", 30, 150, 100),
          new Insumo("Abrillantador de plásticos", "ML", "35.0000", 1000, 3000, 3000));

  private static final int SHAMPOO = 0;
  private static final int CERA = 1;
  private static final int DESENGRASANTE = 2;
  private static final int SILICONA = 3;
  private static final int TAPICERIA = 4;
  private static final int PANOS = 5;
  private static final int AROMA = 6;
  private static final int PLASTICOS = 7;

  private static final int BASICO = 0;
  private static final int COMPLETO = 1;
  private static final int PREMIUM = 2;
  private static final int MOTO = 3;
  private static final int CAMIONETA = 4;
  private static final int TAPICERIA_SERVICIO = 5;
  private static final int ENCERADO = 6;
  private static final int MOTOR = 7;

  private static final List<Plantilla> SERVICIOS_LAVADERO =
      List.of(
          new Plantilla(
              "Lavado básico",
              "Lavado exterior a mano, llantas y secado.",
              30,
              25000,
              List.of(
                  new Ingrediente(SHAMPOO, 50),
                  new Ingrediente(PANOS, 2),
                  new Ingrediente(SILICONA, 15))),
          new Plantilla(
              "Lavado completo",
              "Exterior e interior: aspirado, tablero y vidrios.",
              60,
              45000,
              List.of(
                  new Ingrediente(SHAMPOO, 60),
                  new Ingrediente(PANOS, 3),
                  new Ingrediente(SILICONA, 20),
                  new Ingrediente(AROMA, 1),
                  new Ingrediente(PLASTICOS, 20))),
          new Plantilla(
              "Lavado premium",
              "Lavado completo con cera protectora y brillo de plásticos.",
              90,
              80000,
              List.of(
                  new Ingrediente(SHAMPOO, 60),
                  new Ingrediente(CERA, 40),
                  new Ingrediente(PANOS, 4),
                  new Ingrediente(SILICONA, 20),
                  new Ingrediente(AROMA, 1),
                  new Ingrediente(PLASTICOS, 25))),
          new Plantilla(
              "Lavado de moto",
              "Lavado completo de moto con desengrase de cadena.",
              25,
              15000,
              List.of(
                  new Ingrediente(SHAMPOO, 30),
                  new Ingrediente(DESENGRASANTE, 40),
                  new Ingrediente(PANOS, 1),
                  new Ingrediente(SILICONA, 10))),
          new Plantilla(
              "Lavado de camioneta",
              "Lavado completo para camionetas y SUV.",
              60,
              55000,
              List.of(
                  new Ingrediente(SHAMPOO, 80),
                  new Ingrediente(PANOS, 3),
                  new Ingrediente(SILICONA, 25),
                  new Ingrediente(AROMA, 1))),
          new Plantilla(
              "Limpieza de tapicería",
              "Lavado profundo de sillas y alfombras.",
              90,
              70000,
              List.of(
                  new Ingrediente(TAPICERIA, 120),
                  new Ingrediente(PANOS, 4),
                  new Ingrediente(AROMA, 1))),
          new Plantilla(
              "Encerado",
              "Aplicación de cera líquida y brillado.",
              45,
              40000,
              List.of(new Ingrediente(CERA, 50), new Ingrediente(PANOS, 3))),
          new Plantilla(
              "Lavado de motor",
              "Desengrase y lavado del compartimiento del motor.",
              40,
              30000,
              List.of(new Ingrediente(DESENGRASANTE, 150), new Ingrediente(PANOS, 2))),
          new Plantilla(
              "Desinfección con ozono",
              "Servicio descontinuado.",
              30,
              35000,
              List.of(new Ingrediente(AROMA, 1))));

  private static final List<String> TAREAS_LAVADERO =
      List.of("EXTERIOR_LAVADO", "INTERIOR_ASPIRADO", "LLANTAS", "SECADO", "AROMATIZANTE");

  private static int seleccionLavadero(String tipo, int s) {
    if (tipo.equals("MOTO")) {
      return MOTO;
    }
    if (tipo.equals("CAMIONETA")) {
      return s < 50 ? CAMIONETA : s < 75 ? COMPLETO : s < 90 ? PREMIUM : TAPICERIA_SERVICIO;
    }
    if (s < 30) {
      return BASICO;
    }
    if (s < 65) {
      return COMPLETO;
    }
    if (s < 77) {
      return PREMIUM;
    }
    if (s < 85) {
      return ENCERADO;
    }
    return s < 90 ? MOTOR : TAPICERIA_SERVICIO;
  }

  public static final CatalogoDemo LAVADERO =
      new CatalogoDemo(
          SERVICIOS_LAVADERO,
          true,
          INSUMOS_LAVADERO,
          AROMA,
          TAREAS_LAVADERO,
          true,
          CatalogoDemo::seleccionLavadero,
          new Textos(
              "DANIO_VEHICULO",
              "Rayón previo en la puerta del conductor; se avisó al cliente antes de lavar.",
              "El cliente pidió repasar los vidrios y se hizo sin costo adicional.",
              "El cliente no llegó a la cita y no respondió la llamada.",
              "FALTANTE_INSUMO",
              "Se acabó el limpiador de tapicería a media jornada; se compró en la ferretería del barrio.",
              "Mantenimiento de la hidrolavadora",
              "Cambio de manguera y pistola de presión"));

  // ---------- barbería ----------

  private static final List<Insumo> INSUMOS_BARBERIA =
      List.of(
          new Insumo("Cuchillas desechables", "UNIDAD", "900.0000", 60, 300, 300),
          new Insumo("Cera / pomada", "G", "70.0000", 500, 2000, 3000),
          new Insumo("Aceite de barba", "ML", "120.0000", 200, 800, 1000),
          new Insumo("Toallas desechables", "UNIDAD", "400.0000", 100, 500, 500),
          new Insumo("Talco", "G", "15.0000", 300, 1000, 1500),
          new Insumo("Espuma de afeitar", "ML", "25.0000", 600, 2500, 3000),
          new Insumo("Desinfectante", "ML", "10.0000", 1000, 4000, 5000));

  private static final int CUCHILLAS = 0;
  private static final int POMADA = 1;
  private static final int ACEITE = 2;
  private static final int TOALLAS = 3;
  private static final int TALCO = 4;
  private static final int ESPUMA = 5;
  private static final int DESINFECTANTE = 6;

  private static final List<Plantilla> SERVICIOS_BARBERIA =
      List.of(
          new Plantilla(
              "Corte clásico",
              "Corte a tijera y máquina con acabado a navaja.",
              30,
              25000,
              List.of(
                  new Ingrediente(TOALLAS, 1),
                  new Ingrediente(TALCO, 5),
                  new Ingrediente(POMADA, 8),
                  new Ingrediente(DESINFECTANTE, 15))),
          new Plantilla(
              "Fade",
              "Degradado a máquina y navaja, a la medida.",
              40,
              30000,
              List.of(
                  new Ingrediente(CUCHILLAS, 1),
                  new Ingrediente(TOALLAS, 1),
                  new Ingrediente(TALCO, 5),
                  new Ingrediente(POMADA, 10),
                  new Ingrediente(DESINFECTANTE, 20))),
          new Plantilla(
              "Corte + barba",
              "Corte completo con perfilado y arreglo de barba.",
              50,
              40000,
              List.of(
                  new Ingrediente(CUCHILLAS, 1),
                  new Ingrediente(TOALLAS, 2),
                  new Ingrediente(ACEITE, 5),
                  new Ingrediente(POMADA, 8),
                  new Ingrediente(DESINFECTANTE, 25))),
          new Plantilla(
              "Perfilado de barba",
              "Perfilado de contorno y mejillas.",
              20,
              18000,
              List.of(
                  new Ingrediente(CUCHILLAS, 1),
                  new Ingrediente(ACEITE, 4),
                  new Ingrediente(TOALLAS, 1))),
          new Plantilla(
              "Diseño / líneas",
              "Líneas y diseños a navaja.",
              20,
              15000,
              List.of(
                  new Ingrediente(CUCHILLAS, 1),
                  new Ingrediente(TALCO, 3),
                  new Ingrediente(DESINFECTANTE, 10))),
          new Plantilla(
              "Afeitado con toalla caliente",
              "Afeitado clásico con espuma y toalla caliente.",
              35,
              28000,
              List.of(
                  new Ingrediente(CUCHILLAS, 1),
                  new Ingrediente(ESPUMA, 20),
                  new Ingrediente(TOALLAS, 2),
                  new Ingrediente(ACEITE, 3))),
          new Plantilla(
              "Corte niño",
              "Corte para los más pequeños, hasta 12 años.",
              25,
              20000,
              List.of(
                  new Ingrediente(TOALLAS, 1),
                  new Ingrediente(TALCO, 4),
                  new Ingrediente(DESINFECTANTE, 10))),
          new Plantilla(
              "Cejas",
              "Perfilado de cejas a navaja.",
              10,
              8000,
              List.of(new Ingrediente(CUCHILLAS, 1), new Ingrediente(DESINFECTANTE, 5))));

  private static int seleccionBarberia(String tipo, int s) {
    if (s < 28) {
      return 0;
    }
    if (s < 50) {
      return 1;
    }
    if (s < 70) {
      return 2;
    }
    if (s < 78) {
      return 3;
    }
    if (s < 84) {
      return 5;
    }
    if (s < 90) {
      return 6;
    }
    return s < 95 ? 4 : 7;
  }

  public static final CatalogoDemo BARBERIA =
      new CatalogoDemo(
          SERVICIOS_BARBERIA,
          false,
          INSUMOS_BARBERIA,
          TALCO,
          List.of(),
          false,
          CatalogoDemo::seleccionBarberia,
          new Textos(
              "OTRO",
              "El cliente pidió ajustar el degradado y se repasó sin costo adicional.",
              "Se repasó el perfilado de la barba a pedido del cliente, sin costo.",
              "El cliente no llegó a la cita y no respondió la llamada.",
              "FALTANTE_INSUMO",
              "Se acabaron las cuchillas a media jornada; se compraron en el almacén del barrio.",
              "Afilado y mantenimiento de las máquinas",
              "Reposición de tijeras y peinillas"));
}
