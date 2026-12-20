package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CefrLevel
import com.example.data.model.RoastIntensity
import com.example.data.model.SupportedLanguages
import com.example.data.model.VoicePhase
import com.example.ui.components.ChispaMascotAura
import com.example.ui.components.LanguagePickerSheet
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaWhite
import com.example.ui.theme.InkMuted
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SparkOrange
import com.example.ui.theme.SparkOrangeDark
import com.example.ui.theme.SparkOrangeSoft

@Composable
fun OnboardingScreen(
    onComplete: (
        targetCode: String,
        level: CefrLevel,
        intensity: RoastIntensity,
        nativeCode: String,
    ) -> Unit,
) {
    // Canonical default target language is en-GB
    var selectedTarget by rememberSaveable { mutableStateOf(SupportedLanguages.DEFAULT_TARGET_CODE) }
    var selectedLevel by rememberSaveable { mutableStateOf(CefrLevel.A1.code) }
    var selectedRoast by rememberSaveable { mutableStateOf(RoastIntensity.SPICY.name) }
    var showTargetPicker by rememberSaveable { mutableStateOf(false) }

    val targetLanguage = SupportedLanguages.byCode(selectedTarget)
    val level = CefrLevel.fromCode(selectedLevel)
    val roast = RoastIntensity.fromName(selectedRoast)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ChispaCream)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            ChispaMascotAura(phase = VoicePhase.IDLE, audioLevel = 0f, size = 180.dp)
            Text(
                text = stringResource(R.string.onboarding_title),
                style = MaterialTheme.typography.displayLarge.copy(color = InkPrimary),
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.onboarding_subtitle),
                style = MaterialTheme.typography.bodyLarge.copy(color = InkSecondary),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Step 1: Target language picker (en-GB default)
            Text(
                text = "LANGUAGE TO SPEAK",
                style = MaterialTheme.typography.labelMedium.copy(color = InkMuted),
                modifier = Modifier.align(Alignment.Start),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .testTag("onboarding_language_picker"),
                shape = RoundedCornerShape(18.dp),
                color = ChispaWhite,
                border = BorderStroke(1.dp, ChispaBorder),
                onClick = { showTargetPicker = true },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = targetLanguage.flagEmoji, style = MaterialTheme.typography.headlineMedium)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = targetLanguage.name,
                            style = MaterialTheme.typography.titleMedium.copy(color = InkPrimary),
                        )
                        Text(
                            text = targetLanguage.code,
                            style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Choose target language",
                        tint = InkSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Step 2: Starting CEFR level
            Text(
                text = "STARTING LEVEL",
                style = MaterialTheme.typography.labelMedium.copy(color = InkMuted),
                modifier = Modifier.align(Alignment.Start),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CefrLevel.entries.forEach { item ->
                    val active = item == level
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_level_${item.code}"),
                        shape = RoundedCornerShape(14.dp),
                        color = if (active) SparkOrangeSoft else ChispaWhite,
                        border = BorderStroke(1.dp, if (active) SparkOrange else ChispaBorder),
                        onClick = { selectedLevel = item.code },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = item.code,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = if (active) SparkOrangeDark else InkPrimary,
                                ),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "${level.label} · ${level.roastTone}",
                style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                modifier = Modifier.align(Alignment.Start),
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Step 3: Roast intensity
            Text(
                text = "ROAST INTENSITY",
                style = MaterialTheme.typography.labelMedium.copy(color = InkMuted),
                modifier = Modifier.align(Alignment.Start),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RoastIntensity.entries.forEach { item ->
                    val active = item == roast
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("onboarding_roast_${item.name.lowercase()}"),
                        shape = RoundedCornerShape(16.dp),
                        color = if (active) SparkOrangeSoft else ChispaWhite,
                        border = BorderStroke(1.dp, if (active) SparkOrange else ChispaBorder),
                        onClick = { selectedRoast = item.name },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(text = item.emoji, style = MaterialTheme.typography.titleLarge)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = if (active) SparkOrangeDark else InkPrimary,
                                    ),
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.bodyMedium.copy(color = InkMuted),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = {
                    onComplete(
                        selectedTarget,
                        level,
                        roast,
                        "en",
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 58.dp)
                    .testTag("onboarding_start_button"),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SparkOrange,
                    contentColor = ChispaWhite,
                ),
            ) {
                Text(
                    text = stringResource(R.string.start_speaking),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    if (showTargetPicker) {
        LanguagePickerSheet(
            title = "Choose language to speak",
            selectedCode = selectedTarget,
            onSelect = { selectedTarget = it.code },
            onDismiss = { showTargetPicker = false },
        )
    }
}
