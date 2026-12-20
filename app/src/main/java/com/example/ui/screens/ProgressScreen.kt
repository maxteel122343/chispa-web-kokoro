package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ConversationEntity
import com.example.data.local.GameSessionEntity
import com.example.data.local.GrammarPracticeSessionEntity
import com.example.data.local.GrammarTopicEntity
import com.example.data.local.SituationHistoryEntity
import com.example.data.local.StudyLessonEntity
import com.example.data.local.TutorMemoryEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.CefrLevel
import com.example.data.model.GameType
import com.example.data.model.MemoryCategory
import com.example.data.model.PracticeCatalog
import com.example.data.model.SupportedLanguages
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SparkAmber
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun ProgressScreen(
    activeLanguage: UserLanguageEntity?,
    lessons: List<StudyLessonEntity>,
    conversations: List<ConversationEntity>,
    gameSessions: List<GameSessionEntity>,
    grammarTopics: List<GrammarTopicEntity>,
    grammarSessions: List<GrammarPracticeSessionEntity>,
    situationHistory: List<SituationHistoryEntity>,
    memories: List<TutorMemoryEntity>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)
    val langCode = activeLanguage?.code ?: SupportedLanguages.DEFAULT_TARGET_CODE
    val language = SupportedLanguages.byCode(langCode)
    val level = CefrLevel.fromCode(activeLanguage?.cefrLevel ?: "A1")

    val todayUtc = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date())
    }
    val todayGameXp = remember(gameSessions, todayUtc) {
        gameSessions.filter { it.utcDate == todayUtc }.sumOf { it.xpAwarded }
    }
    val todayGrammarXp = remember(grammarSessions, todayUtc) {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        grammarSessions.filter { formatter.format(Date(it.createdAt)) == todayUtc }.sumOf { 10 + it.score * 2 }
    }
    val todayXp = todayGameXp + todayGrammarXp

    val lessonsCompleted = lessons.count { it.isCompleted }
    val lessonsPct = if (lessons.isEmpty()) 0 else ((lessonsCompleted.toFloat() / lessons.size) * 100f).toInt()
    val speakingPct = ((conversations.size + situationHistory.size).coerceAtMost(10) * 10)
    val gamesPct = if (gameSessions.isEmpty()) {
        0
    } else {
        val totalScore = gameSessions.sumOf { it.score }
        val totalMax = gameSessions.sumOf { it.maxScore }.coerceAtLeast(1)
        ((totalScore.toFloat() / totalMax) * 100f).toInt().coerceIn(0, 100)
    }
    val grammarPct = remember(grammarTopics) {
        val attempts = grammarTopics.sumOf { it.attemptsCount }
        val correct = grammarTopics.sumOf { it.correctCount }
        if (attempts == 0) 0 else ((correct.toFloat() / attempts) * 100f).toInt().coerceIn(0, 100)
    }
    val recurringErrors = remember(memories) {
        memories.filter { it.category == MemoryCategory.RECURRING_ERROR.name }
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
            contentPadding = PaddingValues(top = 12.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("progress_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar",
                            tint = InkPrimary,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Seu Progresso",
                            style = MaterialTheme.typography.headlineMedium.copy(color = InkPrimary),
                        )
                        Text(
                            text = "${language.flagEmoji} ${language.name} · ${level.code} (${level.label})",
                            style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SparkOrangeSoft,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = "Streak",
                                tint = SparkOrangeDark,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${activeLanguage?.streakDays ?: 0}",
                                style = MaterialTheme.typography.labelLarge.copy(color = SparkOrangeDark),
                            )
                        }
                    }
                }
            }

            // Top 3 KPI cards matching Your Progress mockup
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    KpiStatCard(
                        icon = Icons.Rounded.LocalFireDepartment,
                        iconTint = SparkOrange,
                        label = "Streak",
                        value = "${activeLanguage?.streakDays ?: 0}",
                        sub = "dias",
                        progress = ((activeLanguage?.streakDays ?: 0).coerceAtMost(30) / 30f),
                        modifier = Modifier.weight(1f),
                    )
                    KpiStatCard(
                        icon = Icons.Rounded.Star,
                        iconTint = SparkAmber,
                        label = "Hoje",
                        value = "$todayXp",
                        sub = "XP",
                        progress = (todayXp.toFloat() / PracticeCatalog.DAILY_GAME_XP_CAP.coerceAtLeast(1)).coerceIn(0f, 1f),
                        modifier = Modifier.weight(1f),
                    )
                    KpiStatCard(
                        icon = Icons.Rounded.Bolt,
                        iconTint = SparkOrangeDark,
                        label = "Total",
                        value = "${activeLanguage?.xpTotal ?: 0}",
                        sub = "XP",
                        progress = null,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Skills Progress card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = ChispaWhite,
                    border = BorderStroke(1.dp, ChispaBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Text(
                            text = "Skills Progress",
                            style = MaterialTheme.typography.titleLarge.copy(color = InkPrimary),
                        )
                        SkillBarRow(
                            icon = Icons.Rounded.Mic,
                            label = "Speaking & Roleplay",
                            pct = speakingPct,
                            meta = "${conversations.size} chats · ${situationHistory.size} situações",
                        )
                        SkillBarRow(
                            icon = Icons.Rounded.SportsEsports,
                            label = "Games Accuracy",
                            pct = gamesPct,
                            meta = "${gameSessions.size} partidas jogadas",
                        )
                        SkillBarRow(
                            icon = Icons.AutoMirrored.Rounded.MenuBook,
                            label = "Study Lessons",
                            pct = lessonsPct,
                            meta = "$lessonsCompleted/${lessons.size} concluídas",
                        )
                        SkillBarRow(
                            icon = Icons.Rounded.Extension,
                            label = "Grammar Practice",
                            pct = grammarPct,
                            meta = "${grammarSessions.size} sessões concluídas",
                        )
                    }
                }
            }

            // Encouragement mascot card
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = SparkOrangeSoft,
                    border = BorderStroke(1.dp, SparkOrange.copy(alpha = 0.25f)),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Mandando muito bem!",
                                style = MaterialTheme.typography.titleMedium.copy(color = SparkOrangeDark),
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Você está criando ótimos hábitos e melhorando um pouco mais a cada dia.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                            )
                        }
                        Image(
                            painter = painterResource(id = R.drawable.img_chispa_mascot),
                            contentDescription = "Chispa encouragement",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape),
                        )
                    }
                }
            }

            // Recurring errors / Tutor memories
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = ChispaWhite,
                    border = BorderStroke(1.dp, ChispaBorder),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = SparkOrangeDark,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Erros recorrentes & Memórias",
                                style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                            )
                        }
                        if (recurringErrors.isEmpty() && memories.isEmpty()) {
                            Text(
                                text = "Nenhuma memória salva ainda. Adicione pontos de atenção em Settings ou continue praticando.",
                                style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                            )
                        } else {
                            (recurringErrors.ifEmpty { memories }).take(6).forEach { mem ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(8.dp)
                                            .background(SparkOrange, shape = CircleShape),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mem.content,
                                            style = MaterialTheme.typography.bodyMedium.copy(color = InkPrimary),
                                        )
                                        Text(
                                            text = "${MemoryCategory.fromName(mem.category).label} · ${mem.studyLanguageCode}",
                                            style = MaterialTheme.typography.labelSmall.copy(color = InkMuted),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent activity across Games, Grammar, Situations
            val recentActivity = buildList<Triple<String, String, String>> {
                gameSessions.take(4).forEach {
                    add(Triple(GameType.fromId(it.gameType).title, "Score ${it.score}/${it.maxScore} · ${it.utcDate}", "+${it.xpAwarded} XP"))
                }
                grammarSessions.take(3).forEach {
                    add(Triple("Grammar · ${it.topicTitle}", "Score ${it.score}/${it.totalQuestions}", "+${10 + it.score * 2} XP"))
                }
                situationHistory.take(3).forEach {
                    add(Triple("Roleplay · ${it.situationTitle}", it.category, "Praticado"))
                }
            }
            if (recentActivity.isNotEmpty()) {
                item {
                    Text(
                        text = "Atividade recente",
                        style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                    )
                }
                items(recentActivity) { (title, sub, badge) ->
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
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RecordVoiceOver,
                                contentDescription = null,
                                tint = SparkOrangeDark,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary),
                                )
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
                                )
                            }
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelMedium.copy(color = SparkOrangeDark),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiStatCard(
    icon: ImageVector,
    iconTint: Color,
    label: String,
    value: String,
    sub: String,
    progress: Float?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = ChispaWhite,
        border = BorderStroke(1.dp, ChispaBorder),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(color = InkSecondary),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    color = InkPrimary,
                    fontWeight = FontWeight.Bold,
                ),
            )
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(50)),
                    color = SparkOrange,
                    trackColor = SparkOrangeSoft,
                )
            } else {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall.copy(color = SparkOrangeDark),
                )
            }
        }
    }
}

@Composable
private fun SkillBarRow(
    icon: ImageVector,
    label: String,
    pct: Int,
    meta: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .background(SparkOrange, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = ChispaWhite,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary),
                )
                Text(
                    text = "$pct%",
                    style = MaterialTheme.typography.labelLarge.copy(color = InkSecondary),
                )
            }
            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { (pct / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50)),
                color = SparkOrange,
                trackColor = SparkOrangeSoft,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall.copy(color = InkMuted),
            )
        }
    }
}
