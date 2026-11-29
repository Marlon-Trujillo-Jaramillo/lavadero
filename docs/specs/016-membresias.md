# Spec 016: Membresías y fidelización

## Estado

Propuesta (2026-11-29). Sin implementar.

## Contexto

Las membresías (lavados ilimitados o paquetes mensuales) dan ingreso recurrente y son el núcleo de
competidores como Nautilus; en Colombia ya funcionan como diferenciador en lavaderos premium. El
lavadero ya cobra con Wompi (webhooks idempotentes) y tiene CRM por segmentos (spec 010) y
promociones (spec 011).

## Requisitos

- **Plan de membresía** (lo define el dueño): nombre, precio mensual, servicios incluidos, tope de
  usos por mes (o ilimitado) y sucursales donde aplica.
- **Suscripción del cliente:** activa / en mora / cancelada; renovación mensual con cobro recurrente
  (tokenización de tarjeta en Wompi). Si el cobro falla: 3 reintentos y pasa a "en mora".
- **Uso:** al reservar un servicio incluido, precio $0 y se descuenta un uso; con el tope agotado se
  cobra normal. Nunca se combina con cupones (misma regla de "no acumular" de la spec 011).
- **Fidelización simple (sin membresía):** tarjeta de sellos — cada N lavados completados, uno gratis.
  Se calcula desde reservas `COMPLETADA`, sin tabla aparte.
- **Reportes:** ingreso recurrente mensual (MRR), suscriptores activos, bajas del mes, usos por plan.

## Diseño

- Bounded context nuevo `membership`: no depende de `scheduling`; se entera de los lavados por
  `ReservaCompletadaEvent` (outbox, spec 013) y expone un puerto de cotización que `scheduling` consulta
  al cotizar (como promociones).
- Migraciones con RLS force y política por tenant; el uso mensual con `UPDATE` condicional
  (`usos < tope`) para que reservas concurrentes no excedan el tope (mismo patrón que cupones).
- ArchUnit: `membership` no conoce `scheduling` ni `inventory`.

## Criterios de aceptación

- Dos reservas simultáneas con un solo uso disponible: una sale gratis y la otra con precio normal.
- Un webhook de Wompi repetido no renueva dos veces.
- Un cliente en mora cotiza con precio normal.
- Tests de integración con Testcontainers para RLS, concurrencia del tope y renovación.
