package com.magec.runtime.plugins.arcade

import androidx.navigation.NavController
import com.magec.runtime.plugin.ActionResult
import com.magec.runtime.plugin.MagecPlugin
import com.magec.runtime.plugin.PluginConfig
import com.magec.runtime.plugin.PluginConfigImpl
import com.magec.runtime.plugin.PluginRegistry
import com.magec.runtime.plugin.PluginScreen
import kotlinx.coroutines.flow.MutableSharedFlow

/** Board event channels (emitted by the plugin or the arena screen). */
data class ArcadeChannels(
    val tick: MutableSharedFlow<Map<String, Any?>>,
    val touch: MutableSharedFlow<Map<String, Any?>>,
    val collide: MutableSharedFlow<Map<String, Any?>>,
    val goal: MutableSharedFlow<Map<String, Any?>>,
    val match: MutableSharedFlow<Map<String, Any?>>,
    val mismatch: MutableSharedFlow<Map<String, Any?>>,
    val win: MutableSharedFlow<Map<String, Any?>>,
)

/**
 * Factory plugin: minimal 2D engine with sprites (1000×1000 arena).
 *
 * ```yaml
 * plugins:
 *   - {id: arcade, version: "1.0.0"}
 * screens:
 *   Memory:
 *     type: plugin
 *     plugin: arcade
 *     screen: arena
 *     params: {tickMs: "100", background: "#FFFFFF"}
 * ```
 *
 * Actions:
 * - `arcade.spawn` (`sprite`, `x`, `y`, `w`, `h`, `color`, `label?`,
 *   `tag?`, `solid?`, `goal?`, `image?`, `vx?`, `vy?`) → `{sprite, x, y, replaced}`
 *   (`image`: photo/URL/asset drawn over the color)
 * - `arcade.move` (`sprite`, `x`, `y`) → `{sprite, x, y}`
 * - `arcade.setVelocity` (`sprite`, `vx?`, `vy?`, `scale?`) → `{sprite, vx, vy}`
 *   (`scale` multiplies: ideal to map `sensors.motion`)
 * - `arcade.remove` (`sprite`) → `{removed}`
 * - `arcade.reset` → `{cleared: true}`
 * - `arcade.loadLayout` (`json`: array
 *   `[{id,x,y,w,h,color?,label?,tag?,solid?,goal?,image?}]`) → `{sprites}` (replaces the
 *   board; composable with `http.get` via `json: "${result.body}"`)
 * - `arcade.deal` (`rows`, `cols`, comma-separated `faces`, `back?`,
 *   `faceImages?` (one photo per face, no commas inside URLs), `backImage?`,
 *   `seed?` tests only) → `{cards, pairs}` (deals memory from scratch)
 * - `arcade.flip` (`sprite`) → flips through to the outcome (750 ms on
 *   miss): `{sprite, face, matched}` | `{matched, a, b, face, matches,
 *   pairs, won}` | `{matched: false, a, b, moves}`; the outcome also
 *   leaves as an event
 *
 * Events (`tick`/`touch`/`collide` only fire with the `arena` screen open):
 * - `arcade.tick` → `{t, sprites}` (loop at `tickMs`, 50..1000)
 * - `arcade.touch` → `{sprite, x, y}` ("" = empty arena)
 * - `arcade.collide` → `{a, b, tagA, tagB}` (edge-triggered; the engine
 *   stops whoever was moving against a solid)
 * - `arcade.goal` → `{goal, by, tag}` (reaching a goal sprite; never
 *   a `collide`)
 * - `arcade.match` → `{a, b, face, matches, pairs}`
 * - `arcade.mismatch` → `{a, b, moves}`
 * - `arcade.win` → `{moves, pairs}`
 *
 * Screen: `type: plugin`, `plugin: arcade`, `screen: arena`.
 */
class ArcadePlugin : MagecPlugin {
    override val id = "arcade"
    override val version = "1.0.0"
    override val enabledByDefault = true

    private var config: PluginConfig? = null
    private val board = ArcadeBoard()

    private fun channel() = MutableSharedFlow<Map<String, Any?>>(extraBufferCapacity = 64)
    private val channels = ArcadeChannels(
        tick = channel(), touch = channel(), collide = channel(), goal = channel(),
        match = channel(), mismatch = channel(), win = channel(),
    )

    private fun emit(flow: MutableSharedFlow<Map<String, Any?>>, payload: Map<String, Any?>) {
        flow.tryEmit(payload)
    }

    override fun configure(config: Map<String, String>) {
        this.config = PluginConfigImpl(config)
    }

    override fun register(registry: PluginRegistry) {
        registry.registerEvent("arcade.tick", channels.tick)
        registry.registerEvent("arcade.touch", channels.touch)
        registry.registerEvent("arcade.collide", channels.collide)
        registry.registerEvent("arcade.goal", channels.goal)
        registry.registerEvent("arcade.match", channels.match)
        registry.registerEvent("arcade.mismatch", channels.mismatch)
        registry.registerEvent("arcade.win", channels.win)

        registry.registerAction("arcade.spawn") { input ->
            val p = input.params
            val id = p.string("sprite")
            val color = ArcadeColors.parseArgb(p.string("color"))
            val x = p.double("x")
            val y = p.double("y")
            val w = p.double("w")
            val h = p.double("h")
            if (id == null) {
                ActionResult.Error("arcade.spawn requires 'sprite' (id)")
            } else if (x == null || y == null || w == null || h == null) {
                ActionResult.Error("arcade.spawn requires numeric 'x', 'y', 'w', 'h' (arena 0..1000)")
            } else if (color == null) {
                ActionResult.Error("arcade.spawn requires 'color' like \"#RRGGBB\"")
            } else {
                val replaced = board.snapshot.value.sprites.containsKey(id)
                board.spawn(
                    id = id, x = x, y = y, w = w, h = h, colorArgb = color,
                    label = p.string("label") ?: "",
                    tag = p.string("tag") ?: "",
                    solid = p.bool("solid") ?: false,
                    goal = p.bool("goal") ?: false,
                    image = p.string("image") ?: "",
                    vx = p.double("vx") ?: 0.0,
                    vy = p.double("vy") ?: 0.0,
                ).fold(
                    onSuccess = { s ->
                        ActionResult.Success(
                            mapOf("sprite" to s.id, "x" to s.x, "y" to s.y, "replaced" to replaced)
                        )
                    },
                    onFailure = { ActionResult.Error(it.message ?: "arcade.spawn failed") },
                )
            }
        }

        registry.registerAction("arcade.move") { input ->
            val p = input.params
            val id = p.string("sprite")
            val x = p.double("x")
            val y = p.double("y")
            if (id == null) {
                ActionResult.Error("arcade.move requires 'sprite' (id)")
            } else if (x == null || y == null) {
                ActionResult.Error("arcade.move requires numeric 'x' and 'y' (arena 0..1000)")
            } else {
                board.move(id, x, y).fold(
                    onSuccess = { s -> ActionResult.Success(mapOf("sprite" to s.id, "x" to s.x, "y" to s.y)) },
                    onFailure = { ActionResult.Error(it.message ?: "arcade.move failed") },
                )
            }
        }

        registry.registerAction("arcade.setVelocity") { input ->
            val p = input.params
            val id = p.string("sprite")
            if (id == null) {
                ActionResult.Error("arcade.setVelocity requires 'sprite' (id)")
            } else {
                val scale = p.double("scale") ?: 1.0
                if (!scale.isFinite()) {
                    ActionResult.Error("arcade.setVelocity: non-numeric 'scale'")
                } else {
                    val vx = (p.double("vx") ?: 0.0) * scale
                    val vy = (p.double("vy") ?: 0.0) * scale
                    board.setVelocity(id, vx, vy).fold(
                        onSuccess = { s ->
                            ActionResult.Success(mapOf("sprite" to s.id, "vx" to s.vx, "vy" to s.vy))
                        },
                        onFailure = { ActionResult.Error(it.message ?: "arcade.setVelocity failed") },
                    )
                }
            }
        }

        registry.registerAction("arcade.remove") { input ->
            val id = input.params.string("sprite")
            if (id == null) {
                ActionResult.Error("arcade.remove requires 'sprite' (id)")
            } else {
                ActionResult.Success(mapOf("removed" to board.remove(id)))
            }
        }

        registry.registerAction("arcade.reset") {
            board.reset()
            ActionResult.Success(mapOf("cleared" to true))
        }

        registry.registerAction("arcade.loadLayout") { input ->
            val json = input.params.string("json")
            if (json == null) {
                ActionResult.Error("arcade.loadLayout requires 'json' (sprite array)")
            } else {
                board.loadLayout(json).fold(
                    onSuccess = { count -> ActionResult.Success(mapOf("sprites" to count)) },
                    onFailure = { ActionResult.Error(it.message ?: "arcade.loadLayout failed") },
                )
            }
        }

        registry.registerAction("arcade.deal") { input ->
            val p = input.params
            val rows = p.int("rows")
            val cols = p.int("cols")
            val faces = p.string("faces")?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
            if (rows == null || cols == null) {
                ActionResult.Error("arcade.deal requires integer 'rows' and 'cols' (1..10)")
            } else if (faces.isNullOrEmpty()) {
                ActionResult.Error("arcade.deal requires 'faces' (comma-separated labels)")
            } else {
                val back = ArcadeColors.parseArgb(p.string("back") ?: "#9E9E9E")
                    ?: return@registerAction ActionResult.Error("arcade.deal: 'back' is not #RRGGBB")
                val faceImages = p.string("faceImages")?.split(",")?.map { it.trim() }
                board.deal(rows, cols, faces, back, p.long("seed"), faceImages, p.string("backImage") ?: "").fold(
                    onSuccess = { (cards, pairs) ->
                        ActionResult.Success(mapOf("cards" to cards, "pairs" to pairs))
                    },
                    onFailure = { ActionResult.Error(it.message ?: "arcade.deal failed") },
                )
            }
        }

        registry.registerAction("arcade.flip") { input ->
            val id = input.params.string("sprite")
            if (id == null) {
                ActionResult.Error("arcade.flip requires 'sprite' (card id)")
            } else {
                when (val outcome = board.flipAndSettle(id) { event, payload -> emit(channelFor(event), payload) }) {
                    is FlipResult.FirstPick -> ActionResult.Success(
                        mapOf("sprite" to outcome.sprite, "face" to outcome.face, "matched" to false)
                    )
                    is FlipResult.Match -> ActionResult.Success(
                        mapOf(
                            "matched" to true, "a" to outcome.a, "b" to outcome.b,
                            "face" to outcome.face, "matches" to outcome.matches,
                            "pairs" to outcome.pairs, "won" to outcome.won,
                        )
                    )
                    is FlipResult.Mismatch -> ActionResult.Success(
                        mapOf("matched" to false, "a" to outcome.a, "b" to outcome.b, "moves" to outcome.moves)
                    )
                    is FlipResult.Denied -> ActionResult.Error(outcome.reason)
                }
            }
        }
    }

    private fun channelFor(event: String): MutableSharedFlow<Map<String, Any?>> = when (event) {
        "match" -> channels.match
        "mismatch" -> channels.mismatch
        "win" -> channels.win
        else -> channels.touch
    }

    override fun screens(): List<PluginScreen> = listOf(
        PluginScreen(
            route = "arcade/arena",
            label = "Arena",
            composableWithParams = { navController: NavController, params: Map<String, String> ->
                ArcadeArenaScreen(navController, board, channels, params)
            },
            composable = { navController: NavController ->
                ArcadeArenaScreen(navController, board, channels, emptyMap())
            },
        ),
    )

    override fun config(): PluginConfig? = config

    private fun Map<String, Any?>.string(key: String): String? =
        this[key]?.toString()?.trim()?.takeIf { it.isNotEmpty() }

    private fun Map<String, Any?>.double(key: String): Double? =
        when (val v = this[key]) {
            is Number -> v.toDouble().takeIf { it.isFinite() }
            is String -> v.trim().toDoubleOrNull()
            else -> null
        }

    private fun Map<String, Any?>.int(key: String): Int? =
        double(key)?.takeIf { it == kotlin.math.floor(it) }?.toInt()

    private fun Map<String, Any?>.long(key: String): Long? =
        when (val v = this[key]) {
            is Number -> v.toLong()
            is String -> v.trim().toLongOrNull()
            else -> null
        }

    private fun Map<String, Any?>.bool(key: String): Boolean? =
        when (val v = this[key]?.toString()?.trim()?.lowercase()) {
            "true", "1", "sí", "si", "yes" -> true
            "false", "0", "no" -> false
            else -> null
        }
}
