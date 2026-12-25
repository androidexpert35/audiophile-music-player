package com.androidexpert35.audiophilemusicplayer.presentation.viewmodel.equalizer

/** Picks a preset name nobody uses yet, so that an import never overwrites an earlier one. */
object EqPresetNaming {
    /** [base] itself, or [base] followed by the first free number from 2. */
    fun unused(base: String, taken: List<String>): String {
        fun isTaken(name: String) = taken.any { it.equals(name, ignoreCase = true) }
        if (!isTaken(base)) return base
        return generateSequence(2) { it + 1 }.map { "$base $it" }.first { !isTaken(it) }
    }
}
