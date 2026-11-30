package com.ct200h.launcher.ui.setup

enum class SetupStep { HOME_SCREEN, LOCATION, NOW_PLAYING, PHONE_APP, CAMERA_APP, PLACES }

/** The step after [current]. Null in gives the first step; the last step gives null. */
fun nextStep(current: SetupStep?): SetupStep? {
    val steps = SetupStep.entries
    val index = if (current == null) 0 else steps.indexOf(current) + 1
    return steps.getOrNull(index)
}
