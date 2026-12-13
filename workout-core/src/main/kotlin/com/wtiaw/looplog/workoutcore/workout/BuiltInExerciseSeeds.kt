package com.wtiaw.looplog.workoutcore.workout

import com.wtiaw.looplog.workoutcore.workout.ExerciseRecordType.DISTANCE_DURATION
import com.wtiaw.looplog.workoutcore.workout.ExerciseRecordType.DURATION
import com.wtiaw.looplog.workoutcore.workout.ExerciseRecordType.REPS_ONLY
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup.ARMS
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup.BACK
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup.CARDIO
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup.CHEST
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup.CORE
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup.LEGS
import com.wtiaw.looplog.workoutcore.workout.MuscleGroup.SHOULDERS

object BuiltInExerciseSeeds {
    val exercises: List<Exercise> = listOf(
        Exercise("barbell-bench-press", "杠铃卧推", CHEST, defaultRestSec = 120),
        Exercise("dumbbell-bench-press", "哑铃卧推", CHEST),
        Exercise("incline-dumbbell-press", "上斜哑铃卧推", CHEST),
        Exercise("machine-chest-press", "坐姿器械推胸", CHEST),
        Exercise("cable-fly", "绳索夹胸", CHEST, defaultRestSec = 60),
        Exercise("pec-deck-fly", "蝴蝶机夹胸", CHEST, defaultRestSec = 60),
        Exercise("push-up", "俯卧撑", CHEST, REPS_ONLY, 60),
        Exercise("knee-push-up", "跪姿俯卧撑", CHEST, REPS_ONLY, 60),
        Exercise("air-squat", "徒手深蹲", LEGS, REPS_ONLY, 60),
        Exercise("floor-bridge", "自重臀桥", LEGS, REPS_ONLY, 60),
        Exercise("prone-y", "俯卧 Y 字举臂", BACK, REPS_ONLY, 60),

        Exercise("pull-up", "引体向上", BACK, REPS_ONLY, 120),
        Exercise("lat-pulldown", "高位下拉", BACK),
        Exercise("barbell-row", "杠铃俯身划船", BACK, defaultRestSec = 120),
        Exercise("single-arm-dumbbell-row", "单臂哑铃划船", BACK),
        Exercise("seated-cable-row", "坐姿绳索划船", BACK),
        Exercise("chest-supported-row", "胸托划船", BACK),
        Exercise("straight-arm-pulldown", "直臂下压", BACK, defaultRestSec = 60),

        Exercise("barbell-back-squat", "杠铃深蹲", LEGS, defaultRestSec = 120),
        Exercise("goblet-squat", "高脚杯深蹲", LEGS),
        Exercise("leg-press", "腿举", LEGS, defaultRestSec = 120),
        Exercise("romanian-deadlift", "罗马尼亚硬拉", LEGS, defaultRestSec = 120),
        Exercise("bulgarian-split-squat", "保加利亚分腿蹲", LEGS),
        Exercise("barbell-hip-thrust", "杠铃臀推", LEGS, defaultRestSec = 120),
        Exercise("leg-extension", "坐姿腿屈伸", LEGS, defaultRestSec = 60),
        Exercise("seated-leg-curl", "坐姿腿弯举", LEGS, defaultRestSec = 60),
        Exercise("standing-calf-raise", "站姿提踵", LEGS, defaultRestSec = 60),

        Exercise("barbell-overhead-press", "杠铃推举", SHOULDERS, defaultRestSec = 120),
        Exercise("dumbbell-shoulder-press", "坐姿哑铃推肩", SHOULDERS),
        Exercise("dumbbell-lateral-raise", "哑铃侧平举", SHOULDERS, defaultRestSec = 60),
        Exercise("cable-lateral-raise", "绳索侧平举", SHOULDERS, defaultRestSec = 60),
        Exercise("reverse-pec-deck", "反向蝴蝶机飞鸟", SHOULDERS, defaultRestSec = 60),
        Exercise("face-pull", "绳索面拉", SHOULDERS, defaultRestSec = 60),

        Exercise("dumbbell-curl", "哑铃弯举", ARMS, defaultRestSec = 60),
        Exercise("hammer-curl", "哑铃锤式弯举", ARMS, defaultRestSec = 60),
        Exercise("ez-bar-curl", "曲杆弯举", ARMS, defaultRestSec = 60),
        Exercise("cable-triceps-pushdown", "绳索三头下压", ARMS, defaultRestSec = 60),
        Exercise("overhead-triceps-extension", "过顶绳索臂屈伸", ARMS, defaultRestSec = 60),
        Exercise("parallel-bar-dip", "双杠臂屈伸", ARMS, REPS_ONLY),

        Exercise("plank", "平板支撑", CORE, DURATION, 60),
        Exercise("side-plank", "侧平板支撑", CORE, DURATION, 60),
        Exercise("dead-bug", "死虫式", CORE, REPS_ONLY, 60),
        Exercise("hanging-knee-raise", "悬垂举膝", CORE, REPS_ONLY, 60),
        Exercise("cable-crunch", "绳索卷腹", CORE, defaultRestSec = 60),
        Exercise("ab-wheel-rollout", "健腹轮滚动", CORE, REPS_ONLY, 60),

        Exercise("treadmill-running", "跑步机跑步", CARDIO, DISTANCE_DURATION, 60),
        Exercise("stationary-bike", "室内单车", CARDIO, DISTANCE_DURATION, 60),
        Exercise("rowing-ergometer", "划船机", CARDIO, DISTANCE_DURATION, 60),
        Exercise("elliptical", "椭圆机", CARDIO, DURATION, 60),
        Exercise("jump-rope", "跳绳", CARDIO, DURATION, 60),
    )

    internal val byId: Map<String, Exercise> = exercises.associateBy(Exercise::id)
}
