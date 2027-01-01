package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dayOsDataStore: DataStore<Preferences> by preferencesDataStore(name = "dayos_preferences")

data class DayOsPreferences(
    val onboardingCompleted: Boolean = false,
    val onboardingStep: Int = 0,
    val seedVersion: Int = 0,
    val monthlyBudgetCents: Long = 650_000L, // ¥6,500.00
    val contextTokenBudget: Int = 8192,
    val injectBodyContext: Boolean = true,
    val injectPlanContext: Boolean = true,
    val injectAssetContext: Boolean = false,
    val showTransferDisclosure: Boolean = true,
    val vectorDimension: Int = 1024,
    val vectorChunkCount: Int = 1482,
    // Health reminders & daily habits preferences
    val waterGoalMl: Int = 2200,
    val waterReminderEnabled: Boolean = true,
    val waterIntervalMinutes: Int = 90,
    val sedentaryReminderEnabled: Boolean = true,
    val sedentaryThresholdMinutes: Int = 60,
    val lastStandUpEpochMs: Long = 0L,
    // Daily step counter persistence (WeChat-Steps style)
    val dailyStepsDate: String = "",
    val dailyStepsCount: Int = 0,
    val dailyStepGoal: Int = 8000,
    // Home dashboard customizable module visibility (keys hidden by user)
    val homeHiddenModules: Set<String> = emptySet()
)

class AppPreferencesStore(context: Context) {

    private val dataStore = context.applicationContext.dayOsDataStore

    val preferencesFlow: Flow<DayOsPreferences> = dataStore.data
        .catch { ex ->
            if (ex is IOException) emit(emptyPreferences()) else throw ex
        }
        .map { prefs ->
            DayOsPreferences(
                onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
                onboardingStep = prefs[KEY_ONBOARDING_STEP] ?: 0,
                seedVersion = prefs[KEY_SEED_VERSION] ?: 0,
                monthlyBudgetCents = prefs[KEY_MONTHLY_BUDGET_CENTS] ?: 650_000L,
                contextTokenBudget = prefs[KEY_CONTEXT_TOKEN_BUDGET] ?: 8192,
                injectBodyContext = prefs[KEY_INJECT_BODY] ?: true,
                injectPlanContext = prefs[KEY_INJECT_PLAN] ?: true,
                injectAssetContext = prefs[KEY_INJECT_ASSET] ?: false,
                showTransferDisclosure = prefs[KEY_TRANSFER_DISCLOSURE] ?: true,
                vectorDimension = prefs[KEY_VECTOR_DIM] ?: 1024,
                vectorChunkCount = prefs[KEY_VECTOR_CHUNKS] ?: 1482,
                waterGoalMl = prefs[KEY_WATER_GOAL_ML] ?: 2200,
                waterReminderEnabled = prefs[KEY_WATER_REMINDER_ENABLED] ?: true,
                waterIntervalMinutes = prefs[KEY_WATER_INTERVAL_MIN] ?: 90,
                sedentaryReminderEnabled = prefs[KEY_SEDENTARY_ENABLED] ?: true,
                sedentaryThresholdMinutes = prefs[KEY_SEDENTARY_THRESHOLD_MIN] ?: 60,
                lastStandUpEpochMs = prefs[KEY_LAST_STAND_UP_MS] ?: 0L,
                dailyStepsDate = prefs[KEY_DAILY_STEPS_DATE] ?: "",
                dailyStepsCount = prefs[KEY_DAILY_STEPS_COUNT] ?: 0,
                dailyStepGoal = prefs[KEY_DAILY_STEP_GOAL] ?: 8000,
                homeHiddenModules = prefs[KEY_HOME_HIDDEN_MODULES] ?: emptySet()
            )
        }

    suspend fun getSnapshot(): DayOsPreferences = preferencesFlow.first()

    suspend fun setOnboardingStep(step: Int) {
        dataStore.edit { it[KEY_ONBOARDING_STEP] = step.coerceIn(0, 7) }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit {
            it[KEY_ONBOARDING_COMPLETED] = completed
            it[KEY_ONBOARDING_STEP] = 0
        }
    }

    suspend fun setSeedVersion(version: Int) {
        dataStore.edit { it[KEY_SEED_VERSION] = version }
    }

    suspend fun updateContextSettings(
        tokenBudget: Int? = null,
        injectBody: Boolean? = null,
        injectPlan: Boolean? = null,
        injectAsset: Boolean? = null,
        showTransferDisclosure: Boolean? = null
    ) {
        dataStore.edit { prefs ->
            tokenBudget?.let { prefs[KEY_CONTEXT_TOKEN_BUDGET] = it.coerceIn(2048, 32768) }
            injectBody?.let { prefs[KEY_INJECT_BODY] = it }
            injectPlan?.let { prefs[KEY_INJECT_PLAN] = it }
            injectAsset?.let { prefs[KEY_INJECT_ASSET] = it }
            showTransferDisclosure?.let { prefs[KEY_TRANSFER_DISCLOSURE] = it }
        }
    }

    suspend fun updateHealthReminderSettings(
        waterGoalMl: Int? = null,
        waterReminderEnabled: Boolean? = null,
        waterIntervalMinutes: Int? = null,
        sedentaryReminderEnabled: Boolean? = null,
        sedentaryThresholdMinutes: Int? = null,
        dailyStepGoal: Int? = null
    ) {
        dataStore.edit { prefs ->
            waterGoalMl?.let { prefs[KEY_WATER_GOAL_ML] = it.coerceIn(1000, 5000) }
            waterReminderEnabled?.let { prefs[KEY_WATER_REMINDER_ENABLED] = it }
            waterIntervalMinutes?.let { prefs[KEY_WATER_INTERVAL_MIN] = it.coerceIn(30, 240) }
            sedentaryReminderEnabled?.let { prefs[KEY_SEDENTARY_ENABLED] = it }
            sedentaryThresholdMinutes?.let { prefs[KEY_SEDENTARY_THRESHOLD_MIN] = it.coerceIn(20, 180) }
            dailyStepGoal?.let { prefs[KEY_DAILY_STEP_GOAL] = it.coerceIn(2000, 30000) }
        }
    }

    suspend fun saveDailySteps(localDate: String, steps: Int) {
        dataStore.edit { prefs ->
            prefs[KEY_DAILY_STEPS_DATE] = localDate
            prefs[KEY_DAILY_STEPS_COUNT] = steps.coerceAtLeast(0)
        }
    }

    suspend fun recordStandUpReset(nowEpochMs: Long) {
        dataStore.edit { it[KEY_LAST_STAND_UP_MS] = nowEpochMs }
    }

    suspend fun toggleHomeModuleVisibility(moduleKey: String) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_HOME_HIDDEN_MODULES] ?: emptySet()
            prefs[KEY_HOME_HIDDEN_MODULES] = if (moduleKey in current) current - moduleKey else current + moduleKey
        }
    }

    suspend fun bumpVectorChunks(delta: Int) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_VECTOR_CHUNKS] ?: 1482
            prefs[KEY_VECTOR_CHUNKS] = (current + delta).coerceAtLeast(0)
        }
    }

    suspend fun updateVectorStats(dimension: Int? = null, chunkCount: Int? = null) {
        dataStore.edit { prefs ->
            dimension?.takeIf { it > 0 }?.let { prefs[KEY_VECTOR_DIM] = it }
            chunkCount?.takeIf { it >= 0 }?.let { prefs[KEY_VECTOR_CHUNKS] = it }
        }
    }

    companion object {
        private val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        private val KEY_ONBOARDING_STEP = intPreferencesKey("onboarding_step")
        private val KEY_SEED_VERSION = intPreferencesKey("seed_version")
        private val KEY_MONTHLY_BUDGET_CENTS = longPreferencesKey("monthly_budget_cents")
        private val KEY_CONTEXT_TOKEN_BUDGET = intPreferencesKey("context_token_budget")
        private val KEY_INJECT_BODY = booleanPreferencesKey("inject_body_context")
        private val KEY_INJECT_PLAN = booleanPreferencesKey("inject_plan_context")
        private val KEY_INJECT_ASSET = booleanPreferencesKey("inject_asset_context")
        private val KEY_TRANSFER_DISCLOSURE = booleanPreferencesKey("show_transfer_disclosure")
        private val KEY_VECTOR_DIM = intPreferencesKey("vector_dimension")
        private val KEY_VECTOR_CHUNKS = intPreferencesKey("vector_chunk_count")
        private val KEY_WATER_GOAL_ML = intPreferencesKey("water_goal_ml")
        private val KEY_WATER_REMINDER_ENABLED = booleanPreferencesKey("water_reminder_enabled")
        private val KEY_WATER_INTERVAL_MIN = intPreferencesKey("water_interval_min")
        private val KEY_SEDENTARY_ENABLED = booleanPreferencesKey("sedentary_reminder_enabled")
        private val KEY_SEDENTARY_THRESHOLD_MIN = intPreferencesKey("sedentary_threshold_min")
        private val KEY_LAST_STAND_UP_MS = longPreferencesKey("last_stand_up_epoch_ms")
        private val KEY_DAILY_STEPS_DATE = androidx.datastore.preferences.core.stringPreferencesKey("daily_steps_date")
        private val KEY_DAILY_STEPS_COUNT = intPreferencesKey("daily_steps_count")
        private val KEY_DAILY_STEP_GOAL = intPreferencesKey("daily_step_goal")
        private val KEY_HOME_HIDDEN_MODULES = stringSetPreferencesKey("home_hidden_modules")
    }
}
