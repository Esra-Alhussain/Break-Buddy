package com.example.breakbuddy.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.breakbuddy.session.CarePlan
import kotlinx.coroutines.flow.first
import java.time.LocalDate

private val Context.planStore: DataStore<Preferences> by preferencesDataStore(name = "care_plan")

/** Saves today's Care Wheel plan on the phone, so it survives closing the app. A new day starts empty. */
class CarePlanStore(context: Context) {
    private val store = context.applicationContext.planStore

    private object Keys {
        val DATE = stringPreferencesKey("date")
        val SLOTS = stringPreferencesKey("slots")
        val DONE = stringPreferencesKey("done")
        val SOURCE = stringPreferencesKey("source")
        val KEY = stringPreferencesKey("key")
    }

    /** Today's plan, or null if there's none yet today. */
    suspend fun loadToday(): CarePlan? {
        val p = store.data.first()
        if (p[Keys.DATE] != LocalDate.now().toString()) return null
        return CarePlan(
            slots = CarePlan.decodeSlots(p[Keys.SLOTS]),
            done = p[Keys.DONE].orEmpty().split(",").mapNotNull { it.toIntOrNull() }.toSet(),
            source = p[Keys.SOURCE] ?: "BuiltIn",
            key = p[Keys.KEY].orEmpty()
        )
    }

    suspend fun save(plan: CarePlan) {
        store.edit { p ->
            p[Keys.DATE] = LocalDate.now().toString()
            p[Keys.SLOTS] = CarePlan.encodeSlots(plan.slots)
            p[Keys.DONE] = plan.done.joinToString(",")
            p[Keys.SOURCE] = plan.source
            p[Keys.KEY] = plan.key
        }
    }
}
