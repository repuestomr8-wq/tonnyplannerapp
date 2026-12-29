package com.example.data.remote.supabase

/**
 * Runtime configuration for Supabase cloud backup.
 *
 * Intentionally left empty by default: never commit real project URLs, anon/publishable keys,
 * service_role keys, or OAuth secrets inside source code or the APK.
 *
 * When enabling real sync later, inject [projectUrl] and [publishableKey] (never service_role)
 * through CI/local `.env` configuration and keep privileged OAuth token exchange on a backend or
 * Supabase Edge Function.
 */
data class SupabaseConfig(
    val projectUrl: String = "",
    val publishableKey: String = ""
) {
    val isConfigured: Boolean
        get() = projectUrl.isNotBlank() && publishableKey.isNotBlank()
}
