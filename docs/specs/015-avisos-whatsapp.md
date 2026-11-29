# Spec 015: Avisos por WhatsApp

## Estado

- Fase 1 (enlaces `wa.me` en la agenda): implementada (PR #27, 2026-11-29).
- Fase 2 (celular y consentimiento reales): implementada (2026-11-29). Ver "Fase 2".
- Fase 3 (envío automático por API): propuesta, sin implementar.

## Contexto

Las ausencias a reservas cuestan plata y el cliente final valora saber cuándo su carro está listo.
Los competidores especializados (Altegio, Washa) venden recordatorios por WhatsApp; en Colombia es
el canal que el cliente ya usa. Una plantilla de utilidad cuesta del orden de COP 3 por mensaje según
proveedores (confirmar en la tabla oficial de Meta antes de cobrarlo en un plan).

## Alcance en dos fases

**Fase 1 — sin API, sin costo (enlaces `wa.me`).** El panel muestra, en cada reserva de la agenda,
"Avisar por WhatsApp" con el mensaje ya escrito; el empleado lo envía desde su WhatsApp.

- Recordatorio de cita: "Hola Ana, te esperamos mañana a las 10:00 en Lavadero Centro para tu
  Lavado Completo (placa ABC123)."
- Carro listo (al completar la reserva): "Hola Ana, tu carro ABC123 ya está listo."
- Requiere teléfono del cliente y su consentimiento explícito ("Acepto recibir avisos de mi reserva
  por WhatsApp"): los captura la fase 2.

**Fase 2 — celular y consentimiento reales (implementada).** Sin esto la acción de la fase 1 nunca
aparecía, porque el backend no guardaba el celular del cliente.

- Migración `V27__usuario_contacto_whatsapp.sql`: `usuario.telefono` (nullable),
  `acepta_whatsapp` (default false) y `acepta_whatsapp_en` (timestamptz). Un CHECK impide un
  consentimiento sin celular o sin fecha. Son columnas de `usuario`, así que la RLS existente
  (`tenant_isolation`) y los GRANT las cubren sin cambios.
- Dominio (`Usuario`, `TelefonoCelular`): celular de 10 dígitos que empieza por 3, o internacional
  con `+` y 11 a 15 dígitos (mismo criterio que `AvisosWhatsapp.normalizarTelefono`). Aceptar exige
  celular. La fecha se sella al aceptar o al cambiar de número estando aceptado; se limpia al
  retirar el consentimiento (el celular se conserva).
- API del cliente autenticado (rol CLIENTE, siempre sobre su propio usuario):
  `GET` y `PUT /api/v1/clientes/me/contacto`, cuerpo `{ telefono, aceptaWhatsapp }`, respuesta
  `{ telefono, aceptaWhatsapp, aceptaWhatsappEn }`.
- La agenda del staff (`GET /api/v1/agenda/reservas`) agrega `clienteNombre` y `clienteTelefono`;
  el celular solo sale si `acepta_whatsapp = true` (se filtra en el SQL, no en la aplicación).
- App del cliente (`mobile_app`): en el menú de la cuenta, "Avisos por WhatsApp" abre una hoja con el
  campo de celular y el interruptor de consentimiento con el texto explicativo.
- Pendiente: pedir el celular durante el registro/primera reserva (hoy el cliente lo ingresa desde el
  menú de la cuenta).

**Fase 3 — automático (API de WhatsApp Business vía proveedor).** Envío sin intervención: recordatorio
24 h y 2 h antes, y "carro listo" al completar.

- Disparo: los eventos de dominio ya existentes (`ReservaCreada`, `ReservaCompletadaEvent`) por el
  outbox (spec 013) → consumidor en un módulo nuevo `notifications`.
- Recordatorios programados: tabla `aviso_programado` (tenant, reserva, tipo, `enviar_en`, estado) con
  RLS force; un job con `FOR UPDATE SKIP LOCKED` (mismo patrón que el relay del outbox).
- Idempotencia: clave única `(reserva_id, tipo)`; reintentos con backoff; a la DLT tras N fallos.
- Webhook del proveedor para estados (entregado/leído/fallido), verificado por firma.
- Costo por tenant visible en el panel; incluido o no según el plan (spec 005).

## Criterios de aceptación

- Fase 1: el enlace normaliza celulares colombianos (+57), no aparece si no hay teléfono o no hay
  consentimiento, y el texto incluye fecha/hora en zona America/Bogota.
- Fase 2: un cliente sin consentimiento nunca expone su celular en la agenda; un cliente de otro
  lavadero nunca aparece (RLS); retirar el consentimiento limpia la fecha; el celular se valida en
  el dominio.
- Fase 3: una reserva cancelada no recibe recordatorios; un reintento no duplica mensajes; un tenant
  nunca dispara avisos con datos de otro (test de integración con RLS).

## Fuera de alcance

Marketing masivo (otra categoría de plantilla, otro costo y otras reglas de Meta).
