package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CharacterRoster
import com.example.data.model.CharacterTrioBundle
import com.example.data.model.FlameMood
import com.example.data.model.MAX_ACTIVE_CHARACTERS
import com.example.data.model.TutorCharacterSpec
import com.example.data.model.VoicePhase
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.MonoFontFamily

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CharacterShowcaseSheet(
    spendableXp: Int,
    unlockedCharacterIds: Set<String>,
    activeCharacterIds: List<String>,
    onUnlockCharacter: (TutorCharacterSpec) -> Unit,
    onUnlockTrio: (CharacterTrioBundle) -> Unit,
    onToggleActiveCharacter: (String) -> Unit,
    onSwapActiveCharacter: (enterId: String, exitId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val effectiveUnlocked = remember(unlockedCharacterIds) {
        unlockedCharacterIds + CharacterRoster.STARTER_IDS
    }
    val activeSpecs = remember(activeCharacterIds, effectiveUnlocked) {
        CharacterRoster.resolveActiveSpecs(activeCharacterIds, effectiveUnlocked)
    }
    var pendingSwapCharacterId by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0D121E),
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header + XP balance
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = Color(0xFF67E8F9),
                    )
                    Column {
                        Text(
                            text = "Vitrine de Personagens",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            ),
                        )
                        Text(
                            text = "Até $MAX_ACTIVE_CHARACTERS ativos · em silêncio eles conversam entre si",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White.copy(alpha = 0.65f),
                            ),
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ChispaSpark.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, Color(0xFFFDE047).copy(alpha = 0.65f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "Saldo de XP",
                            tint = Color(0xFFFDE047),
                            modifier = Modifier.size(15.dp),
                        )
                        Text(
                            text = "$spendableXp XP",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFEF08A),
                            ),
                            modifier = Modifier.testTag("showcase_xp_balance"),
                        )
                    }
                }
            }

            // Active squad bar (up to 3)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.06f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Em cena agora (${activeSpecs.size}/$MAX_ACTIVE_CHARACTERS)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color(0xFF86EFAC),
                            fontWeight = FontWeight.Bold,
                        ),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        activeSpecs.forEach { spec ->
                            Surface(
                                onClick = {
                                    if (activeSpecs.size > 1) onToggleActiveCharacter(spec.id)
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = Color(spec.bgTintHex).copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, Color(spec.midColorHex).copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("active_squad_chip_${spec.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(Color(spec.midColorHex), RoundedCornerShape(999.dp)),
                                    )
                                    Text(
                                        text = spec.name,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (activeSpecs.size > 1) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Tirar ${spec.name} de cena",
                                            tint = Color.White.copy(alpha = 0.68f),
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Trio bundle offers
            Text(
                text = "Pacotes Trio (desconto único)",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = Color(0xFFFDE047),
                    fontWeight = FontWeight.Bold,
                ),
            )
            CharacterRoster.TRIO_BUNDLES.forEach { bundle ->
                val allOwned = bundle.characterIds.all { it in effectiveUnlocked }
                val canAfford = spendableXp >= bundle.bundleXpCost
                val bundleSpecs = bundle.characterIds.mapNotNull { CharacterRoster.byId(it) }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (allOwned) Color(0xFF14532D).copy(alpha = 0.32f) else Color(0xFF3B1D0A).copy(alpha = 0.56f),
                    border = BorderStroke(
                        1.dp,
                        if (allOwned) Color(0xFF4ADE80).copy(alpha = 0.55f) else Color(0xFFFDBA74).copy(alpha = 0.65f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("trio_bundle_${bundle.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = bundle.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                )
                                Text(
                                    text = bundle.subtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color.White.copy(alpha = 0.72f),
                                    ),
                                )
                            }
                            if (!allOwned && bundle.savingsXp > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFF15803D).copy(alpha = 0.78f),
                                ) {
                                    Text(
                                        text = "-${bundle.savingsXp} XP",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            color = Color(0xFFDCFCE7),
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                bundleSpecs.forEach { spec ->
                                    ExpressiveFlameMascot(
                                        phase = VoicePhase.IDLE,
                                        mood = FlameMood.NEUTRAL,
                                        audioLevel = 0.05f,
                                        flameEnergy = 0.9f,
                                        fuelLevel = 0.88f,
                                        size = 42.dp,
                                        customPalette = flamePaletteForCharacter(spec),
                                        customEyeStyle = spec.eyeStyle,
                                        onClick = {},
                                    )
                                }
                            }
                            if (allOwned) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = "Trio desbloqueado",
                                        tint = Color(0xFF86EFAC),
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Desbloqueado",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = Color(0xFFDCFCE7),
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { onUnlockTrio(bundle) },
                                    enabled = canAfford,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChispaSpark,
                                        disabledContainerColor = Color.White.copy(alpha = 0.14f),
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("trio_buy_${bundle.id}"),
                                ) {
                                    Text(
                                        text = "Liberar trio · ${bundle.bundleXpCost} XP",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Full character catalog
            Text(
                text = "Personagens disponíveis",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = Color.White.copy(alpha = 0.92f),
                    fontWeight = FontWeight.Bold,
                ),
            )
            CharacterRoster.ALL.forEach { spec ->
                val isUnlocked = spec.id in effectiveUnlocked
                val isActive = activeSpecs.any { it.id == spec.id }
                val canAfford = spendableXp >= spec.xpCost
                val isSwapPromptOpen = pendingSwapCharacterId == spec.id

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isActive) {
                        Color(spec.bgTintHex).copy(alpha = 0.92f)
                    } else {
                        Color.White.copy(alpha = 0.05f)
                    },
                    border = BorderStroke(
                        width = if (isActive) 1.5.dp else 1.dp,
                        color = if (isActive) {
                            Color(spec.midColorHex).copy(alpha = 0.85f)
                        } else {
                            Color.White.copy(alpha = 0.12f)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("character_card_${spec.id}"),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ExpressiveFlameMascot(
                                phase = VoicePhase.IDLE,
                                mood = FlameMood.NEUTRAL,
                                audioLevel = 0.06f,
                                flameEnergy = 0.92f,
                                fuelLevel = 0.90f,
                                size = 62.dp,
                                customPalette = flamePaletteForCharacter(spec),
                                customEyeStyle = spec.eyeStyle,
                                onClick = {},
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = "${spec.originFlag} ${spec.name}",
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        ),
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(spec.midColorHex).copy(alpha = 0.24f),
                                    ) {
                                        Text(
                                            text = spec.personality,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color(spec.sparkColorHex),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                            ),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = spec.accentLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color(0xFF93C5FD),
                                        fontWeight = FontWeight.Medium,
                                    ),
                                )
                                Text(
                                    text = spec.originReason,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color.White.copy(alpha = 0.68f),
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            when {
                                isActive -> {
                                    OutlinedButton(
                                        onClick = { onToggleActiveCharacter(spec.id) },
                                        enabled = activeSpecs.size > 1,
                                        border = BorderStroke(1.dp, Color(spec.midColorHex)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("character_remove_${spec.id}"),
                                    ) {
                                        Text(
                                            text = if (activeSpecs.size > 1) "Tirar" else "Ativo",
                                            color = Color.White,
                                            fontSize = 12.sp,
                                        )
                                    }
                                }
                                isUnlocked && activeSpecs.size < MAX_ACTIVE_CHARACTERS -> {
                                    Button(
                                        onClick = {
                                            pendingSwapCharacterId = null
                                            onToggleActiveCharacter(spec.id)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(spec.outerColorHex)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("character_activate_${spec.id}"),
                                    ) {
                                        Text("Entrar", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                                isUnlocked -> {
                                    OutlinedButton(
                                        onClick = {
                                            pendingSwapCharacterId = if (isSwapPromptOpen) null else spec.id
                                        },
                                        border = BorderStroke(1.dp, Color(0xFFFDE047)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("character_swap_${spec.id}"),
                                    ) {
                                        Icon(
                                            Icons.Default.SwapHoriz,
                                            contentDescription = "Trocar personagem",
                                            tint = Color(0xFFFEF08A),
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text("Trocar", color = Color(0xFFFEF08A), fontSize = 12.sp)
                                    }
                                }
                                else -> {
                                    Button(
                                        onClick = { onUnlockCharacter(spec) },
                                        enabled = canAfford,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ChispaSpark,
                                            disabledContainerColor = Color.White.copy(alpha = 0.14f),
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("character_unlock_${spec.id}"),
                                    ) {
                                        Icon(
                                            Icons.Default.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${spec.xpCost}",
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }

                        if (isSwapPromptOpen && activeSpecs.size >= MAX_ACTIVE_CHARACTERS) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Escolha quem sai para ${spec.name} entrar:",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color(0xFFFEF08A),
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    activeSpecs.forEach { current ->
                                        OutlinedButton(
                                            onClick = {
                                                pendingSwapCharacterId = null
                                                onSwapActiveCharacter(spec.id, current.id)
                                            },
                                            border = BorderStroke(1.dp, Color(current.midColorHex)),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("swap_out_${current.id}_for_${spec.id}"),
                                        ) {
                                            Text("Sai ${current.name}", color = Color.White, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
