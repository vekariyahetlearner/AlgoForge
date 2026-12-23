package android.os

object Build {
    object VERSION {
        const val SDK_INT: Int = 30
    }

    object VERSION_CODES {
        const val S: Int = 31
        const val TIRAMISU: Int = 33
    }
}

object SystemClock {
    fun elapsedRealtime(): Long = System.nanoTime() / 1_000_000L
}
