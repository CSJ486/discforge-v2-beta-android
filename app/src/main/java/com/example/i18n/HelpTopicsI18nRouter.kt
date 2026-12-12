package com.example.i18n

internal fun ht(
    id: String,
    title: String,
    summary: String,
    s1: String,
    s2: String,
    s3: String,
    tip: String
): Pair<String, LocalizedHelpTopicText> = id to LocalizedHelpTopicText(
    title = title,
    summary = summary,
    steps = listOf(s1, s2, s3),
    proTip = tip
)

internal fun europeanHelpTopicsFor(lang: AppLanguage): Map<String, LocalizedHelpTopicText> = when (lang) {
    AppLanguage.FRENCH -> frenchHelpTopics
    AppLanguage.GERMAN -> germanHelpTopics
    AppLanguage.SPANISH -> spanishHelpTopics
    AppLanguage.PORTUGUESE -> portugueseHelpTopics
    AppLanguage.DUTCH -> dutchHelpTopics
    AppLanguage.POLISH -> polishHelpTopics
    AppLanguage.FINNISH -> finnishHelpTopics
    AppLanguage.RUSSIAN -> russianHelpTopics
    AppLanguage.UKRAINIAN -> ukrainianHelpTopics
    AppLanguage.CZECH -> czechHelpTopics
    AppLanguage.ITALIAN -> italianHelpTopics
    AppLanguage.TURKISH -> turkishHelpTopics
    AppLanguage.SWEDISH -> swedishHelpTopics
    AppLanguage.GREEK -> greekHelpTopics
    else -> emptyMap()
}

internal fun asianHelpTopicsFor(lang: AppLanguage): Map<String, LocalizedHelpTopicText> = when (lang) {
    AppLanguage.CHINESE_SIMPLIFIED -> chineseSimplifiedHelpTopics
    AppLanguage.CHINESE_TRADITIONAL -> chineseTraditionalHelpTopics
    AppLanguage.JAPANESE -> japaneseHelpTopics
    AppLanguage.KOREAN -> koreanHelpTopics
    AppLanguage.HINDI -> hindiHelpTopics
    AppLanguage.ARABIC -> arabicHelpTopics
    AppLanguage.INDONESIAN -> indonesianHelpTopics
    AppLanguage.MALAY -> malayHelpTopics
    AppLanguage.VIETNAMESE -> vietnameseHelpTopics
    AppLanguage.THAI -> thaiHelpTopics
    AppLanguage.FILIPINO -> filipinoHelpTopics
    else -> emptyMap()
}
