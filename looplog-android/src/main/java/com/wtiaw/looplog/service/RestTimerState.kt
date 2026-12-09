package com.wtiaw.looplog.service

data class RestTimerState(
    val isRunning: Boolean = false,
    val remainingSec: Int = 0,
    val totalSec: Int = 0,
    val exerciseName: String = "",
) {
    fun countDown(elapsedSec: Int = 1): RestTimerState {
        if (!isRunning || elapsedSec <= 0) return this
        val remaining = (remainingSec - elapsedSec).coerceAtLeast(0)
        return copy(isRunning = remaining > 0, remainingSec = remaining)
    }

    fun adjust(deltaSec: Int): RestTimerState {
        if (!isRunning || deltaSec == 0) return this
        val elapsed = totalSec - remainingSec
        val remaining = (remainingSec.toLong() + deltaSec).coerceIn(0, (Int.MAX_VALUE - elapsed).toLong()).toInt()
        return copy(isRunning = remaining > 0, remainingSec = remaining, totalSec = elapsed + remaining)
    }

    companion object {
        fun start(seconds: Int, exerciseName: String): RestTimerState {
            val duration = seconds.coerceAtLeast(0)
            return RestTimerState(duration > 0, duration, duration, exerciseName)
        }
    }
}
