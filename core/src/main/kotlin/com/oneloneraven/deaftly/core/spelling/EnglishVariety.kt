package com.oneloneraven.deaftly.core.spelling

public enum class EnglishVariety(
    public val assetName: String,
) {
    AMERICAN("american"),
    BRITISH("british"),
    CANADIAN("canadian"),
    AUSTRALIAN("australian"),
    ;

    public companion object {
        // Mirrors the UI's string resources: only en-US, en-CA and en-AU differ in spelling; everything else gets British.
        public fun forLocale(
            language: String,
            country: String,
        ): EnglishVariety =
            when {
                language != "en" -> BRITISH
                country == "US" -> AMERICAN
                country == "CA" -> CANADIAN
                country == "AU" -> AUSTRALIAN
                else -> BRITISH
            }
    }
}
