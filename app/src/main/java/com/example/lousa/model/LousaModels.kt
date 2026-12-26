package com.example.lousa.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Paleta base para móveis da Lousa 2D (tons equilibrados com o tema dark azul-petróleo).
 */
object LousaPalette {
    val hexColors: List<String> = listOf(
        "#0E9F9A", // Teal petróleo
        "#38BDF8", // Azul claro
        "#D97706", // Madeira âmbar
        "#F59E0B", // Âmbar quente
        "#94A3B8", // Inox / aço
        "#8B5CF6", // Violeta suave
        "#A78BFA", // Lavanda
        "#F4695A", // Coral
        "#14B8A6", // Petróleo vivo
        "#34D399", // Menta
    )

    fun colorAt(index: Int): String = hexColors[index.coerceAtLeast(0) % hexColors.size]
}

/**
 * Tipos de móveis disponíveis na planta 2D da Lousa.
 * Cada móvel carrega uma regra espacial própria (canto, parede ou proximidade coerente).
 */
@Serializable
enum class FurnitureType(
    val label: String,
    val ruleSummary: String,
    val colorHex: String,
    val widthDp: Float,
    val heightDp: Float,
) {
    SOFA(
        label = "Sofá",
        ruleSummary = "Em frente à TV",
        colorHex = "#0E9F9A",
        widthDp = 96f,
        heightDp = 50f,
    ),
    TV(
        label = "TV",
        ruleSummary = "Encostada na parede, alinhada ao sofá",
        colorHex = "#38BDF8",
        widthDp = 82f,
        heightDp = 34f,
    ),
    TABLE(
        label = "Mesa",
        ruleSummary = "Zona livre com espaço ao redor",
        colorHex = "#C27C3A",
        widthDp = 84f,
        heightDp = 58f,
    ),
    CHAIR(
        label = "Cadeira",
        ruleSummary = "Perto da mesa ou escrivaninha",
        colorHex = "#E0A458",
        widthDp = 48f,
        heightDp = 48f,
    ),
    FRIDGE(
        label = "Geladeira",
        ruleSummary = "Em um dos cantos do espaço",
        colorHex = "#64748B",
        widthDp = 54f,
        heightDp = 54f,
    ),
    BED(
        label = "Cama",
        ruleSummary = "Encostada na parede",
        colorHex = "#7C3AED",
        widthDp = 92f,
        heightDp = 64f,
    ),
    NIGHTSTAND(
        label = "Criado",
        ruleSummary = "Ao lado da cama",
        colorHex = "#A78BFA",
        widthDp = 48f,
        heightDp = 44f,
    ),
    STOVE(
        label = "Fogão",
        ruleSummary = "Parede próxima à geladeira",
        colorHex = "#F4695A",
        widthDp = 58f,
        heightDp = 52f,
    ),
    DESK(
        label = "Escriv.",
        ruleSummary = "Encostada na parede",
        colorHex = "#0D9488",
        widthDp = 82f,
        heightDp = 46f,
    ),
    LAMP(
        label = "Luminária",
        ruleSummary = "Em um canto ou perto de sofá/escrivaninha",
        colorHex = "#EAB308",
        widthDp = 46f,
        heightDp = 46f,
    );

    companion object {
        fun fromRaw(value: String?): FurnitureType =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: TABLE
    }
}

/**
 * Rigidez exigida para validar a coerência espacial dos móveis.
 */
@Serializable
enum class CoherenceStrictness(
    val label: String,
    val description: String,
    val cornerMaxDist: Float,
    val wallMaxDist: Float,
    val pairMaxDist: Float,
    val tvAlignMaxDelta: Float,
    val tvSofaMinDist: Float,
    val tvSofaMaxDist: Float,
    val minSeparation: Float,
    val centerMinWallClearance: Float,
) {
    LENIENT(
        label = "Suave",
        description = "Tolerância ampla de distância",
        cornerMaxDist = 0.28f,
        wallMaxDist = 0.24f,
        pairMaxDist = 0.34f,
        tvAlignMaxDelta = 0.24f,
        tvSofaMinDist = 0.14f,
        tvSofaMaxDist = 0.62f,
        minSeparation = 0.10f,
        centerMinWallClearance = 0.08f,
    ),
    MODERATE(
        label = "Moderada",
        description = "Equilíbrio entre guia e desafio",
        cornerMaxDist = 0.20f,
        wallMaxDist = 0.16f,
        pairMaxDist = 0.26f,
        tvAlignMaxDelta = 0.16f,
        tvSofaMinDist = 0.18f,
        tvSofaMaxDist = 0.50f,
        minSeparation = 0.13f,
        centerMinWallClearance = 0.12f,
    ),
    STRICT(
        label = "Rigorosa",
        description = "Alinhamento e proximidade precisos",
        cornerMaxDist = 0.14f,
        wallMaxDist = 0.11f,
        pairMaxDist = 0.20f,
        tvAlignMaxDelta = 0.10f,
        tvSofaMinDist = 0.20f,
        tvSofaMaxDist = 0.42f,
        minSeparation = 0.16f,
        centerMinWallClearance = 0.16f,
    );

    companion object {
        fun fromRaw(value: String?): CoherenceStrictness =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: MODERATE
    }
}

/**
 * Configuração ajustável de nível da Lousa.
 */
data class LousaLevelConfig(
    val furnitureCount: Int = 5,
    val strictness: CoherenceStrictness = CoherenceStrictness.MODERATE,
    val minAreaToOrganizeRatio: Float = 0.30f,
)

@Serializable
enum class LousaTaskPriority(val label: String) {
    LOW("Baixa"),
    MEDIUM("Média"),
    HIGH("Alta");

    companion object {
        fun fromRaw(value: String?): LousaTaskPriority =
            entries.firstOrNull { it.name.equals(value?.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

@Serializable
enum class LousaBoardStatus(val dbValue: String) {
    ACTIVE("active"),
    COMPLETED("completed");

    companion object {
        fun fromDb(raw: String?): LousaBoardStatus =
            if (raw.equals("completed", ignoreCase = true)) COMPLETED else ACTIVE
    }
}

/**
 * Espelha a tabela public.tasks no Supabase.
 */
@Serializable
data class TaskRecord(
    val id: String,
    @SerialName("user_id") val userId: String = "",
    val title: String,
    val notes: String = "",
    val priority: String = LousaTaskPriority.MEDIUM.name,
    @SerialName("color_hex") val colorHex: String = LousaPalette.hexColors.first(),
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("due_date_iso") val dueDateIso: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

/**
 * Espelha a tabela public.boards no Supabase.
 */
@Serializable
data class BoardRecord(
    val id: String,
    @SerialName("user_id") val userId: String = "",
    val title: String = "Lousa Chispa",
    @SerialName("sphere_count") val sphereCount: Int = 5,
    @SerialName("furniture_count") val furnitureCount: Int = 5,
    @SerialName("coherence_strictness") val coherenceStrictness: String = CoherenceStrictness.MODERATE.name,
    @SerialName("min_area_to_organize") val minAreaToOrganize: Float = 0.30f,
    val status: String = LousaBoardStatus.ACTIVE.dbValue,
    @SerialName("mask_cleared_ratio") val maskClearedRatio: Float = 0f,
    @SerialName("is_reveal_locked") val isRevealLocked: Boolean = false,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

/**
 * Espelha a tabela public.board_tasks no Supabase (relação N:N entre lousa e tasks).
 */
@Serializable
data class BoardTaskRecord(
    val id: String,
    @SerialName("user_id") val userId: String = "",
    @SerialName("board_id") val boardId: String,
    @SerialName("task_id") val taskId: String,
    @SerialName("sphere_color_hex") val sphereColorHex: String = LousaPalette.hexColors.first(),
    @SerialName("furniture_type") val furnitureType: String = FurnitureType.TABLE.name,
    @SerialName("pos_x") val posX: Float = 0.5f,
    @SerialName("pos_y") val posY: Float = 0.5f,
    @SerialName("reveal_ratio") val revealRatio: Float = 0f,
    @SerialName("is_revealed") val isRevealed: Boolean = false,
    @SerialName("is_coherent") val isCoherent: Boolean = false,
    @SerialName("coherence_hint") val coherenceHint: String = "",
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

/**
 * Espelha a tabela public.user_progress no Supabase.
 */
@Serializable
data class UserProgressRecord(
    @SerialName("user_id") val userId: String = "",
    @SerialName("boards_completed") val boardsCompleted: Int = 0,
    @SerialName("tasks_completed") val tasksCompleted: Int = 0,
    @SerialName("total_xp") val totalXp: Int = 0,
    @SerialName("streak_days") val streakDays: Int = 0,
    @SerialName("preferred_sphere_count") val preferredSphereCount: Int = 5,
    @SerialName("preferred_coherence_strictness") val preferredCoherenceStrictness: String = CoherenceStrictness.MODERATE.name,
    @SerialName("preferred_min_area") val preferredMinArea: Float = 0.30f,
    @SerialName("last_completed_date") val lastCompletedDate: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

/**
 * Projeção de UI de um móvel dentro da Lousa 2D (une board_tasks + tasks + avaliação espacial).
 */
data class BoardFurnitureUiState(
    val boardTaskId: String,
    val boardId: String,
    val taskId: String,
    val title: String,
    val notes: String,
    val priority: LousaTaskPriority,
    val furnitureType: FurnitureType,
    val colorHex: String,
    val posX: Float, // 0f..1f
    val posY: Float, // 0f..1f
    val revealRatio: Float, // 0f..1f
    val isRevealed: Boolean,
    val isCoherent: Boolean,
    val coherenceHint: String,
    val isCompleted: Boolean,
)

/**
 * Linha guia visual entre dois móveis relacionados espacialmente (ex.: Sofá <-> TV, Cadeira <-> Mesa).
 */
data class CoherenceLink(
    val fromBoardTaskId: String,
    val toBoardTaskId: String,
    val isSatisfied: Boolean,
)

/**
 * Ponto normalizado (0..1) usado para limpar continuamente a malha preta opaca.
 */
data class EraseStrokePoint(
    val x: Float,
    val y: Float,
    val radiusFraction: Float = 0.095f,
)

/**
 * Estado reativo completo do modal da Lousa espacial.
 */
data class LousaModalUiState(
    val isLoading: Boolean = false,
    val activeBoard: BoardRecord? = null,
    val furniture: List<BoardFurnitureUiState> = emptyList(),
    val coherenceLinks: List<CoherenceLink> = emptyList(),
    val allTasks: List<TaskRecord> = emptyList(),
    val progress: UserProgressRecord = UserProgressRecord(),
    val levelConfig: LousaLevelConfig = LousaLevelConfig(),
    val erasePoints: List<EraseStrokePoint> = emptyList(),
    val activeFingerTrail: List<EraseStrokePoint> = emptyList(),
    val jumpRejectedPoint: EraseStrokePoint? = null,
    val maskClearedRatio: Float = 0f,
    val organizeUnlocked: Boolean = false,
    val showSettingsPanel: Boolean = false,
    val activeSelectedId: String? = null,
    val boardCompletedBanner: String? = null,
    val statusMessage: String? = null,
    val isUsingLocalFallback: Boolean = false,
) {
    val totalItems: Int get() = furniture.size
    val revealedCount: Int get() = furniture.count { it.isRevealed }
    val completedCount: Int get() = furniture.count { it.isCompleted }
    val allCompleted: Boolean get() = furniture.isNotEmpty() && furniture.all { it.isCompleted }
    val minAreaPercent: Int get() = (levelConfig.minAreaToOrganizeRatio * 100f).toInt()
    val clearedAreaPercent: Int get() = (maskClearedRatio * 100f).toInt()
}
