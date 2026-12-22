package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ALL_TARGET_LANGUAGES
import com.example.data.model.CefrLevel
import com.example.data.model.DEFAULT_MY_LANGUAGE_CODE
import com.example.data.model.DEFAULT_TARGET_CODE
import com.example.data.model.NATIVE_LANGUAGE_OPTIONS
import com.example.data.model.RoastIntensity
import com.example.data.model.getNativeLanguageName
import com.example.data.model.getTargetLanguage
import com.example.ui.components.ChispaCard
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaCream
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.MonoFontFamily

@Composable
fun OnboardingScreen(
    onComplete: (targetCode: String, level: CefrLevel, intensity: RoastIntensity, nativeCode: String) -> Unit,
) {
    var targetCode by remember { mutableStateOf(DEFAULT_TARGET_CODE) }
    var nativeCode by remember { mutableStateOf(DEFAULT_MY_LANGUAGE_CODE) }
    var level by remember { mutableStateOf(CefrLevel.A1) }
    var intensity by remember { mutableStateOf(RoastIntensity.SPICY) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var showNativeMenu by remember { mutableStateOf(false) }

    val selectedTarget = remember(targetCode) { getTargetLanguage(targetCode) }
    val selectedNativeLabel = remember(nativeCode) { getNativeLanguageName(nativeCode) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ChispaCream)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_chispa_icon),
                    contentDescription = "Chispa logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
                Column {
                    Text(
                        text = "CHISPA",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = ChispaInk,
                        ),
                    )
                    Text(
                        text = "Voice-first AI tutor with playful roasts",
                        style = MaterialTheme.typography.bodyMedium.copy(color = ChispaInkSecondary),
                    )
                }
            }

            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "1. I want to learn",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Surface(
                        onClick = { showTargetPicker = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .testTag("onboarding_target_language"),
                        shape = RoundedCornerShape(14.dp),
                        color = ChispaCream,
                        border = BorderStroke(1.dp, ChispaBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(selectedTarget.flagEmoji, fontSize = 24.sp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedTarget.name, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold))
                                Text(
                                    "${selectedTarget.nameEn} · ${selectedTarget.code}",
                                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
                                )
                            }
                            Icon(Icons.Default.ExpandMore, contentDescription = "Select target language", tint = ChispaInkSecondary)
                        }
                    }

                    Text(
                        text = "My native language (for tips)",
                        style = MaterialTheme.typography.labelLarge.copy(color = ChispaInkSecondary),
                    )
                    Box {
                        Surface(
                            onClick = { showNativeMenu = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("onboarding_native_language"),
                            shape = RoundedCornerShape(14.dp),
                            color = ChispaCream,
                            border = BorderStroke(1.dp, ChispaBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(selectedNativeLabel, style = MaterialTheme.typography.bodyMedium)
                                Icon(Icons.Default.ExpandMore, contentDescription = "Select native language", tint = ChispaInkSecondary)
                            }
                        }
                        DropdownMenu(
                            expanded = showNativeMenu,
                            onDismissRequest = { showNativeMenu = false },
                            modifier = Modifier.background(ChispaSurface),
                        ) {
                            NATIVE_LANGUAGE_OPTIONS.forEach { (code, name) ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = {
                                        nativeCode = code
                                        showNativeMenu = false
                                    },
                                )
                            }
                        }
                    }
                }
            }

            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("2. Starting CEFR level", style = MaterialTheme.typography.titleMedium)
                    val rows = remember { CefrLevel.entries.chunked(3) }
                    rows.forEach { chunk ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            chunk.forEach { item ->
                                val selected = item == level
                                Surface(
                                    onClick = { level = item },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 60.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) ChispaSparkSoft else ChispaCream,
                                    border = BorderStroke(1.5.dp, if (selected) ChispaSpark else ChispaBorder),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center,
                                    ) {
                                        Text(
                                            text = item.code,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontFamily = MonoFontFamily,
                                                color = if (selected) ChispaSparkDark else ChispaInk,
                                            ),
                                        )
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (selected) ChispaSparkDark else ChispaInkMuted,
                                                fontSize = 10.sp,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            ChispaCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("3. Roast intensity", style = MaterialTheme.typography.titleMedium)
                    RoastIntensity.entries.forEach { item ->
                        val selected = item == intensity
                        Surface(
                            onClick = { intensity = item },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) ChispaSparkSoft else ChispaCream,
                            border = BorderStroke(1.5.dp, if (selected) ChispaSpark else ChispaBorder),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(item.emoji, fontSize = 22.sp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                                    Text(item.subtitle, style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary))
                                }
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(ChispaSpark),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Default.Check, contentDescription = "Selected", tint = ChispaSurface, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { onComplete(targetCode, level, intensity, nativeCode) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("onboarding_start_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChispaSpark, contentColor = ChispaSurface),
                contentPadding = PaddingValues(vertical = 14.dp),
            ) {
                Text("Start Speaking", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.width(8.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showTargetPicker) {
        LanguagePickerDialog(
            activeCode = targetCode,
            userLanguages = emptyList(),
            onSelect = { targetCode = it },
            onDismiss = { showTargetPicker = false },
        )
    }
}
