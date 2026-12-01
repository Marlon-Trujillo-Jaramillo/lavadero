# 017 — Asistente conversacional (WhatsApp con IA)

## Qué resuelve
Los lavaderos pierden clientes porque nadie alcanza a contestar el WhatsApp. El asistente responde
precios, busca horarios libres y agenda o cancela reservas a nombre del cliente, 24/7.

## Alcance de esta versión
- Módulo backend `assistant` (`/api/v1/asistente`):
  - `POST /mensajes` (CLIENTE): el cliente le escribe; actúa a su nombre (id del JWT).
  - `POST /simulador` (ADMIN_TENANT): el dueño prueba el asistente como uno de sus clientes. El
    caso de uso verifica que el id sea un cliente del lavadero (CRM).
- Pantalla **Asistente** en `admin_web` con un chat estilo WhatsApp (simulador).
- Nuevo caso de uso `BuscarHorariosLibresUseCase` en `scheduling` (útil también para la app).
- WhatsApp real (Cloud API de Meta) queda para cuando haya un cliente que lo pague: el webhook
  solo tendrá que traducir el número de teléfono a un cliente y llamar al mismo caso de uso.

## Cómo funciona
1. El cliente manda el mensaje y el historial (el servidor **no guarda conversaciones**: no hay
   tablas nuevas ni datos por tenant que aislar).
2. Si hay cuota (`CuotaIa`, 20 llamadas por lavadero por minuto), se le pregunta a un modelo de
   lenguaje compatible con OpenAI (por defecto Groq, capa gratuita, modelo abierto
   `openai/gpt-oss-120b`) con cinco herramientas: `ver_servicios`, `horarios_libres`, `reservar`,
   `mis_reservas`, `cancelar_reserva`. Máximo 5 pasos.
3. Cada herramienta llama a un caso de uso existente (mismas validaciones, cupos y RLS que la app).
4. Si no hay llave, no hay cuota, el modelo falla o no termina: responde `MotorReglas`, un
   respaldo sin IA que entiende servicio, día ("hoy", "mañana", "el viernes", "5/12") y hora
   ("a las 3", "3pm", "15:30"), y completa lo que falta con los mensajes anteriores.

## Privacidad
- Al modelo solo llegan servicios, precios, sucursales, horarios e ids internos. Nunca nombres,
  correos ni teléfonos de clientes.
- Groq: su contrato no permite entrenar con los datos; activar *Zero Data Retention* en la consola.
  Se descartó la capa gratuita de Gemini porque Google sí usa esos datos para mejorar productos.

## Configuración (`lavadero.asistente.ia`)
| Variable | Por defecto | Para qué |
|---|---|---|
| `LAVADERO_ASISTENTE_IA_API_KEY` | vacía (IA apagada) | Llave del proveedor. Nunca en el repo. |
| `LAVADERO_ASISTENTE_IA_BASE_URL` | `https://api.groq.com/openai/v1` | Cambiar de proveedor. |
| `LAVADERO_ASISTENTE_IA_MODELO` | `openai/gpt-oss-120b` | Modelo con uso de herramientas. |
| `LAVADERO_ASISTENTE_IA_MAX_POR_MINUTO` | `20` | Cuota por lavadero. |
| `LAVADERO_AGENDA_APERTURA` / `_CIERRE` | `08:00` / `18:00` | Horario para buscar cupos. |
