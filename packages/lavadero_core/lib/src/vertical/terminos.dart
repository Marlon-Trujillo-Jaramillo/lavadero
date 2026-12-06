import 'package:flutter/material.dart';

import 'vertical.dart';

/// Palabras, capacidades e iconos que cambian según la vertical del negocio
/// (specs 017 y 018). Sin ARB ni traducciones: constantes. Los textos del
/// asistente no están aquí (paso 3 del plan de barberías).
class Terminos {
  const Terminos._({
    required this.vertical,
    required this.usaVehiculos,
    required this.iconoMarca,
    required this.iconoServicio,
    required this.iconoCliente,
    required this.nombreApp,
    required this.negocio,
    required this.negocios,
    required this.elNegocio,
    required this.delNegocio,
    required this.esteNegocio,
    required this.servicio,
    required this.servicios,
    required this.empleado,
    required this.empleados,
    required this.puesto,
    required this.puestos,
    required this.atendido,
    required this.atendidos,
    required this.eslogan,
    required this.invitacionCatalogo,
    required this.capacidadAyuda,
    required this.ejemplosServicios,
    required this.ejemplosAsistente,
    required this.ejemploServicio,
    required this.ejemploNombre,
    required this.ejemploSlug,
    required this.promesaCliente,
    required this.avisoListo,
  });

  static const lavadero = Terminos._(
    vertical: Vertical.lavadero,
    usaVehiculos: true,
    iconoMarca: Icons.water_drop_rounded,
    iconoServicio: Icons.local_car_wash_rounded,
    iconoCliente: Icons.directions_car_rounded,
    nombreApp: 'Lavadero',
    negocio: 'lavadero',
    negocios: 'lavaderos',
    elNegocio: 'el lavadero',
    delNegocio: 'del lavadero',
    esteNegocio: 'este lavadero',
    servicio: 'lavado',
    servicios: 'lavados',
    empleado: 'lavador',
    empleados: 'lavadores',
    puesto: 'puesto de lavado',
    puestos: 'puestos de lavado',
    atendido: 'auto',
    atendidos: 'autos',
    eslogan: 'Tu auto,\nimpecable.',
    invitacionCatalogo: 'Tu auto merece brillar',
    capacidadAyuda: 'Cuántos autos puedes lavar al mismo tiempo.',
    ejemplosServicios: 'lavado básico, full, polichado',
    ejemplosAsistente: [
      '¿Cuánto vale el lavado?',
      'Quiero lavar mi carro mañana a las 3',
      '¿Qué horarios tienes el sábado?',
      'Mis reservas',
      'Cancelar',
    ],
    ejemploServicio: 'Lavado full',
    ejemploNombre: 'Lavadero Central',
    ejemploSlug: 'lavadero-centro',
    promesaCliente: 'Reserva lavados y sigue el estado de tu auto.',
    avisoListo: 'cuando tu carro esté listo',
  );

  static const barberia = Terminos._(
    vertical: Vertical.barberia,
    usaVehiculos: false,
    iconoMarca: Icons.content_cut_rounded,
    iconoServicio: Icons.content_cut_rounded,
    iconoCliente: Icons.person_rounded,
    nombreApp: 'Barbería',
    negocio: 'barbería',
    negocios: 'barberías',
    elNegocio: 'la barbería',
    delNegocio: 'de la barbería',
    esteNegocio: 'esta barbería',
    servicio: 'corte',
    servicios: 'cortes',
    empleado: 'barbero',
    empleados: 'barberos',
    puesto: 'silla',
    puestos: 'sillas',
    atendido: 'cliente',
    atendidos: 'clientes',
    eslogan: 'Tu estilo,\nimpecable.',
    invitacionCatalogo: 'Tu estilo merece cuidado',
    capacidadAyuda: 'Cuántos clientes puedes atender al mismo tiempo.',
    ejemplosServicios: 'corte, barba, cejas',
    ejemplosAsistente: [
      '¿Cuánto vale un fade?',
      'Quiero un corte mañana a las 4',
      '¿Qué horarios tienes el sábado?',
      'Mis reservas',
      'Cancelar',
    ],
    ejemploServicio: 'Corte clásico',
    ejemploNombre: 'Barbería Central',
    ejemploSlug: 'barberia-centro',
    promesaCliente: 'Reserva tu corte y llega justo a tu hora.',
    avisoListo: 'cuando se acerque tu turno',
  );

  static Terminos de(Vertical vertical) => switch (vertical) {
    Vertical.lavadero => lavadero,
    Vertical.barberia => barberia,
  };

  final Vertical vertical;

  /// Si la vertical administra vehículos asociados a sus reservas y clientes.
  final bool usaVehiculos;

  /// Icono genérico del servicio ofrecido por el negocio.
  final IconData iconoMarca;
  final IconData iconoServicio;

  /// Icono de la persona o vehículo que recibe el servicio.
  final IconData iconoCliente;

  /// Nombre de la app en títulos y logo ("Lavadero", "Barbería").
  final String nombreApp;

  /// "lavadero" / "barbería" (en minúscula, para usar dentro de frases).
  final String negocio;
  final String negocios;

  /// Con artículo, porque cambia el género: "el lavadero" / "la barbería".
  final String elNegocio;
  final String delNegocio;
  final String esteNegocio;

  /// Lo que reserva el cliente: "lavado" / "corte" (ambos masculinos).
  final String servicio;
  final String servicios;

  /// "lavador" / "barbero" y sus plurales.
  final String empleado;
  final String empleados;

  /// Lo que limita cuántas citas caben a la vez: "puestos de lavado" / "sillas".
  final String puesto;
  final String puestos;

  /// A quién se atiende en un puesto: "auto" / "cliente".
  final String atendido;
  final String atendidos;

  /// Titular de marca en login, registro y búsqueda de negocio.
  final String eslogan;

  /// Subtítulo del saludo en el catálogo del cliente.
  final String invitacionCatalogo;
  final String capacidadAyuda;
  final String ejemplosServicios;

  /// Mensajes de ejemplo que el simulador del asistente ofrece para probarlo.
  final List<String> ejemplosAsistente;
  final String ejemploServicio;
  final String ejemploNombre;
  final String ejemploSlug;

  /// Frase corta de lo que el cliente hace con la app.
  final String promesaCliente;

  /// Final de la frase del aviso por WhatsApp: "...y el aviso de {avisoListo}".
  final String avisoListo;

  /// Todos los textos, para pruebas.
  List<String> get todos => [
    nombreApp,
    negocio,
    negocios,
    elNegocio,
    delNegocio,
    esteNegocio,
    servicio,
    servicios,
    empleado,
    empleados,
    puesto,
    puestos,
    atendido,
    atendidos,
    eslogan,
    invitacionCatalogo,
    capacidadAyuda,
    ejemplosServicios,
    ejemploServicio,
    ejemploNombre,
    ejemploSlug,
    promesaCliente,
    avisoListo,
  ];

  static String capitalizar(String texto) =>
      texto.isEmpty ? texto : texto[0].toUpperCase() + texto.substring(1);
}
