package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.GameSessionEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.CefrLevel
import com.example.data.model.DetectiveChallenge
import com.example.data.model.GameMode
import com.example.data.model.GameType
import com.example.data.model.PracticeCatalog
import com.example.data.model.SentenceOrderChallenge
import com.example.data.model.SupportedLanguages
import com.example.data.model.VocabularyPairItem
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.ErrorRedSoft
import com.example.ui.theme.InfoBlue
import com.example.ui.theme.InfoBlueSoft
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.SparkAmberSoft
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenSoft
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun GamesScreen(
    activeLanguage: UserLanguageEntity?,
    gameSessions: List<GameSessionEntity>,
    onCompleteGame: (GameType, GameMode, Int, Int, String) -> Unit,
    onSpeakText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val langCode = activeLanguage?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
    val language = SupportedLanguages.byCode(langCode)
    val level = CefrLevel.fromCode(activeLanguage?.cefrLevel ?: "A1")

    var selectedMode by rememberSaveable { mutableStateOf(GameMode.FREE) }
    var activeGame by rememberSaveable { mutableStateOf<GameType?>(null) }

    val todayUtc = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
    }
    val earnedToday = remember(gameSessions, todayUtc) {
        gameSessions.filter { it.utcDate == todayUtc }.sumOf { it.xpAwarded }
    }

    if (activeGame != null) {
        BackHandler { activeGame = null }
        when (activeGame) {
            GameType.DETECTIVE -> ErrorDetectivePlayView(
                languageCode = langCode,
                level = level,
                mode = selectedMode,
                earnedToday = earnedToday,
                onSpeakText = onSpeakText,
                onFinish = { score, max, details ->
                    onCompleteGame(GameType.DETECTIVE, selectedMode, score, max, details)
                },
                onClose = { activeGame = null },
                modifier = modifier,
            )
            GameType.SENTENCE_ORDER -> SentenceOrderPlayView(
                languageCode = langCode,
                mode = selectedMode,
                earnedToday = earnedToday,
                onSpeakText = onSpeakText,
                onFinish = { score, max, details ->
                    onCompleteGame(GameType.SENTENCE_ORDER, selectedMode, score, max, details)
                },
                onClose = { activeGame = null },
                modifier = modifier,
            )
            GameType.VOCABULARY_PAIRS -> VocabularyPairsPlayView(
                languageCode = langCode,
                mode = selectedMode,
                earnedToday = earnedToday,
                onSpeakText = onSpeakText,
                onFinish = { score, max, details ->
                    onCompleteGame(GameType.VOCABULARY_PAIRS, selectedMode, score, max, details)
                },
                onClose = { activeGame = null },
                modifier = modifier,
            )
            null -> Unit
        }
        return
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Games",
                            style = MaterialTheme.typography.headlineLarge.copy(color = InkPrimary),
                        )
                        Text(
                            text = "${language.flagEmoji} ${language.name} · ${level.code} · Offline ready",
                            style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SparkOrangeSoft,
                        border = BorderStroke(1.dp, SparkOrange.copy(alpha = 0.3f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Daily game XP",
                                tint = SparkOrangeDark,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "$earnedToday/${PracticeCatalog.DAILY_GAME_XP_CAP} XP",
                                style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark),
                            )
                        }
                    }
                }
            }

            // Daily XP cap card with mascot
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = ChispaWhite,
                    border = BorderStroke(1.dp, ChispaBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_chispa_mascot),
                            contentDescription = "Chispa games coach",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (earnedToday >= PracticeCatalog.DAILY_GAME_XP_CAP) {
                                    "Meta diária atingida! Jogue à vontade."
                                } else {
                                    "Faltam ${PracticeCatalog.DAILY_GAME_XP_CAP - earnedToday} XP para o limite diário"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary),
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = {
                                    (earnedToday.toFloat() / PracticeCatalog.DAILY_GAME_XP_CAP).coerceIn(0f, 1f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = SparkOrange,
                                trackColor = SparkOrangeSoft,
                            )
                        }
                    }
                }
            }

            // Mode selector chips
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    GameMode.entries.forEach { mode ->
                        val active = mode == selectedMode
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("game_mode_${mode.id}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) SparkOrange else ChispaWhite,
                            border = BorderStroke(1.dp, if (active) SparkOrange else ChispaBorder),
                            onClick = { selectedMode = mode },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (active) ChispaWhite else InkPrimary,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            // Three core game cards
            item {
                GameHubCard(
                    title = "Error Detective",
                    subtitle = "Encontre o trecho errado e escolha a correção natural.",
                    playsCount = gameSessions.count { it.gameType == GameType.DETECTIVE.id },
                    icon = Icons.Rounded.Policy,
                    iconBg = Color(0xFF2563EB),
                    testTag = "play_game_detective",
                    onClick = { activeGame = GameType.DETECTIVE },
                )
            }
            item {
                GameHubCard(
                    title = "Sentence Order",
                    subtitle = "Monte frases naturais tocando nos fragmentos embaralhados.",
                    playsCount = gameSessions.count { it.gameType == GameType.SENTENCE_ORDER.id },
                    icon = Icons.Rounded.SortByAlpha,
                    iconBg = SuccessGreen,
                    testTag = "play_game_sentence_order",
                    onClick = { activeGame = GameType.SENTENCE_ORDER },
                )
            }
            item {
                GameHubCard(
                    title = "Vocabulary Pairs",
                    subtitle = "Conecte expressões reais ao significado de primeira.",
                    playsCount = gameSessions.count { it.gameType == GameType.VOCABULARY_PAIRS.id },
                    icon = Icons.Rounded.Extension,
                    iconBg = Color(0xFF9333EA),
                    testTag = "play_game_vocabulary_pairs",
                    onClick = { activeGame = GameType.VOCABULARY_PAIRS },
                )
            }

            // History section
            if (gameSessions.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Histórico recente",
                        style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                    )
                }
                items(gameSessions.take(8), key = { it.id }) { session ->
                    val type = GameType.fromId(session.gameType)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = ChispaWhite,
                        border = BorderStroke(1.dp, ChispaBorder),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = type.title,
                                    style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary),
                                )
                                Text(
                                    text = "${session.utcDate} · ${session.mode.replaceFirstChar { it.uppercase() }} · ${session.score}/${session.maxScore}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (session.xpAwarded > 0) SparkOrangeSoft else ChispaCream,
                            ) {
                                Text(
                                    text = "+${session.xpAwarded} XP",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = if (session.xpAwarded > 0) SparkOrangeDark else InkMuted,
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GameHubCard(
    title: String,
    subtitle: String,
    playsCount: Int,
    icon: ImageVector,
    iconBg: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = ChispaWhite,
        border = BorderStroke(1.dp, ChispaBorder),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(iconBg, shape = CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = ChispaWhite,
                    modifier = Modifier.size(24.dp),
                )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (playsCount == 0) "5 desafios · sem cronômetro" else "$playsCount partidas concluídas",
                    style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SparkOrange,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Jogar",
                        style = MaterialTheme.typography.labelLarge.copy(color = ChispaWhite),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = ChispaWhite,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GameTopBar(
    title: String,
    progressText: String,
    progressFraction: Float,
    onClose: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier.testTag("game_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Voltar aos jogos",
                    tint = InkPrimary,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(color = InkPrimary),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = progressText,
                style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        LinearProgressIndicator(
            progress = { progressFraction.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50)),
            color = SparkOrange,
            trackColor = SparkOrangeSoft,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ErrorDetectivePlayView(
    languageCode: String,
    level: CefrLevel,
    mode: GameMode,
    earnedToday: Int,
    onSpeakText: (String) -> Unit,
    onFinish: (score: Int, maxScore: Int, detailsJson: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val challenges = remember(languageCode, level) {
        PracticeCatalog.detectiveChallenges(languageCode, level)
    }
    var index by remember { mutableIntStateOf(0) }
    var pickedFragmentIndex by remember { mutableStateOf<Int?>(null) }
    var pickedOptionIndex by remember { mutableStateOf<Int?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var completed by remember { mutableStateOf(false) }

    if (completed) {
        val xp = PracticeCatalog.calculateGameXp(score, earnedToday)
        GameSummaryView(
            gameTitle = "Error Detective",
            mode = mode,
            score = score,
            maxScore = challenges.size,
            xpEarned = xp,
            onPlayAgain = {
                index = 0
                pickedFragmentIndex = null
                pickedOptionIndex = null
                score = 0
                completed = false
            },
            onBack = onClose,
            modifier = modifier,
        )
        return
    }

    val current: DetectiveChallenge = challenges[index]
    val fragmentCorrect = pickedFragmentIndex == current.errorIndex
    val step2Answered = pickedOptionIndex != null
    val optionCorrect = pickedOptionIndex == current.correctOptionIndex
    val correctedSentence = current.buildCorrectedSentence()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GameTopBar(
            title = "Error Detective",
            progressText = "${index + 1}/${challenges.size}",
            progressFraction = (index + 1).toFloat() / challenges.size,
            onClose = onClose,
        )

        Text(
            text = "1. Toque no trecho que tem um erro:",
            style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = ChispaWhite,
            border = BorderStroke(1.dp, ChispaBorder),
        ) {
            FlowRow(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                current.fragments.forEachIndexed { fragIdx, fragment ->
                    val isPicked = pickedFragmentIndex == fragIdx
                    val isErrorSpot = fragIdx == current.errorIndex
                    val bg = when {
                        pickedFragmentIndex == null -> ChispaCream
                        isPicked && isErrorSpot -> SuccessGreenSoft
                        isPicked && !isErrorSpot -> ErrorRedSoft
                        isErrorSpot -> SparkAmberSoft
                        else -> ChispaCream
                    }
                    val border = when {
                        pickedFragmentIndex == null -> ChispaBorder
                        isPicked && isErrorSpot -> SuccessGreen
                        isPicked && !isErrorSpot -> ErrorRed
                        isErrorSpot -> SparkAmber
                        else -> ChispaBorder
                    }
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("detective_fragment_$fragIdx"),
                        shape = RoundedCornerShape(14.dp),
                        color = bg,
                        border = BorderStroke(1.5.dp, border),
                        enabled = pickedFragmentIndex == null,
                        onClick = { pickedFragmentIndex = fragIdx },
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = fragment,
                                style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = pickedFragmentIndex != null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (fragmentCorrect) {
                        "Acertou o erro! Agora escolha a correção natural:"
                    } else {
                        "O trecho com erro era \"${current.fragments[current.errorIndex]}\". Escolha a correção:"
                    },
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = if (fragmentCorrect) SuccessGreen else ErrorRed,
                    ),
                )

                current.options.forEachIndexed { optIdx, option ->
                    val letter = listOf("A", "B", "C").getOrElse(optIdx) { "?" }
                    val isPicked = pickedOptionIndex == optIdx
                    val isRight = optIdx == current.correctOptionIndex
                    val bg = when {
                        !step2Answered -> ChispaWhite
                        isRight -> SuccessGreenSoft
                        isPicked -> ErrorRedSoft
                        else -> ChispaWhite
                    }
                    val border = when {
                        !step2Answered -> ChispaBorder
                        isRight -> SuccessGreen
                        isPicked -> ErrorRed
                        else -> ChispaBorder
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("detective_option_$optIdx"),
                        shape = RoundedCornerShape(16.dp),
                        color = bg,
                        border = BorderStroke(1.5.dp, border),
                        enabled = !step2Answered,
                        onClick = {
                            pickedOptionIndex = optIdx
                            if (fragmentCorrect && optIdx == current.correctOptionIndex) {
                                score++
                            }
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .background(ChispaCream, shape = CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = letter,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = InkPrimary,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                            }
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyLarge.copy(color = InkPrimary),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = step2Answered) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = if (fragmentCorrect && optionCorrect) SuccessGreenSoft else SparkAmberSoft,
                border = BorderStroke(
                    1.dp,
                    if (fragmentCorrect && optionCorrect) SuccessGreen.copy(alpha = 0.4f) else SparkAmber.copy(alpha = 0.5f),
                ),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (fragmentCorrect && optionCorrect) "Boa! Ponto garantido." else "Quase lá! Confira a forma correta:",
                        style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary),
                    )
                    Text(
                        text = correctedSentence,
                        style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                    )
                    Text(
                        text = current.explanation,
                        style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { onSpeakText(correctedSentence) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Ouvir frase correta",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ouvir")
                        }
                        Button(
                            onClick = {
                                if (index < challenges.lastIndex) {
                                    index++
                                    pickedFragmentIndex = null
                                    pickedOptionIndex = null
                                } else {
                                    onFinish(score, challenges.size, "{\"game\":\"detective\"}")
                                    completed = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SparkOrange,
                                contentColor = ChispaWhite,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("detective_next_button"),
                        ) {
                            Text(if (index < challenges.lastIndex) "Próximo" else "Ver resultado")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SentenceOrderPlayView(
    languageCode: String,
    mode: GameMode,
    earnedToday: Int,
    onSpeakText: (String) -> Unit,
    onFinish: (score: Int, maxScore: Int, detailsJson: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val challenges = remember(languageCode) {
        PracticeCatalog.sentenceOrderChallenges(languageCode)
    }
    var index by remember { mutableIntStateOf(0) }
    val selectedIndices = remember { mutableStateListOf<Int>() }
    var checked by remember { mutableStateOf(false) }
    var isCorrect by remember { mutableStateOf(false) }
    var score by remember { mutableIntStateOf(0) }
    var completed by remember { mutableStateOf(false) }

    if (completed) {
        val xp = PracticeCatalog.calculateGameXp(score, earnedToday)
        GameSummaryView(
            gameTitle = "Sentence Order",
            mode = mode,
            score = score,
            maxScore = challenges.size,
            xpEarned = xp,
            onPlayAgain = {
                index = 0
                selectedIndices.clear()
                checked = false
                isCorrect = false
                score = 0
                completed = false
            },
            onBack = onClose,
            modifier = modifier,
        )
        return
    }

    val current: SentenceOrderChallenge = challenges[index]
    val assembled = selectedIndices.joinToString(current.separator) { current.shuffledFragments[it] }.trim()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        GameTopBar(
            title = "Sentence Order",
            progressText = "${index + 1}/${challenges.size}",
            progressFraction = (index + 1).toFloat() / challenges.size,
            onClose = onClose,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = InfoBlueSoft,
            border = BorderStroke(1.dp, InfoBlue.copy(alpha = 0.25f)),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "PISTA",
                    style = MaterialTheme.typography.labelSmall.copy(color = InfoBlue, fontWeight = FontWeight.Bold),
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = current.clue,
                    style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                )
            }
        }

        // Answer slot
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp),
            shape = RoundedCornerShape(18.dp),
            color = ChispaWhite,
            border = BorderStroke(
                1.5.dp,
                when {
                    !checked -> ChispaBorder
                    isCorrect -> SuccessGreen
                    else -> ErrorRed
                },
            ),
        ) {
            if (selectedIndices.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        text = "Toque nos blocos abaixo para montar a frase",
                        style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                    )
                }
            } else {
                FlowRow(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    selectedIndices.forEachIndexed { pos, fragIdx ->
                        Surface(
                            modifier = Modifier.heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = SparkOrangeSoft,
                            border = BorderStroke(1.dp, SparkOrange),
                            enabled = !checked,
                            onClick = { selectedIndices.removeAt(pos) },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = current.shuffledFragments[fragIdx],
                                    style = MaterialTheme.typography.bodyLarge.copy(color = SparkOrangeDark),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Word bank
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            current.shuffledFragments.forEachIndexed { fragIdx, frag ->
                val used = selectedIndices.contains(fragIdx)
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("order_chip_$fragIdx"),
                    shape = RoundedCornerShape(12.dp),
                    color = if (used) ChispaCream else ChispaWhite,
                    border = BorderStroke(1.dp, if (used) ChispaBorder.copy(alpha = 0.5f) else ChispaBorder),
                    enabled = !used && !checked,
                    onClick = { selectedIndices.add(fragIdx) },
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = frag,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                color = if (used) InkMuted.copy(alpha = 0.4f) else InkPrimary,
                            ),
                        )
                    }
                }
            }
        }

        if (!checked) {
            Button(
                onClick = {
                    val normalizedUser = assembled.replace(Regex("\\s+"), " ").trim().lowercase()
                    val matched = current.acceptedSentences.any {
                        it.replace(Regex("\\s+"), " ").trim().lowercase() == normalizedUser
                    }
                    isCorrect = matched
                    if (matched) score++
                    checked = true
                },
                enabled = selectedIndices.size == current.shuffledFragments.size,
                colors = ButtonDefaults.buttonColors(containerColor = SparkOrange, contentColor = ChispaWhite),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("order_check_button"),
            ) {
                Text("Conferir frase")
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = if (isCorrect) SuccessGreenSoft else ErrorRedSoft,
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isCorrect) "Ordem perfeita!" else "Resposta esperada:",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = if (isCorrect) SuccessGreen else ErrorRed,
                        ),
                    )
                    Text(
                        text = current.canonicalSentence,
                        style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                    )
                    Text(
                        text = current.explanation,
                        style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSpeakText(current.canonicalSentence) },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Ouvir frase",
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Ouvir")
                        }
                        Button(
                            onClick = {
                                if (index < challenges.lastIndex) {
                                    index++
                                    selectedIndices.clear()
                                    checked = false
                                    isCorrect = false
                                } else {
                                    onFinish(score, challenges.size, "{\"game\":\"sentence_order\"}")
                                    completed = true
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SparkOrange, contentColor = ChispaWhite),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("order_next_button"),
                        ) {
                            Text(if (index < challenges.lastIndex) "Próximo" else "Ver resultado")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VocabularyPairsPlayView(
    languageCode: String,
    mode: GameMode,
    earnedToday: Int,
    onSpeakText: (String) -> Unit,
    onFinish: (score: Int, maxScore: Int, detailsJson: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pairs = remember(languageCode) { PracticeCatalog.vocabularyPairs(languageCode) }
    val shuffledMeanings = remember(pairs) { pairs.shuffled() }

    var selectedTermId by remember { mutableStateOf<String?>(null) }
    var selectedMeaningId by remember { mutableStateOf<String?>(null) }
    val solvedIds = remember { mutableStateListOf<String>() }
    val assistedIds = remember { mutableStateListOf<String>() }
    var feedback by remember { mutableStateOf<String?>(null) }
    var feedbackIsError by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }

    val firstTryScore = pairs.count { solvedIds.contains(it.id) && !assistedIds.contains(it.id) }

    if (completed) {
        val xp = PracticeCatalog.calculateGameXp(firstTryScore, earnedToday)
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(ChispaCream)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GameSummaryBanner(
                gameTitle = "Vocabulary Pairs",
                mode = mode,
                score = firstTryScore,
                maxScore = pairs.size,
                xpEarned = xp,
            )
            Text(
                text = "Exemplos para fixar",
                style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
            )
            pairs.forEach { item: VocabularyPairItem ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = ChispaWhite,
                    border = BorderStroke(1.dp, ChispaBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${item.term} — ${item.meaning}",
                                style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary),
                            )
                            Text(
                                text = item.exampleSentence,
                                style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                            )
                            Text(
                                text = item.translation,
                                style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                            )
                        }
                        IconButton(onClick = { onSpeakText(item.exampleSentence) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Ouvir exemplo",
                                tint = SparkOrangeDark,
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onClose,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp),
                ) {
                    Text("Voltar")
                }
                Button(
                    onClick = {
                        selectedTermId = null
                        selectedMeaningId = null
                        solvedIds.clear()
                        assistedIds.clear()
                        feedback = null
                        completed = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SparkOrange, contentColor = ChispaWhite),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp),
                ) {
                    Text("Jogar de novo")
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GameTopBar(
            title = "Vocabulary Pairs",
            progressText = "${solvedIds.size}/${pairs.size}",
            progressFraction = solvedIds.size.toFloat() / pairs.size,
            onClose = onClose,
        )
        Text(
            text = "Selecione um termo e seu significado, depois toque em Conferir par.",
            style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "TERMO",
                    style = MaterialTheme.typography.labelSmall.copy(color = InkMuted),
                )
                pairs.forEach { item ->
                    val solved = solvedIds.contains(item.id)
                    val selected = selectedTermId == item.id
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            solved -> SuccessGreenSoft
                            selected -> SparkOrangeSoft
                            else -> ChispaWhite
                        },
                        border = BorderStroke(
                            1.5.dp,
                            when {
                                solved -> SuccessGreen
                                selected -> SparkOrange
                                else -> ChispaBorder
                            },
                        ),
                        enabled = !solved,
                        onClick = { selectedTermId = item.id },
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = item.term,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    color = if (solved) SuccessGreen else InkPrimary,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "SIGNIFICADO",
                    style = MaterialTheme.typography.labelSmall.copy(color = InkMuted),
                )
                shuffledMeanings.forEach { item ->
                    val solved = solvedIds.contains(item.id)
                    val selected = selectedMeaningId == item.id
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            solved -> SuccessGreenSoft
                            selected -> SparkOrangeSoft
                            else -> ChispaWhite
                        },
                        border = BorderStroke(
                            1.5.dp,
                            when {
                                solved -> SuccessGreen
                                selected -> SparkOrange
                                else -> ChispaBorder
                            },
                        ),
                        enabled = !solved,
                        onClick = { selectedMeaningId = item.id },
                    ) {
                        Box(
                            contentAlignment = Alignment.CenterStart,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Text(
                                text = item.meaning,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = if (solved) SuccessGreen else InkPrimary,
                                ),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(visible = feedback != null) {
            feedback?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (feedbackIsError) ErrorRedSoft else SuccessGreenSoft,
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = if (feedbackIsError) ErrorRed else SuccessGreen,
                        ),
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
        }

        Button(
            onClick = {
                val termId = selectedTermId ?: return@Button
                val meanId = selectedMeaningId ?: return@Button
                if (termId == meanId) {
                    solvedIds.add(termId)
                    val matched = pairs.first { it.id == termId }
                    onSpeakText(matched.term)
                    feedback = "Par certo! \"${matched.term}\" = ${matched.meaning}"
                    feedbackIsError = false
                    selectedTermId = null
                    selectedMeaningId = null
                    if (solvedIds.size == pairs.size) {
                        val finalFirstTry = pairs.count { !assistedIds.contains(it.id) }
                        onFinish(finalFirstTry, pairs.size, "{\"game\":\"vocabulary_pairs\"}")
                        completed = true
                    }
                } else {
                    if (!assistedIds.contains(termId)) assistedIds.add(termId)
                    if (!assistedIds.contains(meanId)) assistedIds.add(meanId)
                    feedback = "Não combina ainda — ambos os itens perderam o bônus de primeira tentativa."
                    feedbackIsError = true
                }
            },
            enabled = selectedTermId != null && selectedMeaningId != null,
            colors = ButtonDefaults.buttonColors(containerColor = SparkOrange, contentColor = ChispaWhite),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("pairs_check_button"),
        ) {
            Text("Conferir par")
        }
    }
}

@Composable
private fun GameSummaryView(
    gameTitle: String,
    mode: GameMode,
    score: Int,
    maxScore: Int,
    xpEarned: Int,
    onPlayAgain: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ChispaCream)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        GameSummaryBanner(
            gameTitle = gameTitle,
            mode = mode,
            score = score,
            maxScore = maxScore,
            xpEarned = xpEarned,
        )
        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp),
            ) {
                Text("Voltar aos jogos")
            }
            Button(
                onClick = onPlayAgain,
                colors = ButtonDefaults.buttonColors(containerColor = SparkOrange, contentColor = ChispaWhite),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Repetir")
            }
        }
    }
}

@Composable
private fun GameSummaryBanner(
    gameTitle: String,
    mode: GameMode,
    score: Int,
    maxScore: Int,
    xpEarned: Int,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = ChispaWhite,
        border = BorderStroke(1.dp, ChispaBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_chispa_mascot),
                contentDescription = "Chispa celebration",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape),
            )
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = SuccessGreen,
                modifier = Modifier.size(28.dp),
            )
            Text(
                text = "$gameTitle concluído!",
                style = MaterialTheme.typography.headlineSmall.copy(color = InkPrimary),
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Modo ${mode.label} · $score de $maxScore de primeira",
                style = MaterialTheme.typography.bodyLarge.copy(color = InkSecondary),
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = SparkOrangeSoft,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = SparkOrangeDark,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (xpEarned > 0) "+$xpEarned XP ganhos!" else "Limite diário de jogos atingido",
                        style = MaterialTheme.typography.titleSmall.copy(color = SparkOrangeDark),
                    )
                }
            }
        }
    }
}
