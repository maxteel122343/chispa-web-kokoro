package com.example.data.reader

import com.example.data.model.ReaderChromocodeMode
import com.example.data.model.ReaderWordAlignment
import com.example.data.model.ReaderWordInsertion
import java.text.Normalizer

enum class ChromocodeTone(val argb: Long) {
    RED(0xFFC62838),
    RED_LIGHT(0xFFF58C98),
    BLUE(0xFF287BA6),
    BLUE_LIGHT(0xFF77C8EA),
    GREEN(0xFF187447),
    GREEN_LIGHT(0xFF85D8A2),
    YELLOW(0xFF916D00),
    YELLOW_LIGHT(0xFFF3D36B),
    PURPLE(0xFF7B2CBF),
    PURPLE_LIGHT(0xFFC59AE8),
    TURQUOISE(0xFF40B6A2),
    ORANGE(0xFFFFA500),
}

data class ChromocodeLetterStyle(
    val upperTone: ChromocodeTone,
    val lowerTone: ChromocodeTone = upperTone,
    val dotted: Boolean = false,
)

data class ChromocodeLegendEntry(
    val letter: Char,
    val style: ChromocodeLetterStyle,
)

data class ChromocodeGlyph(
    val displayedCharacter: Char,
    val encodedLetter: Char? = null,
    val style: ChromocodeLetterStyle? = null,
)

data class ChromocodeWord(
    val glyphs: List<ChromocodeGlyph>,
    val overflow: List<ChromocodeGlyph>,
)

object ReaderChromocodeEngine {
    private val vowelTones = mapOf(
        'a' to ChromocodeTone.RED_LIGHT,
        'e' to ChromocodeTone.BLUE_LIGHT,
        'i' to ChromocodeTone.GREEN_LIGHT,
        'o' to ChromocodeTone.YELLOW_LIGHT,
        'u' to ChromocodeTone.PURPLE_LIGHT,
    )

    private val mode1 = pairMap(
        letters = "BCDFGHJLMNPQRSTVWXYZ",
        upper = listOf(
            ChromocodeTone.RED,
            ChromocodeTone.BLUE,
            ChromocodeTone.GREEN,
            ChromocodeTone.YELLOW,
            ChromocodeTone.PURPLE,
        ),
        lower = listOf(
            ChromocodeTone.RED,
            ChromocodeTone.BLUE,
            ChromocodeTone.GREEN,
            ChromocodeTone.YELLOW,
        ),
    )

    private val mode2 = buildMap {
        put('b', ChromocodeLetterStyle(ChromocodeTone.RED))
        put('c', ChromocodeLetterStyle(ChromocodeTone.BLUE))
        put('d', ChromocodeLetterStyle(ChromocodeTone.GREEN))
        put('f', ChromocodeLetterStyle(ChromocodeTone.YELLOW))
        val groups = listOf(
            ChromocodeTone.RED to listOf(
                ChromocodeTone.BLUE,
                ChromocodeTone.GREEN,
                ChromocodeTone.YELLOW,
                ChromocodeTone.PURPLE,
            ),
            ChromocodeTone.BLUE to listOf(
                ChromocodeTone.RED,
                ChromocodeTone.GREEN,
                ChromocodeTone.YELLOW,
                ChromocodeTone.PURPLE,
            ),
            ChromocodeTone.GREEN to listOf(
                ChromocodeTone.RED,
                ChromocodeTone.BLUE,
                ChromocodeTone.YELLOW,
                ChromocodeTone.PURPLE,
            ),
            ChromocodeTone.YELLOW to listOf(
                ChromocodeTone.RED,
                ChromocodeTone.BLUE,
                ChromocodeTone.GREEN,
                ChromocodeTone.PURPLE,
            ),
        )
        val remainingLetters = "GHJLMNPQRSTVWXYZ"
        var index = 0
        groups.forEach { (upper, lowerTones) ->
            lowerTones.forEach { lower ->
                put(remainingLetters[index++].lowercaseChar(), ChromocodeLetterStyle(upper, lower))
            }
        }
    }

    private val mode3 = mapOf(
        'b' to ChromocodeLetterStyle(ChromocodeTone.RED),
        'c' to ChromocodeLetterStyle(ChromocodeTone.BLUE),
        'd' to ChromocodeLetterStyle(ChromocodeTone.GREEN),
        'f' to ChromocodeLetterStyle(ChromocodeTone.YELLOW),
        'g' to ChromocodeLetterStyle(ChromocodeTone.RED_LIGHT, dotted = true),
        'h' to ChromocodeLetterStyle(ChromocodeTone.BLUE_LIGHT, dotted = true),
        'j' to ChromocodeLetterStyle(ChromocodeTone.GREEN_LIGHT, dotted = true),
        'l' to ChromocodeLetterStyle(ChromocodeTone.YELLOW_LIGHT, dotted = true),
        'm' to ChromocodeLetterStyle(ChromocodeTone.RED, dotted = true),
        'n' to ChromocodeLetterStyle(ChromocodeTone.BLUE, dotted = true),
        'p' to ChromocodeLetterStyle(ChromocodeTone.GREEN, dotted = true),
        'r' to ChromocodeLetterStyle(ChromocodeTone.YELLOW, dotted = true),
        's' to ChromocodeLetterStyle(ChromocodeTone.TURQUOISE),
        't' to ChromocodeLetterStyle(ChromocodeTone.ORANGE),
        'v' to ChromocodeLetterStyle(ChromocodeTone.PURPLE_LIGHT),
        'x' to ChromocodeLetterStyle(ChromocodeTone.PURPLE),
    )

    private val mode4 = mapOf(
        'b' to ChromocodeLetterStyle(ChromocodeTone.RED),
        'c' to ChromocodeLetterStyle(ChromocodeTone.RED_LIGHT, dotted = true),
        'd' to ChromocodeLetterStyle(ChromocodeTone.RED, dotted = true),
        'f' to ChromocodeLetterStyle(ChromocodeTone.BLUE),
        'g' to ChromocodeLetterStyle(ChromocodeTone.BLUE_LIGHT, dotted = true),
        'h' to ChromocodeLetterStyle(ChromocodeTone.BLUE, dotted = true),
        'j' to ChromocodeLetterStyle(ChromocodeTone.GREEN),
        'l' to ChromocodeLetterStyle(ChromocodeTone.GREEN_LIGHT, dotted = true),
        'm' to ChromocodeLetterStyle(ChromocodeTone.GREEN, dotted = true),
        'n' to ChromocodeLetterStyle(ChromocodeTone.YELLOW),
        'p' to ChromocodeLetterStyle(ChromocodeTone.YELLOW_LIGHT, dotted = true),
        'r' to ChromocodeLetterStyle(ChromocodeTone.YELLOW, dotted = true),
        's' to ChromocodeLetterStyle(ChromocodeTone.ORANGE),
        't' to ChromocodeLetterStyle(ChromocodeTone.PURPLE),
        'v' to ChromocodeLetterStyle(ChromocodeTone.PURPLE_LIGHT, dotted = true),
        'x' to ChromocodeLetterStyle(ChromocodeTone.PURPLE, dotted = true),
    )

    fun styleForLetter(character: Char, mode: ReaderChromocodeMode): ChromocodeLetterStyle? {
        val normalized = normalizeLetter(character) ?: return null
        vowelTones[normalized]?.let { return ChromocodeLetterStyle(it) }
        val codeLetter = when (mode) {
            ReaderChromocodeMode.CODE_1,
            ReaderChromocodeMode.CODE_2,
            -> normalized
            ReaderChromocodeMode.CODE_3,
            ReaderChromocodeMode.CODE_4,
            -> when (normalized) {
                'q' -> 'c'
                'z' -> 's'
                'w', 'y' -> return null
                else -> normalized
            }
        }
        return when (mode) {
            ReaderChromocodeMode.CODE_1 -> mode1[codeLetter]
            ReaderChromocodeMode.CODE_2 -> mode2[codeLetter]
            ReaderChromocodeMode.CODE_3 -> mode3[codeLetter]
            ReaderChromocodeMode.CODE_4 -> mode4[codeLetter]
        }
    }

    fun legendEntries(mode: ReaderChromocodeMode): List<ChromocodeLegendEntry> {
        val vowelEntries = vowelTones.map { (letter, tone) ->
            ChromocodeLegendEntry(letter, ChromocodeLetterStyle(tone))
        }
        val consonants = when (mode) {
            ReaderChromocodeMode.CODE_1,
            ReaderChromocodeMode.CODE_2,
            -> "BCDFGHJLMNPQRSTVWXYZ"
            ReaderChromocodeMode.CODE_3,
            ReaderChromocodeMode.CODE_4,
            -> "BCDFGHJLMNPRSTVX"
        }
        return vowelEntries + consonants.mapNotNull { letter ->
            styleForLetter(letter.lowercaseChar(), mode)?.let { ChromocodeLegendEntry(letter, it) }
        }
    }

    /**
     * Organizes consonants into a 5-column legend grid so colors remain consistent per column
     * (aligning with the 5 vowel columns A=Red, E=Blue, I=Green, O=Yellow, U=Purple) without
     * altering any letter color mapping.
     */
    fun consonantLegendGrid(mode: ReaderChromocodeMode): List<List<ChromocodeLegendEntry?>> {
        fun entry(ch: Char): ChromocodeLegendEntry? =
            styleForLetter(ch.lowercaseChar(), mode)?.let { ChromocodeLegendEntry(ch, it) }

        val rows: List<List<Char?>> = when (mode) {
            // 5 upper-tone columns: R, B, G, Y, P; 4 lower-tone rows: R, B, G, Y
            ReaderChromocodeMode.CODE_1 -> listOf(
                listOf('B', 'G', 'M', 'R', 'W'),
                listOf('C', 'H', 'N', 'S', 'X'),
                listOf('D', 'J', 'P', 'T', 'Y'),
                listOf('F', 'L', 'Q', 'V', 'Z'),
            )
            // 4 upper-tone families (R, B, G, Y), 5 entries each
            ReaderChromocodeMode.CODE_2 -> listOf(
                listOf('B', 'G', 'H', 'J', 'L'),
                listOf('C', 'M', 'N', 'P', 'Q'),
                listOf('D', 'R', 'S', 'T', 'V'),
                listOf('F', 'W', 'X', 'Y', 'Z'),
            )
            // Columns: Red (B,G,M), Blue (C,H,N), Green (D,J,P), Yellow (F,L,R), Purple+extra (V,X,S,T)
            ReaderChromocodeMode.CODE_3 -> listOf(
                listOf('B', 'C', 'D', 'F', 'V'),
                listOf('G', 'H', 'J', 'L', 'X'),
                listOf('M', 'N', 'P', 'R', 'S'),
                listOf(null, null, null, null, 'T'),
            )
            // Columns: Red (B,C,D), Blue (F,G,H), Green (J,L,M), Yellow (N,P,R), Purple+S (T,V,X,S)
            ReaderChromocodeMode.CODE_4 -> listOf(
                listOf('B', 'F', 'J', 'N', 'T'),
                listOf('C', 'G', 'L', 'P', 'V'),
                listOf('D', 'H', 'M', 'R', 'X'),
                listOf(null, null, null, null, 'S'),
            )
        }
        return rows.map { row -> row.map { ch -> ch?.let(::entry) } }
    }

    fun encodeWord(
        sourceWord: String,
        targetWords: List<String>,
        mode: ReaderChromocodeMode,
    ): ChromocodeWord {
        val targetLetters = targetWords.flatMap { word -> word.filter(Char::isLetter).toList() }
        var targetIndex = 0
        val glyphs = sourceWord.map { character ->
            if (!character.isLetter()) {
                ChromocodeGlyph(character)
            } else {
                val encoded = targetLetters.getOrNull(targetIndex++)
                ChromocodeGlyph(
                    displayedCharacter = character,
                    encodedLetter = encoded,
                    style = encoded?.let { styleForLetter(it, mode) },
                )
            }
        }
        val overflow = targetLetters.drop(targetIndex).map { letter ->
            ChromocodeGlyph(displayedCharacter = '□', encodedLetter = letter, style = styleForLetter(letter, mode))
        }
        return ChromocodeWord(glyphs = glyphs, overflow = overflow)
    }

    /**
     * Checks whether [alignment] is structurally valid for [sourceWordCount] source words
     * and [targetWordCount] translated words without fabricating missing mappings.
     */
    fun isValidAlignment(
        alignment: ReaderWordAlignment?,
        sourceWordCount: Int,
        targetWordCount: Int,
    ): Boolean {
        if (alignment == null) return false
        if (alignment.sourceWordToTargetWordIndices.size != sourceWordCount) return false
        if (sourceWordCount == 0 && targetWordCount == 0) return true
        val mappedValid = alignment.sourceWordToTargetWordIndices.all { targets ->
            targets.all { it in 0 until targetWordCount }
        }
        val insertionsValid = alignment.insertions.all { insertion ->
            insertion.targetWordIndex in 0 until targetWordCount &&
                insertion.afterSourceWordIndex in -1 until sourceWordCount
        }
        if (!mappedValid || !insertionsValid) return false
        if (sourceWordCount > 0 && targetWordCount > 0) {
            val hasAnyLink = alignment.sourceWordToTargetWordIndices.any { it.isNotEmpty() } ||
                alignment.insertions.isNotEmpty()
            if (!hasAnyLink) return false
        }
        return true
    }

    /**
     * Deprecated for reader UI rendering: never invent alignments when a segment lacks valid alignment.
     * Kept solely for backwards compatibility with legacy utilities.
     */
    @Deprecated("Do not fabricate Chromocode alignments in the reader UI; use isValidAlignment instead.")
    fun buildProportionalAlignment(
        sourceWordCount: Int,
        targetWordCount: Int,
    ): ReaderWordAlignment {
        if (sourceWordCount <= 0) {
            val insertions = (0 until targetWordCount.coerceAtLeast(0)).map { idx ->
                ReaderWordInsertion(targetWordIndex = idx, afterSourceWordIndex = -1)
            }
            return ReaderWordAlignment(sourceWordToTargetWordIndices = emptyList(), insertions = insertions)
        }
        if (targetWordCount <= 0) {
            return ReaderWordAlignment(
                sourceWordToTargetWordIndices = List(sourceWordCount) { emptyList() },
                insertions = emptyList(),
            )
        }
        val mapping = MutableList(sourceWordCount) { mutableListOf<Int>() }
        for (targetIdx in 0 until targetWordCount) {
            val mappedSourceIdx = if (sourceWordCount == 1) {
                0
            } else {
                ((targetIdx.toLong() * sourceWordCount.toLong()) / targetWordCount.toLong())
                    .toInt()
                    .coerceIn(0, sourceWordCount - 1)
            }
            mapping[mappedSourceIdx].add(targetIdx)
        }
        return ReaderWordAlignment(
            sourceWordToTargetWordIndices = mapping.map { it.toList() },
            insertions = emptyList(),
        )
    }

    private fun normalizeLetter(character: Char): Char? {
        val lower = character.lowercaseChar()
        val deaccented = Normalizer.normalize(lower.toString(), Normalizer.Form.NFD)
            .firstOrNull { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
            ?: return null
        return when (deaccented) {
            'ß' -> 's'
            'æ' -> 'a'
            'œ' -> 'o'
            else -> deaccented.takeIf(Char::isLetter)
        }
    }

    private fun pairMap(
        letters: String,
        upper: List<ChromocodeTone>,
        lower: List<ChromocodeTone>,
    ): Map<Char, ChromocodeLetterStyle> =
        letters.mapIndexed { index, letter ->
            letter.lowercaseChar() to ChromocodeLetterStyle(
                upperTone = upper[index / lower.size],
                lowerTone = lower[index % lower.size],
            )
        }.toMap()
}
