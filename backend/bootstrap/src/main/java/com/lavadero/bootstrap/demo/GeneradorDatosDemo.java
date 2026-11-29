package com.lavadero.bootstrap.demo;

import com.lavadero.bootstrap.demo.DatosDemo.ChecklistDemo;
import com.lavadero.bootstrap.demo.DatosDemo.ClienteDemo;
import com.lavadero.bootstrap.demo.DatosDemo.ContextoDemo;
import com.lavadero.bootstrap.demo.DatosDemo.GastoDemo;
import com.lavadero.bootstrap.demo.DatosDemo.IncidenciaDemo;
import com.lavadero.bootstrap.demo.DatosDemo.InsumoDemo;
import com.lavadero.bootstrap.demo.DatosDemo.MovimientoDemo;
import com.lavadero.bootstrap.demo.DatosDemo.PerfilCliente;
import com.lavadero.bootstrap.demo.DatosDemo.PromocionDemo;
import com.lavadero.bootstrap.demo.DatosDemo.RecetaDemo;
import com.lavadero.bootstrap.demo.DatosDemo.ReservaDemo;
import com.lavadero.bootstrap.demo.DatosDemo.ServicioDemo;
import com.lavadero.bootstrap.demo.DatosDemo.VehiculoDemo;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

// Genera, sin tocar la base de datos, los datos del demo RELATIVOS a la fecha actual en
// America/Bogota: historial de ocho semanas solo en el pasado, agenda de hoy anclada a la hora
// actual (completadas antes de ahora, en proceso cubriendo ahora, pendientes despues) y
// pendientes en los proximos dias. La semilla depende solo del dia, asi que regenerar el mismo
// dia conserva el historial y solo mueve la agenda de hoy. Nombres, placas y correos son
// inventados (correos @example.com, sin telefonos para que nadie reciba un aviso real).
@Component
@Profile("demo")
public class GeneradorDatosDemo {

  public static final ZoneId ZONA = ZoneId.of("America/Bogota");
  public static final int DIAS_HISTORIAL = 58;
  public static final int DIAS_FUTURO = 5;
  public static final String CODIGO_CUPON = "BIENVENIDO10";

  private static final String COP = "COP";

  private final Clock clock;

  public GeneradorDatosDemo(Clock clock) {
    this.clock = clock;
  }

  public DatosDemo generar(ContextoDemo ctx) {
    Instant ahora = clock.instant().truncatedTo(ChronoUnit.MINUTES);
    LocalDate hoy = ahora.atZone(ZONA).toLocalDate();
    return new Corrida(ctx, ahora, hoy).ejecutar();
  }

  private record Insumo(
      String nombre, String unidad, String costo, int minimo, int inicial, int lote) {}

  private record Ingrediente(int insumo, int cantidad) {}

  private record Plantilla(
      String nombre, String descripcion, int minutos, int precio, List<Ingrediente> receta) {}

  private static final List<Insumo> INSUMOS =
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

  // Indices en SERVICIOS; el ultimo esta descontinuado y no se usa en reservas.
  private static final int BASICO = 0;
  private static final int COMPLETO = 1;
  private static final int PREMIUM = 2;
  private static final int MOTO = 3;
  private static final int CAMIONETA = 4;
  private static final int TAPICERIA_SERVICIO = 5;
  private static final int ENCERADO = 6;
  private static final int MOTOR = 7;

  private static final List<Plantilla> SERVICIOS =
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

  private static final List<String> NOMBRES =
      List.of(
          "Juan",
          "Camila",
          "Andrés",
          "Valentina",
          "Santiago",
          "Laura",
          "Sebastián",
          "Daniela",
          "Carlos",
          "Natalia",
          "Felipe",
          "Paola",
          "Diego",
          "Mariana",
          "Jorge",
          "Carolina",
          "Alejandro",
          "Luisa",
          "David",
          "Juliana",
          "Mateo",
          "Sofía",
          "Nicolás",
          "Andrea",
          "Esteban",
          "Isabella",
          "Camilo",
          "Manuela",
          "Julián",
          "Tatiana");

  private static final List<String> APELLIDOS =
      List.of(
          "Gómez",
          "Rodríguez",
          "Martínez",
          "López",
          "García",
          "Hernández",
          "Ramírez",
          "Torres",
          "Díaz",
          "Vargas",
          "Castro",
          "Moreno",
          "Ortiz",
          "Rojas",
          "Suárez",
          "Muñoz",
          "Cárdenas",
          "Pardo",
          "Mejía",
          "Restrepo",
          "Zapata",
          "Osorio",
          "Giraldo",
          "Ospina",
          "Quintero",
          "Salazar",
          "Bermúdez",
          "Cifuentes",
          "Acosta",
          "Parra",
          "Pineda",
          "Beltrán",
          "Cortés",
          "Mora",
          "Guerrero",
          "Montoya",
          "Arango",
          "Valencia",
          "Londoño",
          "Peña");

  private static final List<String> MARCAS_AUTO =
      List.of(
          "Chevrolet Spark",
          "Renault Sandero",
          "Kia Picanto",
          "Mazda 2",
          "Nissan Versa",
          "Toyota Corolla",
          "Hyundai Accent",
          "Renault Logan");

  private static final List<String> MARCAS_CAMIONETA =
      List.of("Toyota Hilux", "Chevrolet Captiva", "Ford Escape", "Renault Duster", "Kia Sportage");

  private static final List<String> MARCAS_MOTO =
      List.of("AKT NKD 125", "Honda CB 190", "Bajaj Pulsar NS 160", "Suzuki Gixxer 150");

  private static final List<String> COLORES =
      List.of("Blanco", "Negro", "Gris", "Rojo", "Azul", "Plata");

  private static final String LETRAS = "ABCDEFGHJKLMNPRSTUVWXYZ";

  private static final List<String> MESES =
      List.of(
          "enero",
          "febrero",
          "marzo",
          "abril",
          "mayo",
          "junio",
          "julio",
          "agosto",
          "septiembre",
          "octubre",
          "noviembre",
          "diciembre");

  private static final List<String> TAREAS =
      List.of("EXTERIOR_LAVADO", "INTERIOR_ASPIRADO", "LLANTAS", "SECADO", "AROMATIZANTE");

  private static final class Corrida {

    private final ContextoDemo ctx;
    private final Instant ahora;
    private final LocalDate hoy;
    private final Random rnd;

    private final List<ServicioDemo> servicios = new ArrayList<>();
    private final List<ClienteDemo> clientes = new ArrayList<>();
    private final List<VehiculoDemo> vehiculos = new ArrayList<>();
    private final List<ReservaDemo> reservas = new ArrayList<>();
    private final Map<UUID, VehiculoDemo> vehiculoDe = new HashMap<>();
    private final Map<LocalDate, List<Instant[]>> ocupacion = new HashMap<>();
    private final Set<String> clienteDia = new HashSet<>();
    private final Set<String> placas = new HashSet<>();
    private final Set<String> correos = new HashSet<>();
    private final Set<String> nombres = new HashSet<>();
    private int secuencia;
    private PromocionDemo promocion;
    private int usosPromocion;

    Corrida(ContextoDemo ctx, Instant ahora, LocalDate hoy) {
      this.ctx = ctx;
      this.ahora = ahora;
      this.hoy = hoy;
      this.rnd = new Random(hoy.toEpochDay() * 31 + 7);
    }

    DatosDemo ejecutar() {
      crearServicios();
      crearPromocion();
      crearClientes();
      historial();
      reservasCanceladas();
      agendaDeHoy();
      proximosDias();
      List<ChecklistDemo> checklist = checklistDeHoy();
      List<IncidenciaDemo> incidencias = incidencias();
      List<RecetaDemo> recetas = recetas();
      Inventario inventario = new Inventario(recetas);
      List<GastoDemo> gastos = gastos(inventario);
      PromocionDemo promo =
          new PromocionDemo(
              promocion.id(),
              promocion.nombre(),
              promocion.codigo(),
              promocion.porcentaje(),
              promocion.vigenteDesde(),
              promocion.vigenteHasta(),
              promocion.usosMaximos(),
              usosPromocion,
              promocion.creadaEn());
      return new DatosDemo(
          hoy,
          ahora,
          servicios,
          clientes,
          vehiculos,
          List.of(promo),
          reservas,
          checklist,
          incidencias,
          inventario.insumos,
          recetas,
          inventario.movimientos,
          gastos);
    }

    // ---------- utilidades ----------

    private UUID id(String clave) {
      String semilla = "demo:" + ctx.tenantId() + ":" + clave;
      return UUID.nameUUIDFromBytes(semilla.getBytes(StandardCharsets.UTF_8));
    }

    private Instant en(LocalDate dia, int minutoDelDia) {
      return dia.atStartOfDay(ZONA).plusMinutes(minutoDelDia).toInstant();
    }

    private int minutoDeAhora() {
      return (int) ChronoUnit.MINUTES.between(hoy.atStartOfDay(ZONA).toInstant(), ahora);
    }

    private static int[] horario(LocalDate dia) {
      return switch (dia.getDayOfWeek()) {
        case SATURDAY -> new int[] {480, 1020};
        case SUNDAY -> new int[] {540, 840};
        default -> new int[] {480, 1080};
      };
    }

    private int entre(int minimo, int maximo) {
      return minimo + rnd.nextInt(maximo - minimo + 1);
    }

    private <T> T uno(List<T> lista) {
      return lista.get(rnd.nextInt(lista.size()));
    }

    private static BigDecimal pesos(int valor) {
      return BigDecimal.valueOf(valor).setScale(2, RoundingMode.UNNECESSARY);
    }

    // ---------- catalogo ----------

    private void crearServicios() {
      for (int i = 0; i < SERVICIOS.size(); i++) {
        Plantilla p = SERVICIOS.get(i);
        boolean activo = i != SERVICIOS.size() - 1;
        servicios.add(
            new ServicioDemo(
                id("servicio:" + i),
                p.nombre(),
                p.descripcion(),
                p.minutos(),
                pesos(p.precio()),
                activo));
      }
    }

    private List<RecetaDemo> recetas() {
      List<RecetaDemo> recetas = new ArrayList<>();
      for (int i = 0; i < SERVICIOS.size(); i++) {
        for (Ingrediente ing : SERVICIOS.get(i).receta()) {
          recetas.add(
              new RecetaDemo(
                  servicios.get(i).id(), id("insumo:" + ing.insumo()), cantidad(ing.cantidad())));
        }
      }
      return recetas;
    }

    private static BigDecimal cantidad(long valor) {
      return BigDecimal.valueOf(valor).setScale(3, RoundingMode.UNNECESSARY);
    }

    private void crearPromocion() {
      promocion =
          new PromocionDemo(
              id("promocion:bienvenida"),
              "Bienvenida 10%",
              CODIGO_CUPON,
              10,
              hoy.minusDays(DIAS_HISTORIAL + 2),
              hoy.plusDays(90),
              200,
              0,
              en(hoy.minusDays(DIAS_HISTORIAL + 2), 600));
    }

    // ---------- clientes y vehiculos ----------

    private void crearClientes() {
      crearPerfil(PerfilCliente.FRECUENTE, 30);
      crearPerfil(PerfilCliente.OCASIONAL, 45);
      crearPerfil(PerfilCliente.NUEVO, 18);
      crearPerfil(PerfilCliente.EN_RIESGO, 9);
      crearPerfil(PerfilCliente.SIN_VISITAS, 5);
    }

    private void crearPerfil(PerfilCliente perfil, int cantidad) {
      for (int i = 0; i < cantidad; i++) {
        String nombre = uno(NOMBRES);
        String apellido = uno(APELLIDOS);
        String completo = nombre + " " + apellido + " " + uno(APELLIDOS);
        while (!nombres.add(completo)) {
          completo = nombre + " " + apellido + " " + uno(APELLIDOS);
        }
        String correo = correoDe(nombre, apellido);
        ClienteDemo cliente =
            new ClienteDemo(id("cliente:" + clientes.size()), completo, correo, perfil);
        clientes.add(cliente);
        int carros = rnd.nextInt(10) == 0 ? 2 : 1;
        for (int v = 0; v < carros; v++) {
          crearVehiculo(cliente);
        }
      }
    }

    private String correoDe(String nombre, String apellido) {
      String base = sinTildes(nombre) + "." + sinTildes(apellido);
      String correo = base + "@example.com";
      int n = 2;
      while (!correos.add(correo)) {
        correo = base + n++ + "@example.com";
      }
      return correo;
    }

    private static String sinTildes(String texto) {
      String normal = Normalizer.normalize(texto, Normalizer.Form.NFD);
      return normal.replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private void crearVehiculo(ClienteDemo cliente) {
      int sorteo = rnd.nextInt(100);
      String tipo = sorteo < 60 ? "AUTOMOVIL" : sorteo < 77 ? "CAMIONETA" : "MOTO";
      List<String> marcas =
          tipo.equals("AUTOMOVIL")
              ? MARCAS_AUTO
              : tipo.equals("CAMIONETA") ? MARCAS_CAMIONETA : MARCAS_MOTO;
      String placa = placaNueva(tipo.equals("MOTO"));
      VehiculoDemo vehiculo =
          new VehiculoDemo(
              id("vehiculo:" + vehiculos.size()),
              cliente.id(),
              placa,
              tipo,
              uno(marcas),
              uno(COLORES),
              en(hoy.minusDays(DIAS_HISTORIAL + 1), 600));
      vehiculos.add(vehiculo);
      vehiculoDe.putIfAbsent(cliente.id(), vehiculo);
    }

    private String placaNueva(boolean moto) {
      while (true) {
        StringBuilder placa = new StringBuilder();
        for (int i = 0; i < 3; i++) {
          placa.append(LETRAS.charAt(rnd.nextInt(LETRAS.length())));
        }
        placa.append(rnd.nextInt(10)).append(rnd.nextInt(10));
        placa.append(
            moto ? String.valueOf(LETRAS.charAt(rnd.nextInt(LETRAS.length()))) : rnd.nextInt(10));
        if (placas.add(placa.toString())) {
          return placa.toString();
        }
      }
    }

    // ---------- agenda ----------

    private boolean hayCupo(LocalDate dia, Instant inicio, Instant fin) {
      long solapadas =
          ocupacion.getOrDefault(dia, List.of()).stream()
              .filter(r -> r[0].isBefore(fin) && inicio.isBefore(r[1]))
              .count();
      return solapadas < ctx.capacidad();
    }

    // Busca el hueco mas cercano al minuto deseado (rejilla de 30 min) dentro del horario del dia
    // y entre los limites dados. Devuelve null si no hay.
    private Instant colocar(
        LocalDate dia, int deseado, int duracion, Instant desde, Instant hasta) {
      int[] h = horario(dia);
      for (int delta = 0; delta <= 600; delta += 30) {
        for (int signo : new int[] {1, -1}) {
          int minuto = (deseado + signo * delta) / 30 * 30;
          Instant inicio = en(dia, minuto);
          Instant fin = inicio.plus(Duration.ofMinutes(duracion));
          boolean dentro = minuto >= h[0] && minuto + duracion <= h[1];
          if (dentro
              && !inicio.isBefore(desde)
              && !fin.isAfter(hasta)
              && hayCupo(dia, inicio, fin)) {
            ocupacion.computeIfAbsent(dia, k -> new ArrayList<>()).add(new Instant[] {inicio, fin});
            return inicio;
          }
        }
      }
      return null;
    }

    private int servicioPara(ClienteDemo cliente) {
      String tipo = vehiculoDe.get(cliente.id()).tipo();
      int s = rnd.nextInt(100);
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

    private boolean libre(ClienteDemo cliente, LocalDate dia) {
      return !clienteDia.contains(cliente.id() + "@" + dia);
    }

    private ReservaDemo agregar(
        ClienteDemo cliente, int servicio, Instant inicio, String estado, boolean conCupon) {
      ServicioDemo s = servicios.get(servicio);
      VehiculoDemo v = vehiculoDe.get(cliente.id());
      BigDecimal precio = s.precio();
      BigDecimal lista = null;
      UUID promo = null;
      if (conCupon && !estado.equals("CANCELADA")) {
        lista = s.precio();
        precio = lista.multiply(new BigDecimal("0.90")).setScale(2, RoundingMode.HALF_UP);
        promo = promocion.id();
        usosPromocion++;
      }
      ReservaDemo reserva =
          new ReservaDemo(
              id("reserva:" + secuencia++),
              s.id(),
              cliente.id(),
              v.id(),
              v.placa(),
              inicio,
              inicio.plus(Duration.ofMinutes(s.minutos())),
              s.minutos(),
              precio,
              lista,
              promo,
              estado);
      reservas.add(reserva);
      clienteDia.add(cliente.id() + "@" + inicio.atZone(ZONA).toLocalDate());
      return reserva;
    }

    // ---------- historial ----------

    private List<Integer> diasDeVisita(PerfilCliente perfil) {
      List<Integer> dias = new ArrayList<>();
      switch (perfil) {
        case FRECUENTE -> {
          int d = entre(50, 57);
          int paso = entre(5, 9);
          while (d >= 1) {
            dias.add(Math.max(1, d + entre(-1, 1)));
            d -= paso;
          }
        }
        case OCASIONAL -> {
          int primera = entre(36, 55);
          int ultima = entre(4, 24);
          dias.add(primera);
          if (rnd.nextBoolean()) {
            dias.add(entre(ultima + 3, primera - 3));
          }
          dias.add(ultima);
        }
        case NUEVO -> {
          int primera = entre(1, 25);
          dias.add(primera);
          if (primera >= 4 && rnd.nextInt(10) < 3) {
            dias.add(entre(1, primera - 2));
          }
        }
        case EN_RIESGO -> {
          int d = entre(52, 58);
          int paso = entre(5, 9);
          int visitas = entre(2, 3);
          for (int i = 0; i < visitas; i++) {
            dias.add(d - i * paso);
          }
        }
        default -> {}
      }
      return dias;
    }

    private void historial() {
      // De la mas antigua a la mas reciente, para que el cupo se asigne en orden cronologico.
      List<Object[]> visitas = new ArrayList<>();
      for (ClienteDemo cliente : clientes) {
        List<Integer> dias = diasDeVisita(cliente.perfil());
        for (int i = 0; i < dias.size(); i++) {
          visitas.add(new Object[] {cliente, dias.get(i), i == 0});
        }
      }
      visitas.sort((a, b) -> Integer.compare((int) b[1], (int) a[1]));
      for (Object[] visita : visitas) {
        ClienteDemo cliente = (ClienteDemo) visita[0];
        LocalDate dia = hoy.minusDays((int) visita[1]);
        if (!libre(cliente, dia)) {
          continue;
        }
        int[] h = horario(dia);
        int servicio = servicioPara(cliente);
        int duracion = servicios.get(servicio).minutos();
        int deseado = entre(h[0], Math.max(h[0], h[1] - duracion - 30));
        Instant inicio = colocar(dia, deseado, duracion, Instant.MIN, Instant.MAX);
        if (inicio == null) {
          continue;
        }
        // Solo la primera visita de un cliente nuevo puede llevar el cupon de bienvenida.
        boolean cupon =
            cliente.perfil() == PerfilCliente.NUEVO && (boolean) visita[2] && rnd.nextInt(10) < 6;
        agregar(cliente, servicio, inicio, "COMPLETADA", cupon);
      }
    }

    private void reservasCanceladas() {
      // Cancelaciones pasadas: no ocupan cupo. Los SIN_VISITAS solo tienen canceladas o futuras.
      for (int i = 0; i < 25; i++) {
        ClienteDemo cliente = uno(clientes);
        if (cliente.perfil() == PerfilCliente.EN_RIESGO) {
          continue;
        }
        LocalDate dia = hoy.minusDays(entre(2, 40));
        if (!libre(cliente, dia) || dia.getDayOfWeek() == DayOfWeek.SUNDAY) {
          continue;
        }
        int servicio = servicioPara(cliente);
        agregar(cliente, servicio, en(dia, entre(9, 16) * 60), "CANCELADA", false);
      }
    }

    // ---------- hoy ----------

    private List<ClienteDemo> candidatosDeHoy() {
      List<ClienteDemo> candidatos = new ArrayList<>();
      for (ClienteDemo c : clientes) {
        if (c.perfil() != PerfilCliente.EN_RIESGO && c.perfil() != PerfilCliente.SIN_VISITAS) {
          candidatos.add(c);
        }
      }
      Collections.shuffle(candidatos, rnd);
      return candidatos;
    }

    private void agendaDeHoy() {
      int[] h = horario(hoy);
      Instant apertura = en(hoy, h[0]);
      Instant cierre = en(hoy, h[1]);
      List<ClienteDemo> candidatos = candidatosDeHoy();
      int siguiente = 0;
      int minutoAhora = minutoDeAhora();

      // En proceso: arrancaron hace pocos minutos y siguen sobre la hora actual.
      if (!ahora.isBefore(apertura.plus(Duration.ofMinutes(10))) && ahora.isBefore(cierre)) {
        int enProceso = ctx.capacidad() > 1 ? entre(1, 2) : 1;
        for (int i = 0; i < enProceso; i++) {
          ClienteDemo cliente = candidatos.get(siguiente++);
          int servicio = servicioPara(cliente);
          int duracion = servicios.get(servicio).minutos();
          int transcurrido = Math.min(entre(8, Math.max(8, duracion - 10)), minutoAhora - h[0]);
          Instant inicio = ahora.minus(Duration.ofMinutes(transcurrido));
          Instant fin = inicio.plus(Duration.ofMinutes(duracion));
          if (fin.isAfter(cierre) || fin.isBefore(ahora.plus(Duration.ofMinutes(5)))) {
            continue;
          }
          if (hayCupo(hoy, inicio, fin)) {
            ocupacion.computeIfAbsent(hoy, k -> new ArrayList<>()).add(new Instant[] {inicio, fin});
            agregar(cliente, servicio, inicio, "EN_PROGRESO", false);
          }
        }
      }

      // Completadas: terminaron antes de la hora actual.
      int transcurridos = (int) Math.max(0, ChronoUnit.MINUTES.between(apertura, ahora));
      int completadas = Math.min(transcurridos / 55, 6);
      completadas = completadas == 0 && transcurridos > 60 ? 1 : completadas;
      for (int i = 0; i < completadas; i++) {
        ClienteDemo cliente = candidatos.get(siguiente++);
        int servicio = servicioPara(cliente);
        int duracion = servicios.get(servicio).minutos();
        int maximo = Math.max(h[0], Math.min(minutoAhora, h[1]) - duracion);
        Instant inicio = colocar(hoy, entre(h[0], maximo), duracion, apertura, ahora);
        if (inicio != null) {
          agregar(cliente, servicio, inicio, "COMPLETADA", false);
        }
      }

      // Pendientes: despues de la hora actual, con un margen para que el equipo se prepare.
      Instant desde = ahora.plus(Duration.ofMinutes(15));
      desde = desde.isBefore(apertura) ? apertura : desde;
      int minutoDesde = (int) ChronoUnit.MINUTES.between(hoy.atStartOfDay(ZONA).toInstant(), desde);
      int pendientes = entre(3, 5);
      for (int i = 0; i < pendientes && minutoDesde < h[1] - 30; i++) {
        ClienteDemo cliente = candidatos.get(siguiente++);
        int servicio = servicioPara(cliente);
        int duracion = servicios.get(servicio).minutos();
        int maximo = Math.max(minutoDesde, h[1] - duracion);
        Instant inicio = colocar(hoy, entre(minutoDesde, maximo), duracion, desde, cierre);
        if (inicio != null) {
          agregar(cliente, servicio, inicio, "PENDIENTE", false);
        }
      }
    }

    private void proximosDias() {
      List<ClienteDemo> candidatos = new ArrayList<>();
      for (ClienteDemo c : clientes) {
        if (c.perfil() != PerfilCliente.EN_RIESGO) {
          candidatos.add(c);
        }
      }
      for (int d = 1; d <= DIAS_FUTURO; d++) {
        LocalDate dia = hoy.plusDays(d);
        int[] h = horario(dia);
        int cantidad = dia.getDayOfWeek() == DayOfWeek.SUNDAY ? entre(1, 2) : entre(3, 7);
        for (int i = 0; i < cantidad; i++) {
          ClienteDemo cliente = uno(candidatos);
          if (!libre(cliente, dia)) {
            continue;
          }
          int servicio = servicioPara(cliente);
          int duracion = servicios.get(servicio).minutos();
          int deseado = entre(h[0], Math.max(h[0], h[1] - duracion - 30));
          Instant inicio = colocar(dia, deseado, duracion, Instant.MIN, Instant.MAX);
          if (inicio != null) {
            agregar(cliente, servicio, inicio, "PENDIENTE", false);
          }
        }
      }
    }

    // ---------- checklist e incidencias ----------

    private List<ChecklistDemo> checklistDeHoy() {
      List<ChecklistDemo> items = new ArrayList<>();
      for (ReservaDemo r : reservas) {
        boolean esHoy = r.inicio().atZone(ZONA).toLocalDate().equals(hoy);
        if (!esHoy || r.estado().equals("PENDIENTE") || r.estado().equals("CANCELADA")) {
          continue;
        }
        long transcurridos = Math.max(0, ChronoUnit.MINUTES.between(r.inicio(), ahora));
        for (int i = 0; i < TAREAS.size(); i++) {
          boolean completa =
              r.estado().equals("COMPLETADA") || transcurridos >= (long) (i + 1) * r.minutos() / 6;
          Instant cuando = r.inicio().plus(Duration.ofMinutes((long) (i + 1) * r.minutos() / 6));
          items.add(
              new ChecklistDemo(
                  id("check:" + r.id() + ":" + i),
                  r.id(),
                  TAREAS.get(i),
                  completa,
                  completa ? cuando : null));
        }
      }
      return items;
    }

    private List<IncidenciaDemo> incidencias() {
      List<ReservaDemo> completadas = new ArrayList<>();
      List<ReservaDemo> canceladas = new ArrayList<>();
      for (ReservaDemo r : reservas) {
        if (r.estado().equals("COMPLETADA") && r.fin().isBefore(ahora.minus(Duration.ofDays(2)))) {
          completadas.add(r);
        } else if (r.estado().equals("CANCELADA")) {
          canceladas.add(r);
        }
      }
      List<IncidenciaDemo> lista = new ArrayList<>();
      ReservaDemo a = uno(completadas);
      lista.add(
          incidencia(
              a,
              "DANIO_VEHICULO",
              "Rayón previo en la puerta del conductor; se avisó al cliente antes de lavar."));
      ReservaDemo b = uno(completadas);
      lista.add(
          incidencia(
              b, "OTRO", "El cliente pidió repasar los vidrios y se hizo sin costo adicional."));
      if (!canceladas.isEmpty()) {
        ReservaDemo c = uno(canceladas);
        lista.add(
            incidencia(
                c, "CLIENTE_AUSENTE", "El cliente no llegó a la cita y no respondió la llamada."));
      }
      lista.add(
          incidenciaSinReserva(
              "FALTANTE_INSUMO",
              "Se acabó el limpiador de tapicería a media jornada; se compró en la ferretería del barrio.",
              9));
      return lista;
    }

    private IncidenciaDemo incidencia(ReservaDemo r, String categoria, String descripcion) {
      return new IncidenciaDemo(
          id("incidencia:" + r.id()), r.id(), categoria, descripcion, r.fin());
    }

    private IncidenciaDemo incidenciaSinReserva(String categoria, String descripcion, int dias) {
      Instant cuando = en(hoy.minusDays(dias), 15 * 60);
      return new IncidenciaDemo(
          id("incidencia:libre:" + dias), null, categoria, descripcion, cuando);
    }

    // ---------- inventario ----------

    private final class Inventario {

      final List<InsumoDemo> insumos = new ArrayList<>();
      final List<MovimientoDemo> movimientos = new ArrayList<>();
      final List<GastoDemo> compras = new ArrayList<>();
      private final BigDecimal[] saldo = new BigDecimal[INSUMOS.size()];
      private final Instant[] reposicion = new Instant[INSUMOS.size()];
      private int numero;

      Inventario(List<RecetaDemo> recetas) {
        Instant inicio = en(hoy.minusDays(DIAS_HISTORIAL + 2), 540);
        for (int i = 0; i < INSUMOS.size(); i++) {
          saldo[i] = cantidad(0);
          mover(
              i, "ENTRADA", cantidad(INSUMOS.get(i).inicial()), null, "Inventario inicial", inicio);
        }
        Map<UUID, List<RecetaDemo>> porServicio = new HashMap<>();
        for (RecetaDemo r : recetas) {
          porServicio.computeIfAbsent(r.servicioId(), k -> new ArrayList<>()).add(r);
        }
        List<ReservaDemo> consumos = new ArrayList<>();
        for (ReservaDemo r : reservas) {
          if (r.estado().equals("COMPLETADA")) {
            consumos.add(r);
          }
        }
        consumos.sort((x, y) -> x.fin().compareTo(y.fin()));
        for (ReservaDemo r : consumos) {
          reponerHasta(r.fin());
          for (RecetaDemo receta : porServicio.getOrDefault(r.servicioId(), List.of())) {
            consumir(r, receta);
          }
        }
        reponerHasta(ahora);
        conteoFisico();
        for (int i = 0; i < INSUMOS.size(); i++) {
          Insumo in = INSUMOS.get(i);
          insumos.add(
              new InsumoDemo(
                  id("insumo:" + i),
                  in.nombre(),
                  in.unidad(),
                  new BigDecimal(in.costo()),
                  cantidad(in.minimo()),
                  saldo[i],
                  ahora));
        }
      }

      private int indice(UUID insumoId) {
        for (int i = 0; i < INSUMOS.size(); i++) {
          if (id("insumo:" + i).equals(insumoId)) {
            return i;
          }
        }
        throw new IllegalStateException("Insumo desconocido en la receta");
      }

      private void consumir(ReservaDemo r, RecetaDemo receta) {
        int i = indice(receta.insumoId());
        // Compra de urgencia: el stock nunca queda negativo en el demo.
        while (saldo[i].compareTo(receta.cantidad()) < 0) {
          comprar(i, r.fin().minusSeconds(60));
        }
        mover(i, "CONSUMO", receta.cantidad().negate(), r.id(), null, r.fin());
        boolean bajo = saldo[i].compareTo(cantidad(INSUMOS.get(i).minimo())) < 0;
        if (bajo && reposicion[i] == null) {
          // El pedido llega a las 8 a.m. del dia siguiente.
          LocalDate dia = r.fin().atZone(ZONA).toLocalDate().plusDays(1);
          reposicion[i] = en(dia, 480);
        }
      }

      private void reponerHasta(Instant limite) {
        for (int i = 0; i < INSUMOS.size(); i++) {
          if (reposicion[i] != null && !reposicion[i].isAfter(limite)) {
            Instant cuando = reposicion[i];
            reposicion[i] = null;
            comprar(i, cuando);
          }
        }
      }

      private void comprar(int i, Instant cuando) {
        Insumo in = INSUMOS.get(i);
        mover(i, "ENTRADA", cantidad(in.lote()), null, "Compra a proveedor", cuando);
        BigDecimal monto =
            new BigDecimal(in.costo()).multiply(BigDecimal.valueOf(in.lote())).setScale(2);
        String texto = "Compra de " + in.nombre().toLowerCase(Locale.ROOT);
        compras.add(
            new GastoDemo(
                id("gasto:compra:" + numero),
                cuando.atZone(ZONA).toLocalDate(),
                "INSUMOS",
                texto,
                monto,
                true,
                cuando));
      }

      // Un conteo fisico de hoy deja el aromatizante por debajo del minimo ("por reponer").
      private void conteoFisico() {
        int i = AROMA;
        BigDecimal objetivo = cantidad(INSUMOS.get(i).minimo() / 2);
        if (saldo[i].compareTo(objetivo) > 0) {
          BigDecimal diferencia = objetivo.subtract(saldo[i]);
          mover(i, "AJUSTE", diferencia, null, "Conteo físico: faltante", ahora);
        }
        reposicion[i] = null;
      }

      private void mover(
          int i, String tipo, BigDecimal cantidad, UUID reservaId, String nota, Instant cuando) {
        saldo[i] = saldo[i].add(cantidad);
        movimientos.add(
            new MovimientoDemo(
                id("movimiento:" + numero++),
                id("insumo:" + i),
                tipo,
                cantidad,
                saldo[i],
                reservaId,
                nota,
                cuando));
      }
    }

    // ---------- gastos ----------

    private List<GastoDemo> gastos(Inventario inventario) {
      List<GastoDemo> gastos = new ArrayList<>(inventario.compras);
      LocalDate desde = hoy.minusDays(DIAS_HISTORIAL);
      LocalDate cursor = desde.withDayOfMonth(1);
      while (!cursor.isAfter(hoy)) {
        String mes = MESES.get(cursor.getMonthValue() - 1) + " " + cursor.getYear();
        fijo(gastos, cursor, 1, "ARRIENDO", "Arriendo del local, " + mes, 1800000, false);
        fijo(gastos, cursor, 5, "OTRO", "Publicidad en redes sociales, " + mes, 100000, true);
        fijo(
            gastos,
            cursor,
            10,
            "SERVICIOS_PUBLICOS",
            "Energía y acueducto, " + mes,
            entre(65, 90) * 10000,
            true);
        fijo(gastos, cursor, 12, "SERVICIOS_PUBLICOS", "Internet, " + mes, 90000, true);
        fijo(gastos, cursor, 15, "NOMINA", "Nómina primera quincena, " + mes, 1000000, false);
        int ultimo = Math.min(30, cursor.lengthOfMonth());
        fijo(gastos, cursor, ultimo, "NOMINA", "Nómina segunda quincena, " + mes, 1000000, false);
        cursor = cursor.plusMonths(1);
      }
      LocalDate a = hoy.minusDays(entre(30, 50));
      gastos.add(
          gasto("mant:1", a, "MANTENIMIENTO", "Mantenimiento de la hidrolavadora", 180000, true));
      LocalDate b = hoy.minusDays(entre(5, 20));
      gastos.add(
          gasto(
              "mant:2",
              b,
              "MANTENIMIENTO",
              "Cambio de manguera y pistola de presión",
              95000,
              true));
      gastos.removeIf(g -> g.fecha().isBefore(desde) || g.fecha().isAfter(hoy));
      return gastos;
    }

    private void fijo(
        List<GastoDemo> gastos,
        LocalDate mes,
        int dia,
        String categoria,
        String descripcion,
        int monto,
        boolean sucursal) {
      LocalDate fecha = mes.withDayOfMonth(dia);
      gastos.add(
          gasto("fijo:" + categoria + ":" + fecha, fecha, categoria, descripcion, monto, sucursal));
    }

    private GastoDemo gasto(
        String clave,
        LocalDate fecha,
        String categoria,
        String descripcion,
        int monto,
        boolean sucursal) {
      Instant cuando = en(fecha, 17 * 60);
      Instant creado = cuando.isAfter(ahora) ? ahora : cuando;
      return new GastoDemo(
          id("gasto:" + clave), fecha, categoria, descripcion, pesos(monto), sucursal, creado);
    }
  }
}
