import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';

const RUTA = '/navaja-barber-studio/';
const tamanos = [
  { nombre: '1920', width: 1920, height: 1080 },
  { nombre: '390', width: 390, height: 844 },
];

/** Recorre la página para que los bloques que entran con el scroll queden visibles. */
async function recorrer(page: Page) {
  const alto = await page.evaluate(() => document.documentElement.scrollHeight);
  for (let y = 0; y < alto; y += 700) {
    await page.evaluate((v) => window.scrollTo(0, v), y);
    await page.waitForTimeout(40);
  }
  await page.evaluate(() => window.scrollTo(0, 0));
  await page.waitForTimeout(1500);
}

for (const t of tamanos) {
  test.describe(`a ${t.nombre}px`, () => {
    test.use({ viewport: { width: t.width, height: t.height } });

    test('título, servicios con precio y axe', async ({ page }) => {
      await page.goto(RUTA);
      await expect(page).toHaveTitle('Navaja Barber Studio');
      await expect(page.locator('html')).toHaveAttribute('lang', 'es');
      await expect(page.getByRole('heading', { level: 1 })).toContainText('El arte del corte');
      const tarjetas = page.locator('#servicios article');
      await expect(tarjetas).toHaveCount(6);
      for (const tarjeta of await tarjetas.all()) await expect(tarjeta).toContainText(/\$\s?[\d.]+/);
      await expect(page.getByRole('link', { name: 'Cómo llegar' })).toHaveAttribute('href', /google\.com\/maps/);
      await recorrer(page);
      const r = await new AxeBuilder({ page }).analyze();
      expect(r.violations).toEqual([]);
    });

    test('Arma tu corte: total, antes y después, horarios y WhatsApp', async ({ page }) => {
      await page.goto(RUTA);
      const seccion = page.locator('#arma-tu-corte');
      await seccion.scrollIntoViewIfNeeded();
      const total = page.getByTestId('total');
      await expect(total).toContainText('25.000');

      await page.getByRole('radio', { name: 'Medio', exact: true }).check();
      await expect(total).toContainText('30.000');
      await page.getByRole('radio', { name: 'Perfilada', exact: true }).check();
      // Fade + barba se reemplaza por "Corte + barba".
      await expect(total).toContainText('40.000');
      await expect(page.getByTestId('duracion')).toHaveText('50 min');
      await expect(seccion.getByText('Fade medio + barba perfilada')).toBeVisible();

      const control = page.getByRole('slider', { name: 'Comparar antes y después' });
      await expect(control).toHaveAttribute('aria-valuenow', '50');
      // Al marcar los radios la página baja hasta el panel y, a 390px, el slider puede quedar
      // con el centro por encima de la pantalla; el mouse.down caería fuera y no se arrastra nada.
      await control.scrollIntoViewIfNeeded();
      const caja = (await control.boundingBox())!;
      await page.mouse.move(caja.x + caja.width * 0.5, caja.y + caja.height * 0.5);
      await page.mouse.down();
      await page.mouse.move(caja.x + caja.width * 0.85, caja.y + caja.height * 0.5, { steps: 6 });
      await page.mouse.up();
      expect(Number(await control.getAttribute('aria-valuenow'))).toBeGreaterThan(75);
      await control.press('ArrowLeft');
      expect(Number(await control.getAttribute('aria-valuenow'))).toBeLessThan(85);

      await page.getByRole('button', { name: 'Ver horarios' }).click();
      const horas = page.locator('#horarios-libres').getByRole('group', { name: 'Hora' });
      await expect(horas.getByRole('button')).toHaveCount(6);
      await horas.getByRole('button', { name: '10:00' }).click();
      const cta = page.getByRole('link', { name: 'Reservar por WhatsApp' });
      const href = (await cta.getAttribute('href'))!;
      expect(href).toMatch(/^https:\/\/wa\.me\/573233075596\?text=/);
      expect(decodeURIComponent(href.split('?text=')[1]!)).toMatch(
        /^Hola, quiero reservar Fade medio \+ barba perfilada el \S+ \d{1,2} \S+ a las 10:00 en Navaja Barber Studio$/,
      );
    });
  });
}

test.describe('reduced motion', () => {
  test.use({ reducedMotion: 'reduce', viewport: { width: 1920, height: 1080 } });

  test('corte terminado quieto, los 4 capítulos en lista y axe', async ({ page }) => {
    await page.goto(RUTA);
    await expect(page.locator('video')).toHaveCount(0);
    await expect(page.locator('#el-fade li')).toHaveCount(4);
    for (const titulo of ['Marcamos la línea', 'Degradado a máquina', 'Detalle a navaja', 'Tu estilo, listo']) {
      await expect(page.getByRole('heading', { name: titulo })).toBeVisible();
    }
    const r = await new AxeBuilder({ page }).analyze();
    expect(r.violations).toEqual([]);
  });
});

test('portada lista los negocios de las dos verticales', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('link', { name: 'Navaja Barber Studio' })).toHaveAttribute('href', RUTA);
  await expect(page.getByRole('link', { name: 'Lavadero Brillo Express' })).toHaveAttribute('href', '/lavadero-brillo-express/');
});
