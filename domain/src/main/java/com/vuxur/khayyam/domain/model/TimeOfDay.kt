package com.vuxur.khayyam.domain.model

/** A 24-hour time with hour in 0..23 and minute in 0..59.
 * @throws IllegalArgumentException if either component is outside its range, including on copy.
 */
data class TimeOfDay(
    val hour: Int,
    val minute: Int,
) {
    init {
        require(hour in 0..23) { "Invalid hour: $hour" }
        require(minute in 0..59) { "Invalid minute: $minute" }
    }
}
