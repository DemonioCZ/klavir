package cz.klavir.jadro

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HudbaTest {

    @Test
    fun ceskeNazvyNot() {
        assertEquals("C", Noty.nazev(60))
        assertEquals("H", Noty.nazev(71))
        assertEquals("B", Noty.nazev(70))
        assertEquals("A4", Noty.nazevSOktavou(69))
        assertEquals(440.0, Noty.frekvence(69), 1e-9)
    }

    @Test
    fun poziceVOsnove() {
        assertEquals(-2, Noty.poziceVOsnove(60)) // C4 na pomocné lince
        assertEquals(0, Noty.poziceVOsnove(64)) // E4 na první lince
        assertEquals(2, Noty.poziceVOsnove(67)) // G4 na druhé lince
        assertEquals(5, Noty.poziceVOsnove(72)) // C5 ve třetí mezeře
    }

    /** Index bílé klávesy (C4 = 0, D4 = 1 …) – pro kontrolu polohy ruky. */
    private fun bila(midi: Int): Int {
        val st = intArrayOf(0, -1, 1, -1, 2, 3, -1, 4, -1, 5, -1, 6)[midi % 12]
        require(st >= 0) { "Černá klávesa v písničce" }
        return (midi / 12) * 7 + st
    }

    /** Vestavěné písničky i ty z katalogu na GitHubu (pisnicky/pisnicky.json). */
    private val katalog by lazy { KatalogPisnicek.zJsonPrisne(java.io.File("../pisnicky/pisnicky.json").readText()) }
    private val vsechnyPisnicky by lazy { Pisnicky.vsechny + katalog }

    @Test
    fun katalogSePrecte() {
        assertEquals(listOf("pasli_ovce_valasi", "stedrej_vecer", "stesti_zdravi"), katalog.map { it.id })
        assertEquals("C G G F E F G C G G F E D C", katalog[0].noty.take(14).joinToString(" ") { Noty.nazev(it.midi) })
        assertEquals(72, katalog[0].noty[0].midi) // vysoké C
        assertEquals(3, KatalogPisnicek.spoj(Pisnicky.vsechny, katalog).size - Pisnicky.vsechny.size)
        // stejné id jako vestavěná písnička se nepřidá podruhé
        assertEquals(Pisnicky.vsechny.size, KatalogPisnicek.spoj(Pisnicky.vsechny, listOf(Pisnicky.skakalPes)).size)
        assertEquals(mapOf("a" to listOf(1.0, "č\\n", true, null)), Json.cti("""{"a": [1, "\u010d\\n", true, null]}"""))
    }

    @Test
    fun prstokladDavaSmysl() {
        for (p in vsechnyPisnicky) {
            var predchoziPoloha: Int? = null
            var predchoziMelaPosun = false
            p.noty.forEachIndexed { i, n ->
                assertTrue(n.prst in 1..5, "${p.nazev}: prst ${n.prst}")
                // Poloha ruky = bílá klávesa pod palcem.
                val poloha = bila(n.midi) - (n.prst - 1)
                if (predchoziPoloha != null && poloha != predchoziPoloha) {
                    assertTrue(
                        n.posun != null || predchoziMelaPosun,
                        "${p.nazev}, nota ${i + 1} (${n.slabika}): ruka se posouvá bez nápovědy",
                    )
                }
                predchoziPoloha = poloha
                predchoziMelaPosun = n.posun != null
            }
        }
    }

    @Test
    fun taktyMajiSpravnyPocetDob() {
        for (p in vsechnyPisnicky) {
            var doby = 0f
            p.noty.forEachIndexed { i, n ->
                if (n.novyTakt && i > 0) {
                    assertEquals(p.taktDoby.toFloat(), doby, "${p.nazev}: takt před notou ${i + 1}")
                    doby = 0f
                }
                doby += n.doby
            }
            assertEquals(p.taktDoby.toFloat(), doby, "${p.nazev}: poslední takt")
        }
    }

    @Test
    fun melodieOdpovidajiZapisum() {
        fun jmena(p: Pisnicka) = p.noty.joinToString(" ") { Noty.nazev(it.midi) }
        assertEquals(
            "G G E G G E G G A G G F F F D F F D F F G F F E",
            jmena(Pisnicky.skakalPes),
        )
        assertEquals(
            "G G A G G G A G G G A G G G A G F F F F E E E D D G G C C C",
            jmena(Pisnicky.prsiPrsi),
        )
        assertEquals(
            "G E E E G E E E G G A G G F F F D D D F D D D F F G F F E E",
            jmena(Pisnicky.pecNamSpadla),
        )
        assertTrue(jmena(Pisnicky.kockaLeze).startsWith("C D E F G G A A G A A G F F F F E E D D G"))
        assertEquals("E E F G G E F F D D G G E E", jmena(Pisnicky.travickaZelena).split(" ").take(14).joinToString(" "))
        assertEquals("C E C E G G G C E C E D D D", jmena(Pisnicky.beziLiska).split(" ").take(14).joinToString(" "))
        assertEquals("G A G G E G F F D F G G E F", jmena(Pisnicky.holkaModrooka).split(" ").take(14).joinToString(" "))
        assertEquals("E E E G A G G F D F E", jmena(Pisnicky.kdybyBylBavorov).split(" ").take(11).joinToString(" "))
    }

    @Test
    fun slovaSeCtouCela() {
        val slova = Pisnicky.skakalPes.noty.map { it.slovo }.filter { it.isNotEmpty() }
        assertEquals(listOf("Skákal", "pes", "přes", "oves", "přes", "zelenou", "louku"), slova.take(7))
        // slovo přes taktovou čáru
        assertTrue("klobouku" in slova)
        assertTrue("k Táboru" in Pisnicky.beziLiska.noty.map { it.slovo })
        for (p in vsechnyPisnicky) {
            assertTrue(p.noty.none { it.slabika.endsWith("-") }, "${p.nazev}: pomlčka ve slabice")
            assertEquals("", p.noty.last().slovo.takeIf { p.noty.last().slabika.isEmpty() } ?: "", p.nazev)
        }
    }

    @Test
    fun lekceJsouPoRadeAOpakujiNoty() {
        Lekce1az5.vsechny.forEachIndexed { i, l ->
            assertEquals(i + 1, l.cislo, "Číslo lekce ${l.nazev}")
            assertTrue(l.ukoly.isNotEmpty())
            l.notyVOsnove.let { noty -> l.ukoly.forEach { u -> assertTrue(noty.isEmpty() || u.cil in noty) } }
        }
        // V lekcích C D E a F G začíná každá nota aspoň třemi opakováními za sebou.
        for (l in listOf(Lekce1az5.cde, Lekce1az5.fg, Lekce1az5.ah)) {
            assertEquals(List(3) { l.ukoly[0].cil }, l.ukoly.take(3).map { it.cil })
        }
    }

    @Test
    fun bodyASerie() {
        val h = Hodnoceni()
        assertEquals(10, h.spravne())
        assertEquals(11, h.spravne())
        h.chyba()
        assertEquals(10, h.spravne())
        assertEquals(2, h.nejdelsiSerie)
        assertEquals(31, h.body)
    }

    @Test
    fun hvezdicky() {
        val h = Hodnoceni()
        repeat(19) { h.spravne() }
        h.chyba()
        assertEquals(3, h.hvezdy()) // 95 %
        val h2 = Hodnoceni()
        repeat(3) { h2.spravne() }
        h2.chyba()
        assertEquals(1, h2.hvezdy()) // 75 %
    }

    @Test
    fun profilOdznakyADny() {
        var p = Profil("1", "Anička", "🦊")
        val h = Hodnoceni().apply { repeat(24) { spravne() } }
        val (p2, nove) = p.zapisVysledek(null, "skakal_pes", h, dnes = 100)
        p = p2
        assertEquals(3, p.hvezdyPisnicek["skakal_pes"])
        assertTrue(nove.any { it.id == "prvni_pisnicka" })
        assertTrue(nove.any { it.id == "bez_chyby" })
        assertEquals(1, p.dnuVRade)
        assertEquals(2, p.zapisDen(101).dnuVRade)
        assertEquals(1, p.zapisDen(103).dnuVRade)
        assertTrue(p.pisnickaOdemcena(Pisnicky.prsiPrsi))
        assertTrue(!p.pisnickaOdemcena(Pisnicky.pecNamSpadla))
    }
}
