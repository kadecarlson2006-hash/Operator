package com.operator.core.conversation

/**
 * The phone numbers what is said to Operator by name, and by a gap in the numbers the computer knows what it did not hear about. How
 * wide the gap is says what it was, because not everything ends the same things.
 */
object Turns {
    /** A tone. A "yes" after it does not answer what was asked before it. */
    const val TONE = 1L

    /** The phone said something itself. "Forget that" is not about what the computer stored before it either. */
    const val SPOKE = 1_000L

    /** "Never mind." Nothing that was begun is still wanted. */
    const val NEVER_MIND = 1_000_000L
}
