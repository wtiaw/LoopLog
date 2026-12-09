package com.wtiaw.looplog.workoutcore.workout

object BuiltInTemplateSeeds {
    val templates: List<WorkoutTemplate> = listOf(
        template("push", "推日 · 胸 / 肩 / 三头", "推",
            "barbell-bench-press" to 3,
            "incline-dumbbell-press" to 3,
            "dumbbell-shoulder-press" to 3,
            "dumbbell-lateral-raise" to 2,
            "cable-triceps-pushdown" to 3,
        ),
        template("pull", "拉日 · 背 / 后束 / 二头", "拉",
            "lat-pulldown" to 3,
            "barbell-row" to 3,
            "seated-cable-row" to 3,
            "reverse-pec-deck" to 2,
            "dumbbell-curl" to 3,
        ),
        template("legs", "腿日 · 下肢 / 核心", "腿",
            "barbell-back-squat" to 3,
            "romanian-deadlift" to 3,
            "seated-leg-curl" to 3,
            "standing-calf-raise" to 2,
            "plank" to 3,
        ),
    )

    private fun template(
        id: String,
        name: String,
        splitShort: String,
        vararg exercises: Pair<String, Int>,
    ): WorkoutTemplate = WorkoutTemplate(id, name, splitShort, exercises.mapIndexed { index, (exerciseId, sets) ->
        TemplateExercise(
            id = "$id-$exerciseId",
            exerciseId = exerciseId,
            sortOrder = index,
            targetSets = sets,
            restSec = BuiltInExerciseSeeds.byId.getValue(exerciseId).defaultRestSec,
        )
    })
}
