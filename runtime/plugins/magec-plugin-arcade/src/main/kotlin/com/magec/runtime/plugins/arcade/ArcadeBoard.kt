package com.magec.runtime.plugins.arcade

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlin.random.Random

/** Arena side in logical units (screen-size independent). */
const val ARENA_SIZE = 1000.0

/** How long a mismatched pair stays face-up before hiding again. */
const val MISMATCH_DELAY_MS = 750L

/** One board item (wall, ball, card…). */
data class Sprite(
    val id: String,
    val x: Double,
    val y: Double,
    val w: Double,
    val h: Double,
    val colorArgb: Int,
    val label: String = "",
    val tag: String = "",
    val solid: Boolean = false,
    /** Reaching this sprite fires `goal` instead of `collide`. */
    val goal: Boolean = false,
    val vx: Double = 0.0,
    val vy: Double = 0.0,
    val visible: Boolean = true,
    val isCard: Boolean = false,
    val face: String = "",
    val faceUp: Boolean = false,
    val matched: Boolean = false,
    /** Display image source (photo, URL…); "" = flat color + label. */
    val image: String = "",
    /** Face-up image source for memory cards ("" = face color + label). */
    val faceImage: String = "",
    /** Load failure reported by the arena (null = ok or not attempted). */
    val imageError: String? = null,
)

/** An ongoing memory game (null = no game). */
data class MemoryState(
    val rows: Int,
    val cols: Int,
    val pairs: Int,
    val backArgb: Int,
    val firstPick: String? = null,
    val pending: Pair<String, String>? = null,
    val matches: Int = 0,
    val moves: Int = 0,
)

/** Immutable board snapshot for Compose. */
data class BoardSnapshot(
    val sprites: Map<String, Sprite> = emptyMap(),
    val memory: MemoryState? = null,
    val seq: Long = 0,
)

/** New collision (edge-triggered: only when the overlap starts). */
data class Collide(
    val a: String,
    val b: String,
    val tagA: String,
    val tagB: String,
)

/** Reaching a goal sprite (edge-triggered, like collisions). */
data class GoalHit(
    /** The goal sprite id. */
    val goal: String,
    /** Who reached it. */
    val by: String,
    val tag: String,
)

/** What one `tick` produced. */
data class TickResult(
    val collides: List<Collide> = emptyList(),
    val goals: List<GoalHit> = emptyList(),
)

/** Final outcome of flipping a card (after the delay when it misses). */
sealed interface FlipResult {
    data class FirstPick(val sprite: String, val face: String) : FlipResult
    data class Match(
        val a: String,
        val b: String,
        val face: String,
        val matches: Int,
        val pairs: Int,
        val won: Boolean,
    ) : FlipResult
    data class Mismatch(val a: String, val b: String, val moves: Int) : FlipResult
    data class Denied(val reason: String) : FlipResult
}

/** Intermediate `flip` step before the possible delay. */
private sealed interface FlipStep {
    data class FirstPick(val sprite: String, val face: String) : FlipStep
    data class Match(
        val a: String,
        val b: String,
        val face: String,
        val matches: Int,
        val pairs: Int,
        val won: Boolean,
    ) : FlipStep
    data class AwaitMismatch(val a: String, val b: String) : FlipStep
    data class Denied(val reason: String) : FlipStep
}

/** What is under a tap. */
sealed interface TapHit {
    data class Card(val id: String) : TapHit
    data class Touch(val sprite: String, val x: Double, val y: Double) : TapHit
}

/**
 * Minimal 2D board: sprites with velocity, edge-triggered AABB collisions
 * and memory-game logic (no branching in YAML: outcomes leave as `match` /
 * `mismatch` / `win` events).
 *
 * Pure except the snapshot `StateFlow` (read-only from outside): all logic
 * is JVM-testable. Units are logical 0..1000.
 */
class ArcadeBoard {

    private val _snapshot = MutableStateFlow(BoardSnapshot())
    val snapshot: StateFlow<BoardSnapshot> = _snapshot.asStateFlow()

    /** Overlapping pairs (ordered) for edge-triggered collisions. */
    private var overlaps = mutableSetOf<Pair<String, String>>()

    private fun update(sprites: Map<String, Sprite>, memory: MemoryState?) {
        _snapshot.value = BoardSnapshot(sprites, memory, _snapshot.value.seq + 1)
    }

    private fun sprites() = _snapshot.value.sprites

    private fun memory() = _snapshot.value.memory

    private fun clamp(v: Double, lo: Double, hi: Double): Double =
        v.coerceIn(lo, hi).takeIf { it.isFinite() } ?: 0.0

    // ─── Sprites ────────────────────────────────────────────────────────

    /**
     * Creates or replaces a sprite (`replaced` reports it in the result).
     * Position is clipped to the arena; size must be positive.
     */
    fun spawn(
        id: String,
        x: Double,
        y: Double,
        w: Double,
        h: Double,
        colorArgb: Int,
        label: String = "",
        tag: String = "",
        solid: Boolean = false,
        goal: Boolean = false,
        image: String = "",
        vx: Double = 0.0,
        vy: Double = 0.0,
    ): Result<Sprite> {
        if (id.isBlank()) return Result.failure(IllegalArgumentException("arcade.spawn requires 'sprite' (id)"))
        if (!w.isFinite() || !h.isFinite() || w <= 0 || h <= 0) {
            return Result.failure(IllegalArgumentException("arcade.spawn: 'w' and 'h' must be positive"))
        }
        if (!x.isFinite() || !y.isFinite() || !vx.isFinite() || !vy.isFinite()) {
            return Result.failure(IllegalArgumentException("arcade.spawn: non-numeric coordinates or velocity"))
        }
        val replaced = sprites().containsKey(id)
        val sprite = Sprite(
            id = id,
            x = clamp(x, 0.0, ARENA_SIZE - w),
            y = clamp(y, 0.0, ARENA_SIZE - h),
            w = w, h = h,
            colorArgb = colorArgb,
            label = label, tag = tag, solid = solid, goal = goal, image = image, vx = vx, vy = vy,
        )
        val next = sprites().toMutableMap()
        next[id] = sprite
        update(next, memory())
        return Result.success(sprite)
    }

    /** Teleports a sprite (clipped to the arena). */
    fun move(id: String, x: Double, y: Double): Result<Sprite> {
        val current = sprites()[id]
            ?: return Result.failure(IllegalArgumentException("arcade: unknown sprite '$id'"))
        if (!x.isFinite() || !y.isFinite()) {
            return Result.failure(IllegalArgumentException("arcade.move: non-numeric coordinates"))
        }
        val moved = current.copy(
            x = clamp(x, 0.0, ARENA_SIZE - current.w),
            y = clamp(y, 0.0, ARENA_SIZE - current.h),
        )
        val next = sprites().toMutableMap()
        next[id] = moved
        update(next, memory())
        return Result.success(moved)
    }

    /** Sets velocity (units/s); `scale` multiplies vx/vy (e.g. sensors). */
    fun setVelocity(id: String, vx: Double, vy: Double): Result<Sprite> {
        val current = sprites()[id]
            ?: return Result.failure(IllegalArgumentException("arcade: unknown sprite '$id'"))
        if (!vx.isFinite() || !vy.isFinite()) {
            return Result.failure(IllegalArgumentException("arcade.setVelocity: non-numeric velocity"))
        }
        val next = sprites().toMutableMap()
        val updated = current.copy(vx = vx, vy = vy)
        next[id] = updated
        update(next, memory())
        return Result.success(updated)
    }

    fun remove(id: String): Boolean {
        if (!sprites().containsKey(id)) return false
        val next = sprites().toMutableMap()
        next.remove(id)
        overlaps = overlaps.filter { it.first != id && it.second != id }.toMutableSet()
        update(next, memory())
        return true
    }

    /** Records an image load failure for a sprite (shown in the arena status). */
    fun noteImageError(id: String, message: String) {
        val current = sprites()[id] ?: return
        if (current.imageError != null) return
        val next = sprites().toMutableMap()
        next[id] = current.copy(imageError = message)
        update(next, memory())
    }

    /** Clears a previous image load failure (successful load). */
    fun clearImageError(id: String) {
        val current = sprites()[id] ?: return
        if (current.imageError == null) return
        val next = sprites().toMutableMap()
        next[id] = current.copy(imageError = null)
        update(next, memory())
    }

    /** Empties the board (sprites, game and overlaps). */
    fun reset() {
        overlaps = mutableSetOf()
        update(emptyMap(), null)
    }

    // ─── Loop ───────────────────────────────────────────────────────────

    /**
     * Advances `dtSec` seconds: moves sprites with velocity, clips to the
     * arena and returns new collisions and goals (mover first, else
     * alphabetical). Reaching a goal fires `goal`, never `collide`. On
     * hitting a solid, the engine stops whoever was moving (a maze needs
     * no bounce). Small steps beat big ones: a fast mover can tunnel
     * through a thin wall in a single large tick.
     */
    fun tick(dtSec: Double): TickResult {
        if (!dtSec.isFinite() || dtSec <= 0) return TickResult()
        val next = sprites().toMutableMap()
        val moved = mutableSetOf<String>()
        for ((id, s) in sprites()) {
            if (!s.visible || (s.vx == 0.0 && s.vy == 0.0)) continue
            val nx = clamp(s.x + s.vx * dtSec, 0.0, ARENA_SIZE - s.w)
            val ny = clamp(s.y + s.vy * dtSec, 0.0, ARENA_SIZE - s.h)
            if (nx != s.x || ny != s.y) {
                next[id] = s.copy(x = nx, y = ny)
                moved.add(id)
            }
        }
        val freshCollides = mutableListOf<Collide>()
        val freshGoals = mutableListOf<GoalHit>()
        val seen = mutableSetOf<Pair<String, String>>()
        val list = next.values.filter { it.visible }.toList()
        for (i in list.indices) {
            for (j in i + 1 until list.size) {
                val a = list[i]
                val b = list[j]
                if (!overlap(a, b)) continue
                val key = if (a.id < b.id) a.id to b.id else b.id to a.id
                seen.add(key)
                if (key !in overlaps) {
                    // Deterministic order: the mover first (YAML matches on
                    // tags without caring about spawn order).
                    val (first, second) = when {
                        a.id in moved && b.id !in moved -> a to b
                        b.id in moved && a.id !in moved -> b to a
                        a.id < b.id -> a to b
                        else -> b to a
                    }
                    val goalSprite = if (first.goal != second.goal) {
                        if (first.goal) first else second
                    } else {
                        null
                    }
                    if (goalSprite != null) {
                        val by = if (goalSprite.id == first.id) second else first
                        freshGoals.add(GoalHit(goalSprite.id, by.id, goalSprite.tag))
                    } else {
                        freshCollides.add(Collide(first.id, second.id, first.tag, second.tag))
                        // Engine response: stop movers against a solid (they
                        // must not cross walls).
                        if (first.solid || second.solid) {
                            if (first.id in moved) next[first.id] = first.copy(vx = 0.0, vy = 0.0)
                            if (second.id in moved) next[second.id] = second.copy(vx = 0.0, vy = 0.0)
                        }
                    }
                }
            }
        }
        overlaps = seen
        if (next != sprites()) update(next, memory())
        return TickResult(freshCollides, freshGoals)
    }

    private fun overlap(a: Sprite, b: Sprite): Boolean =
        a.x < b.x + b.w && a.x + a.w > b.x && a.y < b.y + b.h && a.y + a.h > b.y

    /** Topmost visible sprite under the point (or an empty touch). */
    fun tap(x: Double, y: Double): TapHit {
        val hit = sprites().values.toList().lastOrNull {
            it.visible && x >= it.x && x <= it.x + it.w && y >= it.y && y <= it.y + it.h
        }
        return when {
            hit == null -> TapHit.Touch("", x, y)
            hit.isCard && memory() != null -> TapHit.Card(hit.id)
            else -> TapHit.Touch(hit.id, x, y)
        }
    }

    // ─── Memory ─────────────────────────────────────────────────────────

    /**
     * Deals a grid of pairs (`faces` = faces, each dealt twice, shuffled).
     * Starts from scratch: empties the board before dealing. `faceImages`
     * (same count as `faces`, empty = colored labels) gives each face a
     * photo; `backImage` is shown face-down. `seed` only exists for
     * deterministic tests.
     */
    fun deal(
        rows: Int,
        cols: Int,
        faces: List<String>,
        backArgb: Int,
        seed: Long? = null,
        faceImages: List<String>? = null,
        backImage: String = "",
    ): Result<Pair<Int, Int>> {
        if (rows !in 1..10 || cols !in 1..10) {
            return Result.failure(IllegalArgumentException("arcade.deal: 'rows' and 'cols' between 1 and 10"))
        }
        val clean = faces.map { it.trim() }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) {
            return Result.failure(IllegalArgumentException("arcade.deal requires 'faces' (comma-separated list)"))
        }
        if (rows * cols != 2 * clean.size) {
            return Result.failure(
                IllegalArgumentException(
                    "arcade.deal: rows×cols (${rows * cols}) must be twice the faces (${clean.size})"
                )
            )
        }
        val images = faceImages?.map { it.trim() }
        if (images != null && images.size != clean.size) {
            return Result.failure(
                IllegalArgumentException(
                    "arcade.deal: 'faceImages' (${images.size}) must match 'faces' (${clean.size})"
                )
            )
        }
        if (images != null && images.any { it.isEmpty() }) {
            return Result.failure(IllegalArgumentException("arcade.deal: 'faceImages' has empty entries"))
        }
        val rng = if (seed != null) Random(seed) else Random.Default
        val deck = (clean + clean).shuffled(rng)
        val cw = ARENA_SIZE / cols
        val ch = ARENA_SIZE / rows
        val pad = minOf(cw, ch) * 0.06
        val next = LinkedHashMap<String, Sprite>()
        val faceToImage = clean.indices.associate { clean[it] to (images?.get(it) ?: "") }
        deck.forEachIndexed { index, face ->
            val r = index / cols
            val c = index % cols
            val id = "carta-$index"
            next[id] = Sprite(
                id = id,
                x = c * cw + pad,
                y = r * ch + pad,
                w = cw - 2 * pad,
                h = ch - 2 * pad,
                colorArgb = backArgb,
                label = "?",
                tag = "carta",
                isCard = true,
                face = face,
                image = backImage,
                faceImage = faceToImage.getValue(face),
            )
        }
        overlaps = mutableSetOf()
        update(next, MemoryState(rows = rows, cols = cols, pairs = clean.size, backArgb = backArgb))
        return Result.success(deck.size to clean.size)
    }

    private fun flipStep(id: String): FlipStep {
        val mem = memory() ?: return FlipStep.Denied("no hay partida de memoria: usa arcade.deal primero")
        val card = sprites()[id] ?: return FlipStep.Denied("sprite '$id' desconocido")
        if (!card.isCard) return FlipStep.Denied("'$id' no es una carta")
        if (card.matched || card.faceUp) return FlipStep.Denied("'$id' ya está visible")
        if (mem.pending != null) return FlipStep.Denied("espera a que se resuelva la jugada")
        val next = sprites().toMutableMap()
        next[id] = card.copy(faceUp = true, colorArgb = ArcadeColors.faceColor(card.face), label = card.face)
        val first = mem.firstPick
        return if (first == null) {
            update(next, mem.copy(firstPick = id))
            FlipStep.FirstPick(id, card.face)
        } else {
            val moves = mem.moves + 1
            val firstCard = next.getValue(first)
            if (firstCard.face == card.face) {
                next[first] = firstCard.copy(matched = true)
                next[id] = next.getValue(id).copy(matched = true)
                val matches = mem.matches + 1
                update(next, mem.copy(firstPick = null, matches = matches, moves = moves))
                FlipStep.Match(first, id, card.face, matches, mem.pairs, matches == mem.pairs)
            } else {
                update(next, mem.copy(firstPick = null, pending = first to id, moves = moves))
                FlipStep.AwaitMismatch(first, id)
            }
        }
    }

    /** Hides the pending pair (after the caller-managed delay). */
    fun resolvePick(): Pair<String, String>? {
        val mem = memory() ?: return null
        val (a, b) = mem.pending ?: return null
        val next = sprites().toMutableMap()
        next[a] = next.getValue(a).copy(faceUp = false, colorArgb = mem.backArgb, label = "?")
        next[b] = next.getValue(b).copy(faceUp = false, colorArgb = mem.backArgb, label = "?")
        update(next, mem.copy(pending = null))
        return a to b
    }

    /**
     * Flips a card through to its outcome: a miss waits [MISMATCH_DELAY_MS]
     * before hiding. Suspends (cancellable); never swallows
     * `CancellationException`. `emit` receives ("match"|"mismatch"|"win", map).
     */
    suspend fun flipAndSettle(
        id: String,
        emit: (event: String, payload: Map<String, Any?>) -> Unit,
    ): FlipResult {
        return when (val step = flipStep(id)) {
            is FlipStep.FirstPick -> FlipResult.FirstPick(step.sprite, step.face)
            is FlipStep.Denied -> FlipResult.Denied(step.reason)
            is FlipStep.Match -> {
                emit(
                    "match",
                    mapOf(
                        "a" to step.a, "b" to step.b, "face" to step.face,
                        "matches" to step.matches, "pairs" to step.pairs,
                    ),
                )
                if (step.won) emit("win", mapOf("moves" to memory()?.moves, "pairs" to step.pairs))
                FlipResult.Match(step.a, step.b, step.face, step.matches, step.pairs, step.won)
            }
            is FlipStep.AwaitMismatch -> {
                delay(MISMATCH_DELAY_MS)
                val resolved = resolvePick()
                if (resolved != null) {
                    emit("mismatch", mapOf("a" to resolved.first, "b" to resolved.second, "moves" to (memory()?.moves ?: 0)))
                    FlipResult.Mismatch(resolved.first, resolved.second, memory()?.moves ?: 0)
                } else {
                    // The game was reset while waiting: nothing to hide.
                    FlipResult.Denied("la partida cambió durante la espera")
                }
            }
        }
    }

    // ─── Layout ─────────────────────────────────────────────────────────

    /**
     * Replaces the board with a JSON array:
     * `[{"id","x","y","w","h","color"?,"label"?,"tag"?,"solid"?,"goal"?,"image"?}]`.
     * Everything is validated before touching the board (never half-applied).
     */
    fun loadLayout(jsonText: String): Result<Int> {
        val array: JsonArray
        try {
            array = Json.parseToJsonElement(jsonText) as? JsonArray
                ?: return Result.failure(IllegalArgumentException("arcade.loadLayout: a JSON array was expected"))
        } catch (e: Exception) {
            return Result.failure(IllegalArgumentException("arcade.loadLayout: invalid JSON (${e.message})"))
        }
        data class Parsed(
            val id: String, val x: Double, val y: Double, val w: Double, val h: Double,
            val colorArgb: Int, val label: String, val tag: String, val solid: Boolean, val goal: Boolean,
            val image: String,
        )
        val parsed = mutableListOf<Parsed>()
        val seen = mutableSetOf<String>()
        array.forEachIndexed { index, element ->
            val obj = element as? JsonObject
                ?: return Result.failure(IllegalArgumentException("arcade.loadLayout: item[$index] is not an object"))
            fun string(key: String, required: Boolean): String? {
                val raw = (obj[key] as? kotlinx.serialization.json.JsonPrimitive)?.content
                if (raw == null && required) return null
                return raw
            }
            val id = string("id", true)?.trim().orEmpty()
            if (id.isEmpty()) return Result.failure(IllegalArgumentException("arcade.loadLayout: item[$index] has no 'id'"))
            if (!seen.add(id)) return Result.failure(IllegalArgumentException("arcade.loadLayout: duplicated id '$id'"))
            fun number(key: String): Double? =
                (obj[key] as? kotlinx.serialization.json.JsonPrimitive)?.doubleOrNull
            val x = number("x")
            val y = number("y")
            val w = number("w")
            val h = number("h")
            if (x == null || y == null || w == null || h == null || w <= 0 || h <= 0) {
                return Result.failure(IllegalArgumentException("arcade.loadLayout: item[$index] ('$id') has invalid dimensions"))
            }
            val colorRaw = string("color", false) ?: "#888888"
            val colorArgb = ArcadeColors.parseArgb(colorRaw)
                ?: return Result.failure(IllegalArgumentException("arcade.loadLayout: item[$index] ('$id') invalid color ('$colorRaw')"))
            val solid = (obj["solid"] as? kotlinx.serialization.json.JsonPrimitive)?.booleanOrNull ?: false
            val goal = (obj["goal"] as? kotlinx.serialization.json.JsonPrimitive)?.booleanOrNull ?: false
            parsed.add(
                Parsed(
                    id, x, y, w, h, colorArgb,
                    string("label", false) ?: "",
                    string("tag", false) ?: "",
                    solid, goal,
                    string("image", false) ?: "",
                )
            )
        }
        overlaps = mutableSetOf()
        val next = LinkedHashMap<String, Sprite>()
        for (p in parsed) {
            next[p.id] = Sprite(
                id = p.id,
                x = p.x.coerceIn(0.0, ARENA_SIZE - p.w),
                y = p.y.coerceIn(0.0, ARENA_SIZE - p.h),
                w = p.w, h = p.h,
                colorArgb = p.colorArgb,
                label = p.label, tag = p.tag, solid = p.solid, goal = p.goal, image = p.image,
            )
        }
        update(next, null)
        return Result.success(parsed.size)
    }
}
