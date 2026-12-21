import { createClient } from '@supabase/supabase-js'
import { NextResponse } from 'next/server'

type AuthResult =
  | { ok: true; userId: string }
  | { ok: false; response: NextResponse }

function isAllowedSupabaseUrl(value: string): boolean {
  try {
    const url = new URL(value)
    return (
      url.protocol === 'https:' ||
      (url.protocol === 'http:' &&
        ['localhost', '127.0.0.1', '[::1]'].includes(url.hostname))
    )
  } catch {
    return false
  }
}

export async function requireSupabaseUser(request: Request): Promise<AuthResult> {
  const authorization = request.headers.get('authorization') ?? ''
  const token = /^Bearer\s+(\S+)$/i.exec(authorization)?.[1]
  if (!token) {
    return {
      ok: false,
      response: NextResponse.json(
        { error: 'Entre na sua conta para usar este serviço.' },
        { status: 401 },
      ),
    }
  }

  const supabaseUrl = process.env.NEXT_PUBLIC_SUPABASE_URL?.trim() ?? ''
  const supabaseAnonKey = process.env.NEXT_PUBLIC_SUPABASE_ANON_KEY?.trim() ?? ''
  if (
    !isAllowedSupabaseUrl(supabaseUrl) ||
    !supabaseAnonKey ||
    supabaseAnonKey.startsWith('YOUR_')
  ) {
    console.error('[auth] Supabase server verification is not configured')
    return {
      ok: false,
      response: NextResponse.json(
        { error: 'A autenticação do serviço não está configurada.' },
        { status: 503 },
      ),
    }
  }

  const client = createClient(supabaseUrl, supabaseAnonKey, {
    auth: {
      autoRefreshToken: false,
      detectSessionInUrl: false,
      persistSession: false,
    },
  })

  try {
    const { data, error } = await client.auth.getUser(token)
    if (error) {
      if (error.status === 401 || error.status === 403) {
        return {
          ok: false,
          response: NextResponse.json(
            { error: 'Sua sessão expirou. Entre novamente.' },
            { status: 401 },
          ),
        }
      }

      console.error(`[auth] Supabase user verification returned HTTP ${error.status}`)
      return {
        ok: false,
        response: NextResponse.json(
          { error: 'Não foi possível verificar sua sessão.' },
          { status: 503 },
        ),
      }
    }

    if (!data.user) {
      return {
        ok: false,
        response: NextResponse.json(
          { error: 'Sua sessão expirou. Entre novamente.' },
          { status: 401 },
        ),
      }
    }

    return { ok: true, userId: data.user.id }
  } catch (error) {
    console.error('[auth] Supabase user verification failed', error)
    return {
      ok: false,
      response: NextResponse.json(
        { error: 'Não foi possível verificar sua sessão.' },
        { status: 503 },
      ),
    }
  }
}
