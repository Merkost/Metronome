package com.merkost.metronome.engine

fun shouldStopWhenHidden(
    backgroundPlay: Boolean,
    screenInteractive: Boolean,
    gigSession: Boolean = false,
    changingConfiguration: Boolean = false,
): Boolean = !backgroundPlay && screenInteractive && !gigSession && !changingConfiguration
