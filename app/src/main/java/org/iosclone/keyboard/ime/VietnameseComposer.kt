package org.iosclone.keyboard.ime

import java.text.Normalizer

/** Standalone Vietnamese syllable composer. No network or Android dependencies. */
class VietnameseComposer {
    enum class Method { TELEX, VNI }
    var method = Method.TELEX
    private val history = mutableListOf<String>()
    var composing = ""
        private set
    val isEmpty get() = composing.isEmpty()
    private val tones = "\u0301\u0300\u0309\u0303\u0323"
    private fun nfd(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD)
    private fun nfc(s: String) = Normalizer.normalize(s, Normalizer.Form.NFC)
    private fun base(c: Char) = nfd(c.toString()).first().lowercaseChar()
    private fun tone(c: Char) = nfd(c.toString()).firstOrNull { it in tones }
    private fun strip(c: Char) = nfc(nfd(c.toString()).filterNot { it in tones })
    fun handles(c: Char) = c in 'a'..'z' || c in 'A'..'Z' ||
        (method == Method.VNI && c in '0'..'9' && !isEmpty)
    fun input(c: Char) {
        history.add(composing)
        val key = c.lowercaseChar()
        val chars = composing.toMutableList()
        val vowels = chars.indices.filter { base(chars[it]) in "aeiouy" }
        val toneKeys = if (method == Method.TELEX) "sfrxj" else "12345"
        val ti = toneKeys.indexOf(key)
        val oldTone = chars.firstNotNullOfOrNull { tone(it) }
        fun applyTone(mark: Char?) {
            for (i in chars.indices) chars[i] = strip(chars[i]).first()
            if (mark == null) return
            val vs = chars.indices.filter { base(chars[it]) in "aeiouy" }.filterNot {
                it + 1 < chars.size && ((it == 1 && base(chars[0]) == 'q' && base(chars[it]) == 'u') ||
                    (it == 1 && base(chars[0]) == 'g' && base(chars[it]) == 'i')) &&
                    chars.indices.any { j -> j > it && base(chars[j]) in "aeiouy" }
            }
            if (vs.isEmpty()) return
            val target = vs.lastOrNull { chars[it].lowercaseChar() in "êơ" }
                ?: vs.firstOrNull { chars[it].lowercaseChar() in "ăâô" }
                ?: if (vs.size >= 3) vs[1] else if (vs.size == 2 && vs.last() < chars.lastIndex) vs.last() else vs.first()
            chars[target] = nfc(chars[target].toString() + mark).first()
        }
        if (ti >= 0 && vowels.isNotEmpty()) {
            val mark = tones[ti]
            applyTone(if (oldTone == mark) null else mark)
            if (oldTone == mark) chars.add(c)
        } else if ((key == 'z' && method == Method.TELEX || key == '0' && method == Method.VNI) && oldTone != null) {
            applyTone(null)
        } else {
            val mapping = if (method == Method.TELEX) when(key) {
                'a' -> mapOf('a' to 'â'); 'e' -> mapOf('e' to 'ê'); 'o' -> mapOf('o' to 'ô')
                'w' -> mapOf('a' to 'ă', 'o' to 'ơ', 'u' to 'ư'); 'd' -> mapOf('d' to 'đ')
                else -> emptyMap()
            } else when(key) {
                '6' -> mapOf('a' to 'â', 'e' to 'ê', 'o' to 'ô')
                '7' -> mapOf('o' to 'ơ', 'u' to 'ư'); '8' -> mapOf('a' to 'ă')
                '9' -> mapOf('d' to 'đ'); else -> emptyMap()
            }
            val idx = chars.indexOfLast { strip(it).first().lowercaseChar() in mapping }
            if (idx >= 0) {
                val replacement = mapping.getValue(strip(chars[idx]).first().lowercaseChar())
                chars[idx] = if (chars[idx].isUpperCase()) replacement.uppercaseChar() else replacement
                if (key == 'w' || key == '7') {
                    if (idx > 0 && replacement == 'ơ' && strip(chars[idx-1]).first().lowercaseChar() == 'u')
                        chars[idx-1] = if (chars[idx-1].isUpperCase()) 'Ư' else 'ư'
                }
            } else chars.add(c)
            if (oldTone != null) applyTone(oldTone)
        }
        composing = chars.joinToString("")
    }
    fun backspace(): Boolean {
        if (history.isEmpty()) return false
        composing = history.removeAt(history.lastIndex)
        return true
    }
    fun reset() { composing = ""; history.clear() }
    fun flush() = composing.also { reset() }
}
