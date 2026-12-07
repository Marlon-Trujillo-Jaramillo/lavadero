import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';

const RUTA = '/lavadero-brillo-express/';
const tamanos = [
  { nombre: '1920', width: 1920, height: 1080 },
  { nombre: '390', width: 390, height: 844 },
];
const PASOS = ['Espuma activa', 'Enjuague a presión', 'Secado con microfibra', 'Brillo final'];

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
  test.describe(`lavadero a ${t.nombre}px`, () => {
    test.use({ viewport: { width: t.width, height: t.height } });

    test('el túnel abre la página, servicios con precio y axe', async ({ page }) => {
      await page.goto(RUTA);
      await expect(page).toHaveTitle('Lavadero Brillo Express');
      await expect(page.getByRole('heading', { level: 1 })).toHaveText('Entra con barro. Sale brillando.');
      await expect(page.locator('main canvas')).toHaveCount(1);
      const tarjetas = page.locator('#servicios article');
      await expect(tarjetas).toHaveCount(4);
      for (const tarjeta of await tarjetas.all()) await expect(tarjeta).toContainText(/\$\s?[\d.]+/);
      await recorrer(page);
      const r = await new AxeBuilder({ page }).analyze();
      expect(r.violations).toEqual([]);
    });

    test('el paso cambia con el scroll', async ({ page }) => {
      await page.goto(RUTA);
      const activo = page.locator('li[data-activo="true"] h2');
      await expect(activo).toHaveText(PASOS[0]!);
      await page.evaluate(() => window.scrollTo(0, document.querySelector('main section')!.scrollHeight - innerHeight));
      await expect(activo).toHaveText(PASOS[3]!, { timeout: 5000 });
    });

    test('reserva: servicio, horarios y WhatsApp', async ({ page }) => {
      await page.goto(RUTA);
      await page.locator('#reserva').scrollIntoViewIfNeeded();
      await page.getByRole('radio', { name: /Lavado completo/ }).check();
      await page.getByRole('button', { name: 'Ver horarios' }).click();
      const horas = page.locator('#horarios-libres').getByRole('group', { name: 'Hora' });
      await horas.getByRole('button', { name: '10:00' }).click();
      const href = (await page.getByRole('link', { name: 'Reservar por WhatsApp' }).getAttribute('href'))!;
      expect(decodeURIComponent(href.split('?text=')[1]!)).toMatch(
        /^Hola, quiero reservar Lavado completo el \S+ \d{1,2} \S+ a las 10:00 en Lavadero Brillo Express$/,
      );
    });
  });
}

test.describe('lavadero con reduced motion', () => {
  test.use({ reducedMotion: 'reduce', viewport: { width: 390, height: 844 } });

  test('carro limpio y quieto, los 4 pasos visibles y axe', async ({ page }) => {
    await page.goto(RUTA);
    for (const paso of PASOS) await expect(page.getByRole('heading', { name: paso })).toBeVisible();
    const r = await new AxeBuilder({ page }).analyze();
    expect(r.violations).toEqual([]);
  });
});
