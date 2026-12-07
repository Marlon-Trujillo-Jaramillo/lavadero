# Spec 028 · Escenas ilustradas ligadas al scroll en las demás landings

6 de diciembre de 2026 · extiende la spec 027 (web de Navaja Barber Studio) a las otras cuatro páginas.

## Por qué
A Marlon le gustó la web de la barbería con ilustración propia ligada al scroll ("me gustó todo") y pidió lo mismo en las demás landings: Navaja (software), Lavadero (software), OmniBiz y la web cliente del lavadero.

## Reglas comunes (las de la spec 027)
- Nada se mueve solo: cada movimiento depende del scroll, con inercia. Sin loops nuevos.
- Ilustración propia en SVG y canvas, nada de video de stock. Paleta de cada producto.
- Con `prefers-reduced-motion`, el estado final quieto y el texto completo.
- axe sin violaciones; revisión a 1920 y 390 px.
- **Una escena, un módulo.** El dibujo vive en un módulo sin framework (`web_cliente/lib/escena-*.ts`). La web en Next lo usa directamente, y las landings HTML usan un bundle IIFE que genera `npm run escenas` (esbuild). Así no hay dos copias del mismo dibujo.

## Las cuatro escenas
1. **Navaja (software), `navaja-site/index.html`.** Sección fija después del hero: "Tú cortas, Navaja contesta". La nuca de la spec 027 se va cortando con el scroll mientras al lado llegan mensajes de WhatsApp que Navaja contesta y agenda, sincronizados con las fases del corte. Al terminar el fade, la agenda ya está llena.
2. **Lavadero (software), `lavadero-site/index.html`.** Un carro de perfil que avanza por el túnel con el scroll: espuma, enjuague a presión, secado con microfibra y brillo final. Cada fase acompaña una función (agenda, utilidad, inventario, clientes).
3. **Web cliente del lavadero, vertical LAVADERO en `web_cliente`.** La misma escena del carro en la página de cada lavadero, con sus servicios reales. Hoy no se publica: publicarla es decisión aparte.
4. **OmniBiz, `omnibiz-site/index.html`.** Mostrador: un producto pasa por el lector, la línea roja lo escanea, el tiquete se imprime renglón a renglón, el total aparece y el inventario baja en vivo. Sin señal sigue funcionando (icono de nube tachada).

## Orden
Uno por sesión, en el orden de la lista: Navaja reutiliza la escena de la nuca; el carro se dibuja una vez y sirve para el 2 y el 3; OmniBiz va al final.

## Cómo se verifica
- `web_cliente`: lint, typecheck, test y e2e en verde.
- Cada landing: revisión en el navegador a 1920 y 390 px recorriendo el scroll, más axe con `@axe-core/playwright` sobre la página servida en local.

## Escena 2 · detalle (7 de diciembre de 2026)
**Dónde.** Sección `.tunel` de `lavadero-site/index.html`, a todo el ancho, entre el bloque partido (hero y funciones) y la franja de cierre. Fondo petróleo; carro océano, espuma papel, agua y luz aqua, mugre ámbar apagado.

**Qué se ve.** La cámara sigue al carro de perfil (queda fijo en pantalla y el túnel pasa por detrás). Cuatro arcos en fila; cada punto del carro cambia de estado cuando lo cruza (el frente primero):
| Fase | Arco | Lo que le pasa al carro | Función del panel |
|---|---|---|---|
| 0 | Espuma | la espuma tapa la mugre | Agenda: el Mazda de Juan Martínez entra a su cupo de las 10:00 |
| 1 | Enjuague a presión | chorros quitan la espuma, quedan gotas | Utilidad: Lavado completo cobrado, +$45.000 |
| 2 | Secado (cortinas de microfibra) | las tiras se arrastran sobre la carrocería y quitan las gotas | Inventario: bajan shampoo y microfibras; aviso de stock bajo |
| 3 | Brillo | la luz del arco barre la carrocería, destellos | Clientes: Juan, 5.ª visita, queda como frecuente |

**Reglas.** Todo es función pura de p (0..1) en `web_cliente/lib/tunel.ts`; la partícula que cae, la rueda que gira y la tira que se dobla dependen de p, no del reloj. Dibujo en `lib/escena-tunel.ts` (`montarTunel(...).irA(p)`, misma inercia que el oficio). `npm run escenas` genera también `escenas/escena-tunel.js` (global `EscenaTunel`). Reduced motion: carro limpio y estacionado (p = 1), sección sin sticky y los cuatro eventos visibles.

**Casos borde.** p fuera de 0..1 se satura. Al subir el scroll el lavado se deshace igual. En 390 px el carro ocupa ~85 % del ancho arriba y el texto va abajo con velo; en 1920 el texto va a la izquierda y el carro a la derecha.

**Cómo se verifica.** `tests/tunel.test.ts` (capítulos, estados por punto del carro, p = 0 sucio y p = 1 limpio, perfil del techo), lint/typecheck/test de `web_cliente`, y en la landing: capturas a 1920 y 390 en cada fase, reduced motion y axe en 0.
