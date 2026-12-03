package cz.klavir.app.data

import android.content.Context
import cz.klavir.jadro.KatalogPisnicek
import cz.klavir.jadro.Pisnicka
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Stahování nových písniček z GitHubu bez nové verze aplikace.
 *
 * Katalog je soubor pisnicky/pisnicky.json ve větvi main repozitáře DemonioCZ/klavir.
 * Aplikace si ho po spuštění stáhne a uloží, takže písničky fungují i bez internetu.
 */
object StahovaniPisnicek {
    private const val URL_KATALOGU = "https://raw.githubusercontent.com/DemonioCZ/klavir/main/pisnicky/pisnicky.json"

    private fun soubor(context: Context) = File(context.filesDir, "pisnicky.json")

    /** Naposledy stažené písničky (prázdné, pokud se ještě nic nestáhlo nebo je soubor vadný). */
    fun nactiUlozene(context: Context): List<Pisnicka> = runCatching {
        KatalogPisnicek.zJson(soubor(context).readText())
    }.getOrDefault(emptyList())

    /** Stáhne aktuální katalog a uloží ho. Vrací stažené písničky; při chybě vyhodí výjimku. */
    suspend fun stahni(context: Context): List<Pisnicka> = withContext(Dispatchers.IO) {
        val spojeni = (URL(URL_KATALOGU).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 15_000
            useCaches = false
        }
        try {
            if (spojeni.responseCode != 200) error("GitHub odpověděl kódem ${spojeni.responseCode}")
            val text = spojeni.inputStream.bufferedReader().readText()
            val pisnicky = KatalogPisnicek.zJson(text) // ověří, že je soubor v pořádku, než ho uložíme
            soubor(context).writeText(text)
            pisnicky
        } finally {
            spojeni.disconnect()
        }
    }
}
