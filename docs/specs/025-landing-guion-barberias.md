# Spec 025 · Landing y guion de venta para barberías

5 de diciembre de 2026 · paso 6 del plan de barberías (`Desktop/Proyectos/Nuevas aplicaciones - análisis de nichos.md`).

## Qué es
Una página que le vende **Navaja** (la cara de barbería del motor de citas) al **dueño** de la barbería, y un guion para los primeros 10 contactos. No es la web del cliente final (esa es la spec 020).

## Reglas
- Solo promete lo que ya funciona: asistente de WhatsApp con IA que agenda, agenda con cupos, avisos por WhatsApp desde la agenda, clientes que vuelven y que no, insumos por servicio, gastos y utilidad, promociones por horario y cupón, y factura electrónica DIAN. **Comisiones por barbero** aparecen como "próximamente" (paso 5). No se mencionan membresías.
- Sin precio publicado: primer mes gratis y precio fijo en pesos que se acuerda. No se compara con cifras de la competencia que no publican.
- Identidad Navaja (spec 019): fondo `#0E0D0B`, latón `#D4AF6A`, texto `#EDE6D8`, Bebas Neue + Plus Jakarta Sans. Siempre oscura.
- Un solo archivo HTML estático, sin build. Movimiento con `IntersectionObserver` y CSS; todo se ve igual (sin animación) con "reducir movimiento".
- Enlaza a la demo publicada: `lavadero-demo/barberia/` con `demo@barberia.app` / `BarberiaDemo2026`.

## Dónde
- Página: proyecto aparte (decisión de Marlon, 5 dic: más limpio que mezclarla con el lavadero). Código en `~/Desarrollo/navaja-landing`, repo `navaja-site`, publicada en https://marlon-trujillo-jaramillo.github.io/navaja-site/
- Guion: `Desktop/Proyectos/Clientes potenciales/03 - Barberías (guion de venta).md`.

## Cómo se verifica
- Navegador a 1920 y 390 px: sin desborde horizontal, sin errores en consola, textos legibles.
- Contraste de los pares de texto ≥ 4.5:1 (los de la spec 019).
- Todos los enlaces apuntan a algo que existe (demo con 200).
