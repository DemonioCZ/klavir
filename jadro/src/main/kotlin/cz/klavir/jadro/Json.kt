package cz.klavir.jadro

/**
 * Malá čtečka JSONu bez dalších knihoven (modul jádra nesmí záviset na Androidu).
 * Výsledek: Map<String, Any?>, List<Any?>, String, Double, Boolean nebo null.
 */
object Json {

    fun cti(text: String): Any? {
        val c = Cteni(text)
        val hodnota = c.hodnota()
        c.mezery()
        require(c.i == text.length) { "Za koncem JSONu je ještě text (pozice ${c.i})" }
        return hodnota
    }

    private class Cteni(val t: String) {
        var i = 0

        fun mezery() {
            while (i < t.length && t[i].isWhitespace()) i++
        }

        fun hodnota(): Any? {
            mezery()
            require(i < t.length) { "Neočekávaný konec JSONu" }
            return when (val z = t[i]) {
                '{' -> objekt()
                '[' -> pole()
                '"' -> retezec()
                't' -> slovo("true", true)
                'f' -> slovo("false", false)
                'n' -> slovo("null", null)
                else -> if (z == '-' || z.isDigit()) cislo() else error("Neočekávaný znak '$z' na pozici $i")
            }
        }

        private fun slovo(s: String, v: Any?): Any? {
            require(t.startsWith(s, i)) { "Očekávám $s na pozici $i" }
            i += s.length
            return v
        }

        private fun cislo(): Double {
            val od = i
            while (i < t.length && (t[i].isDigit() || t[i] in "+-.eE")) i++
            return t.substring(od, i).toDouble()
        }

        private fun retezec(): String {
            i++ // úvodní uvozovka
            val sb = StringBuilder()
            while (true) {
                require(i < t.length) { "Neukončený řetězec" }
                val z = t[i++]
                when (z) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        when (val e = t[i++]) {
                            'n' -> sb.append('\n'); 't' -> sb.append('\t'); 'r' -> sb.append('\r')
                            'b' -> sb.append('\b'); 'f' -> sb.append('\u000C')
                            'u' -> { sb.append(t.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                            else -> sb.append(e)
                        }
                    }
                    else -> sb.append(z)
                }
            }
        }

        private fun pole(): List<Any?> {
            i++
            val v = mutableListOf<Any?>()
            mezery()
            if (t[i] == ']') { i++; return v }
            while (true) {
                v += hodnota()
                mezery()
                when (t[i++]) {
                    ',' -> continue
                    ']' -> return v
                    else -> error("V poli čekám ',' nebo ']' (pozice ${i - 1})")
                }
            }
        }

        private fun objekt(): Map<String, Any?> {
            i++
            val v = LinkedHashMap<String, Any?>()
            mezery()
            if (t[i] == '}') { i++; return v }
            while (true) {
                mezery()
                require(t[i] == '"') { "Klíč musí být řetězec (pozice $i)" }
                val klic = retezec()
                mezery()
                require(t[i++] == ':') { "Za klíčem čekám ':'" }
                v[klic] = hodnota()
                mezery()
                when (t[i++]) {
                    ',' -> continue
                    '}' -> return v
                    else -> error("V objektu čekám ',' nebo '}' (pozice ${i - 1})")
                }
            }
        }
    }
}
