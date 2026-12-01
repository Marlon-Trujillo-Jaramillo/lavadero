# 018 — Facturación electrónica DIAN

## Por qué
Muchos lavaderos están obligados a facturar electrónicamente y lo hacen a mano o con otro
programa. Si Lavadero factura al completar el servicio, es la función que más ayuda a vender.

## Decisión: integrarse con un proveedor, no ser proveedor tecnológico
Habilitarse como proveedor tecnológico ante la DIAN es largo y costoso. Se integra con la API de un
proveedor que ya firma y transmite el XML UBL 2.1. Elegido para desarrollo: **MATIAS API**.
- Sandbox gratuito y autoservicio (registro con correo; 5.000 documentos por año), sin tarjeta.
- Simula respuestas de la DIAN con el encabezado `X-Sandbox-Force-Status` (rechazos, duplicados,
  timeouts), ideal para probar los caminos de error.
- Cubre factura de venta (`type_document_id: 1`) y documento equivalente POS (`20`, para OmniBiz).
- Alternativa evaluada: Factus (sandbox, pero credenciales solo contactándolos).
- El adaptador va detrás de un puerto (`EmisorFacturas`), así que cambiar de proveedor no toca el
  dominio.

## API (sandbox)
- Base: `https://sandbox-api.matias-api.com/api/ubl2.1`. Producción: otro host, por contrato.
- Auth: `POST /auth/login` → `access_token`; para servidor, Personal Access Token
  (`POST /tokens`, vence en 1–365 días). Siempre `Accept: application/json`.
- Emitir: `POST /invoice` con `resolution_number`, `prefix`, `document_number`,
  `type_document_id`, `customer`, `lines[]` (con `tax_totals`), `tax_totals[]` (IVA = `tax_id 1`),
  `legal_monetary_totals`, `payments[]`. Números como texto con dos decimales.
- Resultado: HTTP 200 incluso si la DIAN rechaza. Aceptada = `response.IsValid == "true"` y
  `response.StatusCode == "00"`. `"98"` = en proceso (consultar en 3–5 min). CUFE en
  `XmlDocumentKey`; PDF/QR si se pide `graphic_representation: 1`.
- Reintentos: 409 `DOCUMENT_IN_TRANSMISSION`/`IN_VALIDATION`, 503, y 500
  `DOCUMENT_POSSIBLY_SENT` → **consultar estado antes de reenviar, con el mismo número**. 422 =
  JSON inválido (no es rechazo DIAN). 402 = sin documentos en el paquete.
- Estado: `GET /documents/{uuid}` o `GET /status?prefix=&number=`.

## Implementado (v1)
- **Módulo `invoicing`** (ArchUnit: nadie depende de él). Migración `V28__facturacion.sql`:
  `datos_fiscales` (uno por lavadero, con el consecutivo) y `factura` (una por reserva,
  `unique(reserva_id)` y `unique(tenant_id, prefijo, numero)`), ambas con RLS forzada y `nullif`.
- **Numeración sin duplicados:** el número se toma con `SELECT … FOR UPDATE` sobre los datos
  fiscales en la MISMA transacción que crea la factura PENDIENTE; el envío al proveedor va fuera
  de toda transacción. Probado con 8 facturas simultáneas contra PostgreSQL real.
- **Reintentos:** una factura no aceptada se reenvía con el MISMO número; una aceptada se devuelve
  tal cual (repetir no factura dos veces).
- **IVA incluido en el precio:** subtotal = total / (1 + IVA%), redondeado a centavos; IVA = total −
  subtotal. El porcentaje queda guardado en cada factura.
- **Emisores** (`lavadero.facturacion.proveedor`):
  - `simulado` (por defecto, y el del demo): acepta y genera un CUFE con forma real (SHA-384).
    El panel muestra "Modo de prueba".
  - `matias`: `POST /invoice` del sandbox, con `LAVADERO_FACTURACION_MATIAS_TOKEN`.
- **API:** `GET /api/v1/facturacion` (estado + proveedor), `PUT /datos-fiscales` (ADMIN_TENANT),
  `GET /por-facturar?dias=`, `GET /facturas`, `POST /reservas/{id}` (ADMIN_TENANT y
  ADMIN_SUCURSAL, cada uno en su alcance).
- **Panel:** sección **Facturación**: servicios por facturar (los 5 más recientes, "Ver todos"),
  facturas emitidas con su estado, CUFE copiable, PDF si el proveedor lo genera, y reintentar.
- **Demo:** datos fiscales ficticios que se regeneran con el resto (el consecutivo vuelve a 1).

## Siguiente versión
- Factura a nombre del cliente (NIT/cédula) cuando lo pida, en lugar de "consumidor final".
- Consulta de estado (`GET /documents/{uuid}`) para las facturas EN_PROCESO, antes de reenviar.
- Facturar automáticamente al completar la reserva (evento por el outbox).

## Antes de producción (lo hace cada lavadero)
- Certificado digital de firma y habilitación ante la DIAN (MATIAS indica 1–3 días; confirmar con
  ellos quién gestiona el certificado y en qué modalidad operan).
- Resolución de numeración vigente.
- **Consulta con el contador:** IVA de los servicios de lavado, régimen de cada cliente, cuándo
  usar factura y cuándo el documento POS.

## Pendiente de confirmar con MATIAS
- Catálogo `identity_document_id` y cómo marcar "consumidor final".
- Si `/pos` existe como ruta o se usa `/invoice` con `type_document_id: 20` (la doc se contradice).
- Precio por documento en producción.
