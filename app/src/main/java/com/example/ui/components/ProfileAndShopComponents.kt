package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CefrLevel
import com.example.data.model.FlameShopCatalog
import com.example.data.model.FlameShopItem
import com.example.data.model.UserGender
import com.example.data.model.burnDecayMultiplier
import com.example.data.model.extractScaffoldingWord
import com.example.data.model.flameSizeBonusMultiplier
import com.example.data.model.resolveAdjectiveAgreement
import com.example.ui.theme.ChispaBorder
import com.example.ui.theme.ChispaInk
import com.example.ui.theme.ChispaInkMuted
import com.example.ui.theme.ChispaInkSecondary
import com.example.ui.theme.ChispaSpark
import com.example.ui.theme.ChispaSparkDark
import com.example.ui.theme.ChispaSparkSoft
import com.example.ui.theme.ChispaSuccess
import com.example.ui.theme.ChispaSurface
import com.example.ui.theme.MonoFontFamily
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UserProfileSettingsCard(
    userName: String,
    userAvatarPath: String,
    userGender: UserGender,
    spendableXp: Int,
    onSaveName: (String) -> Unit,
    onSetGender: (UserGender) -> Unit,
    onSetAvatarPath: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var draftName by remember(userName) { mutableStateOf(userName) }
    val avatarBitmap = remember(userAvatarPath) {
        val file = userAvatarPath.takeIf { it.isNotBlank() }?.let { File(it) }
        if (file != null && file.exists()) {
            runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
        } else {
            null
        }
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                val outFile = File(context.filesDir, "profile_avatar_${System.currentTimeMillis()}.jpg")
                // Remove old avatar files so internal storage stays tidy
                context.filesDir.listFiles { f -> f.name.startsWith("profile_avatar_") }
                    ?.forEach { it.delete() }
                context.contentResolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                if (outFile.exists() && outFile.length() > 0L) {
                    onSetAvatarPath(outFile.absolutePath)
                }
            }
        }
    }
    val resolvedGender = resolveAdjectiveAgreement(draftName, userGender)

    ChispaCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = ChispaSparkDark)
                    Text("Perfil do usuário", style = MaterialTheme.typography.titleMedium)
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ChispaSparkSoft,
                ) {
                    Text(
                        text = "$spendableXp XP",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = ChispaSparkDark,
                        ),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(ChispaSparkSoft)
                        .border(2.dp, ChispaSpark.copy(alpha = 0.55f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (avatarBitmap != null) {
                        Image(
                            bitmap = avatarBitmap,
                            contentDescription = "Foto de perfil",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Sem foto de perfil",
                            tint = ChispaSparkDark,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("profile_pick_photo_button"),
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (avatarBitmap != null) "Trocar foto" else "Escolher foto", color = ChispaInk)
                    }
                    if (avatarBitmap != null) {
                        Text(
                            text = "Foto salva no aparelho",
                            style = MaterialTheme.typography.labelSmall.copy(color = ChispaSuccess),
                        )
                    }
                }
            }

            OutlinedTextField(
                value = draftName,
                onValueChange = {
                    draftName = it.take(48)
                    onSaveName(draftName)
                },
                label = { Text("Seu nome") },
                placeholder = { Text("Ex.: Ana, Lucas, Bia…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Concordância nos xingamentos e elogios (${resolvedGender.label.lowercase()})",
                    style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkSecondary),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    UserGender.entries.forEach { option ->
                        val selected = option == userGender
                        Surface(
                            onClick = { onSetGender(option) },
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) ChispaSpark else ChispaSurface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) ChispaSpark else ChispaBorder,
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("profile_gender_${option.name.lowercase()}"),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = option.shortLabel,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = if (selected) Color.White else ChispaInk,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "O Chispa e a Brasa vão chamar você pelo nome e usar os adjetivos no gênero certo.",
                style = MaterialTheme.typography.bodySmall.copy(color = ChispaInkMuted),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlameXpShopSheet(
    spendableXp: Int,
    ownedItems: Set<String>,
    equippedItemId: String,
    onPurchaseItem: (FlameShopItem) -> Unit,
    onEquipItem: (FlameShopItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val decayFactor = burnDecayMultiplier(spendableXp, ownedItems, equippedItemId)
    val durationMultiplierPercent = ((1f / decayFactor - 1f) * 100f).roundToInt().coerceAtLeast(0)
    val sizeBonusPercent = ((flameSizeBonusMultiplier(spendableXp, equippedItemId) - 1f) * 100f)
        .roundToInt()
        .coerceAtLeast(0)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF101521),
        contentColor = Color.White,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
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
                        imageVector = Icons.Default.Storefront,
                        contentDescription = null,
                        tint = Color(0xFFFFB74D),
                    )
                    Text(
                        text = "Loja do Fogo",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        ),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ChispaSpark.copy(alpha = 0.24f),
                    border = BorderStroke(1.dp, Color(0xFFFFB74D).copy(alpha = 0.65f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Bolt,
                            contentDescription = "XP disponível",
                            tint = Color(0xFFFDE047),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "$spendableXp XP",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFEF08A),
                            ),
                            modifier = Modifier.testTag("shop_xp_balance"),
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.06f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Duração da chama: +$durationMultiplierPercent%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color(0xFF86EFAC),
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                    Text(
                        text = "Tamanho: +$sizeBonusPercent%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color(0xFFFDBA74),
                            fontWeight = FontWeight.SemiBold,
                        ),
                    )
                }
            }

            Text(
                text = "Acerte frases para ganhar XP. Itens comprados substituem a lenha do canto, aumentam a chama e podem cair do céu.",
                style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.72f)),
            )

            FlameShopCatalog.items.forEach { item ->
                val isOwned = item.id.storageKey in ownedItems
                val isEquipped = item.id.storageKey == equippedItemId
                val canAfford = spendableXp >= item.xpCost

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isEquipped) {
                        Color(0xFFFB923C).copy(alpha = 0.18f)
                    } else {
                        Color.White.copy(alpha = 0.05f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isEquipped) Color(0xFFFDBA74).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.12f),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shop_item_${item.id.storageKey.lowercase()}"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FirewoodPropArt(
                            size = 52.dp,
                            highlightGlow = isEquipped,
                            equippedItemId = item.id.storageKey,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = item.name,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color.White.copy(alpha = 0.70f),
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.unlocksSkyDrop != null) {
                                Text(
                                    text = "Libera ${item.unlocksSkyDrop.label} caindo do céu",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color(0xFFFDE047),
                                    ),
                                )
                            }
                        }
                        when {
                            isEquipped -> {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFF14532D).copy(alpha = 0.75f),
                                    border = BorderStroke(1.dp, Color(0xFF4ADE80).copy(alpha = 0.75f)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = "Equipado",
                                            tint = Color(0xFF86EFAC),
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Em uso",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color(0xFFDCFCE7),
                                                fontWeight = FontWeight.Bold,
                                            ),
                                        )
                                    }
                                }
                            }
                            isOwned -> {
                                OutlinedButton(
                                    onClick = { onEquipItem(item) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("shop_equip_${item.id.storageKey.lowercase()}"),
                                    border = BorderStroke(1.dp, Color(0xFFFDBA74)),
                                ) {
                                    Text("Equipar", color = Color(0xFFFFEDD5), fontSize = 12.sp)
                                }
                            }
                            else -> {
                                Button(
                                    onClick = { onPurchaseItem(item) },
                                    enabled = canAfford,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ChispaSpark,
                                        disabledContainerColor = Color.White.copy(alpha = 0.12f),
                                    ),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("shop_buy_${item.id.storageKey.lowercase()}"),
                                ) {
                                    Icon(
                                        Icons.Default.ShoppingBag,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${item.xpCost}",
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                    )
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

@Composable
fun PlannedRepeatPhraseCard(
    cefrLevel: CefrLevel,
    phrase: String,
    hintPt: String,
    repeatAttempts: Int,
    isActiveTarget: Boolean,
    onPracticeClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPersonalizedExercise: Boolean = false,
) {
    val showWordScaffold = isActiveTarget && repeatAttempts >= 1
    val scaffoldWord = remember(phrase, repeatAttempts, showWordScaffold) {
        if (showWordScaffold) extractScaffoldingWord(phrase, repeatAttempts - 1) else ""
    }

    Surface(
        onClick = onPracticeClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isActiveTarget) {
            Color(0xFF0F2F23).copy(alpha = 0.86f)
        } else {
            Color(0xFF0E1624).copy(alpha = 0.72f)
        },
        border = BorderStroke(
            width = if (isActiveTarget) 1.5.dp else 1.dp,
            color = if (isActiveTarget) {
                Color(0xFF4ADE80).copy(alpha = 0.78f)
            } else {
                Color.White.copy(alpha = 0.18f)
            },
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("target_repeat_phrase_card"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = null,
                        tint = if (isActiveTarget) Color(0xFF86EFAC) else Color(0xFF93C5FD),
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = when {
                            showWordScaffold && scaffoldWord.isNotBlank() -> "1 palavra primeiro:"
                            isPersonalizedExercise -> "Sua frase pra falar:"
                            isActiveTarget -> "Fale esta frase:"
                            else -> "Exercício do nível (${cefrLevel.code}):"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isActiveTarget || isPersonalizedExercise) Color(0xFF86EFAC) else Color(0xFFBFDBFE),
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp,
                        ),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isPersonalizedExercise) Color(0xFF14532D).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.12f),
                ) {
                    Text(
                        text = if (isPersonalizedExercise) "Sua fala" else cefrLevel.code,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.92f),
                        ),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }

            if (showWordScaffold && scaffoldWord.isNotBlank()) {
                Text(
                    text = scaffoldWord,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        color = Color(0xFFFEF08A),
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Depois volte para: \"$phrase\"",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White.copy(alpha = 0.72f),
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Text(
                    text = phrase,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (hintPt.isNotBlank() && !isActiveTarget) {
                    Text(
                        text = hintPt,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White.copy(alpha = 0.62f),
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
