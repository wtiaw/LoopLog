package com.wtiaw.looplog.workoutcore.workout

object BuiltInTemplateSeeds {
    val templates: List<WorkoutTemplate> = listOf(
        template("push", "推日 · 胸 / 肩 / 三头", "推",
            linear("barbell-bench-press", 20.0),
            double("incline-dumbbell-press", 10.0, restSec = 90),
            double("dumbbell-shoulder-press", 7.5, restSec = 90),
            double("dumbbell-lateral-raise", 5.0, sets = 2, reps = 12, repMax = 16),
            double("cable-triceps-pushdown", 12.5, reps = 10, repMax = 14),
        ),
        template("pull", "拉日 · 背 / 后束 / 二头", "拉",
            double("lat-pulldown", 25.0, restSec = 90),
            linear("barbell-row", 25.0),
            double("seated-cable-row", 20.0, restSec = 90),
            double("reverse-pec-deck", 12.5, sets = 2, reps = 12, repMax = 16),
            double("dumbbell-curl", 7.5, reps = 10, repMax = 14),
        ),
        template("legs", "腿日 · 下肢 / 核心", "腿",
            linear("barbell-back-squat", 25.0),
            linear("romanian-deadlift", 25.0, reps = 6),
            double("seated-leg-curl", 15.0, reps = 10, repMax = 14),
            double("standing-calf-raise", 10.0, sets = 2, reps = 12, repMax = 16),
            double("cable-crunch", 12.5, reps = 10, repMax = 14),
        ),
        template("sl5x5_a", "5×5 力量日 A · 蹲/推/划", "力",
            linear("barbell-back-squat", 20.0, sets = 5),
            linear("barbell-bench-press", 20.0, sets = 5),
            linear("barbell-row", 25.0, sets = 5, restSec = 90),
        ),
        template("upper_hypertrophy", "上肢增肌 · 双重渐进", "上",
            double("dumbbell-bench-press", 10.0, restSec = 90),
            double("chest-supported-row", 15.0, restSec = 90),
            double("lat-pulldown", 20.0, restSec = 90),
            double("dumbbell-lateral-raise", 5.0),
            double("cable-triceps-pushdown", 12.5),
            double("dumbbell-curl", 7.5),
        ),
    )

    private fun template(
        id: String,
        name: String,
        splitShort: String,
        vararg exercises: TemplateExercise,
    ): WorkoutTemplate = WorkoutTemplate(id, name, splitShort, exercises.mapIndexed { index, exercise ->
        exercise.copy(id = "$id-${exercise.exerciseId}", sortOrder = index)
    })

    private fun linear(exerciseId: String, weightKg: Double, sets: Int = 3, reps: Int = 5, restSec: Int = 120) =
        TemplateExercise(
            id = "", exerciseId = exerciseId, sortOrder = 0, targetSets = sets, restSec = restSec,
            targetWeightKg = weightKg, targetReps = reps, progressionScheme = ProgressionScheme.LINEAR,
        )

    private fun double(
        exerciseId: String, weightKg: Double, sets: Int = 3, reps: Int = 8, repMax: Int = 12, restSec: Int = 60,
    ) = TemplateExercise(
        id = "", exerciseId = exerciseId, sortOrder = 0, targetSets = sets, restSec = restSec,
        targetWeightKg = weightKg, targetReps = reps, targetRepMax = repMax, progressionScheme = ProgressionScheme.DOUBLE,
    )
}
