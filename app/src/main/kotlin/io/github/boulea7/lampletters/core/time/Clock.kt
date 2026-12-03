package io.github.boulea7.lampletters.core.time

/**
 * Time source abstraction so domain rules and tests can drive time
 * deterministically instead of calling `System.currentTimeMillis()` directly.
 */
interface Clock {
    fun nowMillis(): Long
}

/** Production clock backed by the wall clock. */
object SystemClock : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
}

/** Mutable clock for tests and debug entry points; starts at a fixed instant. */
class MutableClock(initialMillis: Long) : Clock {
    var nowMillisValue: Long = initialMillis
        private set

    override fun nowMillis(): Long = nowMillisValue

    fun set(millis: Long) {
        nowMillisValue = millis
    }

    fun advance(deltaMillis: Long) {
        nowMillisValue += deltaMillis
    }
}
