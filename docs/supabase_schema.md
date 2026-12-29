# Arquitectura Base: Offline-First (Room/DataStore) + Supabase

Este documento define la base inicial para respaldar el estado y la sincronización de **Tonny Planner** en Supabase **sin romper el enfoque offline-first** actual.

El SQL ejecutable vive en [schema.sql](../supabase/schema.sql).

## 1. Room / DataStore vs. Supabase

| Capa | Qué guarda | Rol |
| --- | --- | --- |
| **Room (`planner_items`)** | Tareas y hábitos (`TaskOrHabitEntity`) | Fuente de verdad local para lectura/escritura instantánea sin conexión. |
| **DataStore (`tonny_user_preferences`)** | Onboarding, perfil local, preferencias UI, XP y fecha de reseteo de hábitos | Estado local inmediato sin latencia de red. |
| **Supabase (`user_profiles`)** | Respaldo de perfil, onboarding, preferencias y estadísticas de XP | Sincronización entre dispositivos y recuperación tras reinstalar. |
| **Supabase (`calendar_items`)** | Ítems de calendario + metadatos `CalendarSyncRecord` (`local_id`, `google_event_id`, `calendar_id`, `etag`, `updated_at`, `origin`, `sync_status`, `sync_token`) | Respaldo en nube, resolución de conflictos (`etag` + `updated_at`) y tombstones (`deleted_at`). |
| **Supabase (`calendar_sync_state`)** | Cursor incremental `sync_token`, `calendar_id`, `is_enabled`, `connection_state`, `last_synced_at` | Estado de sincronización de Google Calendar por usuario. |

> **Nota:** `syncToken` es un **cursor incremental** de cambios devuelto por Google Calendar API, **no** un token de acceso OAuth ni una credencial.

## 2. Mapeo de campos existentes

| Modelo Kotlin | Campo Kotlin | Columna Supabase |
| --- | --- | --- |
| `CalendarSyncRecord` | `localId` | `calendar_items.local_id` |
| `CalendarSyncRecord` | `googleEventId` | `calendar_items.google_event_id` |
| `CalendarSyncRecord` | `calendarId` | `calendar_items.calendar_id` / `calendar_sync_state.calendar_id` |
| `CalendarSyncRecord` | `etag` | `calendar_items.etag` |
| `CalendarSyncRecord` | `updatedAt` | `calendar_items.updated_at` |
| `CalendarSyncRecord` | `origin` (`LOCAL`, `GOOGLE`) | `calendar_items.origin` |
| `CalendarSyncRecord` | `syncStatus` (`PENDING`, `SYNCED`, `CONFLICT`, `ERROR`) | `calendar_items.sync_status` |
| `CalendarSyncRecord` | `syncToken` | `calendar_items.sync_token` / `calendar_sync_state.sync_token` |
| `TaskOrHabit` | `id`, `title`, `type`, `scheduledDate`, `startTime`, `endTime`, `completed`, `completedAt`, `xpAwarded` | `local_id`, `title`, `type`, `scheduled_date`, `start_time`, `end_time`, `completed`, `completed_at`, `xp_awarded` |

## 3. Seguridad: por qué NO guardar tokens ni API keys en el APK

- Todo APK Android puede descompilarse fácilmente: cualquier secreto en `BuildConfig`, `strings.xml`, `local.properties` versionado o código fuente en texto plano se considera **público**.
- **Nunca** incluyas:
  - `service_role` key o secret key de Supabase (ignora RLS y da control total de la base de datos).
  - `client_secret` de Google OAuth.
  - Access/refresh tokens de Google en tablas públicas o en `SharedPreferences`/`DataStore` sin cifrar.
- La app cliente únicamente debe usar:
  - `SUPABASE_URL` del proyecto.
  - **Publishable key** (o `anon` key legado) protegida siempre por **RLS** estricto (`TO authenticated` + `(select auth.uid()) = user_id`).
- Para operaciones sensibles con Google Calendar API (intercambio de códigos OAuth, refresh de tokens), usa un backend o **Supabase Edge Function** con secretos almacenados en el servidor.

## 4. Adaptador desacoplado actual

Para no añadir el SDK de Supabase ni credenciales todavía, el proyecto incluye:

- `com.example.data.remote.supabase.SupabaseConfig`: contenedor de configuración vacío por defecto (`isConfigured == false`).
- `com.example.data.remote.supabase.SupabaseSyncDtos`: DTOs y mappers con los nombres existentes (`localId`, `googleEventId`, `calendarId`, `etag`, `updatedAt`, `origin`, `syncStatus`, `syncToken`).
- `com.example.data.remote.supabase.SupabaseCalendarSyncAdapter`: contrato `SupabaseCalendarCloudAdapter`, implementación `NoOpSupabaseCalendarCloudAdapter` y wrapper `SupabaseCalendarSyncRepository` que delega en un `CalendarSyncRepository` local (p. ej. `MockCalendarSyncRepository`) mientras no haya credenciales ni sesión activa.

No se ha añadido ninguna dependencia nueva en Gradle ni se ha alterado `TonnyPlannerViewModel`.

## 5. Qué debes configurar tú en el panel web de Supabase

1. **Crear el proyecto** en Supabase Dashboard (si aún no existe).
2. **Aplicar la migración SQL:** abre *SQL Editor*, pega el contenido de `supabase/schema.sql` y ejecútalo.
3. **Configurar Auth:**
   - Activa los proveedores que usarás (Email/Password y/o Google Sign-In).
   - Añade las *Redirect URLs* de Android (deep link / app scheme) cuando implementes el login real.
4. **Verificar Data API & RLS:**
   - Confirma que `user_profiles`, `calendar_items` y `calendar_sync_state` tienen **RLS enabled**.
   - Confirma que las políticas son `TO authenticated` y que `anon` no tiene acceso.
5. **Obtener URL y Publishable/Anon key:**
   - *Project Settings → API* → copia `Project URL` y la **Publishable key** (NO la `service_role` key).
   - Inyéctalas más adelante mediante `.env` (con el plugin `secrets` ya configurado en `app/build.gradle.kts`, sin commitear `.env`) o variables de CI.
