package com.lagradost.cloudstream3.utils

import com.lagradost.cloudstream3.mvvm.logError
import kotlin.math.pow

private val HUNTER_DETECT_REGEX =
    Regex("""eval\s*\(\s*function\s*\(\s*h\s*,\s*u\s*,\s*n\s*,\s*t\s*,\s*e\s*,\s*r\s*\)""")
private val HUNTER_DEHUNT_REGEX =
    Regex("""(?s)\}\(\s*["']([^"']+)["']\s*,\s*[^,]+\s*,\s*["']([^"']+)["']\s*,\s*(\d+)\s*,\s*(\d+)""")

// author: https://github.com/daarkdemon
class JsHunter(private val hunterJS: String) {

    /**
     * Detects whether the javascript is H.U.N.T.E.R coded.
     *
     * @return true if it's H.U.N.T.E.R coded.
     */
    fun detect(): Boolean {
        return HUNTER_DETECT_REGEX.containsMatchIn(hunterJS)
    }

    /**
     * Unpack the javascript
     *
     * @return the javascript unhunt or null.
     */
    fun dehunt(): String? {
        try {
            val match = HUNTER_DEHUNT_REGEX.find(hunterJS)
            if (match != null && match.groupValues.size >= 5) {
                val h = match.groupValues[1]
                val n = match.groupValues[2]
                val t = match.groupValues[3].toIntOrNull() ?: return null
                val e = match.groupValues[4].toIntOrNull() ?: return null
                return hunter(h, n, t, e)
            }
        } catch (e: Exception) {
            logError(e)
        }
        return null
    }

    private fun duf(d: String, e: Int, f: Int = 10): Int {
        val str = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ+/"
        val g = str.toList()
        val h = g.take(e)
        val i = g.take(f)
        val dList = d.reversed().toList()
        var j = 0.0
        for ((c, b) in dList.withIndex()) {
            if (b in h) {
                j += h.indexOf(b) * e.toDouble().pow(c)
            }
        }
        var k = ""
        while (j > 0) {
            k = i[(j % f).toInt()] + k
            j = (j - j % f) / f
        }
        return k.toIntOrNull() ?: 0
    }

    private fun hunter(h: String, n: String, t: Int, e: Int): String {
        if (e >= n.length || n.isEmpty()) return ""
        var result = ""
        var i = 0
        while (i < h.length) {
            var j = 0
            var s = ""
            while (i < h.length && h[i] != n[e]) {
                s += h[i]
                i++
            }
            val str = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ+/"
            while (j < n.length) {
                val replacement = if (j in str.indices) str[j] else (j % 36).digitToChar(36)
                s = s.replace(n[j], replacement)
                j++
            }
            result += (duf(s, e) - t).toChar()
            i++
        }
        return result
    }
}
