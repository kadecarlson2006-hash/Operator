package com.operator.core.conversation

/** Yes and no to "Forget that?" and "Cancel that?", which the phone asks and the computer asks, and both must take the same way. The whole of it has to be one. */
object Answers {
    private const val DO = "do it|do that|cancel it|forget it|drop it|delete it|go ahead|go for it|please do"
    private val YES = Regex("""(?:yes|yeah|yep|yup)(?:,? (?:$DO|please do it|please|that's right|drop the old one))?|(?:sure|okay|ok),? (?:yes|$DO|please)|do it|go ahead|go for it|please do|correct|that's right""")
    private val NO = Regex("""(?:no|nope)(?:,? (?:don't|keep it|keep both|thanks|thank you|leave it))?|don't|keep it|keep both|wait|not that(?: one)?|leave it""")
    private val UNSURE = Regex("sure|okay|ok|alright")

    fun yes(plain: String): Boolean = YES.matches(plain)
    fun no(plain: String): Boolean = NO.matches(plain)

    /** Heard, but not a yes to taking something away. */
    fun unsure(plain: String): Boolean = UNSURE.matches(plain)
}
