package com.bily31.auroraquest.engine

/**
 * Deterministic, stateless-by-value RNG: every value is a pure function of (seed, counter).
 * It uses the SplitMix64 finalizer, so there is no global or shared random source.
 * Callers keep the counter inside [GameState] so that save/restore preserves the stream.
 */
object DeterministicRng {

    /** Mixes [seed] and [counter] into a well-distributed 64-bit value. */
    fun mix(seed: Long, counter: Long): Long {
        var z = seed + (counter + 1L) * -7046029254386353131L
        z = (z xor (z ushr 30)) * -4658895280553007687L
        z = (z xor (z ushr 27)) * -7723592293110705685L
        return z xor (z ushr 31)
    }

    /** Returns an int in [0, bound) for the given (seed, counter). */
    fun nextInt(seed: Long, counter: Long, bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        val v = mix(seed, counter) ushr 1
        return (v % bound.toLong()).toInt()
    }

    /** Returns a double in [0, 1) for the given (seed, counter). */
    fun nextDouble(seed: Long, counter: Long): Double {
        return (mix(seed, counter) ushr 11).toDouble() / (1L shl 53).toDouble()
    }
}

/**
 * Sequential helper over [DeterministicRng] used by world generation.
 * It is a local value holder (seed + counter), never shared between generations.
 */
class SeededStream(private val seed: Long, startCounter: Long = 0L) {
    var counter: Long = startCounter
        private set

    fun nextInt(bound: Int): Int = DeterministicRng.nextInt(seed, counter++, bound)

    fun nextInt(from: Int, toInclusive: Int): Int = from + nextInt(toInclusive - from + 1)

    fun nextDouble(): Double = DeterministicRng.nextDouble(seed, counter++)

    fun <T> shuffled(items: List<T>): List<T> {
        val list = items.toMutableList()
        for (i in list.size - 1 downTo 1) {
            val j = nextInt(i + 1)
            val tmp = list[i]
            list[i] = list[j]
            list[j] = tmp
        }
        return list
    }
}
