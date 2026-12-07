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

## Escena 2.1 · que no se vea hecha por IA (7 de diciembre de 2026)
Marlon: "ojalá no se viera tan IA la animación, pero me gusta ese estilo de webs". Lo que delata a la IA y lo que lo reemplaza:
| Hoy | Cambio |
|---|---|
| Destellos de 4 puntas en el brillo | Se quitan. El brillo es el reflejo de las lámparas del techo corriendo por la pintura limpia y el carro reflejado en el piso mojado |
| Burbujas redondas iguales | Grumos irregulares de espuma (varios círculos solapados) que escurren hacia abajo |
| Gotas iguales | Gotas de tamaños distintos |
| Solo chorros | Un cepillo de rodillo en el arco de espuma, que gira con el avance y sube y baja siguiendo el techo del carro |
| Techo vacío y cono de luz | Techo con lámparas de tubo; el arco de brillo es una barra de luz sin cono |
| Todo plano | Contorno a tinta en el carro, el nombre del lavadero pintado en la pared (`rotulo`) y grano de papel encima |
| Tarjetas con borde y píldoras en los eventos | Lista tipográfica: etiqueta en versalitas y una línea fina |

Sigue siendo función pura de p: la altura del cepillo es `alturaCepillo(x, p, r)` en `lib/tunel.ts`, con pruebas.

## Escena 3 · web del lavadero para sus clientes (7 de diciembre de 2026)
`web_cliente`, ruta `/[slug]` con vertical `LAVADERO`, en `components/lavadero/`. Tema `data-tema="lavadero"` (paper, petrol, ocean, aqua; EB Garamond en titulares).
1. **El túnel abre la página** (como en la landing): nombre del lavadero, titular y la escena con `rotulo` = nombre del negocio. Los cuatro capítulos hablan del lavado (espuma, enjuague, secado, brillo), no del software.
2. **Servicios**: el componente `Servicios` de la barbería, con el tema del lavadero.
3. **Reserva**: eliges un servicio y ves los horarios con `Horarios` (mismo flujo de WhatsApp que la barbería).
4. **Visítanos**: el de la barbería.

`generateStaticParams` genera ambas verticales; la página elige el componente por `negocio.vertical`. **Publicarla sigue siendo decisión aparte**: no se copia a ningún sitio.
Verificación: lint, typecheck, test y e2e (`e2e/lavadero.spec.ts` sobre el fixture `demo`: la escena monta, los servicios salen con precio, reduced motion muestra los cuatro capítulos), y la revisión a 1920 y 390 con axe en 0.

## App del cliente (Flutter, `mobile_app/lib/features/client/`)
El inicio ya es premium por la spec 023 (héroe con foto, escena "Así lo lavamos" y galería): pintar el carro sobre esas fotos chocaría. Así que el carro va donde muestra un dato real: **la tarjeta de la próxima reserva** (`ProximaReservaHero`), solo en lavaderos (`Terminos.usaVehiculos`).
- `CarroLavado(progreso:)` en `mobile_app/lib/features/client/widgets/` (tiene un solo consumidor; sube a `lavadero_core` si otra feature lo necesita), con `CustomPainter`: el mismo perfil de la escena web, a tinta, con los colores de `IdentidadVisual` (cero `Color(0x…)` nuevos).
- El estado sigue al lavado: reserva por venir → carro sucio; "Lavando ahora" → espuma, enjuague, secado y brillo según el avance (`EstadoLavado.de(progreso)`, función pura con pruebas). Sin animación propia: cambia cuando cambia el dato.
- Es decorativo para lectores de pantalla (el texto de la tarjeta ya dice el estado).
- Verificación: `flutter analyze` en 0, pruebas de `lavadero_core` y `mobile_app` en verde, y la revisión del `flutter-reviewer`.

## Escena 4 · OmniBiz, el mostrador (7 de diciembre de 2026)
**Dónde.** Sección `.mostrador` de `omnibiz-site/index.html`, a todo el ancho, justo después del hero (el POS interactivo del hero se queda). Paleta de la landing: pared lavanda suave, tinta `#1D1B2E`, mostrador blanco con frente lavanda, menta para lo cobrado y un solo rojo, el de la línea del lector.

**Qué se ve.** El mostrador de una tienda de barrio, de frente. Cuatro productos entran por la izquierda uno tras otro, se detienen sobre el vidrio del lector, la línea roja cruza su código de barras y siguen a la zona de empaque. A la derecha la impresora térmica saca el tiquete renglón a renglón (el papel sube un renglón por producto), después el total y el borde rasgado. Detrás, la estantería con un rótulo de existencias por producto: baja en el instante del escaneo. La pantallita de la caja lleva el total acumulado y la nube tachada desde el principio: todo pasa sin internet.

| Cap. | Momento | Lista de eventos |
|---|---|---|
| 0 | Café molido ($16.900) escaneado | Venta: entra a la venta en un segundo |
| 1 | Leche entera ($4.600) escaneada | Tiquete: cada producto sale impreso con su precio |
| 2 | Pan tajado ($7.200) escaneado | Inventario: el pan queda en 3 y su rótulo se marca "bajo" (círculo a lápiz rojo) |
| 3 | Panela ($3.800) escaneada; total $32.500 | Sin señal: la venta queda guardada y cifrada en el celular |

**Que no se vea IA** (escena 2.1): contorno a tinta, grano de papel, el nombre de la tienda pintado a mano en la pared (`rotulo`, "Tienda Doña Rosa"), el producto reflejado en el vidrio del lector, papel térmico con letra monoespaciada y tinta despareja, borde rasgado irregular, rótulos de estantería escritos y el círculo a lápiz trazado con el scroll. Sin destellos, sin conos de luz, sin burbujas; la lista de eventos tipográfica como en el túnel.

**Reglas.** Todo es función pura de p en `web_cliente/lib/mostrador.ts` (posición de cada producto, escaneo, línea roja, existencias, total, renglones del tiquete y capítulo). Dibujo en `lib/escena-mostrador.ts` (`montarMostrador(...).irA(p)`, global `EscenaMostrador`), con la misma inercia del túnel; el grano de papel pasa a `lib/grano.ts` para no copiarlo. Reduced motion: p = 1 (productos empacados, tiquete completo), sección sin sticky y los cuatro eventos visibles.

**Casos borde.** p fuera de 0..1 se satura. Nunca hay dos productos sobre el lector. Al subir el scroll el producto vuelve, la existencia sube y el papel se recoge. En 390 px el encuadre recorta desde el lector hasta la caja y el texto va abajo con velo; en 1920 el texto va a la izquierda.

**Cómo se verifica.** `tests/mostrador.test.ts`; lint, typecheck, test y e2e de `web_cliente` en CI; en la landing, capturas a 1920 y 390 en las cuatro fases, reduced motion y axe en 0.
