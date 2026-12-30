# Spec 032 — El asistente del cliente saluda, agradece y no se enreda con un "sí" de más

## Problema (probado en producción el 2026-12-16, simulador del panel, motor "ia")
1. "hola" o "hola buenas" → "Eso lo ve un empleado: te escribirá pronto…". El modelo no tiene la
   acción `saludo` (es solo de las reglas), así que clasifica el saludo como `otra`. Es lo primero
   que escribe casi cualquier cliente. Lo mismo pasa con "gracias" al final.
2. Tras "¡Listo! Quedaste agendado ✅ … 1:00 p.m.", el cliente responde "si" → el modelo vuelve a
   pedir `reservar` con los mismos datos y el asistente contesta "A las 1:00 p.m. no tengo cupo…":
   el cupo lo ocupa la reserva que acaba de hacer.

## Qué cambia
1. **Cortesía sin modelo.** Antes de gastar cuota, si el mensaje es *solo* un saludo ("hola",
   "buenas tardes", "hola, ¿cómo estás?") o *solo* un agradecimiento ("gracias", "mil gracias",
   "listo, gracias"), responde el motor de reglas:
   - saludo → el saludo de siempre (`EjecutorIntencion.saludo`);
   - gracias → "¡Con gusto! Si necesitas algo más, aquí estoy.".
   Con cualquier otra palabra ("hola, quiero lavar el carro") sigue el camino normal.
2. **"Sí" justo después de agendar.** Si el último mensaje del asistente (firmado) dice "Quedaste
   agendado" y el cliente responde solo una afirmación ("si", "ok", "dale", "listo", "de acuerdo"),
   es un cierre: "¡Con gusto! Si necesitas algo más, aquí estoy.", sin modelo. Medido con Groq: el
   modelo a veces lo tomaba como reservar otra vez y a veces volvía a preguntar el servicio.
3. **Reserva repetida.** Al reservar, si el cliente ya tiene una reserva próxima de ese servicio
   que empieza a esa misma hora, no se intenta otra: "Ya quedaste agendado ✅" con el detalle.
   Vale para los dos motores (modelo y reglas), porque está en el ejecutor. Se busca **antes** de
   mirar el cupo: con capacidad mayor que 1 el horario sigue libre y la reserva se duplicaría.

## Qué no cambia
- El prompt y el esquema JSON del modelo: las 70 respuestas grabadas de las evals siguen sirviendo.
- La cuota: un saludo o un "gracias" ya no la consumen.

## Casos borde
- "hola" con mayúsculas, tildes, signos o emoji ("¡Hola! 👋") → saludo.
- "buenas, cuánto vale el lavado" → no es solo saludo: camino normal.
- "gracias, pero cancela mi reserva" → camino normal.
- "listo, gracias" cuando el asistente dejó una pregunta ("¿Confirmas que cancelo…?") → es una
  respuesta, no una despedida: camino normal. "Gracias" a secas sigue siendo cortesía.
- Misma hora pero **otro** servicio → no es la misma reserva: sigue la validación de cupo normal.

## Verificación
Pruebas unitarias primero en rojo: detector de cortesía (`InterpreteReglas`), caso de uso (no
llama al modelo ni consume cuota) y ejecutor (reserva repetida). `./gradlew spotlessApply check`
en verde. Después del deploy, repetir en producción la conversación del problema.

## Tono (pedido de Marlon, 2026-12-16)
Sin emojis en los mensajes del asistente (se quitaron 👋 y ✅), pero cordial y agradable: "Qué
gusto saludarte", "¿Para qué día te gustaría?", "Qué pena, a las 3 no tengo cupo…", "Te
esperamos". No cambia "Responde sí o no." en la confirmación de cancelar, porque ese texto se valida contra el
historial firmado. "Quedaste agendado" se mantiene: de esa frase depende la regla del "sí".
