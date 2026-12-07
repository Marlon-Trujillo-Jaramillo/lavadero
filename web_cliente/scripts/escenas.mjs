// Genera lo que las landings HTML necesitan para usar las escenas (spec 028), sin copiar el dibujo:
//   escenas/escena-oficio.js   bundle IIFE (global EscenaOficio.montarOficio)
//   escenas/escena-tunel.js    bundle IIFE (global EscenaTunel.montarTunel)
//   escenas/escena-mostrador.js  bundle IIFE (global EscenaMostrador.montarMostrador)
//   escenas/maquina.svg, escenas/navaja.svg, escenas/tijeras.svg   las herramientas, en SVG estático
// Uso: npm run escenas. La salida no se versiona: se copia a cada landing al publicar.
import { build } from 'esbuild';
import { mkdir, writeFile, rm } from 'node:fs/promises';
import { join, dirname } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const raiz = join(dirname(fileURLToPath(import.meta.url)), '..');
const salida = join(raiz, 'escenas');
await mkdir(salida, { recursive: true });

for (const [archivo, global] of [
  ['escena-oficio', 'EscenaOficio'],
  ['escena-tunel', 'EscenaTunel'],
  ['escena-mostrador', 'EscenaMostrador'],
]) {
  await build({
    entryPoints: [join(raiz, `lib/${archivo}.ts`)],
    bundle: true,
    format: 'iife',
    globalName: global,
    minify: true,
    target: 'es2019',
    outfile: join(salida, `${archivo}.js`),
    logLevel: 'warning',
  });
}

// Las herramientas se dibujan en React (Herramientas.tsx); aquí se renderizan una vez a SVG.
// Dentro del proyecto, para que Node resuelva react y react-dom (quedan externos al bundle).
const temporal = join(raiz, 'node_modules/.cache', `herramientas-${process.pid}.mjs`);
await mkdir(dirname(temporal), { recursive: true });
await build({
  stdin: {
    contents: `
      import { renderToStaticMarkup } from 'react-dom/server';
      import { Maquina, Navaja, Tijeras } from './components/barberia/Herramientas';
      export const svgs = {
        maquina: renderToStaticMarkup(<Maquina />),
        navaja: renderToStaticMarkup(<Navaja />),
        tijeras: renderToStaticMarkup(<Tijeras />),
      };`,
    loader: 'tsx',
    resolveDir: raiz,
  },
  bundle: true,
  platform: 'node',
  format: 'esm',
  packages: 'external',
  jsx: 'automatic',
  outfile: temporal,
  logLevel: 'warning',
});
const { svgs } = await import(pathToFileURL(temporal).href);
await rm(temporal);
for (const [nombre, svg] of Object.entries(svgs)) {
  await writeFile(join(salida, `${nombre}.svg`), svg.replace('<svg', '<svg xmlns="http://www.w3.org/2000/svg"'));
}
console.log(`Escenas listas en ${salida}`);
