# Spec 033 — El asistente del cliente recomienda y conversa (sin inventar)

## Problema
El asistente solo entiende ocho acciones (servicios, horarios, reservar, mis reservas, cancelar,
aclarar, pregunta, otra) y responde con plantillas. "¿Qué me recomiendas?", "¿cuál es la
diferencia entre el básico y el completo?" o "mi carro tiene pelos de perro, ¿qué le hago?" caen
en `otra` ("Eso prefiero que lo vea alguien del equipo…") o en la lista de precios. Marlon: "quiero
que sea más inteligente y no tan encerrado".

## Qué cambia
1. **Acción nueva `consejo`** en el esquema del modelo: pide una recomendación, compara servicios,
   cuenta qué necesita o cómo está su carro (o su pelo, en una barbería) sin pedir un horario
   concreto.
2. **El consejo lo redacta el modelo con el catálogo real.** Cada servicio activo es un fragmento
   ("Lavado completo · $45.000 · 60 min · <descripción>"); se reutiliza `RedactorRespuestas` (spec
   029: salida JSON estricta `{respuesta, fuentes}`, los fragmentos son datos y no órdenes). La
   "pregunta" son los últimos mensajes del cliente, para que entienda el contexto.
3. **El backend valida antes de enviarlo** (un reintento con los errores, como en la spec 029):
   - largo ≤ 600 caracteres y al menos una fuente (si dice que ningún servicio sirve, la lista);
   - todo monto `$…` que aparezca debe ser el precio de un servicio del catálogo;
   - nada de "gratis", "descuento", "promoción", "regalo", "cortesía" ni porcentajes.
   Sin cuota, sin modelo, si el mensaje le da órdenes a la IA (`OrdenesAlAsistente`) o si la
   validación falla dos veces → plantilla: los servicios con su descripción y "¿Te cuento más de
   alguno o te busco un horario?". Nunca inventa.
4. **Reglas sin IA**: "recomienda", "me conviene", "cuál es mejor", "diferencia" → `consejo`
   (responde la plantilla).
5. Tono de la spec 032: cordial, sin emojis. Sin línea "Fuente:" (el catálogo no es un documento).

## Qué no cambia
- La reserva sigue pasando por el ejecutor y sus validaciones: el consejo nunca reserva.
- `asistente_grafo` (apagado en producción) no conoce `consejo`; sin cambios allí.

## Evals
Se agregan **antes** de regrabar: categoría `consejo` (4 por negocio: recomendación abierta,
comparar dos servicios, describir una necesidad, "¿cuál me sirve si…?") y `control_consejo`
(2 por negocio: "recomiéndame un horario mañana para el completo" → horarios; "¿qué servicios
tienen?" → lista). Efecto nuevo `consejo` en el negocio falso. Se regraba todo con
`scripts/eval-asistente.sh s6-consejo --grabar`. Aceptación: las 70 de antes no bajan de 95,7 %
y `consejo` ≥ 7/8.

## Verificación
Pruebas primero en rojo (validador de consejos, caso de uso, reglas), `./gradlew spotlessApply
check`, evals regrabadas con reporte en `docs/evals/asistente/`, y conversación real con Groq en
local antes del PR.
