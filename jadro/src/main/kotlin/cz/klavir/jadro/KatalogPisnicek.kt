package cz.klavir.jadro

/**
 * Písničky, které se stahují z GitHubu (soubor pisnicky/pisnicky.json v repozitáři),
 * aby nová písnička nevyžadovala novou verzi aplikace.
 *
 * Formát souboru:
 * ```
 * { "verze": 1,
 *   "pisnicky": [
 *     { "id": "pasli_ovce", "nazev": "Pásli ovce valaši", "obrazek": "🐑",
 *       "taktDoby": 4, "tempo": 96, "poloha": "…", "potrebaHvezd": 0, "zdroj": "…",
 *       "takty": [ { "tony": "C5 G G F", "prsty": "5 2 2 1", "slabiky": "Pás- li ov- ce",
 *                    "posuny": { "0": "nápověda k posunu ruky" } } ] } ] }
 * ```
 * Zápis taktů je stejný jako u vestavěných písniček (viz [Zapis]).
 */
object KatalogPisnicek {

    /** Nejvyšší verze formátu, které tato aplikace rozumí. */
    const val VERZE_FORMATU = 1

    /** Přečte katalog; vadné písničky přeskočí. Vadný celý soubor vyhodí výjimku. */
    fun zJson(text: String): List<Pisnicka> {
        val koren = Json.cti(text) as? Map<*, *> ?: error("Katalog musí být objekt")
        val verze = (koren["verze"] as? Double)?.toInt() ?: 1
        require(verze <= VERZE_FORMATU) { "Katalog má novější formát ($verze), aktualizujte aplikaci" }
        val seznam = koren["pisnicky"] as? List<*> ?: error("V katalogu chybí seznam písniček")
        return seznam.mapNotNull { runCatching { pisnicka(it as Map<*, *>) }.getOrNull() }
    }

    /** Jako [zJson], ale chyby v jednotlivých písničkách nehlásí potichu (pro testy). */
    fun zJsonPrisne(text: String): List<Pisnicka> {
        val koren = Json.cti(text) as Map<*, *>
        return (koren["pisnicky"] as List<*>).map { pisnicka(it as Map<*, *>) }
    }

    private fun pisnicka(m: Map<*, *>): Pisnicka {
        fun s(k: String) = m[k] as? String ?: error("Písnička: chybí '$k'")
        fun c(k: String, vychozi: Int? = null) = (m[k] as? Double)?.toInt() ?: vychozi ?: error("Písnička: chybí '$k'")
        val zapis = Zapis()
        val takty = m["takty"] as? List<*> ?: error("Písnička ${m["id"]}: chybí takty")
        for (t in takty) {
            t as Map<*, *>
            val posuny = (t["posuny"] as? Map<*, *>).orEmpty()
                .map { (k, v) -> k.toString().toInt() to v.toString() }.toMap()
            zapis.takt(t["tony"] as String, t["prsty"] as String, t["slabiky"] as String, posuny)
        }
        require(zapis.noty.isNotEmpty()) { "Písnička ${m["id"]} nemá noty" }
        return Pisnicka(
            id = s("id"), nazev = s("nazev"), obrazek = m["obrazek"] as? String ?: "🎵",
            taktDoby = c("taktDoby"), tempo = c("tempo", 96), poloha = m["poloha"] as? String ?: "",
            potrebaHvezd = c("potrebaHvezd", 0), noty = zapis.noty, zdroj = m["zdroj"] as? String ?: "",
        )
    }

    /** Vestavěné písničky doplněné o stažené (stažená písnička se stejným id vestavěnou nepřepíše). */
    fun spoj(vestavene: List<Pisnicka>, stazene: List<Pisnicka>): List<Pisnicka> {
        val ids = vestavene.map { it.id }.toSet()
        return vestavene + stazene.filter { it.id !in ids }.distinctBy { it.id }
    }
}
