package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.data.local.GameSessionEntity
import com.example.data.local.GrammarPracticeSessionEntity
import com.example.data.local.SituationHistoryEntity
import com.example.data.local.StudyLessonEntity
import com.example.data.local.TutorMemoryEntity
import com.example.data.local.UserLanguageEntity
import com.example.data.model.MemoryCategory
import com.example.data.model.formatUtcDate
import com.example.data.model.getTargetLanguage
import com.example.data.seed.PracticeCatalog
import com.example.ui.components.ChispaCard
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaCreamDeep
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily

@Composable
fun ProgressScreen(
    activeLanguage: UserLanguageEntity,
    lessons: List<StudyLessonEntity>,
    gameSessions: List<GameSessionEntity>,
    grammarSessions: List<GrammarPracticeSessionEntity>,
    situationHistory: List<SituationHistoryEntity>,
    memories: List<TutorMemoryEntity>,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val targetLang = remember(activeLanguage.code) { getTargetLanguage(activeLanguage.code) }
    val todayUtc = remember { formatUtcDate() }
    val gamesTodayXp = remember(gameSessions, todayUtc) {
        gameSessions.filter { it.utcDate == todayUtc }.sumOf { it.xpAwarded }
    }
    val lessonsProgress = if (lessons.isEmpty()) 0f else lessons.count { it.isCompleted }.toFloat() / lessons.size
    val gameAccuracy = remember(gameSessions) {
        val total = gameSessions.sumOf { it.maxScore }
        if (total == 0) 0f else gameSessions.sumOf { it.score }.toFloat() / total
    }
    val grammarAccuracy = remember(grammarSessions) {
        val total = grammarSessions.sumOf { it.totalQuestions }
        if (total == 0) 0f else grammarSessions.sumOf { it.score }.toFloat() / total
    }
    val recurringErrors = remember(memories) {
        memories.filter { it.category == MemoryCategory.RECURRING_ERROR.name }
    }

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
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ChispaInk)
                }
                Column {
                    Text("Seu Progresso", style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplayFontFamily))
                    Text("${targetLang.flagEmoji} ${targetLang.name} · ${activeLanguage.cefrLevel}", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary))
                }
            }

            // KPI strip (2x2)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("STREAK", "${activeLanguage.streakDays}d", Modifier.weight(1f))
                KpiCard("TOTAL XP", "${activeLanguage.xpTotal}", Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard("GAMES TODAY", "$gamesTodayXp / ${PracticeCatalog.DAILY_GAME_XP_CAP}", Modifier.weight(1f))
                KpiCard("SITUATIONS", "${situationHistory.size}", Modifier.weight(1f))
            }

            // Skills progress
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Skills Breakdown", style = MaterialTheme.typography.titleMedium)
                    SkillBar("Study Plan Lessons", lessonsProgress)
                    SkillBar("Games Accuracy", gameAccuracy)
                    SkillBar("Grammar Accuracy", grammarAccuracy)
                }
            }

            // Recurring Errors
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Recurring Errors (Global)", style = MaterialTheme.typography.titleMedium)
                    if (recurringErrors.isEmpty()) {
                        Text(
                            "No recurring errors logged yet. Add notes in Settings or keep practicing!",
                            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                        )
                    } else {
                        recurringErrors.forEach { err ->
                            Text("• ${err.content}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Recent Activity
            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Recent Activity", style = MaterialTheme.typography.titleMedium)
                    if (gameSessions.isEmpty() && grammarSessions.isEmpty() && situationHistory.isEmpty()) {
                        Text("Start speaking, playing, or studying to see your activity feed.", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted))
                    } else {
                        situationHistory.take(3).forEach { s ->
                            Text("Roleplay · ${s.situationTitle}", style = MaterialTheme.typography.bodySmall)
                        }
                        grammarSessions.take(3).forEach { g ->
                            Text("Grammar · ${g.topicTitle} (${g.score}/${g.totalQuestions})", style = MaterialTheme.typography.bodySmall)
                        }
                        gameSessions.take(4).forEach { g ->
                            Text("Game · ${g.gameType} (${g.score}/${g.maxScore}, +${g.xpAwarded} XP)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun KpiCard(label: String, value: String, modifier: Modifier = Modifier) {
    ChispaCard(modifier = modifier) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, color = ChispaInkMuted))
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily, color = ChispaSparkDark))
        }
    }
}

@Composable
private fun SkillBar(label: String, progress: Float) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(
                "${(progress * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily, color = ChispaSparkDark),
            )
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = ChispaSpark,
            trackColor = ChispaCreamDeep,
        )
    }
}
