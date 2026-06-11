package com.sentinel.tank.model

/**
 * Structured data class representing a single recorded waypoint node
 * in the Teach-and-Repeat path planning system.
 *
 * @property step Sequential index starting at 1.
 * @property cmd The exact direction label (e.g., "DIR:UP", "DIR:UP_R").
 * @property leftTicks Relative encoder distance traveled during this command block (left wheel).
 * @property rightTicks Relative encoder distance traveled during this command block (right wheel).
 * @property headingDeg Absolute BNO055 compass orientation angle bounded within [0.0, 360.0).
 */
data class Waypoint(
    val step: Int,
    val cmd: String,
    val leftTicks: Int,
    val rightTicks: Int,
    val headingDeg: Float
) {
    /**
     * Formats this waypoint into the canonical debug display string.
     * Example: "[Step 01] DIR:UP | L_Ticks: 42 | R_Ticks: 42 | Heading: 12.4°"
     */
    fun toDisplayString(): String {
        val stepStr = step.toString().padStart(2, '0')
        val headingStr = String.format("%.1f", headingDeg)
        return "[Step $stepStr] $cmd | L_Ticks: $leftTicks | R_Ticks: $rightTicks | Heading: $headingStr°"
    }
}
