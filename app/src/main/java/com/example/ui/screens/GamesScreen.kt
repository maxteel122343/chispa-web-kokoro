package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.GameSessionEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.CefrLevel
import com.example.data.model.GameMode
import com.example.data.model.GameType
import com.example.data.model.formatUtcDate
import com.example.data.model.getTargetLanguage
import com.example.data.seed.PracticeCatalog
import com.example.ui.components.ChispaCard
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaCreamDeep
import com.example.ui.theme.ChispaDanger
import com.example.ui.theme.ChispaDangerSoft
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSuccess
import com.example.ui.theme.ChispaSuccessSoft
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily

@Composable
fun GamesScreen(
    activeLanguage: UserLanguageEntity,
    gameSessions: List<GameSessionEntity>,
    onRecordCompletion: (GameType, GameMode, Int, Int, (Int) -> Unit) -> Unit,
    onSpeakText: (String, String) -> Unit,
) {
    var selectedMode by remember { mutableStateOf(GameMode.FREE) }
    var activeGame by remember { mutableStateOf<GameType?>(null) }

    val todayUtc = remember { formatUtcDate() }
    val earnedToday = remember(gameSessions, todayUtc) {
        gameSessions.filter { it.utcDate == todayUtc }.sumOf { it.xpAwarded }
    }
    val targetLang = remember(activeLanguage.code) { getTargetLanguage(activeLanguage.code) }

    if (activeGame != null) {
        BackHandler { activeGame = null }
        when (activeGame) {
            GameType.DETECTIVE -> DetectiveGameView(
                languageCode = activeLanguage.code,
                level = CefrLevel.fromCode(activeLanguage.cefrLevel),
                mode = selectedMode,
                onBack = { activeGame = null },
                onSpeakText = onSpeakText,
                onFinish = { score, max, cb -> onRecordCompletion(GameType.DETECTIVE, selectedMode, score, max, cb) },
            )
            GameType.SENTENCE_ORDER -> SentenceOrderGameView(
                languageCode = activeLanguage.code,
                mode = selectedMode,
                onBack = { activeGame = null },
                onSpeakText = onSpeakText,
                onFinish = { score, max, cb -> onRecordCompletion(GameType.SENTENCE_ORDER, selectedMode, score, max, cb) },
            )
            GameType.VOCABULARY_PAIRS -> VocabularyPairsGameView(
                languageCode = activeLanguage.code,
                mode = selectedMode,
                onBack = { activeGame = null },
                onSpeakText = onSpeakText,
                onFinish = { score, max, cb -> onRecordCompletion(GameType.VOCABULARY_PAIRS, selectedMode, score, max, cb) },
            )
            null -> Unit
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ChispaCream)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Games", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily))
                Text(
                    "${targetLang.flagEmoji} ${targetLang.name} · ${activeLanguage.cefrLevel}",
                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                )

                // Daily UTC XP cap card
                ChispaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Daily Game XP (UTC)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "$earnedToday / ${PracticeCatalog.DAILY_GAME_XP_CAP} XP",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = MonoFontFamily,
                                    color = ChispaSparkDark,
                                ),
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (earnedToday.toFloat() / PracticeCatalog.DAILY_GAME_XP_CAP).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = ChispaSpark,
                            trackColor = ChispaCreamDeep,
                        )
                    }
                }

                // Mode selector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GameMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(mode.label) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("game_mode_${mode.id}"),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ChispaSparkSoft,
                                selectedLabelColor = ChispaSparkDark,
                            ),
                        )
                    }
                }
            }
        }

        items(GameType.entries, key = { it.id }) { game ->
            val icon = when (game) {
                GameType.DETECTIVE -> Icons.Default.Search
                GameType.SENTENCE_ORDER -> Icons.Default.SortByAlpha
                GameType.VOCABULARY_PAIRS -> Icons.Default.Link
            }
            Surface(
                onClick = { activeGame = game },
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .testTag("game_card_${game.id}"),
                shape = RoundedCornerShape(16.dp),
                color = ChispaSurface,
                border = BorderStroke(1.dp, ChispaBorder),
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = ChispaSparkSoft,
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = ChispaSparkDark,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(game.title, style = MaterialTheme.typography.titleMedium)
                        Text(
                            game.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                        )
                    }
                    Icon(Icons.Default.PlayArrow, contentDescription = "Start ${game.title}", tint = ChispaSpark)
                }
            }
        }

        if (gameSessions.isNotEmpty()) {
            item {
                Text(
                    "Recent History",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .padding(top = 8.dp),
                )
            }
            items(gameSessions.take(8), key = { it.id }) { session ->
                ChispaCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                GameType.fromId(session.gameType).title,
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                "${session.mode.uppercase()} · ${session.utcDate}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    color = ChispaInkMuted,
                                ),
                            )
                        }
                        Text(
                            "${session.score}/${session.maxScore} · +${session.xpAwarded} XP",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                color = ChispaSparkDark,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetectiveGameView(
    languageCode: String,
    level: CefrLevel,
    mode: GameMode,
    onBack: () -> Unit,
    onSpeakText: (String, String) -> Unit,
    onFinish: (Int, Int, (Int) -> Unit) -> Unit,
) {
    val challenges = remember(languageCode, level) { PracticeCatalog.detectiveChallenges(languageCode, level) }
    var index by remember { mutableIntStateOf(0) }
    var pickedFragment by remember { mutableStateOf<Int?>(null) }
    var pickedOption by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var xpAwarded by remember { mutableStateOf<Int?>(null) }

    val current = challenges.getOrNull(index)

    GameScaffold(title = "Error Detective · ${mode.label}", onBack = onBack) {
        if (finished || current == null) {
            GameSummaryCard(
                score = score,
                maxScore = challenges.size,
                xpAwarded = xpAwarded,
                onBack = onBack,
            )
        } else {
            Text(
                "Challenge ${index + 1} / ${challenges.size}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, color = ChispaInkMuted),
            )
            Text("Tap the incorrect fragment in this sentence:", style = MaterialTheme.typography.titleMedium)

            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                FlowRow(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    current.fragments.forEachIndexed { fIdx, part ->
                        val isErrorFound = pickedFragment == current.errorIndex && fIdx == current.errorIndex
                        val isWrongPick = pickedFragment == fIdx && fIdx != current.errorIndex
                        val bg = when {
                            isErrorFound -> ChispaSuccessSoft
                            isWrongPick -> ChispaDangerSoft
                            else -> ChispaCream
                        }
                        val border = when {
                            isErrorFound -> ChispaSuccess
                            isWrongPick -> ChispaDanger
                            else -> ChispaBorder
                        }
                        Surface(
                            onClick = {
                                if (pickedOption == null && pickedFragment != current.errorIndex) {
                                    pickedFragment = fIdx
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            color = bg,
                            border = BorderStroke(1.5.dp, border),
                        ) {
                            Text(
                                text = part,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            }

            if (pickedFragment == current.errorIndex) {
                Text("Great eye! Now choose the natural fix:", style = MaterialTheme.typography.titleSmall)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    current.options.forEachIndexed { optIdx, opt ->
                        val answered = pickedOption != null
                        val isCorrect = optIdx == current.correctOptionIndex
                        val isSelected = pickedOption == optIdx
                        val bg = when {
                            answered && isCorrect -> ChispaSuccessSoft
                            answered && isSelected && !isCorrect -> ChispaDangerSoft
                            else -> ChispaSurface
                        }
                        Surface(
                            onClick = {
                                if (!answered) {
                                    pickedOption = optIdx
                                    if (optIdx == current.correctOptionIndex) score += 1
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            border = BorderStroke(1.dp, if (answered && isCorrect) ChispaSuccess else ChispaBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(opt, style = MaterialTheme.typography.bodyLarge)
                                if (answered && isCorrect) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Correct", tint = ChispaSuccess)
                                }
                            }
                        }
                    }
                }
            } else if (pickedFragment != null) {
                Text(
                    "Not that fragment — look closely at the grammar and try again.",
                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaDanger),
                )
            }

            if (pickedOption != null) {
                ChispaCard(containerColor = ChispaSuccessSoft, borderColor = ChispaSuccess.copy(alpha = 0.35f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            current.buildCorrectedSentence(),
                            style = MaterialTheme.typography.titleSmall.copy(color = ChispaSuccess),
                        )
                        Text(current.explanation, style = MaterialTheme.typography.bodySmall)
                        Row {
                            IconButton(onClick = { onSpeakText(current.buildCorrectedSentence(), "det_${current.id}") }) {
                                Icon(Icons.Default.VolumeUp, contentDescription = "Listen to corrected sentence", tint = ChispaSuccess)
                            }
                        }
                    }
                }
                Button(
                    onClick = {
                        if (index < challenges.lastIndex) {
                            index += 1
                            pickedFragment = null
                            pickedOption = null
                        } else {
                            finished = true
                            onFinish(score, challenges.size) { awarded -> xpAwarded = awarded }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                ) {
                    Text(if (index < challenges.lastIndex) "Next Challenge" else "Finish Game")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SentenceOrderGameView(
    languageCode: String,
    mode: GameMode,
    onBack: () -> Unit,
    onSpeakText: (String, String) -> Unit,
    onFinish: (Int, Int, (Int) -> Unit) -> Unit,
) {
    val challenges = remember(languageCode) { PracticeCatalog.sentenceOrderChallenges(languageCode) }
    var index by remember { mutableIntStateOf(0) }
    val selected = remember { mutableStateListOf<Int>() }
    var checked by remember { mutableStateOf(false) }
    var lastCorrect by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }
    var xpAwarded by remember { mutableStateOf<Int?>(null) }

    val current = challenges.getOrNull(index)

    GameScaffold(title = "Sentence Order · ${mode.label}", onBack = onBack) {
        if (finished || current == null) {
            GameSummaryCard(score = score, maxScore = challenges.size, xpAwarded = xpAwarded, onBack = onBack)
        } else {
            Text(
                "Challenge ${index + 1} / ${challenges.size}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily, color = ChispaInkMuted),
            )
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("MEANING", style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, color = ChispaInkMuted))
                    Text(current.clue, style = MaterialTheme.typography.titleMedium)
                }
            }

            // Built sentence box
            ChispaCard(
                containerColor = ChispaSurface,
                borderColor = if (checked) (if (lastCorrect) ChispaSuccess else ChispaDanger) else ChispaBorder,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 76.dp),
            ) {
                if (selected.isEmpty()) {
                    Text(
                        "Tap fragments below to build the sentence…",
                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                        modifier = Modifier.padding(14.dp),
                    )
                } else {
                    FlowRow(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        selected.forEach { fragIdx ->
                            Surface(
                                onClick = { if (!checked) selected.remove(fragIdx) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = ChispaSparkSoft,
                                border = BorderStroke(1.dp, ChispaSpark),
                            ) {
                                Text(
                                    current.shuffledFragments[fragIdx],
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.bodyMedium.copy(color = ChispaSparkDark, fontWeight = FontWeight.Medium),
                                )
                            }
                        }
                    }
                }
            }

            // Available pool
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                current.shuffledFragments.forEachIndexed { fragIdx, text ->
                    val used = fragIdx in selected
                    Surface(
                        onClick = { if (!used && !checked) selected.add(fragIdx) },
                        enabled = !used && !checked,
                        modifier = Modifier.heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp),
                        color = if (used) ChispaCreamDeep else ChispaSurface,
                        border = BorderStroke(1.dp, ChispaBorder),
                    ) {
                        Text(
                            text = text,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                color = if (used) ChispaInkMuted else ChispaInk,
                            ),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            if (!checked) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { selected.clear() },
                        modifier = Modifier.heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear")
                    }
                    Button(
                        onClick = {
                            val built = selected.joinToString(current.separator) { current.shuffledFragments[it] }.trim()
                            val ok = current.acceptedSentences.any { it.trim().equals(built, ignoreCase = true) }
                            lastCorrect = ok
                            if (ok) score += 1
                            checked = true
                        },
                        enabled = selected.size == current.shuffledFragments.size,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                    ) {
                        Text("Check Sentence")
                    }
                }
            } else {
                ChispaCard(
                    containerColor = if (lastCorrect) ChispaSuccessSoft else ChispaDangerSoft,
                    borderColor = if (lastCorrect) ChispaSuccess else ChispaDanger,
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            if (lastCorrect) "Spot on!" else "Canonical sentence:",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = if (lastCorrect) ChispaSuccess else ChispaDanger,
                            ),
                        )
                        Text(current.canonicalSentence, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium))
                        Text(current.explanation, style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { onSpeakText(current.canonicalSentence, "so_${current.id}") }) {
                            Icon(Icons.Default.VolumeUp, contentDescription = "Listen", tint = ChispaInk)
                        }
                    }
                }
                Button(
                    onClick = {
                        if (index < challenges.lastIndex) {
                            index += 1
                            selected.clear()
                            checked = false
                        } else {
                            finished = true
                            onFinish(score, challenges.size) { awarded -> xpAwarded = awarded }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                ) {
                    Text(if (index < challenges.lastIndex) "Next Challenge" else "Finish Game")
                }
            }
        }
    }
}

@Composable
private fun VocabularyPairsGameView(
    languageCode: String,
    mode: GameMode,
    onBack: () -> Unit,
    onSpeakText: (String, String) -> Unit,
    onFinish: (Int, Int, (Int) -> Unit) -> Unit,
) {
    val pairs = remember(languageCode) { PracticeCatalog.vocabularyPairs(languageCode) }
    val shuffledMeanings = remember(pairs) { pairs.shuffled() }
    var selectedTermId by remember { mutableStateOf<String?>(null) }
    val matchedIds = remember { mutableStateListOf<String>() }
    val missedTermIds = remember { mutableStateListOf<String>() }
    var lastError by remember { mutableStateOf<String?>(null) }
    var finished by remember { mutableStateOf(false) }
    var xpAwarded by remember { mutableStateOf<Int?>(null) }

    GameScaffold(title = "Vocabulary Pairs · ${mode.label}", onBack = onBack) {
        if (finished) {
            val firstTryScore = (pairs.size - missedTermIds.distinct().size).coerceAtLeast(0)
            GameSummaryCard(
                score = firstTryScore,
                maxScore = pairs.size,
                xpAwarded = xpAwarded,
                onBack = onBack,
            )
        } else {
            Text(
                "Match each term with its meaning (${matchedIds.size}/${pairs.size}):",
                style = MaterialTheme.typography.titleSmall,
            )
            if (lastError != null) {
                Text(lastError!!, style = MaterialTheme.typography.bodySmall.copy(color = ChispaDanger))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    pairs.forEach { item ->
                        val matched = item.id in matchedIds
                        val selected = selectedTermId == item.id
                        Surface(
                            onClick = {
                                if (!matched) {
                                    selectedTermId = item.id
                                    lastError = null
                                    onSpeakText(item.term, "vp_${item.id}")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                matched -> ChispaSuccessSoft
                                selected -> ChispaSparkSoft
                                else -> ChispaSurface
                            },
                            border = BorderStroke(
                                1.5.dp,
                                when {
                                    matched -> ChispaSuccess
                                    selected -> ChispaSpark
                                    else -> ChispaBorder
                                },
                            ),
                        ) {
                            Text(
                                text = item.term,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    shuffledMeanings.forEach { item ->
                        val matched = item.id in matchedIds
                        Surface(
                            onClick = {
                                val pick = selectedTermId
                                if (!matched && pick != null) {
                                    if (pick == item.id) {
                                        matchedIds.add(item.id)
                                        selectedTermId = null
                                        lastError = null
                                        if (matchedIds.size == pairs.size) {
                                            finished = true
                                            val firstTry = (pairs.size - missedTermIds.distinct().size).coerceAtLeast(0)
                                            onFinish(firstTry, pairs.size) { awarded -> xpAwarded = awarded }
                                        }
                                    } else {
                                        missedTermIds.add(pick)
                                        lastError = "Not a match — try again!"
                                        selectedTermId = null
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = if (matched) ChispaSuccessSoft else ChispaSurface,
                            border = BorderStroke(1.dp, if (matched) ChispaSuccess else ChispaBorder),
                        ) {
                            Text(
                                text = item.meaning,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ChispaCream)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to games", tint = ChispaInk)
                }
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily))
            }
            content()
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun GameSummaryCard(
    score: Int,
    maxScore: Int,
    xpAwarded: Int?,
    onBack: () -> Unit,
) {
    ChispaCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ChispaSuccess, modifier = Modifier.size(48.dp))
            Text("Session Complete!", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily))
            Text(
                "$score / $maxScore first-try accuracy",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily, color = ChispaInkSecondary),
            )
            if (xpAwarded != null) {
                Text(
                    if (xpAwarded > 0) "+$xpAwarded XP earned" else "Daily 45 XP cap reached (UTC)",
                    style = MaterialTheme.typography.titleSmall.copy(color = ChispaSparkDark),
                )
            }
            Button(
                onClick = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
            ) {
                Text("Back to Games")
            }
        }
    }
}
