package com.example.ui.components

import org.json.JSONArray
import org.json.JSONObject

enum class LudoColor(
    val key: String,
    val startOffset: Int,
    val emoji: String,
    val labelEn: String,
    val labelBn: String,
) {
    RED("red", 0, "🔴", "Red", "লাল"),
    GREEN("green", 13, "🟢", "Green", "সবুজ"),
    YELLOW("yellow", 26, "🟡", "Yellow", "হলুদ"),
    BLUE("blue", 39, "🔵", "Blue", "নীল");

    fun label(isBangla: Boolean): String = if (isBangla) labelBn else labelEn

    companion object {
        fun fromKey(raw: String?): LudoColor? = entries.firstOrNull { it.key == raw }
    }
}

enum class LudoPhase(val key: String) {
    WAITING("waiting"),
    PLAYING("playing"),
    FINISHED("finished");

    companion object {
        fun fromKey(raw: String?): LudoPhase =
            entries.firstOrNull { it.key == raw } ?: WAITING
    }
}

enum class LudoTurnPhase(val key: String) {
    NEED_ROLL("need_roll"),
    NEED_MOVE("need_move");

    companion object {
        fun fromKey(raw: String?): LudoTurnPhase =
            entries.firstOrNull { it.key == raw } ?: NEED_ROLL
    }
}

enum class LudoMode(val key: String) {
    ONE_VS_ONE("1v1"),
    GROUP("group");

    companion object {
        fun fromKey(raw: String?): LudoMode =
            entries.firstOrNull { it.key == raw } ?: GROUP
    }
}

/**
 * Token position convention:
 * - `-1`: Home yard (locked; needs a roll of 6 to enter `0`).
 * - `0..50`: Shared 52-cell outer perimeter (relative to slot color's startOffset).
 * - `51..55`: Color's 5-cell protected home column.
 * - `56`: Center finished home triangle.
 */
data class LudoPlayerSlot(
    val color: LudoColor,
    val uid: String = "",
    val name: String = "",
    val tokens: List<Int> = listOf(-1, -1, -1, -1),
    val captures: Int = 0,
    val sixes: Int = 0,
) {
    val isJoined: Boolean get() = uid.isNotBlank()
    val finishedCount: Int get() = tokens.count { it == LudoGameEngine.HOME_STEP }
    val isCompleted: Boolean get() = isJoined && finishedCount == LudoGameEngine.TOKENS_PER_PLAYER
}

data class LudoGameState(
    val mode: LudoMode,
    val phase: LudoPhase,
    val hostUid: String,
    val slots: Map<LudoColor, LudoPlayerSlot>,
    val turnColor: LudoColor = LudoColor.RED,
    val turnPhase: LudoTurnPhase = LudoTurnPhase.NEED_ROLL,
    val diceValue: Int = 0,
    val consecutiveSixes: Int = 0,
    val finishOrder: List<LudoColor> = emptyList(),
    val lastEvent: String = "",
    val moveSeq: Long = 0L,
) {
    fun slot(color: LudoColor): LudoPlayerSlot =
        slots[color] ?: LudoPlayerSlot(color = color)

    fun activeSlot(): LudoPlayerSlot = slot(turnColor)

    fun joinedSlotsInOrder(): List<LudoPlayerSlot> =
        LudoColor.entries.mapNotNull { color -> slot(color).takeIf { it.isJoined } }

    fun slotForUid(uid: String): LudoPlayerSlot? =
        if (uid.isBlank()) null else LudoColor.entries.map { slot(it) }.firstOrNull { it.uid == uid }

    fun toJson(): String {
        val root = JSONObject()
        root.put("v", 1)
        root.put("mode", mode.key)
        root.put("phase", phase.key)
        root.put("hostUid", hostUid)
        root.put("turn", turnColor.key)
        root.put("turnPhase", turnPhase.key)
        root.put("dice", diceValue)
        root.put("sixesStreak", consecutiveSixes)
        root.put("lastEvent", lastEvent)
        root.put("moveSeq", moveSeq)

        val finishArr = JSONArray()
        finishOrder.forEach { finishArr.put(it.key) }
        root.put("finishOrder", finishArr)

        val slotsObj = JSONObject()
        LudoColor.entries.forEach { color ->
            val s = slot(color)
            val sObj = JSONObject()
            sObj.put("uid", s.uid)
            sObj.put("name", s.name)
            sObj.put("captures", s.captures)
            sObj.put("sixes", s.sixes)
            val tokArr = JSONArray()
            s.tokens.take(LudoGameEngine.TOKENS_PER_PLAYER).forEach { tokArr.put(it) }
            sObj.put("tokens", tokArr)
            slotsObj.put(color.key, sObj)
        }
        root.put("slots", slotsObj)
        return root.toString()
    }

    companion object {
        fun fromJson(raw: String?): LudoGameState? {
            if (raw.isNullOrBlank()) return null
            return try {
                val root = JSONObject(raw)
                val mode = LudoMode.fromKey(root.optString("mode"))
                val phase = LudoPhase.fromKey(root.optString("phase"))
                val hostUid = root.optString("hostUid", "")
                val turn = LudoColor.fromKey(root.optString("turn")) ?: LudoColor.RED
                val turnPhase = LudoTurnPhase.fromKey(root.optString("turnPhase"))
                val dice = root.optInt("dice", 0).coerceIn(0, 6)
                val streak = root.optInt("sixesStreak", 0).coerceIn(0, 3)
                val lastEvent = root.optString("lastEvent", "")
                val moveSeq = root.optLong("moveSeq", 0L)

                val finishArr = root.optJSONArray("finishOrder")
                val finishOrder = buildList {
                    if (finishArr != null) {
                        for (i in 0 until finishArr.length()) {
                            LudoColor.fromKey(finishArr.optString(i))?.let { add(it) }
                        }
                    }
                }

                val slotsObj = root.optJSONObject("slots")
                val slots = LudoColor.entries.associateWith { color ->
                    val sObj = slotsObj?.optJSONObject(color.key)
                    if (sObj == null) {
                        LudoPlayerSlot(color = color)
                    } else {
                        val tokArr = sObj.optJSONArray("tokens")
                        val tokens = (0 until LudoGameEngine.TOKENS_PER_PLAYER).map { idx ->
                            val v = tokArr?.optInt(idx, -1) ?: -1
                            v.coerceIn(-1, LudoGameEngine.HOME_STEP)
                        }
                        LudoPlayerSlot(
                            color = color,
                            uid = sObj.optString("uid", ""),
                            name = sObj.optString("name", ""),
                            tokens = tokens,
                            captures = sObj.optInt("captures", 0).coerceAtLeast(0),
                            sixes = sObj.optInt("sixes", 0).coerceAtLeast(0),
                        )
                    }
                }

                LudoGameState(
                    mode = mode,
                    phase = phase,
                    hostUid = hostUid,
                    slots = slots,
                    turnColor = turn,
                    turnPhase = turnPhase,
                    diceValue = dice,
                    consecutiveSixes = streak,
                    finishOrder = finishOrder,
                    lastEvent = lastEvent,
                    moveSeq = moveSeq,
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

object LudoGameEngine {
    const val TOKENS_PER_PLAYER = 4
    const val HOME_BASE_STEP = -1
    const val OUTER_LAST_STEP = 50
    const val HOME_COLUMN_START_STEP = 51
    const val HOME_STEP = 56
    const val OUTER_TRACK_SIZE = 52
    const val GRID_SIZE = 15

    /**
     * 52-cell clockwise outer loop in `(row, col)` on the 15x15 Ludo board.
     * Index 0 = Red Start (6,1), 13 = Green Start (1,8),
     * 26 = Yellow Start (8,13), 39 = Blue Start (13,6).
     */
    val OUTER_TRACK_COORDS: List<Pair<Int, Int>> = listOf(
        // 0..4: Red arm top row moving right
        6 to 1, 6 to 2, 6 to 3, 6 to 4, 6 to 5,
        // 5..10: Top arm left column moving up
        5 to 6, 4 to 6, 3 to 6, 2 to 6, 1 to 6, 0 to 6,
        // 11: Top middle turn
        0 to 7,
        // 12..17: Top arm right column moving down (13 = Green Start)
        0 to 8, 1 to 8, 2 to 8, 3 to 8, 4 to 8, 5 to 8,
        // 18..23: Right arm top row moving right
        6 to 9, 6 to 10, 6 to 11, 6 to 12, 6 to 13, 6 to 14,
        // 24: Right middle turn
        7 to 14,
        // 25..30: Right arm bottom row moving left (26 = Yellow Start)
        8 to 14, 8 to 13, 8 to 12, 8 to 11, 8 to 10, 8 to 9,
        // 31..36: Bottom arm right column moving down
        9 to 8, 10 to 8, 11 to 8, 12 to 8, 13 to 8, 14 to 8,
        // 37: Bottom middle turn
        14 to 7,
        // 38..43: Bottom arm left column moving up (39 = Blue Start)
        14 to 6, 13 to 6, 12 to 6, 11 to 6, 10 to 6, 9 to 6,
        // 44..49: Left arm bottom row moving left
        8 to 5, 8 to 4, 8 to 3, 8 to 2, 8 to 1, 8 to 0,
        // 50..51: Left middle turn & top-left corner wrap
        7 to 0, 6 to 0,
    )

    /** 4 color start squares + 4 classic star squares = 8 safe squares on the 52-cell track. */
    val SAFE_GLOBAL_INDICES: Set<Int> = setOf(0, 8, 13, 21, 26, 34, 39, 47)

    val STAR_ONLY_COORDS: Set<Pair<Int, Int>> = setOf(
        OUTER_TRACK_COORDS[8],
        OUTER_TRACK_COORDS[21],
        OUTER_TRACK_COORDS[34],
        OUTER_TRACK_COORDS[47],
    )

    val START_SQUARE_COORDS: Map<LudoColor, Pair<Int, Int>> = mapOf(
        LudoColor.RED to OUTER_TRACK_COORDS[0],
        LudoColor.GREEN to OUTER_TRACK_COORDS[13],
        LudoColor.YELLOW to OUTER_TRACK_COORDS[26],
        LudoColor.BLUE to OUTER_TRACK_COORDS[39],
    )

    val HOME_COLUMN_COORDS: Map<LudoColor, List<Pair<Int, Int>>> = mapOf(
        LudoColor.RED to listOf(7 to 1, 7 to 2, 7 to 3, 7 to 4, 7 to 5),
        LudoColor.GREEN to listOf(1 to 7, 2 to 7, 3 to 7, 4 to 7, 5 to 7),
        LudoColor.YELLOW to listOf(7 to 13, 7 to 12, 7 to 11, 7 to 10, 7 to 9),
        LudoColor.BLUE to listOf(13 to 7, 12 to 7, 11 to 7, 10 to 7, 9 to 7),
    )

    /** Fractional grid coordinates `(rowFloat, colFloat)` inside each 6x6 base yard for 4 tokens. */
    val BASE_YARD_CENTERS: Map<LudoColor, List<Pair<Float, Float>>> = mapOf(
        LudoColor.RED to listOf(2f to 2f, 2f to 4f, 4f to 2f, 4f to 4f),
        LudoColor.GREEN to listOf(2f to 11f, 2f to 13f, 4f to 11f, 4f to 13f),
        LudoColor.YELLOW to listOf(11f to 11f, 11f to 13f, 13f to 11f, 13f to 13f),
        LudoColor.BLUE to listOf(11f to 2f, 11f to 4f, 13f to 2f, 13f to 4f),
    )

    /** Fractional center-triangle resting spots `(rowFloat, colFloat)` for finished tokens (`step == 56`). */
    val CENTER_FINISH_COORDS: Map<LudoColor, Pair<Float, Float>> = mapOf(
        LudoColor.RED to (7.5f to 6.6f),
        LudoColor.GREEN to (6.6f to 7.5f),
        LudoColor.YELLOW to (7.5f to 8.4f),
        LudoColor.BLUE to (8.4f to 7.5f),
    )

    fun toGlobalTrackIndex(color: LudoColor, relativeStep: Int): Int? {
        if (relativeStep !in 0..OUTER_LAST_STEP) return null
        return (color.startOffset + relativeStep) % OUTER_TRACK_SIZE
    }

    fun isSafeGlobalIndex(globalIndex: Int): Boolean = SAFE_GLOBAL_INDICES.contains(globalIndex)

    /** Returns fractional board coordinates `(rowCenterFloat, colCenterFloat)` in `0f..15f` space. */
    fun tokenGridPosition(color: LudoColor, tokenIndex: Int, step: Int): Pair<Float, Float> {
        val safeIdx = tokenIndex.coerceIn(0, TOKENS_PER_PLAYER - 1)
        return when {
            step < 0 -> BASE_YARD_CENTERS.getValue(color)[safeIdx]
            step in 0..OUTER_LAST_STEP -> {
                val globalIdx = toGlobalTrackIndex(color, step) ?: 0
                val (r, c) = OUTER_TRACK_COORDS[globalIdx]
                (r + 0.5f) to (c + 0.5f)
            }
            step in HOME_COLUMN_START_STEP until HOME_STEP -> {
                val colIdx = step - HOME_COLUMN_START_STEP
                val (r, c) = HOME_COLUMN_COORDS.getValue(color)[colIdx]
                (r + 0.5f) to (c + 0.5f)
            }
            else -> CENTER_FINISH_COORDS.getValue(color)
        }
    }

    fun createInitial1v1(
        creatorUid: String,
        creatorName: String,
        opponentUid: String,
        opponentName: String,
    ): LudoGameState {
        val cleanCreatorName = creatorName.trim().take(24).ifBlank { "Player 1" }
        val cleanOpponentName = opponentName.trim().take(24).ifBlank { "Player 2" }
        val slots = mapOf(
            LudoColor.RED to LudoPlayerSlot(LudoColor.RED, uid = creatorUid, name = cleanCreatorName),
            LudoColor.GREEN to LudoPlayerSlot(LudoColor.GREEN),
            LudoColor.YELLOW to LudoPlayerSlot(LudoColor.YELLOW, uid = opponentUid, name = cleanOpponentName),
            LudoColor.BLUE to LudoPlayerSlot(LudoColor.BLUE),
        )
        return LudoGameState(
            mode = LudoMode.ONE_VS_ONE,
            phase = LudoPhase.PLAYING,
            hostUid = creatorUid,
            slots = slots,
            turnColor = LudoColor.RED,
            turnPhase = LudoTurnPhase.NEED_ROLL,
            diceValue = 0,
            consecutiveSixes = 0,
            finishOrder = emptyList(),
            lastEvent = "$cleanCreatorName's turn • Roll dice!",
            moveSeq = 1L,
        )
    }

    fun createInitialGroupLobby(
        creatorUid: String,
        creatorName: String,
    ): LudoGameState {
        val cleanCreatorName = creatorName.trim().take(24).ifBlank { "Host" }
        val slots = mapOf(
            LudoColor.RED to LudoPlayerSlot(LudoColor.RED, uid = creatorUid, name = cleanCreatorName),
            LudoColor.GREEN to LudoPlayerSlot(LudoColor.GREEN),
            LudoColor.YELLOW to LudoPlayerSlot(LudoColor.YELLOW),
            LudoColor.BLUE to LudoPlayerSlot(LudoColor.BLUE),
        )
        return LudoGameState(
            mode = LudoMode.GROUP,
            phase = LudoPhase.WAITING,
            hostUid = creatorUid,
            slots = slots,
            turnColor = LudoColor.RED,
            turnPhase = LudoTurnPhase.NEED_ROLL,
            diceValue = 0,
            consecutiveSixes = 0,
            finishOrder = emptyList(),
            lastEvent = "Waiting for players to join...",
            moveSeq = 1L,
        )
    }

    fun joinLobbySlot(
        state: LudoGameState,
        color: LudoColor,
        uid: String,
        name: String,
    ): LudoGameState? {
        if (state.phase != LudoPhase.WAITING || state.mode != LudoMode.GROUP) return null
        if (uid.isBlank()) return null
        val target = state.slot(color)
        if (target.isJoined && target.uid != uid) return null
        if (target.uid == uid) return null // Already seated in this color

        val cleanName = name.trim().take(24).ifBlank { "Player" }
        // If user already holds a different color seat, free their old seat cleanly when switching colors
        val updatedSlots = state.slots.toMutableMap()
        LudoColor.entries.forEach { c ->
            val existing = updatedSlots[c]
            if (existing != null && existing.uid == uid) {
                updatedSlots[c] = LudoPlayerSlot(color = c)
            }
        }
        updatedSlots[color] = LudoPlayerSlot(color = color, uid = uid, name = cleanName)

        return state.copy(
            slots = updatedSlots,
            lastEvent = "$cleanName joined ${color.labelEn} ${color.emoji}",
            moveSeq = state.moveSeq + 1L,
        )
    }

    fun startGroupMatch(
        state: LudoGameState,
        requesterUid: String,
    ): LudoGameState? {
        if (state.phase != LudoPhase.WAITING) return null
        val joined = state.joinedSlotsInOrder()
        if (joined.size < 2) return null
        val isParticipantOrHost = requesterUid == state.hostUid || joined.any { it.uid == requesterUid }
        if (!isParticipantOrHost) return null

        val firstTurn = joined.first()
        return state.copy(
            phase = LudoPhase.PLAYING,
            turnColor = firstTurn.color,
            turnPhase = LudoTurnPhase.NEED_ROLL,
            diceValue = 0,
            consecutiveSixes = 0,
            lastEvent = "Match started! ${firstTurn.name}'s turn",
            moveSeq = state.moveSeq + 1L,
        )
    }

    fun canMoveToken(currentStep: Int, roll: Int): Boolean {
        if (roll !in 1..6) return false
        return when {
            currentStep == HOME_BASE_STEP -> roll == 6
            currentStep in 0 until HOME_STEP -> currentStep + roll <= HOME_STEP
            else -> false
        }
    }

    fun legalTokenIndices(state: LudoGameState, color: LudoColor, roll: Int): List<Int> {
        val slot = state.slot(color)
        if (!slot.isJoined || slot.isCompleted) return emptyList()
        return slot.tokens.indices.filter { idx -> canMoveToken(slot.tokens[idx], roll) }
    }

    fun applyRoll(
        state: LudoGameState,
        actorUid: String,
        roll: Int,
    ): LudoGameState? {
        if (state.phase != LudoPhase.PLAYING || state.turnPhase != LudoTurnPhase.NEED_ROLL) return null
        if (roll !in 1..6) return null
        val active = state.activeSlot()
        if (!active.isJoined || active.uid != actorUid) return null

        val nextSixStreak = if (roll == 6) state.consecutiveSixes + 1 else 0
        val updatedSixesCount = active.sixes + if (roll == 6) 1 else 0
        val updatedActive = active.copy(sixes = updatedSixesCount)
        val updatedSlots = state.slots.toMutableMap().apply { put(active.color, updatedActive) }

        // Three consecutive 6s rule: forfeit turn cleanly
        if (nextSixStreak >= 3) {
            val nextTurn = nextActiveColor(state.copy(slots = updatedSlots), state.turnColor)
            val nextPlayerName = updatedSlots[nextTurn]?.name.orEmpty()
            return state.copy(
                slots = updatedSlots,
                turnColor = nextTurn,
                turnPhase = LudoTurnPhase.NEED_ROLL,
                diceValue = roll,
                consecutiveSixes = 0,
                lastEvent = "${active.name} rolled three 6s! Turn passed to $nextPlayerName",
                moveSeq = state.moveSeq + 1L,
            )
        }

        val legalMoves = legalTokenIndices(state.copy(slots = updatedSlots), active.color, roll)
        if (legalMoves.isEmpty()) {
            val nextTurn = nextActiveColor(state.copy(slots = updatedSlots), state.turnColor)
            val nextPlayerName = updatedSlots[nextTurn]?.name.orEmpty()
            return state.copy(
                slots = updatedSlots,
                turnColor = nextTurn,
                turnPhase = LudoTurnPhase.NEED_ROLL,
                diceValue = roll,
                consecutiveSixes = 0,
                lastEvent = "${active.name} rolled $roll • No move → $nextPlayerName",
                moveSeq = state.moveSeq + 1L,
            )
        }

        return state.copy(
            slots = updatedSlots,
            turnPhase = LudoTurnPhase.NEED_MOVE,
            diceValue = roll,
            consecutiveSixes = nextSixStreak,
            lastEvent = "${active.name} rolled $roll • Choose a token",
            moveSeq = state.moveSeq + 1L,
        )
    }

    fun applyMove(
        state: LudoGameState,
        actorUid: String,
        tokenIndex: Int,
    ): LudoGameState? {
        if (state.phase != LudoPhase.PLAYING || state.turnPhase != LudoTurnPhase.NEED_MOVE) return null
        if (tokenIndex !in 0 until TOKENS_PER_PLAYER) return null
        val active = state.activeSlot()
        if (!active.isJoined || active.uid != actorUid) return null

        val roll = state.diceValue
        val currentStep = active.tokens[tokenIndex]
        if (!canMoveToken(currentStep, roll)) return null

        val newStep = if (currentStep == HOME_BASE_STEP) 0 else currentStep + roll
        val updatedTokens = active.tokens.toMutableList().apply { this[tokenIndex] = newStep }
        val updatedSlots = state.slots.toMutableMap()

        var didCapture = false
        var captureCount = 0
        val capturedNames = mutableListOf<String>()

        if (newStep in 0..OUTER_LAST_STEP) {
            val landedGlobal = toGlobalTrackIndex(active.color, newStep)
            if (landedGlobal != null && !isSafeGlobalIndex(landedGlobal)) {
                LudoColor.entries.forEach { otherColor ->
                    if (otherColor != active.color) {
                        val otherSlot = updatedSlots.getValue(otherColor)
                        if (otherSlot.isJoined) {
                            var changed = false
                            val nextOtherTokens = otherSlot.tokens.map { otherStep ->
                                val otherGlobal = toGlobalTrackIndex(otherColor, otherStep)
                                if (otherGlobal == landedGlobal) {
                                    changed = true
                                    captureCount++
                                    HOME_BASE_STEP
                                } else {
                                    otherStep
                                }
                            }
                            if (changed) {
                                didCapture = true
                                capturedNames.add(otherSlot.name)
                                updatedSlots[otherColor] = otherSlot.copy(tokens = nextOtherTokens)
                            }
                        }
                    }
                }
            }
        }

        val nextActiveSlot = active.copy(
            tokens = updatedTokens,
            captures = active.captures + captureCount,
        )
        updatedSlots[active.color] = nextActiveSlot

        val reachedHome = newStep == HOME_STEP
        val playerJustCompleted = nextActiveSlot.isCompleted && !state.finishOrder.contains(active.color)
        val nextFinishOrder = if (playerJustCompleted) {
            state.finishOrder + active.color
        } else {
            state.finishOrder
        }

        val joinedColors = LudoColor.entries.filter { updatedSlots.getValue(it).isJoined }
        val remainingUnfinished = joinedColors.filterNot { nextFinishOrder.contains(it) }
        val isMatchFinished = remainingUnfinished.size <= 1 && nextFinishOrder.isNotEmpty()

        if (isMatchFinished) {
            val finalRanking = nextFinishOrder + remainingUnfinished
            val winnerName = updatedSlots.getValue(finalRanking.first()).name
            return state.copy(
                phase = LudoPhase.FINISHED,
                slots = updatedSlots,
                turnPhase = LudoTurnPhase.NEED_ROLL,
                consecutiveSixes = 0,
                finishOrder = finalRanking,
                lastEvent = "🏆 $winnerName won Classic Ludo!",
                moveSeq = state.moveSeq + 1L,
            )
        }

        val grantBonusRoll = !playerJustCompleted && (roll == 6 || didCapture || reachedHome)
        val nextTurnColor = if (grantBonusRoll) {
            active.color
        } else {
            nextActiveColor(state.copy(slots = updatedSlots, finishOrder = nextFinishOrder), active.color)
        }
        val nextStreak = if (grantBonusRoll && roll == 6) state.consecutiveSixes else 0

        val eventMsg = when {
            playerJustCompleted -> "🎉 ${active.name} finished #${nextFinishOrder.size}!"
            didCapture -> "💥 ${active.name} captured ${capturedNames.distinct().joinToString()}! Bonus roll"
            reachedHome -> "🏠 ${active.name} reached Home! Bonus roll"
            currentStep == HOME_BASE_STEP -> "${active.name} unlocked ${active.color.emoji} token! Bonus roll"
            roll == 6 -> "${active.name} moved ${active.color.emoji} • Bonus roll for 6"
            else -> {
                val nextName = updatedSlots.getValue(nextTurnColor).name
                "${active.name} moved ($roll) → $nextName's turn"
            }
        }

        return state.copy(
            phase = LudoPhase.PLAYING,
            slots = updatedSlots,
            turnColor = nextTurnColor,
            turnPhase = LudoTurnPhase.NEED_ROLL,
            consecutiveSixes = nextStreak,
            finishOrder = nextFinishOrder,
            lastEvent = eventMsg,
            moveSeq = state.moveSeq + 1L,
        )
    }

    /** Computes intermediate board `(rowFloat, colFloat)` steps for hop animation. */
    fun computeStepTrail(color: LudoColor, fromStep: Int, toStep: Int): List<Pair<Float, Float>> {
        if (toStep <= fromStep) return listOf(tokenGridPosition(color, 0, toStep))
        if (fromStep < 0) {
            return listOf(tokenGridPosition(color, 0, 0))
        }
        return ((fromStep + 1)..toStep).map { step ->
            tokenGridPosition(color, 0, step)
        }
    }

    private fun nextActiveColor(state: LudoGameState, currentColor: LudoColor): LudoColor {
        val order = LudoColor.entries
        val startIdx = order.indexOf(currentColor)
        for (offset in 1..order.size) {
            val candidate = order[(startIdx + offset) % order.size]
            val slot = state.slot(candidate)
            if (slot.isJoined && !slot.isCompleted && !state.finishOrder.contains(candidate)) {
                return candidate
            }
        }
        return currentColor
    }
}
