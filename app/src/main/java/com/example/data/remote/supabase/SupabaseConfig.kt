package com.example.data.remote.supabase

import com.example.BuildConfig

/**
 * Runtime configuration for Supabase cloud backup and authentication.
 *
 * Values are read from [BuildConfig], populated by the Secrets Gradle Plugin from your
 * untracked local `.env` (or `.env.example` empty defaults). Never commit real keys or
 * use `service_role` in a client APK.
 */
data class SupabaseConfig(
    val projectUrl: String = "",
    val publishableKey: String = ""
) {
    val normalizedUrl: String
        get() = projectUrl.trim().trimEnd('/')

    val isConfigured: Boolean
        get() = normalizedUrl.isNotBlank() && publishableKey.isNotBlank()

    companion object {
        const val AUTH_CALLBACK_SCHEME = "tonnyplanner"
        const val AUTH_CALLBACK_HOST = "auth"
        const val AUTH_CALLBACK_PATH = "/callback"
        const val AUTH_REDIRECT_URL = "$AUTH_CALLBACK_SCHEME://$AUTH_CALLBACK_HOST$AUTH_CALLBACK_PATH"

        fun fromBuildConfig(): SupabaseConfig = SupabaseConfig(
            projectUrl = BuildConfig.SUPABASE_URL.trim(),
            publishableKey = BuildConfig.SUPABASE_ANON_KEY.trim()
        )
    }
}
