# Spec 023 · Paleta Grafito y app del cliente premium

5 de diciembre de 2026 · pedido de Marlon en la sesión del paso 5 del plan de barberías. Ajusta la spec 019 (identidad Navaja).

## Por qué
1. **Se lee mal.** Navaja (spec 019) quedó toda en marrones: fondo negro cálido, tarjetas café, bordes café y texto crema. Marlon: "siento que hay demasiado café, los colores se me dificulta mucho leer".
2. **El cliente esperaba algo premium:** fotos, secciones que cambian al bajar "como si fuera un video", cosas que reaccionan al mouse y al dedo. Hoy el inicio del cliente es una lista de tarjetas sobre un degradado.

## Decidido por Marlon (5 dic)
- **Grafito + dorado de acento.** Superficies grises neutras, texto blanco, y el dorado SOLO en el botón principal, precios, cifras clave e íconos activos.
- **Primero la app Flutter del cliente** (`mobile_app`, celular y web). La web React (spec 020) usa la misma paleta en la próxima sesión.

## Paleta Grafito (reemplaza los valores de `NavajaColors`)
| Rol | Antes | Ahora |
|---|---|---|
| Fondo | `#0E0D0B` | `#0B0B0C` |
| Superficie | `#17150F` | `#131315` |
| Tarjeta | `#211E17` | `#1A1A1D` |
| Borde | `#3A3222` | `#2C2C31` |
| Borde fuerte | `#6B5D3F` | `#4A4A52` |
| Texto | `#EDE6D8` | `#FFFFFF` |
| Texto secundario | `#B5AC9B` | `#A8A8B0` |
| Dorado (acento) | `#D4AF6A` | `#E3B95C` |
| CTA | `#E2C285 → #B08A45` | `#F0CD7A → #C99A3E`, texto `#111111` |
| Héroe profundo | cafés | `#1F1F23 → #131315 → #0B0B0C` |
| Contenedor del acento | `#332B18` | `#2A2414` (solo chips/selección) |

- Los semánticos y contenedores se revisan contra las superficies nuevas: todo par texto/fondo ≥ 4.5:1 (prueba de contraste existente).
- Donde hoy el dorado pinta títulos, bordes o fondos de tarjetas, pasa a texto blanco y borde neutro. El dorado queda para lo que se toca o se cobra.
- El lavadero ("Agua fresca") no cambia.

## Inicio del cliente premium (`mobile_app`, ambas verticales)
Mismo contenido de hoy (próxima reserva, servicios, reservar), con otra piel y movimiento:
1. **Héroe con foto a sangre:** foto del negocio de ejemplo con parallax (se mueve más lento que el scroll y hace zoom suave al bajar), velo oscuro para que el texto pase AA, título grande (Bebas en la barbería) y botón Reservar. Con mouse, la foto se desplaza unos píxeles siguiendo el puntero.
2. **Escena que avanza con el scroll ("como un video"):** una sección fija mientras se baja (~3 pantallas de recorrido) donde 4 fotos se funden una en otra con zoom lento y un texto por foto ("El corte", "El fade", "La barba", "Toalla caliente"; en lavadero, sus equivalentes). El avance lo da el scroll, no un temporizador: si el usuario sube, retrocede.
3. **Servicios como tarjetas con foto:** se inclinan en 3D siguiendo el mouse (y el dedo al mantener presionado) con un brillo que sigue el puntero; al tocar se hunden levemente. Entran escalonadas al aparecer.
4. **Carrusel de trabajos/galería:** desliza horizontal con imán; la tarjeta centrada crece y las de los lados se atenúan.
5. Los barberos (spec 022) aparecen como fila de retratos con iniciales cuando no hay foto.

## Fotos
- Fotos libres de uso comercial sin atribución obligatoria (licencia Unsplash o Pexels), 6–8 por vertical, guardadas en `mobile_app/assets/verticales/<vertical>/` a ≤ 1600 px de ancho y ≤ 250 KB cada una. Origen y licencia en `ORIGEN.md` de esa carpeta.
- Sin red en tiempo de ejecución: son assets de la app.
- Con "reducir movimiento" o sin fotos para una vertical, se ve el héroe con degradado y las fotos fijas.

## Reglas de movimiento (heredan las de la 019)
- Todo ligado al scroll lee la posición del `ScrollController`/sliver y transforma con `Transform`/`Opacity` en `RepaintBoundary`; nada de `setState` de pantalla completa por cuadro.
- Solo `transform` y `opacity`; 60 fps en un Android de gama media; perfilado con DevTools.
- `MediaQuery.disableAnimations` apaga el parallax, la inclinación y la escena (se muestra la primera foto y los textos como lista).
- Sin paquetes nuevos.

## No metas
- Cambiar las pantallas del panel (`admin_web`) más allá de la paleta.
- Video real (archivos .mp4): la sensación de video sale de la secuencia de fotos.

## Cómo se verifica
- `contraste_test.dart` y `identidad_visual_test.dart` actualizados y en verde; prueba que ninguna superficie de Navaja tenga tono cálido (saturación ≤ 6 %).
- Pruebas de widget: el inicio del cliente arma héroe, escena y servicios; con `disableAnimations` no anima.
- `flutter analyze` 0 y `flutter test` en verde en las tres librerías.
- Navegador a 1920 y 390 px: capturas del inicio en barbería y lavadero, bajando por la escena (antes/después); perfil de scroll sin cuadros perdidos.
