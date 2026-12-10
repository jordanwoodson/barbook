package com.barbook.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode(val label: String) {
    DARK("Studio dark"),
    LIGHT("Cotton light"),
    SYSTEM("System")
}

@Serializable
enum class EditorFont(val label: String) {
    SANS("Sans"),
    SERIF("Serif"),
    MONO("Mono")
}

@Serializable
enum class LineSpacingMode(val label: String, val multiplier: Float) {
    COMPACT("Compact", 1.45f),
    NORMAL("Normal", 1.65f),
    AIRY("Airy", 1.9f)
}

@Serializable
enum class AiProvider(
    val label: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val suggestedModels: List<String>,
    val keyHint: String
) {
    OPENAI(
        label = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4.1-mini",
        suggestedModels = listOf("gpt-5", "gpt-5-mini", "gpt-4.1", "gpt-4.1-mini"),
        keyHint = "sk-..."
    ),
    ANTHROPIC(
        label = "Anthropic",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-sonnet-4-5",
        suggestedModels = listOf("claude-opus-4-1", "claude-sonnet-4-5", "claude-3-7-sonnet-latest", "claude-3-5-haiku-latest"),
        keyHint = "sk-ant-..."
    ),
    CUSTOM(
        label = "Custom",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "anthropic/claude-sonnet-4.5",
        suggestedModels = listOf("anthropic/claude-sonnet-4.5", "openai/gpt-4.1-mini", "llama3.1:8b"),
        keyHint = "Bearer token (optional for local)"
    )
}

@Serializable
data class ProviderConfig(
    val provider: AiProvider,
    val baseUrl: String = provider.defaultBaseUrl,
    val model: String = provider.defaultModel,
    val hasApiKey: Boolean = false
)

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val editorFont: EditorFont = EditorFont.SANS,
    val fontSizeSp: Int = 16,
    val lineSpacing: LineSpacingMode = LineSpacingMode.NORMAL,
    val highlightMode: HighlightMode = HighlightMode.FAMILIES,
    val rhymeSensitivity: RhymeSensitivity = RhymeSensitivity.BALANCED,
    val showSyllables: Boolean = true,
    val showSchemeLetters: Boolean = true,
    val showBeatTicks: Boolean = true,
    val activeProvider: AiProvider = AiProvider.OPENAI,
    val temperature: Float = 0.8f,
    val sendFullSongContext: Boolean = false,
    val artistVoice: String = "Concrete everyday imagery, grounded conversational phrasing, internal slant rhymes over predictable pairs. Never sound melodramatic or ornate.",
    val enforceClicheFilter: Boolean = true,
    val bannedCliches: List<String> = DEFAULT_BANNED_CLICHES
) {
    companion object {
        val DEFAULT_BANNED_CLICHES = listOf(
            "neon",
            "shadows",
            "echoes",
            "static",
            "electric",
            "tapestry",
            "embers",
            "abyss",
            "kaleidoscope",
            "whisper",
            "breaking chains",
            "ignite",
            "shatter",
            "symphony",
            "horizon",
            "fire and desire"
        )
    }
}
