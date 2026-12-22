package com.oneloneraven.deaftly.core.settings

private const val SMALL_SP = 16
private const val MEDIUM_SP = 20
private const val LARGE_SP = 26
private const val EXTRA_LARGE_SP = 32

public enum class ChatTextSize(
    public val sp: Int,
) {
    Small(SMALL_SP),
    Medium(MEDIUM_SP),
    Large(LARGE_SP),
    ExtraLarge(EXTRA_LARGE_SP),
    ;

    public fun next(): ChatTextSize = entries[(ordinal + 1) % entries.size]

    public companion object {
        public val Default: ChatTextSize = Medium
    }
}
