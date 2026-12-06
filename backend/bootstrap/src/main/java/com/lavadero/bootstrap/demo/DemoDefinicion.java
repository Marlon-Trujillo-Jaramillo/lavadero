package com.lavadero.bootstrap.demo;

import java.util.List;

/**
 * Lo que distingue un tenant de demo de otro: identidad, vertical, credenciales del admin, personal
 * y catálogo. {@code RefrescoDatosDemo} corre el mismo ciclo para cada definición.
 */
public record DemoDefinicion(
    String slug,
    String nombre,
    String vertical,
    String razonSocial,
    String adminEmail,
    String adminClave,
    int capacidadInicial,
    List<Empleado> empleados,
    long claveBloqueo,
    CatalogoDemo catalogo) {

  public record Empleado(String email, String nombre) {}

  public static DemoDefinicion lavadero(String slug, String adminEmail, String adminClave) {
    return new DemoDefinicion(
        slug,
        "Lavadero Demo",
        "LAVADERO",
        "Lavadero Agua Fresca S.A.S.",
        adminEmail,
        adminClave,
        2,
        List.of(new Empleado("empleado@lavadero.app", "Empleado Demo")),
        724911L,
        CatalogoDemo.LAVADERO);
  }

  // Tres barberos, uno por silla: la capacidad simultanea de la sucursal es 3.
  public static DemoDefinicion barberia(String slug, String adminEmail, String adminClave) {
    return new DemoDefinicion(
        slug,
        "Navaja Barber Studio",
        "BARBERIA",
        "Navaja Barber Studio S.A.S.",
        adminEmail,
        adminClave,
        3,
        List.of(
            new Empleado("andres@barberia.app", "Andrés Felipe Cárdenas"),
            new Empleado("camilo@barberia.app", "Camilo Restrepo"),
            new Empleado("julian@barberia.app", "Julián Ospina")),
        724912L,
        CatalogoDemo.BARBERIA);
  }
}
