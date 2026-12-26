package com.example.lousa.domain

import com.example.lousa.model.BoardFurnitureUiState
import com.example.lousa.model.CoherenceLink
import com.example.lousa.model.CoherenceStrictness
import com.example.lousa.model.CoherentZone
import com.example.lousa.model.FurnitureCoherenceResult
import com.example.lousa.model.FurnitureTaskState
import com.example.lousa.model.FurnitureType
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

data class CoherenceEvaluationResult(
    val furniture: List<BoardFurnitureUiState>,
    val links: List<CoherenceLink>,
)

/**
 * Motor determinístico de coerência espacial da Lousa.
 * Regras organizacionais definem exclusivamente se cada task (móvel) está concluída:
 * - Geladeira (FRIDGE): em um dos 4 cantos do espaço.
 * - TV: encostada em uma parede e alinhada com o Sofá (quando presente).
 * - Sofá (SOFA): em frente à TV (ou afastado da parede na área central se não houver TV).
 * - Cadeira (CHAIR): perto da Mesa ou Escrivaninha.
 * - Mesa (TABLE): em área livre/central com folga das paredes.
 * - Cama (BED): encostada em uma parede.
 * - Criado-mudo (NIGHTSTAND): ao lado da Cama.
 * - Fogão (STOVE): encostado na parede (e perto da Geladeira se presente).
 * - Escrivaninha (DESK): encostada na parede.
 * - Luminária (LAMP): em um canto ou próxima do Sofá/Escrivaninha.
 */
object LousaCoherenceEngine {

    private val canonicalKits: List<FurnitureType> = listOf(
        FurnitureType.SOFA,
        FurnitureType.TV,
        FurnitureType.TABLE,
        FurnitureType.CHAIR,
        FurnitureType.FRIDGE,
        FurnitureType.BED,
        FurnitureType.NIGHTSTAND,
        FurnitureType.STOVE,
        FurnitureType.DESK,
        FurnitureType.LAMP,
    )

    private val roomCorners: List<Pair<Float, Float>> = listOf(
        0.10f to 0.14f,
        0.90f to 0.14f,
        0.10f to 0.86f,
        0.90f to 0.86f,
    )

    /**
     * Escolhe móveis coerentes em pares (Sofá+TV, Mesa+Cadeira, Cama+Criado, Geladeira+Fogão)
     * para que o desafio organizacional faça sentido real com qualquer quantidade (0..10).
     */
    fun assignFurnitureTypes(count: Int): List<FurnitureType> =
        canonicalKits.take(count.coerceIn(0, canonicalKits.size))

    /**
     * Gera posições iniciais espalhadas (sem sobreposição forte) para que o usuário
     * precise revelar e reorganizar os móveis no espaço.
     */
    fun scatterInitialPositions(count: Int): List<Pair<Float, Float>> {
        val placed = mutableListOf<Pair<Float, Float>>()
        val minDist = if (count <= 5) 0.25f else 0.19f
        return (0 until count).map { idx ->
            var chosenX = 0.5f
            var chosenY = 0.5f
            for (attempt in 0 until 70) {
                // Evita colocar já prontos nos cantos extremos para valorizar a organização
                val candX = 0.18f + Random.nextFloat() * 0.64f
                val candY = 0.24f + Random.nextFloat() * 0.52f
                val farEnough = placed.all { (px, py) -> hypot(candX - px, candY - py) >= minDist }
                if (farEnough || attempt == 69) {
                    chosenX = candX
                    chosenY = candY
                    break
                }
            }
            placed.add(chosenX to chosenY)
            // Mantém leve variação determinística caso o random caia igual
            if (placed.size > 1 && idx == placed.lastIndex) {
                chosenX.coerceIn(0.14f, 0.86f) to chosenY.coerceIn(0.18f, 0.82f)
            } else {
                chosenX to chosenY
            }
        }
    }

    /**
     * Avalia cada móvel da lousa com base na posição atual, nos outros móveis e na rigidez do nível.
     * Apenas móveis revelados e espacialmente coerentes são marcados como concluídos.
     */
    fun evaluateBoard(
        items: List<BoardFurnitureUiState>,
        strictness: CoherenceStrictness,
    ): CoherenceEvaluationResult {
        val links = mutableListOf<CoherenceLink>()
        val evaluated = items.map { item ->
            if (!item.isRevealed) {
                return@map item.copy(
                    isCoherent = false,
                    isCompleted = false,
                    coherenceHint = "Limpe a malha para revelar",
                )
            }

            // Verifica sobreposição com qualquer outro móvel já revelado
            val overlapping = items.firstOrNull { other ->
                other.boardTaskId != item.boardTaskId &&
                    other.isRevealed &&
                    hypot(item.posX - other.posX, item.posY - other.posY) < strictness.minSeparation
            }
            if (overlapping != null) {
                return@map item.copy(
                    isCoherent = false,
                    isCompleted = false,
                    coherenceHint = "Afaste de ${overlapping.furnitureType.label}",
                )
            }

            val verdict = evaluateSingleRule(item, items, strictness, links)
            item.copy(
                isCoherent = verdict.first,
                isCompleted = verdict.first,
                coherenceHint = verdict.second,
            )
        }
        return CoherenceEvaluationResult(
            furniture = evaluated,
            links = links.distinctBy { setOf(it.fromBoardTaskId, it.toBoardTaskId) },
        )
    }

    private fun evaluateSingleRule(
        item: BoardFurnitureUiState,
        all: List<BoardFurnitureUiState>,
        strictness: CoherenceStrictness,
        links: MutableList<CoherenceLink>,
    ): Pair<Boolean, String> {
        val wallDist = distanceToNearestWall(item.posX, item.posY)
        val cornerDist = distanceToNearestCorner(item.posX, item.posY)

        return when (item.furnitureType) {
            FurnitureType.FRIDGE -> {
                if (cornerDist <= strictness.cornerMaxDist) {
                    true to "No canto · coerente"
                } else {
                    false to "Leve para um canto"
                }
            }

            FurnitureType.TV -> {
                val sofa = all.firstOrNull { it.furnitureType == FurnitureType.SOFA }
                val onWall = wallDist <= strictness.wallMaxDist
                if (!onWall) {
                    return false to "Encoste a TV na parede"
                }
                if (sofa != null && sofa.isRevealed) {
                    val aligned = isFacingAligned(item, sofa, strictness)
                    links.add(CoherenceLink(item.boardTaskId, sofa.boardTaskId, aligned))
                    if (aligned) true to "Alinhada ao sofá" else false to "Alinhe em frente ao sofá"
                } else if (sofa != null) {
                    true to "Na parede · revele o sofá"
                } else {
                    true to "Encostada na parede"
                }
            }

            FurnitureType.SOFA -> {
                val tv = all.firstOrNull { it.furnitureType == FurnitureType.TV }
                if (tv != null) {
                    if (!tv.isRevealed) {
                        return false to "Revele a TV para alinhar"
                    }
                    val aligned = isFacingAligned(tv, item, strictness)
                    links.add(CoherenceLink(item.boardTaskId, tv.boardTaskId, aligned))
                    return if (aligned) {
                        true to "Em frente à TV"
                    } else {
                        false to "Posicione em frente à TV"
                    }
                }
                if (wallDist >= strictness.centerMinWallClearance) {
                    true to "Área de estar livre"
                } else {
                    false to "Afaste um pouco da parede"
                }
            }

            FurnitureType.CHAIR -> {
                val anchors = all.filter {
                    it.furnitureType == FurnitureType.TABLE || it.furnitureType == FurnitureType.DESK
                }
                if (anchors.isEmpty()) {
                    return if (wallDist >= strictness.centerMinWallClearance * 0.5f) {
                        true to "Bem posicionada"
                    } else {
                        false to "Centralize um pouco"
                    }
                }
                val revealedAnchors = anchors.filter { it.isRevealed }
                if (revealedAnchors.isEmpty()) {
                    return false to "Revele a Mesa para organizar"
                }
                val nearest = revealedAnchors.minByOrNull { hypot(item.posX - it.posX, item.posY - it.posY) }!!
                val dist = hypot(item.posX - nearest.posX, item.posY - nearest.posY)
                val ok = dist <= strictness.pairMaxDist
                links.add(CoherenceLink(item.boardTaskId, nearest.boardTaskId, ok))
                if (ok) {
                    true to "Perto de ${nearest.furnitureType.label}"
                } else {
                    false to "Aproxime de ${nearest.furnitureType.label}"
                }
            }

            FurnitureType.TABLE -> {
                val freeFromWalls = wallDist >= strictness.centerMinWallClearance
                val chairs = all.filter { it.furnitureType == FurnitureType.CHAIR && it.isRevealed }
                val nearestChair = chairs.minByOrNull { hypot(item.posX - it.posX, item.posY - it.posY) }
                if (nearestChair != null) {
                    val chairOk = hypot(item.posX - nearestChair.posX, item.posY - nearestChair.posY) <= strictness.pairMaxDist
                    links.add(CoherenceLink(item.boardTaskId, nearestChair.boardTaskId, chairOk))
                }
                if (freeFromWalls) {
                    true to "Zona central livre"
                } else {
                    false to "Afaste a mesa da parede"
                }
            }

            FurnitureType.BED -> {
                if (wallDist <= strictness.wallMaxDist) {
                    true to "Encostada na parede"
                } else {
                    false to "Encoste a cama na parede"
                }
            }

            FurnitureType.NIGHTSTAND -> {
                val bed = all.firstOrNull { it.furnitureType == FurnitureType.BED }
                if (bed == null) {
                    return if (cornerDist <= strictness.cornerMaxDist || wallDist <= strictness.wallMaxDist) {
                        true to "Junto à parede"
                    } else {
                        false to "Aproxime de uma parede"
                    }
                }
                if (!bed.isRevealed) {
                    return false to "Revele a Cama para alinhar"
                }
                val dist = hypot(item.posX - bed.posX, item.posY - bed.posY)
                val ok = dist <= strictness.pairMaxDist
                links.add(CoherenceLink(item.boardTaskId, bed.boardTaskId, ok))
                if (ok) true to "Ao lado da cama" else false to "Aproxime da cama"
            }

            FurnitureType.STOVE -> {
                val onWall = wallDist <= strictness.wallMaxDist
                if (!onWall) {
                    return false to "Encoste o fogão na parede"
                }
                val fridge = all.firstOrNull { it.furnitureType == FurnitureType.FRIDGE && it.isRevealed }
                if (fridge != null) {
                    val nearFridge = hypot(item.posX - fridge.posX, item.posY - fridge.posY) <= strictness.pairMaxDist * 1.45f
                    links.add(CoherenceLink(item.boardTaskId, fridge.boardTaskId, nearFridge))
                    if (strictness == CoherenceStrictness.STRICT && !nearFridge) {
                        return false to "Aproxime da geladeira"
                    }
                }
                true to "Parede de cozinha"
            }

            FurnitureType.DESK -> {
                if (wallDist <= strictness.wallMaxDist) {
                    true to "Estação na parede"
                } else {
                    false to "Encoste a escriv. na parede"
                }
            }

            FurnitureType.LAMP -> {
                val partners = all.filter {
                    (it.furnitureType == FurnitureType.SOFA || it.furnitureType == FurnitureType.DESK) && it.isRevealed
                }
                val nearestPartner = partners.minByOrNull { hypot(item.posX - it.posX, item.posY - it.posY) }
                val nearPartner = nearestPartner != null &&
                    hypot(item.posX - nearestPartner.posX, item.posY - nearestPartner.posY) <= strictness.pairMaxDist
                if (nearestPartner != null) {
                    links.add(CoherenceLink(item.boardTaskId, nearestPartner.boardTaskId, nearPartner))
                }
                if (cornerDist <= strictness.cornerMaxDist || nearPartner) {
                    true to if (nearPartner) "Iluminando ${nearestPartner!!.furnitureType.label}" else "No canto · coerente"
                } else {
                    false to "Canto ou perto de Sofá/Escriv."
                }
            }
        }
    }

    private fun isFacingAligned(
        tv: BoardFurnitureUiState,
        sofa: BoardFurnitureUiState,
        strictness: CoherenceStrictness,
    ): Boolean {
        val dist = hypot(tv.posX - sofa.posX, tv.posY - sofa.posY)
        if (dist < strictness.tvSofaMinDist || dist > strictness.tvSofaMaxDist) return false
        val sameVerticalAxis = abs(tv.posX - sofa.posX) <= strictness.tvAlignMaxDelta
        val sameHorizontalAxis = abs(tv.posY - sofa.posY) <= strictness.tvAlignMaxDelta
        return sameVerticalAxis || sameHorizontalAxis
    }

    private fun distanceToNearestWall(nx: Float, ny: Float): Float =
        min(min(nx, 1f - nx), min(ny, 1f - ny))

    private fun distanceToNearestCorner(nx: Float, ny: Float): Float =
        roomCorners.minOf { (cx, cy) -> hypot(nx - cx, ny - cy) }

    /**
     * Verifica se uma célula (col, row) está conectada à área já limpa (adjacência 8-vizinhos)
     * para impedir que o usuário pule trechos da malha preta opaca.
     */
    fun isConnectedToClearedFrontier(
        nx: Float,
        ny: Float,
        clearedCells: BooleanArray,
        gridCols: Int,
        gridRows: Int,
        radiusCells: Int = 2,
    ): Boolean {
        if (clearedCells.none { it }) return true
        val col = (nx * gridCols).toInt().coerceIn(0, gridCols - 1)
        val row = (ny * gridRows).toInt().coerceIn(0, gridRows - 1)
        for (dr in -radiusCells..radiusCells) {
            val r = row + dr
            if (r !in 0 until gridRows) continue
            for (dc in -radiusCells..radiusCells) {
                val c = col + dc
                if (c !in 0 until gridCols) continue
                if (clearedCells[r * gridCols + c]) return true
            }
        }
        return false
    }

    /**
     * Verifica se o ponto de destino ao arrastar um móvel está dentro da área já revelada.
     */
    fun isPositionRevealed(
        nx: Float,
        ny: Float,
        clearedCells: BooleanArray,
        gridCols: Int,
        gridRows: Int,
    ): Boolean {
        val col = (nx * gridCols).toInt().coerceIn(0, gridCols - 1)
        val row = (ny * gridRows).toInt().coerceIn(0, gridRows - 1)
        return clearedCells[row * gridCols + col]
    }

    /**
     * Sugere um móvel coerente com o título da tarefa (ou distribui pelos kits canônicos).
     */
    fun suggestFurnitureType(title: String, index: Int): FurnitureType {
        val lower = title.lowercase()
        return when {
            "sofá" in lower || "sofa" in lower || "sala" in lower || "descans" in lower -> FurnitureType.SOFA
            "tv" in lower || "telev" in lower || "filme" in lower || "vídeo" in lower || "video" in lower -> FurnitureType.TV
            "mesa" in lower || "jantar" in lower || "almoç" in lower || "reuni" in lower -> FurnitureType.TABLE
            "cadeir" in lower || "sentar" in lower -> FurnitureType.CHAIR
            "geladeir" in lower || "compra" in lower || "mercado" in lower || "cozinh" in lower -> FurnitureType.FRIDGE
            "fogão" in lower || "fogao" in lower || "cozinhar" in lower || "comida" in lower -> FurnitureType.STOVE
            "cama" in lower || "dorm" in lower || "quarto" in lower || "arrumar" in lower -> FurnitureType.BED
            "criado" in lower || "abajur" in lower || "acord" in lower -> FurnitureType.NIGHTSTAND
            "estud" in lower || "trabalh" in lower || "pc" in lower || "escriv" in lower || "relat" in lower -> FurnitureType.DESK
            "luz" in lower || "lâmp" in lower || "lamp" in lower || "ler" in lower || "leitur" in lower -> FurnitureType.LAMP
            else -> canonicalKits[index.coerceAtLeast(0) % canonicalKits.size]
        }
    }

    /**
     * Avalia combinações espaciais coerentes APENAS para destacar áreas visualmente na Lousa.
     * Nunca altera o estado de conclusão (isCompleted) — a conclusão é exclusiva do botão V
     * ou do toggle "Dois cliques conclui".
     */
    fun evaluateFurnitureZones(
        items: List<FurnitureTaskState>,
        strictness: CoherenceStrictness = CoherenceStrictness.MODERATE,
    ): FurnitureCoherenceResult {
        val projected = items.map { item ->
            BoardFurnitureUiState(
                boardTaskId = item.taskId,
                boardId = "furniture_lousa_v1",
                taskId = item.taskId,
                title = item.title,
                notes = item.description,
                priority = com.example.lousa.model.LousaTaskPriority.MEDIUM,
                furnitureType = item.furnitureType,
                colorHex = item.furnitureType.colorHex,
                posX = item.posX,
                posY = item.posY,
                revealRatio = item.revealRatio,
                isRevealed = item.isRevealed,
                isCoherent = false,
                coherenceHint = "",
                isCompleted = item.isCompleted,
            )
        }
        val eval = evaluateBoard(projected, strictness)
        val coherentIds = eval.furniture.filter { it.isCoherent }.map { it.boardTaskId }.toSet()
        val hintsById = eval.furniture.associate { it.boardTaskId to it.coherenceHint }
        val byId = items.associateBy { it.taskId }

        val zones = mutableListOf<CoherentZone>()
        val groupedIds = mutableSetOf<String>()

        // 1) Agrupa pares/grupos conectados por links satisfeitos (ex.: Sofá + TV, Cadeira + Mesa, Cama + Criado)
        val satisfiedLinks = eval.links.filter { it.isSatisfied }
        val adj = mutableMapOf<String, MutableSet<String>>()
        for (link in satisfiedLinks) {
            if (link.fromBoardTaskId in coherentIds && link.toBoardTaskId in coherentIds) {
                adj.getOrPut(link.fromBoardTaskId) { mutableSetOf() }.add(link.toBoardTaskId)
                adj.getOrPut(link.toBoardTaskId) { mutableSetOf() }.add(link.fromBoardTaskId)
            }
        }
        val visited = mutableSetOf<String>()
        for (startId in adj.keys) {
            if (startId in visited) continue
            val component = mutableListOf<String>()
            val queue = ArrayDeque<String>()
            queue.add(startId)
            visited.add(startId)
            while (queue.isNotEmpty()) {
                val curr = queue.removeFirst()
                component.add(curr)
                for (nb in adj[curr].orEmpty()) {
                    if (visited.add(nb)) queue.add(nb)
                }
            }
            if (component.size >= 2) {
                val members = component.mapNotNull { byId[it] }
                val minX = members.minOf { it.posX }
                val maxX = members.maxOf { it.posX }
                val minY = members.minOf { it.posY }
                val maxY = members.maxOf { it.posY }
                val label = members
                    .map { it.furnitureType.label }
                    .distinct()
                    .take(3)
                    .joinToString(" + ")
                zones.add(
                    CoherentZone(
                        id = "group_${component.sorted().joinToString("_")}",
                        label = label,
                        memberTaskIds = component,
                        centerX = (minX + maxX) / 2f,
                        centerY = (minY + maxY) / 2f,
                        radiusX = max(0.14f, (maxX - minX) / 2f + 0.11f),
                        radiusY = max(0.13f, (maxY - minY) / 2f + 0.10f),
                    ),
                )
                groupedIds.addAll(component)
            }
        }

        // 2) Peças coerentes isoladas (ex.: Geladeira no canto, Mesa central, Cama na parede)
        for (item in items) {
            if (item.taskId in coherentIds && item.taskId !in groupedIds && item.isRevealed) {
                zones.add(
                    CoherentZone(
                        id = "solo_${item.taskId}",
                        label = item.furnitureType.label,
                        memberTaskIds = listOf(item.taskId),
                        centerX = item.posX,
                        centerY = item.posY,
                        radiusX = 0.13f,
                        radiusY = 0.11f,
                    ),
                )
            }
        }

        return FurnitureCoherenceResult(
            coherentTaskIds = coherentIds,
            hintsByTaskId = hintsById,
            links = eval.links,
            zones = zones,
        )
    }
}
