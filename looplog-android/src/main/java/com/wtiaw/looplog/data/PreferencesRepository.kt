package com.wtiaw.looplog.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.wtiaw.looplog.workoutcore.bridge.ModuleVisibilityConfig
import com.wtiaw.looplog.workoutcore.workout.WorkoutPlan
import com.wtiaw.looplog.workoutcore.workout.WorkoutPlanLogic
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.loopLogDataStore: DataStore<Preferences> by preferencesDataStore(name = "looplog_prefs")

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM,
}

data class AppUserSettings(
    val onboardingCompleted: Boolean = false,
    val modules: ModuleVisibilityConfig = ModuleVisibilityConfig(
        trainEnabled = true,
        bodyEnabled = true,
    ),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val profileHeightCm: Float = 176f,
    val profileTargetWeightKg: Float = 70.0f,
    val activeWorkoutPlanRaw: String? = null,
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ENABLE_TRAIN = booleanPreferencesKey("enable_train_module")
        val ENABLE_BODY = booleanPreferencesKey("enable_body_module")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val HEIGHT_CM = floatPreferencesKey("profile_height_cm")
        val TARGET_WEIGHT_KG = floatPreferencesKey("profile_target_weight_kg")
        val ACTIVE_WORKOUT_PLAN = stringPreferencesKey("active_workout_plan")
    }

    val settingsFlow: Flow<AppUserSettings> = context.loopLogDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { raw ->
            runCatching { ThemeMode.valueOf(raw) }.getOrNull()
        } ?: ThemeMode.SYSTEM
        AppUserSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            modules = ModuleVisibilityConfig(
                trainEnabled = prefs[Keys.ENABLE_TRAIN] ?: true,
                bodyEnabled = prefs[Keys.ENABLE_BODY] ?: true,
            ),
            themeMode = theme,
            profileHeightCm = prefs[Keys.HEIGHT_CM] ?: 176f,
            profileTargetWeightKg = prefs[Keys.TARGET_WEIGHT_KG] ?: 70.0f,
            activeWorkoutPlanRaw = prefs[Keys.ACTIVE_WORKOUT_PLAN],
        )
    }

    suspend fun setActiveWorkoutPlan(plan: WorkoutPlan?) {
        context.loopLogDataStore.edit { prefs ->
            if (plan == null) {
                prefs.remove(Keys.ACTIVE_WORKOUT_PLAN)
            } else {
                prefs[Keys.ACTIVE_WORKOUT_PLAN] = WorkoutPlanLogic.serializePlan(plan)
            }
        }
    }

    internal suspend fun updateActiveWorkoutPlan(transform: (WorkoutPlan) -> WorkoutPlan): WorkoutPlan? {
        val updated = context.loopLogDataStore.edit { prefs ->
            val current = prefs[Keys.ACTIVE_WORKOUT_PLAN]?.let(WorkoutPlanLogic::parsePlan) ?: return@edit
            prefs[Keys.ACTIVE_WORKOUT_PLAN] = WorkoutPlanLogic.serializePlan(transform(current))
        }
        return updated[Keys.ACTIVE_WORKOUT_PLAN]?.let(WorkoutPlanLogic::parsePlan)
    }

    suspend fun completeOnboarding(trainEnabled: Boolean, bodyEnabled: Boolean) {
        context.loopLogDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.ENABLE_TRAIN] = trainEnabled
            prefs[Keys.ENABLE_BODY] = bodyEnabled
        }
    }

    suspend fun setTrainEnabled(enabled: Boolean) {
        context.loopLogDataStore.edit { it[Keys.ENABLE_TRAIN] = enabled }
    }

    suspend fun setBodyEnabled(enabled: Boolean) {
        context.loopLogDataStore.edit { it[Keys.ENABLE_BODY] = enabled }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.loopLogDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun updateProfile(heightCm: Float, targetWeightKg: Float) {
        context.loopLogDataStore.edit { prefs ->
            prefs[Keys.HEIGHT_CM] = heightCm.coerceIn(100f, 250f)
            prefs[Keys.TARGET_WEIGHT_KG] = targetWeightKg.coerceIn(25f, 250f)
        }
    }
}
