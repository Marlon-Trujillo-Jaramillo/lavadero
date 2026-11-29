# Spec 015: Avisos por WhatsApp

## Estado

Propuesta (2026-11-29). Sin implementar.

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
- Requiere teléfono del cliente (hoy opcional): se pide al reservar desde la app, con consentimiento
  explícito ("Acepto avisos por WhatsApp").

**Fase 2 — automático (API de WhatsApp Business vía proveedor).** Envío sin intervención: recordatorio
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
- Fase 2: una reserva cancelada no recibe recordatorios; un reintento no duplica mensajes; un tenant
  nunca dispara avisos con datos de otro (test de integración con RLS).

## Fuera de alcance

Marketing masivo (otra categoría de plantilla, otro costo y otras reglas de Meta).
