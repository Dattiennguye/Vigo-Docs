package com.vigo.docs.data.repo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vigo.docs.domain.model.AppSettings
import com.vigo.docs.domain.model.MotionPreference
import com.vigo.docs.domain.model.ThemeMode
import com.vigo.docs.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
) : SettingsRepository {
    private val store = context.settingsStore

    override val settings: Flow<AppSettings> = store.data.map { p ->
        AppSettings(
            theme = runCatching { ThemeMode.valueOf(p[THEME] ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM),
            onboardingDone = p[ONBOARDING] ?: false,
            pdfNightMode = p[NIGHT] ?: false,
            motion = runCatching { MotionPreference.valueOf(p[MOTION] ?: "AUTO") }.getOrDefault(MotionPreference.AUTO),
        )
    }

    override suspend fun setTheme(mode: ThemeMode) { store.edit { it[THEME] = mode.name } }
    override suspend fun setOnboardingDone(done: Boolean) { store.edit { it[ONBOARDING] = done } }
    override suspend fun setPdfNightMode(enabled: Boolean) { store.edit { it[NIGHT] = enabled } }
    override suspend fun setMotion(pref: MotionPreference) { store.edit { it[MOTION] = pref.name } }

    private companion object {
        val THEME = stringPreferencesKey("theme")
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val NIGHT = booleanPreferencesKey("pdf_night")
        val MOTION = stringPreferencesKey("motion")
    }
}
