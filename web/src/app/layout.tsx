import type { Metadata, Viewport } from 'next'
import './globals.css'
import { SwRegister } from '@/components/SwRegister'

export const metadata: Metadata = {
  title: 'Chispa — Tutor de Idiomas',
  description: 'Pratique idiomas com correção, roast calibrado e desafio usando Qwen e Supabase.',
  manifest: '/manifest.json',
}

export const viewport: Viewport = {
  themeColor: '#F97316',
}

export default function RootLayout({ children }: { children: React.ReactNode }) {
  return (
    <html lang="pt-BR">
      <body className="min-h-screen antialiased">
        <SwRegister />
        {children}
      </body>
    </html>
  )
}
