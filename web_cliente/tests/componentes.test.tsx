import { readFileSync } from 'node:fs';
import { render, screen } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import { Landing } from '@/components/Landing';
import { TarjetaServicio } from '@/components/TarjetaServicio';
import { parsearNegocio } from '@/lib/negocio';

const negocio = (n: string) => parsearNegocio(JSON.parse(readFileSync(`fixtures/${n}.json`, 'utf8')));

describe('TarjetaServicio', () => {
  it('muestra nombre, duración y precio', () => {
    const s = negocio('demo-barberia').servicios[1]!;
    render(<TarjetaServicio servicio={s} foto="/x.jpg" />);
    expect(screen.getByRole('heading', { name: 'Fade' })).toBeInTheDocument();
    expect(screen.getByText('40 min')).toBeInTheDocument();
    expect(screen.getByText(/30\.000/)).toBeInTheDocument();
  });
});

describe('Landing', () => {
  it('elige el tema por vertical', () => {
    const { container, rerender } = render(<Landing negocio={negocio('demo-barberia')} />);
    expect(container.firstElementChild).toHaveAttribute('data-vertical', 'BARBERIA');
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Tu silla te espera');
    rerender(<Landing negocio={negocio('demo')} />);
    expect(container.firstElementChild).toHaveAttribute('data-vertical', 'LAVADERO');
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Brillo de agencia');
  });
});
