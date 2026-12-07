import type { Metadata } from 'next';
import { Cormorant_Garamond } from 'next/font/google';
import localFont from 'next/font/local';
import './globals.css';

const bebas = localFont({
  src: './fuentes/BebasNeue-Regular.ttf',
  weight: '400',
  variable: '--fuente-bebas',
  display: 'swap',
});

const cormorant = Cormorant_Garamond({
  subsets: ['latin'],
  weight: ['400', '500', '600'],
  style: ['normal', 'italic'],
  variable: '--fuente-serif',
  display: 'swap',
});

const jakarta = localFont({
  src: [
    { path: './fuentes/PlusJakartaSans-Regular.ttf', weight: '400' },
    { path: './fuentes/PlusJakartaSans-Medium.ttf', weight: '500' },
    { path: './fuentes/PlusJakartaSans-SemiBold.ttf', weight: '600' },
    { path: './fuentes/PlusJakartaSans-Bold.ttf', weight: '700' },
  ],
  variable: '--fuente-jakarta',
  display: 'swap',
});

export const metadata: Metadata = {
  title: 'Negocios',
  description: 'Páginas públicas de negocios hechas con Lavadero.',
};

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="es" className={`${bebas.variable} ${jakarta.variable} ${cormorant.variable}`}>
      <body>{children}</body>
    </html>
  );
}
