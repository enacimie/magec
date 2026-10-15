package com.magec.runtime.plugins.arcade

import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ArcadeBoardTest {

    private fun board() = ArcadeBoard()

    private fun spawnBall(b: ArcadeBoard, id: String = "bola", x: Double = 100.0): Sprite =
        b.spawn(id, x, 100.0, 60.0, 60.0, ArcadeColors.parseArgb("#FF0000")!!).getOrThrow()

    // ─── Colors ─────────────────────────────────────────────────────────

    @Test
    fun `parseArgb accepts rgb and argb hex`() {
        assertEquals(0xFFFF0000.toInt(), ArcadeColors.parseArgb("#FF0000"))
        assertEquals(0x80FF0000.toInt(), ArcadeColors.parseArgb("#80FF0000"))
        assertEquals(0xFF00FF00.toInt(), ArcadeColors.parseArgb("00FF00"))
    }

    @Test
    fun `parseArgb rejects garbage`() {
        assertNull(ArcadeColors.parseArgb(null))
        assertNull(ArcadeColors.parseArgb(""))
        assertNull(ArcadeColors.parseArgb("#FFF"))
        assertNull(ArcadeColors.parseArgb("#GGGGGG"))
        assertNull(ArcadeColors.parseArgb("red"))
    }

    @Test
    fun `faceColor is deterministic and opaque`() {
        val a = ArcadeColors.faceColor("Perro")
        assertEquals(a, ArcadeColors.faceColor("Perro"))
        assertNotEquals(a, ArcadeColors.faceColor("Gato"))
        assertEquals(0xFF, (a ushr 24) and 0xFF)
        assertEquals("#%08X".format(a), ArcadeColors.formatArgb(a))
    }

    // ─── Sprites ────────────────────────────────────────────────────────

    @Test
    fun `spawn stores the sprite and replaces same id`() {
        val b = board()
        val color = ArcadeColors.parseArgb("#00FF00")!!
        val first = b.spawn("muro", 0.0, 0.0, 1000.0, 40.0, color, tag = "muro", solid = true).getOrThrow()
        assertEquals("muro", first.id)
        assertEquals(1, b.snapshot.value.sprites.size)

        val second = b.spawn("muro", 10.0, 10.0, 50.0, 50.0, color).getOrThrow()
        assertEquals(10.0, second.x)
        assertEquals(1, b.snapshot.value.sprites.size, "same id replaces, not duplicates")
    }

    @Test
    fun `spawn rejects bad input without touching the board`() {
        val b = board()
        assertTrue(b.spawn("", 0.0, 0.0, 10.0, 10.0, 0xFF000000.toInt()).isFailure)
        assertTrue(b.spawn("a", 0.0, 0.0, 0.0, 10.0, 0xFF000000.toInt()).isFailure)
        assertTrue(b.spawn("a", Double.NaN, 0.0, 10.0, 10.0, 0xFF000000.toInt()).isFailure)
        assertTrue(b.snapshot.value.sprites.isEmpty())
    }

    @Test
    fun `move clamps to the arena and rejects unknown sprites`() {
        val b = board()
        spawnBall(b)
        val moved = b.move("bola", 950.0, 980.0).getOrThrow()
        assertEquals(940.0, moved.x, "1000 - 60 width")
        assertEquals(940.0, moved.y, "1000 - 60 height")
        assertTrue(b.move("fantasma", 0.0, 0.0).isFailure)
        assertTrue(b.move("bola", Double.NaN, 0.0).isFailure)
    }

    @Test
    fun `setVelocity stores velocity and rejects garbage`() {
        val b = board()
        spawnBall(b)
        val updated = b.setVelocity("bola", 120.0, -30.0).getOrThrow()
        assertEquals(120.0, updated.vx)
        assertEquals(-30.0, updated.vy)
        assertTrue(b.setVelocity("bola", Double.NaN, 0.0).isFailure)
        assertTrue(b.setVelocity("fantasma", 1.0, 1.0).isFailure)
    }

    @Test
    fun `remove and reset report honestly`() {
        val b = board()
        spawnBall(b)
        assertTrue(b.remove("bola"))
        assertFalse(b.remove("bola"))
        spawnBall(b)
        b.reset()
        assertTrue(b.snapshot.value.sprites.isEmpty())
        assertNull(b.snapshot.value.memory)
    }

    // ─── Loop ───────────────────────────────────────────────────────────

    @Test
    fun `tick moves sprites by velocity and clips at edges`() {
        val b = board()
        b.spawn("bola", 100.0, 100.0, 60.0, 60.0, 0xFF000000.toInt(), vx = 1000.0).getOrThrow()
        val step = b.tick(0.1)
        assertTrue(step.collides.isEmpty() && step.goals.isEmpty())
        assertEquals(200.0, b.snapshot.value.sprites.getValue("bola").x)
        b.tick(10.0)
        assertEquals(940.0, b.snapshot.value.sprites.getValue("bola").x, "clipped to 1000 - 60")
    }

    @Test
    fun `tick ignores non-positive or invalid dt`() {
        val b = board()
        b.spawn("bola", 100.0, 100.0, 60.0, 60.0, 0xFF000000.toInt(), vx = 1000.0).getOrThrow()
        for (dt in listOf(0.0, -1.0, Double.NaN)) {
            val result = b.tick(dt)
            assertTrue(result.collides.isEmpty() && result.goals.isEmpty())
        }
        assertEquals(100.0, b.snapshot.value.sprites.getValue("bola").x)
    }

    @Test
    fun `collide fires once per overlap and stops movers against solids`() {
        val b = board()
        b.spawn("muro", 400.0, 0.0, 40.0, 1000.0, 0xFF000000.toInt(), tag = "muro", solid = true).getOrThrow()
        b.spawn("bola", 100.0, 100.0, 60.0, 60.0, 0xFF000000.toInt(), vx = 400.0).getOrThrow()

        // Small steps: a fast mover tunnels through a thin wall in one big tick.
        val hits = mutableListOf<Collide>()
        repeat(20) { hits += b.tick(0.05).collides }
        assertEquals(1, hits.size)
        assertEquals("bola", hits[0].a, "the mover goes first")
        assertEquals("muro", hits[0].b)
        assertEquals("muro", hits[0].tagB)
        assertEquals(0.0, b.snapshot.value.sprites.getValue("bola").vx, "engine stops the mover")

        assertTrue(b.tick(0.5).collides.isEmpty(), "no repeat while still overlapping")

        b.move("bola", 100.0, 100.0).getOrThrow()
        b.setVelocity("bola", 400.0, 0.0).getOrThrow()
        val reentry = mutableListOf<Collide>()
        repeat(20) { reentry += b.tick(0.05).collides }
        assertEquals(1, reentry.size, "re-entering fires again")
    }

    @Test
    fun `reaching a goal fires goal instead of collide`() {
        val b = board()
        b.spawn("meta", 800.0, 800.0, 200.0, 200.0, 0xFF000000.toInt(), tag = "meta", goal = true).getOrThrow()
        b.spawn("bola", 100.0, 800.0, 60.0, 60.0, 0xFF000000.toInt(), vx = 400.0).getOrThrow()
        val collides = mutableListOf<Collide>()
        val goals = mutableListOf<GoalHit>()
        repeat(60) {
            val result = b.tick(0.05)
            collides += result.collides
            goals += result.goals
        }
        assertTrue(collides.isEmpty(), "goals never collide")
        assertEquals(1, goals.size)
        assertEquals("meta", goals[0].goal)
        assertEquals("bola", goals[0].by)
        assertEquals("meta", goals[0].tag)
        assertEquals(400.0, b.snapshot.value.sprites.getValue("bola").vx, "goals do not stop")
    }

    // ─── Memory ─────────────────────────────────────────────────────────

    @Test
    fun `deal validates rows cols and faces`() {
        val b = board()
        val back = ArcadeColors.parseArgb("#9E9E9E")!!
        assertTrue(b.deal(0, 2, listOf("A"), back, seed = 1).isFailure)
        assertTrue(b.deal(2, 11, listOf("A"), back, seed = 1).isFailure)
        assertTrue(b.deal(2, 2, emptyList(), back, seed = 1).isFailure)
        assertTrue(b.deal(2, 2, listOf("A", "B", "C"), back, seed = 1).isFailure)
        assertTrue(b.snapshot.value.sprites.isEmpty(), "failed deal touches nothing")
    }

    @Test
    fun `deal lays a shuffled grid of hidden cards`() {
        val b = board()
        val (cards, pairs) = b.deal(2, 2, listOf("Perro", "Gato"), ArcadeColors.parseArgb("#9E9E9E")!!, seed = 7).getOrThrow()
        assertEquals(4, cards)
        assertEquals(2, pairs)
        val snap = b.snapshot.value
        assertEquals(4, snap.sprites.size)
        assertTrue(snap.sprites.values.all { it.isCard && !it.faceUp && !it.matched && it.label == "?" })
        assertEquals(setOf("Perro", "Gato"), snap.sprites.values.map { it.face }.toSet())
        assertEquals(2, snap.memory?.pairs)
    }

    @Test
    fun `flip without a game is denied`() = runBlocking {
        val b = board()
        val outcome = b.flipAndSettle("carta-0") { _, _ -> }
        assertTrue(outcome is FlipResult.Denied)
    }

    @Test
    fun `matching pair stays up and emits match`() = runBlocking {
        val b = board()
        b.deal(2, 2, listOf("Perro", "Gato"), ArcadeColors.parseArgb("#9E9E9E")!!, seed = 7).getOrThrow()
        val events = mutableListOf<Pair<String, Map<String, Any?>>>()
        val byFace = b.snapshot.value.sprites.values.groupBy { it.face }
        val pair = byFace.getValue("Perro").map { it.id }

        val first = b.flipAndSettle(pair[0]) { e, p -> events.add(e to p) }
        assertTrue(first is FlipResult.FirstPick)
        assertTrue(events.isEmpty(), "first pick emits nothing")

        val second = b.flipAndSettle(pair[1]) { e, p -> events.add(e to p) }
        assertTrue(second is FlipResult.Match)
        assertEquals(listOf("match"), events.map { it.first })
        assertEquals(1, events[0].second["matches"])
        assertTrue(b.snapshot.value.sprites.getValue(pair[0]).matched)
        assertTrue(b.snapshot.value.sprites.getValue(pair[1]).matched)
    }

    @Test
    fun `full game emits win on the last pair`() = runBlocking {
        val b = board()
        b.deal(1, 2, listOf("Solo"), ArcadeColors.parseArgb("#9E9E9E")!!, seed = 3).getOrThrow()
        val events = mutableListOf<Pair<String, Map<String, Any?>>>()
        val ids = b.snapshot.value.sprites.keys.toList()
        b.flipAndSettle(ids[0]) { e, p -> events.add(e to p) }
        val end = b.flipAndSettle(ids[1]) { e, p -> events.add(e to p) }
        assertTrue(end is FlipResult.Match && (end as FlipResult.Match).won)
        assertEquals(listOf("match", "win"), events.map { it.first })
        assertEquals(1, events[1].second["moves"])
    }

    @Test
    fun `mismatched pair hides again and emits mismatch`() = runBlocking {
        val b = board()
        b.deal(2, 2, listOf("Perro", "Gato"), ArcadeColors.parseArgb("#9E9E9E")!!, seed = 7).getOrThrow()
        val events = mutableListOf<Pair<String, Map<String, Any?>>>()
        val byFace = b.snapshot.value.sprites.values.groupBy { it.face }
        val a = byFace.getValue("Perro").first().id
        val c = byFace.getValue("Gato").first().id
        b.flipAndSettle(a) { e, p -> events.add(e to p) }
        val outcome = b.flipAndSettle(c) { e, p -> events.add(e to p) }
        assertTrue(outcome is FlipResult.Mismatch, "real 750 ms delay elapsed")
        assertEquals(listOf("mismatch"), events.map { it.first })
        assertEquals(1, events[0].second["moves"])
        assertFalse(b.snapshot.value.sprites.getValue(a).faceUp)
        assertFalse(b.snapshot.value.sprites.getValue(c).faceUp)
    }

    @Test
    fun `resolvePick without pending returns null`() {
        assertNull(board().resolvePick())
    }

    // ─── Layout ─────────────────────────────────────────────────────────

    @Test
    fun `loadLayout replaces the board from json`() {
        val b = board()
        spawnBall(b)
        val count = b.loadLayout(
            """[{"id":"muro","x":0,"y":0,"w":1000,"h":40,"color":"#333333","tag":"muro","solid":true},
                |{"id":"meta","x":800,"y":800,"w":200,"h":200,"tag":"meta"}]""".trimMargin()
        ).getOrThrow()
        assertEquals(2, count)
        val snap = b.snapshot.value
        assertEquals(setOf("muro", "meta"), snap.sprites.keys)
        assertTrue(snap.sprites.getValue("muro").solid)
        assertEquals("meta", snap.sprites.getValue("meta").tag)
        assertEquals(0xFF888888.toInt(), snap.sprites.getValue("meta").colorArgb, "default color")
    }

    @Test
    fun `loadLayout validates everything before touching the board`() {
        val b = board()
        spawnBall(b)
        assertTrue(b.loadLayout("no-json").isFailure)
        assertTrue(b.loadLayout("{}").isFailure)
        assertTrue(b.loadLayout("""[{"x":0,"y":0,"w":10,"h":10}]""").isFailure, "missing id")
        assertTrue(b.loadLayout("""[{"id":"a","x":0,"y":0,"w":10,"h":10},{"id":"a","x":0,"y":0,"w":10,"h":10}]""").isFailure, "dup id")
        assertTrue(b.loadLayout("""[{"id":"a","x":0,"y":0,"w":10,"h":10,"color":"red"}]""").isFailure, "bad color")
        assertTrue(b.loadLayout("""[{"id":"a","x":0,"y":0,"w":-5,"h":10}]""").isFailure, "bad size")
        assertEquals(setOf("bola"), b.snapshot.value.sprites.keys, "board untouched by failures")
    }

    // ─── Tap ────────────────────────────────────────────────────────────

    @Test
    fun `tap hits topmost sprite card or void`() {
        val b = board()
        val empty = b.tap(10.0, 10.0)
        assertTrue(empty is TapHit.Touch && empty.sprite.isEmpty())

        spawnBall(b)
        val hit = b.tap(110.0, 110.0)
        assertTrue(hit is TapHit.Touch && hit.sprite == "bola")

        b.deal(2, 2, listOf("Perro", "Gato"), ArcadeColors.parseArgb("#9E9E9E")!!, seed = 7).getOrThrow()
        val card = b.snapshot.value.sprites.getValue("carta-0")
        val cardHit = b.tap(card.x + 1, card.y + 1)
        assertTrue(cardHit is TapHit.Card)
    }

    // ─── Images ─────────────────────────────────────────────────────────

    @Test
    fun `spawn and layout carry image sources`() {
        val b = board()
        val sprite = b.spawn(
            "foto", 0.0, 0.0, 100.0, 100.0, 0xFF000000.toInt(), image = "content://media/1"
        ).getOrThrow()
        assertEquals("content://media/1", sprite.image)

        val count = b.loadLayout(
            """[{"id":"a","x":0,"y":0,"w":10,"h":10,"image":"https://example.com/a.png"}]"""
        ).getOrThrow()
        assertEquals(1, count)
        assertEquals("https://example.com/a.png", b.snapshot.value.sprites.getValue("a").image)
    }

    @Test
    fun `deal assigns face and back photos`() {
        val b = board()
        b.deal(
            rows = 1, cols = 4,
            faces = listOf("Sol", "Luna"),
            backArgb = ArcadeColors.parseArgb("#9E9E9E")!!,
            seed = 5,
            faceImages = listOf("https://example.com/sol.png", "https://example.com/luna.png"),
            backImage = "https://example.com/dorso.png",
        ).getOrThrow()
        val cards = b.snapshot.value.sprites.values
        assertEquals(4, cards.size)
        assertTrue(cards.all { it.image == "https://example.com/dorso.png" })
        val byFace = cards.groupBy { it.face }
        assertTrue(byFace.getValue("Sol").all { it.faceImage == "https://example.com/sol.png" })
        assertTrue(byFace.getValue("Luna").all { it.faceImage == "https://example.com/luna.png" })
    }

    @Test
    fun `deal rejects mismatched or empty face images`() {
        val b = board()
        val back = ArcadeColors.parseArgb("#9E9E9E")!!
        assertTrue(
            b.deal(1, 4, listOf("Sol", "Luna"), back, seed = 5, faceImages = listOf("solo-una")).isFailure,
            "count must match faces",
        )
        assertTrue(
            b.deal(1, 4, listOf("Sol", "Luna"), back, seed = 5, faceImages = listOf("a", " ")).isFailure,
            "no blank entries",
        )
        assertTrue(b.snapshot.value.sprites.isEmpty(), "failed deal touches nothing")
    }

    @Test
    fun `image errors are recorded and cleared`() {
        val b = board()
        spawnBall(b)
        b.noteImageError("bola", "HTTP 404")
        assertEquals("HTTP 404", b.snapshot.value.sprites.getValue("bola").imageError)
        b.noteImageError("fantasma", "HTTP 404")
        b.clearImageError("bola")
        assertNull(b.snapshot.value.sprites.getValue("bola").imageError)
        spawnBall(b, id = "otra")
        b.noteImageError("otra", "x")
        b.reset()
        assertTrue(b.snapshot.value.sprites.isEmpty())
    }
}
