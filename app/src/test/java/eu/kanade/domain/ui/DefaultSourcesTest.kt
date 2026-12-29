package eu.kanade.domain.ui

import eu.kanade.domain.ui.defaults.DefaultSourcesConfig
import eu.kanade.domain.ui.defaults.ManagedEntry
import eu.kanade.domain.ui.defaults.SourceHealth
import eu.kanade.domain.ui.defaults.planSetup
import eu.kanade.domain.ui.defaults.suggested
import eu.kanade.domain.ui.model.ContentVisibility
import eu.kanade.domain.ui.model.OnboardingStepKind
import eu.kanade.domain.ui.model.onboardingPlan
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

class DefaultSourcesTest {

    private fun m(id: String) = ManagedEntry(id, id, "manga", "eu.kanade.tachiyomi.extension.all.$id")

    @Test
    fun `shipped asset parses and keeps the owner order`() {
        val text = File("src/main/assets/default-sources.json").readText()
        val c = DefaultSourcesConfig.parse(text, 1)!!
        assertEquals(7, c.revision)
        assertEquals(listOf("mangafire", "mangadex", "mangakakalot"), c.entries("manga").map { it.id })
        assertEquals(listOf("anikoto"), c.entries("anime").map { it.id })
        assertEquals(
            listOf(
                "eu.kanade.tachiyomi.extension.all.mangafire",
                "eu.kanade.tachiyomi.extension.all.mangadex",
                "eu.kanade.tachiyomi.extension.en.mangakakalot",
                "eu.kanade.tachiyomi.animeextension.en.anikoto",
            ),
            c.suggested(ContentVisibility()).flatMap { it.entries }.map { it.pkg },
        )
        assertEquals(3, c.activeCount("manga"))
        assertEquals(1, c.activeCount("anime"))
        assertTrue(c.entries("movies").isEmpty())
        assertTrue(c.entries("novels").isEmpty())
    }

    @Test
    fun `remote copy in the repo matches the built-in one`() {
        assertEquals(
            File("src/main/assets/default-sources.json").readText(),
            File("../config/default-sources.json").readText(),
        )
    }

    @Test
    fun `bad json, other schema and too-new config are rejected`() {
        assertNull(DefaultSourcesConfig.parse("nope", 1))
        assertNull(DefaultSourcesConfig.parse("""{"schema":2}""", 1))
        assertNull(DefaultSourcesConfig.parse("""{"schema":1,"minAppVersionCode":50}""", 10))
        assertNotNull(DefaultSourcesConfig.parse("""{"schema":1,"minAppVersionCode":10}""", 10))
    }

    @Test
    fun `invalid entries are dropped, not the whole config`() {
        val text = """{"content":{"manga":{"entries":[
            {"id":"ok","kind":"manga","pkg":"eu.kanade.tachiyomi.extension.all.ok"},
            {"id":"evil","kind":"manga","pkg":"com.evil.app"},
            {"id":"ok","kind":"manga","pkg":"eu.kanade.tachiyomi.extension.all.dup"},
            {"id":"wrongkind","kind":"anime","pkg":"eu.kanade.tachiyomi.extension.all.x"}
        ]}}}"""
        val c = DefaultSourcesConfig.parse(text, 1)!!
        assertEquals(listOf("ok"), c.entries("manga").map { it.id })
    }

    @Test
    fun `anime flag off removes anime and movies, blocked ids are skipped`() {
        val text = """{"blocked":["b"],"content":{
          "anime":{"enabled":false,"entries":[{"id":"a","kind":"anime","pkg":"eu.kanade.tachiyomi.animeextension.en.a"}]},
          "movies":{"entries":[{"id":"mv","kind":"anime","pkg":"eu.kanade.tachiyomi.animeextension.en.mv"}]},
          "manga":{"entries":[{"id":"b","kind":"manga","pkg":"eu.kanade.tachiyomi.extension.all.b"},
                              {"id":"c","kind":"manga","pkg":"eu.kanade.tachiyomi.extension.all.c"}]}}}"""
        val c = DefaultSourcesConfig.parse(text, 1)!!
        assertTrue(c.entries("anime").isEmpty())
        assertTrue(c.entries("movies").isEmpty())
        assertEquals(listOf("c"), c.entries("manga").map { it.id })
    }

    @Test
    fun `a newer revision wins even when it is the built-in copy`() {
        val oldCached = DefaultSourcesConfig(revision = 1, ttlHours = 2)
        val newBuiltIn = DefaultSourcesConfig(revision = 2, ttlHours = 1)
        assertEquals(newBuiltIn, DefaultSourcesConfig.choose(newBuiltIn, oldCached, null))
        assertEquals(oldCached, DefaultSourcesConfig.choose(DefaultSourcesConfig(revision = 0), oldCached, null))
    }

    @Test
    fun `remote beats cached beats built-in`() {
        val a = DefaultSourcesConfig(ttlHours = 1)
        val b = DefaultSourcesConfig(ttlHours = 2)
        val c = DefaultSourcesConfig(ttlHours = 3)
        assertEquals(c, DefaultSourcesConfig.choose(a, b, c))
        assertEquals(b, DefaultSourcesConfig.choose(a, b, null))
        assertEquals(a, DefaultSourcesConfig.choose(a, null, null))
    }

    private val shipped = DefaultSourcesConfig.parse(File("src/main/assets/default-sources.json").readText(), 1)!!

    private fun plan(
        pending: Boolean = true,
        config: DefaultSourcesConfig = shipped,
        visibility: ContentVisibility = ContentVisibility(),
        dead: Set<String> = emptySet(),
        installed: Set<String> = emptySet(),
    ) = planSetup(pending, config, visibility, dead) { it.id in installed }

    @Test
    fun `no pending setup plans nothing, so users updating the app get nothing installed`() {
        assertNull(plan(pending = false))
        assertNull(plan(pending = false, installed = setOf("mangafire")))
    }

    @Test
    fun `a pending setup installs what is missing for the ticked types`() {
        assertEquals(
            listOf("mangafire", "mangadex", "mangakakalot", "anikoto"),
            plan()!!.toInstall.map { it.id },
        )
        assertEquals(
            listOf("anikoto"),
            plan(visibility = ContentVisibility(manga = false))!!.toInstall.map { it.id },
        )
        assertEquals(
            listOf("mangadex"),
            plan(installed = setOf("mangafire", "mangakakalot", "anikoto"))!!.toInstall.map {
                it.id
            },
        )
    }

    @Test
    fun `reanime is no longer suggested but not blocked, so an installed one is left alone`() {
        assertTrue(shipped.blocked.isEmpty())
        val suggested = shipped.suggested(ContentVisibility()).flatMap { it.entries }
        assertTrue(suggested.none { it.id == "reanime" })
        val all = suggested.map { it.id }.toSet()
        assertTrue(plan(installed = all + "reanime")!!.finished)
        assertNull(plan(pending = false, installed = setOf("reanime")))
    }

    @Test
    fun `setup is finished once everything was installed`() {
        val all = shipped.suggested(ContentVisibility()).flatMap { it.entries }.map { it.id }.toSet()
        val done = plan(installed = all)!!
        assertTrue(done.finished)
        assertTrue(done.givenUp.isEmpty())
    }

    @Test
    fun `an entry the loaded listing never has ends after repeated failures`() {
        val health = SourceHealth()
        val installed = setOf("mangafire", "mangakakalot", "anikoto")
        repeat(2) { health.failure("mangadex") }
        assertFalse(plan(dead = health.dead(), installed = installed)!!.finished)
        health.failure("mangadex")
        val left = plan(dead = health.dead(), installed = installed)!!
        assertTrue(left.finished)
        assertEquals(listOf("mangadex"), left.givenUp.map { it.id })
    }

    @Test
    fun `nothing to suggest for only novels or only live tv`() {
        val onlyNovels = ContentVisibility(manga = false, novels = true, anime = false, live = false)
        assertTrue(shipped.suggested(onlyNovels).isEmpty())
        assertTrue(plan(visibility = onlyNovels)!!.finished)
        assertTrue(shipped.suggested(onlyNovels.copy(novels = false, live = true)).isEmpty())
    }

    @Test
    fun `the wizard has the sources step only when there is something to suggest`() {
        val full = listOf(
            OnboardingStepKind.CONTENT_TYPES,
            OnboardingStepKind.SOURCES,
            OnboardingStepKind.THEME,
            OnboardingStepKind.STORAGE,
            OnboardingStepKind.PERMISSION,
            OnboardingStepKind.GUIDES,
        )
        assertEquals(full, onboardingPlan(hasSources = true))
        assertEquals(full - OnboardingStepKind.SOURCES, onboardingPlan(hasSources = false))
    }

    @Test
    fun `health marks dead after consecutive failures and a success clears it`() {
        val h = SourceHealth(threshold = 3)
        h.failure("a")
        h.failure("a")
        assertFalse(h.isDead("a"))
        h.failure("a")
        assertTrue(h.isDead("a"))
        h.success("a")
        assertFalse(h.isDead("a"))
        h.failure("b")
        h.failure("b")
        h.failure("b")
        assertEquals(setOf("b"), SourceHealth(3, h.snapshot()).dead())
        h.reset()
        assertTrue(h.dead().isEmpty())
    }
}
