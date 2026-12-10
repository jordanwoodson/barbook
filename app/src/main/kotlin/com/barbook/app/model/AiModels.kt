package com.barbook.app.model

enum class AiAction(
    val label: String,
    val shortDescription: String,
    val isCritique: Boolean = false
) {
    PUNCH_UP("Punch up", "Sharper verbs and imagery, same meter"),
    SLANT_MULTIS("Slant & multi", "Phrase-level contextual rhymes"),
    NEXT_BARS("Next 2 bars", "Three distinct continuations"),
    FLIP_LINE("Flip line", "Four fresh angles on the active text"),
    CRITIQUE("Critique", "Line-editor notes on meter and clichés", isCritique = true),
    CUSTOM("Custom note", "Run your own studio instruction")
}

data class AiRequest(
    val action: AiAction,
    val songTitle: String,
    val bpm: Int,
    val musicalKey: String,
    val targetSyllables: Int?,
    val focusText: String,
    val contextText: String,
    val activeRhymeEndWords: List<String>,
    val customInstruction: String = "",
    val artistVoice: String = "",
    val bannedCliches: List<String> = emptyList()
)

data class AiLineAudit(
    val line: String,
    val syllableCount: Int,
    val matchedCliches: List<String>
)

data class AiOption(
    val id: String,
    val tag: String,
    val text: String,
    val note: String = "",
    val lineAudits: List<AiLineAudit> = emptyList()
) {
    val totalCliches: List<String>
        get() = lineAudits.flatMap { it.matchedCliches }.distinct()
}

data class AiResponse(
    val provider: AiProvider,
    val model: String,
    val action: AiAction,
    val options: List<AiOption>,
    val critiqueMarkdown: String = "",
    val targetSyllables: Int? = null
)
