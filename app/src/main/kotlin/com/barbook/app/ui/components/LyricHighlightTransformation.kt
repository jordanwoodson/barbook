package com.barbook.app.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.barbook.app.model.HighlightMode
import com.barbook.app.model.LyricAnalysis
import com.barbook.app.ui.theme.BarbookColors
import com.barbook.app.ui.theme.JetBrainsMonoFamily

fun buildHighlightedLyrics(
    rawText: String,
    analysis: LyricAnalysis,
    mode: HighlightMode,
    activeFamilyIndex: Int?,
    showBeatTicks: Boolean,
    headerFontSize: TextUnit,
    colors: BarbookColors
): AnnotatedString = buildAnnotatedString {
    append(rawText)
    val length = rawText.length

    for (line in analysis.lines) {
        val s = line.startOffset.coerceIn(0, length)
        val e = line.endOffset.coerceIn(s, length)
        if (s >= e) continue
        if (line.isSectionHeader) {
            addStyle(
                SpanStyle(
                    color = colors.accent,
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = headerFontSize,
                    letterSpacing = 0.06.em
                ),
                start = s,
                end = e
            )
        } else if (showBeatTicks) {
            var idx = rawText.indexOf('/', startIndex = s)
            while (idx in s until e) {
                addStyle(
                    SpanStyle(
                        color = colors.inkDim,
                        fontFamily = JetBrainsMonoFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    start = idx,
                    end = idx + 1
                )
                idx = rawText.indexOf('/', startIndex = idx + 1)
            }
        }
    }

    if (mode != HighlightMode.OFF) {
        for (span in analysis.spans) {
            val s = span.start.coerceIn(0, length)
            val e = span.end.coerceIn(s, length)
            if (s >= e) continue
            val swatch = colors.rhyme(span.familyIndex)
            val isFocused = activeFamilyIndex != null && span.familyIndex == activeFamilyIndex
            addStyle(
                SpanStyle(
                    background = if (isFocused) swatch.backgroundFocused else swatch.background,
                    color = swatch.ink,
                    fontWeight = if (isFocused || span.isMulti || span.isEndWord) FontWeight.Medium else FontWeight.Normal,
                    textDecoration = if (isFocused) {
                        TextDecoration.Underline
                    } else {
                        TextDecoration.None
                    }
                ),
                start = s,
                end = e
            )
        }
    }
}

class LyricHighlightTransformation(
    private val analyzedText: String,
    private val analysis: LyricAnalysis,
    private val mode: HighlightMode,
    private val activeFamilyIndex: Int?,
    private val showBeatTicks: Boolean,
    private val headerFontSize: TextUnit,
    private val colors: BarbookColors
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        // Avoid mis-aligned highlight offsets during the single frame while debounced analysis catches up.
        val raw = text.text
        if (raw != analyzedText) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val styled = buildHighlightedLyrics(
            rawText = raw,
            analysis = analysis,
            mode = mode,
            activeFamilyIndex = activeFamilyIndex,
            showBeatTicks = showBeatTicks,
            headerFontSize = headerFontSize,
            colors = colors
        )
        return TransformedText(styled, OffsetMapping.Identity)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LyricHighlightTransformation) return false
        return analyzedText == other.analyzedText &&
            analysis === other.analysis &&
            mode == other.mode &&
            activeFamilyIndex == other.activeFamilyIndex &&
            showBeatTicks == other.showBeatTicks &&
            headerFontSize == other.headerFontSize &&
            colors == other.colors
    }

    override fun hashCode(): Int {
        var result = analyzedText.hashCode()
        result = 31 * result + System.identityHashCode(analysis)
        result = 31 * result + mode.hashCode()
        result = 31 * result + (activeFamilyIndex ?: -1)
        result = 31 * result + showBeatTicks.hashCode()
        result = 31 * result + headerFontSize.hashCode()
        result = 31 * result + colors.hashCode()
        return result
    }
}
