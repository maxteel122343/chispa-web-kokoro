package com.example.data.remote

/**
 * Thrown when an authenticated Chispa proxy endpoint (`/api/chat` or `/api/tts`)
 * cannot proceed because there is no active Supabase session token or the server returned 401.
 */
class SupabaseSessionRequiredException(
    message: String = "Entre na sua conta para usar a IA e a voz Kokoro.",
) : IllegalStateException(message)
