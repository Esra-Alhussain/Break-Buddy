package com.example.breakbuddy.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// One small settings file on the phone, named "settings".
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** Saves and reads the user's settings. Reading gives a Flow: it updates by itself when something changes. */
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    private object Keys {
        val FOCUS = intPreferencesKey("focus_minutes")
        val SHORT_BREAK = intPreferencesKey("short_break_minutes")
        val LONG_BREAK = intPreferencesKey("long_break_minutes")
        val LONG_EVERY = intPreferencesKey("long_break_every")
        val GOAL = intPreferencesKey("daily_goal_hours")
        val FOCUS_TYPE = stringPreferencesKey("focus_type")
        val RECHARGE = stringSetPreferencesKey("recharge")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val CUSTOM_FOCUS = stringPreferencesKey("custom_focus")
        val CUSTOM_RECHARGE = stringPreferencesKey("custom_recharge") // items joined by a newline (keeps order)
        val CUSTOM_RECHARGE_ON = stringSetPreferencesKey("custom_recharge_on")
        val MOCHI_VOICE = booleanPreferencesKey("mochi_voice")
        val CARE_AREAS = stringSetPreferencesKey("care_areas")
        val CARE_PICKED = stringSetPreferencesKey("care_picked")
        val CARE_CUSTOM = stringPreferencesKey("care_custom") // one mission per line, fields split by |
        val CARE_DONE = booleanPreferencesKey("care_setup_done")
    }

    val settings: Flow<UserSettings> = store.data.map { p ->
        val d = UserSettings()
        UserSettings(
            focusMinutes = p[Keys.FOCUS] ?: d.focusMinutes,
            shortBreakMinutes = p[Keys.SHORT_BREAK] ?: d.shortBreakMinutes,
            longBreakMinutes = p[Keys.LONG_BREAK] ?: d.longBreakMinutes,
            longBreakEvery = p[Keys.LONG_EVERY] ?: d.longBreakEvery,
            dailyGoalHours = p[Keys.GOAL] ?: d.dailyGoalHours,
            focusType = p[Keys.FOCUS_TYPE]
                ?.let { name -> FocusType.entries.find { it.name == name } } ?: d.focusType,
            recharge = p[Keys.RECHARGE]
                ?.mapNotNull { name -> Recharge.entries.find { it.name == name } }?.toSet()
                ?: d.recharge,
            customFocus = p[Keys.CUSTOM_FOCUS] ?: d.customFocus,
            customRecharge = p[Keys.CUSTOM_RECHARGE]?.split("\n")?.filter { it.isNotEmpty() } ?: d.customRecharge,
            customRechargeOn = p[Keys.CUSTOM_RECHARGE_ON] ?: d.customRechargeOn,
            mochiVoice = p[Keys.MOCHI_VOICE] ?: d.mochiVoice,
            care = CareSetup(
                areas = p[Keys.CARE_AREAS]?.mapNotNull { n -> CareArea.entries.find { it.name == n } }?.toSet()
                    ?: d.care.areas,
                picked = p[Keys.CARE_PICKED] ?: d.care.picked,
                custom = CareSetup.decodeCustom(p[Keys.CARE_CUSTOM])
            ),
            careSetupDone = p[Keys.CARE_DONE] ?: d.careSetupDone,
            onboardingDone = p[Keys.ONBOARDING_DONE] ?: d.onboardingDone
        )
    }

    /** Saves all settings at once. */
    suspend fun save(s: UserSettings) {
        store.edit { p ->
            p[Keys.FOCUS] = s.focusMinutes
            p[Keys.SHORT_BREAK] = s.shortBreakMinutes
            p[Keys.LONG_BREAK] = s.longBreakMinutes
            p[Keys.LONG_EVERY] = s.longBreakEvery
            p[Keys.GOAL] = s.dailyGoalHours
            p[Keys.FOCUS_TYPE] = s.focusType.name
            p[Keys.RECHARGE] = s.recharge.map { it.name }.toSet()
            p[Keys.CUSTOM_FOCUS] = s.customFocus
            p[Keys.CUSTOM_RECHARGE] = s.customRecharge.joinToString("\n")
            p[Keys.CUSTOM_RECHARGE_ON] = s.customRechargeOn
            p[Keys.MOCHI_VOICE] = s.mochiVoice
            p[Keys.CARE_AREAS] = s.care.areas.map { it.name }.toSet()
            p[Keys.CARE_PICKED] = s.care.picked
            p[Keys.CARE_CUSTOM] = CareSetup.encodeCustom(s.care.custom)
            p[Keys.CARE_DONE] = s.careSetupDone
            p[Keys.ONBOARDING_DONE] = s.onboardingDone
        }
    }
}
