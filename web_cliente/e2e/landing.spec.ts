import AxeBuilder from '@axe-core/playwright';
import { expect, test } from '@playwright/test';

const tamanos = [
  { nombre: '1920', width: 1920, height: 1080 },
  { nombre: '390', width: 390, height: 844 },
];

for (const t of tamanos) {
  test(`barbería a ${t.nombre}px: título, 6 servicios con precio y axe`, async ({ page }) => {
    await page.setViewportSize({ width: t.width, height: t.height });
    await page.goto('/demo-barberia/');
    await expect(page).toHaveTitle('Navaja Barber Studio');
    await expect(page.locator('html')).toHaveAttribute('lang', 'es');
    const tarjetas = page.locator('#servicios article');
    await expect(tarjetas).toHaveCount(6);
    for (const tarjeta of await tarjetas.all()) {
      await expect(tarjeta).toContainText(/\$\s?[\d.]+/);
    }
    await expect(page.getByRole('link', { name: 'Cómo llegar' })).toHaveAttribute('href', /google\.com\/maps/);
    const r = await new AxeBuilder({ page }).analyze();
    expect(r.violations).toEqual([]);
  });
}

test('lavadero: título, 4 servicios y axe', async ({ page }) => {
  await page.goto('/demo/');
  await expect(page).toHaveTitle('Lavadero Brillo Express');
  await expect(page.locator('#servicios article')).toHaveCount(4);
  const r = await new AxeBuilder({ page }).analyze();
  expect(r.violations).toEqual([]);
});

test('portada lista los negocios', async ({ page }) => {
  await page.goto('/');
  await expect(page.getByRole('link', { name: 'Navaja Barber Studio' })).toBeVisible();
});
