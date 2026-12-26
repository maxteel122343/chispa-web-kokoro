package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lousa.model.BacktimeAlertChannel
import com.example.lousa.model.BacktimeSettings
import com.example.lousa.model.BacktimeTone
import com.example.lousa.model.DailyModeSettings
import com.example.lousa.model.SermonModeSettings
import com.example.ui.theme.ChispaAmber
import com.example.ui.theme.ChispaAmberDark
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaDanger
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSuccess
import com.example.ui.theme.ChispaSurface

/**
 * Painel in-box (NUNCA usa AlertDialog nativo!) para configurar:
 * - Modo Diário (ativar, quantidade/dia, permitir fixas de outro dia, alarme ocioso + canais)
 * - Modo Sermão (ativar, opções marcáveis de consulta, toggle separado "Dar sermão", botão Testar)
 */
@Composable
fun TaskDailyAlarmSermonOverlay(
    visible: Boolean,
    dailyMode: DailyModeSettings,
    sermonMode: SermonModeSettings,
    onDismiss: () -> Unit,
    onSave: (DailyModeSettings, SermonModeSettings) -> Unit,
    onTestNow: (DailyModeSettings, SermonModeSettings) -> Unit,
    backtime: BacktimeSettings = BacktimeSettings(),
    onSaveBacktime: ((BacktimeSettings) -> Unit)? = null,
    onTestBacktime: ((BacktimeSettings) -> Unit)? = null,
) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        var dailyEnabled by remember(visible, dailyMode) { mutableStateOf(dailyMode.enabled) }
        var tasksPerDay by remember(visible, dailyMode) { mutableIntStateOf(dailyMode.tasksPerDay.coerceIn(1, 20)) }
        var allowFixedOther by remember(visible, dailyMode) { mutableStateOf(dailyMode.allowFixedOnOtherDays) }
        var idleAlarmEnabled by remember(visible, dailyMode) { mutableStateOf(dailyMode.idleAlarmEnabled) }
        var idleMinutes by remember(visible, dailyMode) { mutableIntStateOf(dailyMode.idleAlarmMinutes.coerceIn(1, 720)) }
        var idlePlaySound by remember(visible, dailyMode) { mutableStateOf(dailyMode.idlePlaySound) }
        var idleVoiceAi by remember(visible, dailyMode) { mutableStateOf(dailyMode.idleVoiceAi) }
        var idleNotifyPhone by remember(visible, dailyMode) { mutableStateOf(dailyMode.idleNotifyPhone) }

        var sermonEnabled by remember(visible, sermonMode) { mutableStateOf(sermonMode.enabled) }
        var checkSchedule by remember(visible, sermonMode) { mutableStateOf(sermonMode.checkSchedule) }
        var checkOnePending by remember(visible, sermonMode) { mutableStateOf(sermonMode.checkOnePending) }
        var listTop5 by remember(visible, sermonMode) { mutableStateOf(sermonMode.listTop5Pending) }
        var giveSermon by remember(visible, sermonMode) { mutableStateOf(sermonMode.giveSermon) }

        var backtimeEnabled by remember(visible, backtime) { mutableStateOf(backtime.enabled) }
        var backtimeInterval by remember(visible, backtime) { mutableIntStateOf(backtime.intervalHours.coerceIn(1, 24)) }
        var backtimeTone by remember(visible, backtime) { mutableStateOf(backtime.tone) }
        var backtimeChannel by remember(visible, backtime) { mutableStateOf(backtime.alertChannel) }

        fun currentDaily() = dailyMode.copy(
            enabled = dailyEnabled,
            tasksPerDay = tasksPerDay.coerceIn(1, 20),
            allowFixedOnOtherDays = allowFixedOther,
            idleAlarmEnabled = idleAlarmEnabled,
            idleAlarmMinutes = idleMinutes.coerceIn(1, 720),
            idlePlaySound = idlePlaySound,
            idleVoiceAi = idleVoiceAi,
            idleNotifyPhone = idleNotifyPhone,
        )

        fun currentSermon() = SermonModeSettings(
            enabled = sermonEnabled,
            checkSchedule = checkSchedule,
            checkOnePending = checkOnePending,
            listTop5Pending = listTop5,
            giveSermon = giveSermon,
        )

        fun currentBacktime() = backtime.copy(
            enabled = backtimeEnabled,
            intervalHours = backtimeInterval.coerceIn(1, 24),
            tone = backtimeTone,
            alertChannel = backtimeChannel,
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x99090D16))
                .clickable(onClick = onDismiss)
                .padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ChispaSurface,
                border = BorderStroke(1.dp, ChispaBorder),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = false) {}
                    .testTag("daily_alarm_sermon_modal"),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Diário · Sermão · Backtime",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = ChispaInk,
                                ),
                            )
                            Text(
                                text = "Entrega do dia, cobrança inteligente e check-in enxuto.",
                                style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("daily_sermon_close")) {
                            Icon(Icons.Default.Close, contentDescription = "Fechar", tint = ChispaInkSecondary)
                        }
                    }

                    // --- SEÇÃO 1: MODO DIÁRIO ---
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ChispaCream,
                        border = BorderStroke(1.dp, ChispaBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Today, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text("Modo Diário", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = ChispaInk))
                                        Text("Mostra só tasks e lousa do dia", style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted))
                                    }
                                }
                                Switch(
                                    checked = dailyEnabled,
                                    onCheckedChange = { dailyEnabled = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                                    modifier = Modifier.testTag("toggle_daily_mode"),
                                )
                            }

                            HorizontalDivider(color = ChispaBorder)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Tasks por dia", style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk, fontWeight = FontWeight.Medium))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { tasksPerDay = (tasksPerDay - 1).coerceAtLeast(1) },
                                        enabled = tasksPerDay > 1,
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Diminuir tasks por dia", tint = ChispaInk)
                                    }
                                    Text(
                                        text = tasksPerDay.toString(),
                                        style = MaterialTheme.typography.titleSmall.copy(color = ChispaSparkDark, fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                    IconButton(
                                        onClick = { tasksPerDay = (tasksPerDay + 1).coerceAtMost(20) },
                                        enabled = tasksPerDay < 20,
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Aumentar tasks por dia", tint = ChispaInk)
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Permite inserir tasks fixas em lousa que não é aquele dia",
                                    style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary),
                                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                                )
                                Switch(
                                    checked = allowFixedOther,
                                    onCheckedChange = { allowFixedOther = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = ChispaAmberDark),
                                    modifier = Modifier.testTag("toggle_allow_fixed_other_days"),
                                )
                            }

                            HorizontalDivider(color = ChispaBorder)

                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Alarm, contentDescription = null, tint = ChispaAmberDark, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Alarme de tempo ocioso (Diário)",
                                        style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk, fontWeight = FontWeight.Medium),
                                    )
                                }
                                Switch(
                                    checked = idleAlarmEnabled,
                                    onCheckedChange = { idleAlarmEnabled = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = ChispaAmberDark),
                                    modifier = Modifier.testTag("toggle_daily_idle_alarm"),
                                )
                            }

                            if (idleAlarmEnabled) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    listOf(15, 30, 60, 120, 180).forEach { mins ->
                                        FilterChip(
                                            selected = idleMinutes == mins,
                                            onClick = { idleMinutes = mins },
                                            label = { Text(if (mins >= 60) "${mins / 60}h" else "${mins}m", fontSize = 11.sp) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ChispaSparkSoft,
                                                selectedLabelColor = ChispaSparkDark,
                                            ),
                                        )
                                    }
                                }
                            }

                            // Formas de aviso combináveis
                            Text("Formas de aviso (pode combinar):", style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilterChip(
                                    selected = idlePlaySound,
                                    onClick = { idlePlaySound = !idlePlaySound },
                                    leadingIcon = { Icon(Icons.Default.VolumeUp, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Alarme", fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                                FilterChip(
                                    selected = idleVoiceAi,
                                    onClick = { idleVoiceAi = !idleVoiceAi },
                                    leadingIcon = { Icon(Icons.Default.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Voz IA", fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                                FilterChip(
                                    selected = idleNotifyPhone,
                                    onClick = { idleNotifyPhone = !idleNotifyPhone },
                                    leadingIcon = { Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(15.dp)) },
                                    label = { Text("Notificação", fontSize = 11.sp) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                )
                            }
                        }
                    }

                    // --- SEÇÃO 2: MODO SERMÃO ---
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (sermonEnabled) Color(0xFFFFF5F0) else ChispaCream,
                        border = BorderStroke(1.dp, if (sermonEnabled) ChispaDanger.copy(alpha = 0.45f) else ChispaBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Campaign, contentDescription = null, tint = ChispaDanger, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text("Modo Sermão", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = ChispaInk))
                                        Text("Ligado ao alarme de tempo ocioso", style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted))
                                    }
                                }
                                Switch(
                                    checked = sermonEnabled,
                                    onCheckedChange = { sermonEnabled = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = ChispaDanger),
                                    modifier = Modifier.testTag("toggle_sermon_mode"),
                                )
                            }

                            if (sermonEnabled) {
                                HorizontalDivider(color = ChispaBorder)
                                Text(
                                    text = "O que a IA deve fazer quando o alarme tocar:",
                                    style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary, fontWeight = FontWeight.SemiBold),
                                )
                                CheckOptionRow(
                                    label = "Consultar agenda fixa por prioridade",
                                    checked = checkSchedule,
                                    onToggle = { checkSchedule = !checkSchedule },
                                    testTag = "sermon_check_schedule",
                                )
                                CheckOptionRow(
                                    label = "Consultar uma task pendente",
                                    checked = checkOnePending,
                                    onToggle = { checkOnePending = !checkOnePending },
                                    testTag = "sermon_check_one_pending",
                                )
                                CheckOptionRow(
                                    label = "Listar as 5 pendentes",
                                    checked = listTop5,
                                    onToggle = { listTop5 = !listTop5 },
                                    testTag = "sermon_check_top5",
                                )
                                HorizontalDivider(color = ChispaBorder)
                                Row(
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Dar sermão",
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = ChispaDanger,
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                        Text(
                                            text = "Explica a importância da tarefa e consequências de adiar",
                                            style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                                        )
                                    }
                                    Switch(
                                        checked = giveSermon,
                                        onCheckedChange = { giveSermon = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = ChispaDanger),
                                        modifier = Modifier.testTag("toggle_give_sermon"),
                                    )
                                }
                            }
                        }
                    }

                    // --- SEÇÃO 3: MODO BACKTIME ENXUTO ---
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (backtimeEnabled) ChispaSparkSoft.copy(alpha = 0.45f) else ChispaCream,
                        border = BorderStroke(1.dp, if (backtimeEnabled) ChispaSpark.copy(alpha = 0.55f) else ChispaBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Schedule, contentDescription = null, tint = ChispaSparkDark, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column {
                                        Text("Modo Backtime", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = ChispaInk))
                                        Text("Pergunta curta com 1 único dado por disparo", style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted))
                                    }
                                }
                                Switch(
                                    checked = backtimeEnabled,
                                    onCheckedChange = { backtimeEnabled = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = ChispaSpark),
                                    modifier = Modifier.testTag("toggle_backtime_mode"),
                                )
                            }

                            HorizontalDivider(color = ChispaBorder)

                            Text("Intervalo:", style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary, fontWeight = FontWeight.SemiBold))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                listOf(2, 4, 6, 8).forEach { hrs ->
                                    FilterChip(
                                        selected = backtimeInterval == hrs,
                                        onClick = { backtimeInterval = hrs },
                                        label = { Text("${hrs}h", fontSize = 11.sp) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("backtime_interval_${hrs}h"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ChispaSparkSoft,
                                            selectedLabelColor = ChispaSparkDark,
                                        ),
                                    )
                                }
                            }

                            Text("Estilo de tom:", style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary, fontWeight = FontWeight.SemiBold))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                BacktimeTone.entries.forEach { t ->
                                    FilterChip(
                                        selected = backtimeTone == t,
                                        onClick = { backtimeTone = t },
                                        label = { Text(t.label, fontSize = 11.sp) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("backtime_tone_${t.name.lowercase()}"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ChispaSparkSoft,
                                            selectedLabelColor = ChispaSparkDark,
                                        ),
                                    )
                                }
                            }
                            Text(
                                text = backtimeTone.hint,
                                style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkMuted),
                            )

                            Text("Tipo de aviso:", style = MaterialTheme.typography.labelSmall.copy(color = ChispaInkSecondary, fontWeight = FontWeight.SemiBold))
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                BacktimeAlertChannel.entries.forEach { ch ->
                                    FilterChip(
                                        selected = backtimeChannel == ch,
                                        onClick = { backtimeChannel = ch },
                                        label = { Text(ch.label, fontSize = 11.sp) },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("backtime_channel_${ch.name.lowercase()}"),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ChispaSparkSoft,
                                            selectedLabelColor = ChispaSparkDark,
                                        ),
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    onTestBacktime?.invoke(currentBacktime())
                                    onDismiss()
                                },
                                border = BorderStroke(1.dp, ChispaSpark),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("test_backtime_button"),
                            ) {
                                Text("Testar Backtime agora", color = ChispaSparkDark, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    // Ações
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { onTestNow(currentDaily(), currentSermon()) },
                            border = BorderStroke(1.dp, ChispaAmber),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("test_alarm_sermon_button"),
                        ) {
                            Text("Testar aviso", color = ChispaAmberDark, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Cancelar", color = ChispaInkSecondary)
                        }
                        Button(
                            onClick = {
                                onSave(currentDaily(), currentSermon())
                                onSaveBacktime?.invoke(currentBacktime())
                                onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("save_daily_sermon_button"),
                        ) {
                            Text("Salvar", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckOptionRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onToggle)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(checkedColor = ChispaSuccess),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(color = ChispaInk),
        )
    }
}
