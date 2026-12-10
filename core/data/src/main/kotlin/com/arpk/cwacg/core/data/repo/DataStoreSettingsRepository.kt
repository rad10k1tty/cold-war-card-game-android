package com.arpk.cwacg.core.data.repo

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.arpk.cwacg.core.domain.Settings
import com.arpk.cwacg.core.domain.SettingsRepository
import com.arpk.cwacg.core.model.Language
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    private val store: DataStore<Preferences>,
) : SettingsRepository {

    private object Keys {
        val language = stringPreferencesKey("language")
        val firstLaunch = booleanPreferencesKey("first_launch_done")
        val sound = booleanPreferencesKey("sound")
        val music = booleanPreferencesKey("music")
        val reducedMotion = booleanPreferencesKey("reduced_motion")
        val hotseatPrivacy = booleanPreferencesKey("hotseat_privacy")
        val confirmPass = booleanPreferencesKey("confirm_pass")
        val tutorialHints = booleanPreferencesKey("tutorial_hints")
    }

    override val settings: Flow<Settings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            Settings(
                language = Language.fromTag(p[Keys.language]),
                firstLaunchDone = p[Keys.firstLaunch] ?: false,
                soundEnabled = p[Keys.sound] ?: false,
                musicEnabled = p[Keys.music] ?: false,
                reducedMotion = p[Keys.reducedMotion] ?: false,
                hotseatPrivacy = p[Keys.hotseatPrivacy] ?: true,
                confirmPass = p[Keys.confirmPass] ?: true,
                tutorialHints = p[Keys.tutorialHints] ?: true,
            )
        }

    override suspend fun setLanguage(language: Language) { store.edit { it[Keys.language] = language.tag } }
    override suspend fun setFirstLaunchDone() { store.edit { it[Keys.firstLaunch] = true } }
    override suspend fun setSound(enabled: Boolean) { store.edit { it[Keys.sound] = enabled } }
    override suspend fun setMusic(enabled: Boolean) { store.edit { it[Keys.music] = enabled } }
    override suspend fun setReducedMotion(enabled: Boolean) { store.edit { it[Keys.reducedMotion] = enabled } }
    override suspend fun setHotseatPrivacy(enabled: Boolean) { store.edit { it[Keys.hotseatPrivacy] = enabled } }
    override suspend fun setConfirmPass(enabled: Boolean) { store.edit { it[Keys.confirmPass] = enabled } }
    override suspend fun setTutorialHints(enabled: Boolean) { store.edit { it[Keys.tutorialHints] = enabled } }
}
