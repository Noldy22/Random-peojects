package com.nolx.launcher.data

import java.text.Normalizer
import java.util.Locale

object AppSearch {
    private fun norm(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)

    /** Higher is better; 0 means no match. */
    fun score(label: String, query: String): Int {
        val q = norm(query.trim())
        if (q.isEmpty()) return 0
        val l = norm(label)
        if (l == q) return 1000
        if (l.startsWith(q)) return 800 - l.length
        val words = l.split(' ', '-', '_', '.', ':').filter { it.isNotEmpty() }
        if (words.any { it.startsWith(q) }) return 600 - l.length
        val initials = words.joinToString("") { it.take(1) }
        if (initials.startsWith(q)) return 500
        if (l.contains(q)) return 400 - l.indexOf(q)
        // letters in order ("ytm" -> "YouTube Music")
        var i = 0
        for (c in l) if (i < q.length && c == q[i]) i++
        if (i == q.length && q.length >= 2) return 100
        return 0
    }

    fun <T> filter(items: List<T>, query: String, label: (T) -> String): List<T> =
        items.map { it to score(label(it), query) }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }
}

/** Tiny calculator so "12*8+3" in search shows an answer. */
object Calc {
    fun tryEval(input: String): String? {
        val s = input.replace(" ", "").replace('×', '*').replace('÷', '/').replace(',', '.')
        if (s.length < 3 || s.none { it in "+-*/^%" } || s.none { it.isDigit() }) return null
        if (s.any { !(it.isDigit() || it in "+-*/^%().") }) return null
        return try {
            val p = Parser(s)
            val v = p.expr()
            if (p.pos != s.length || v.isNaN() || v.isInfinite()) null else format(v)
        } catch (_: Exception) {
            null
        }
    }

    private fun format(v: Double): String =
        if (v == Math.floor(v) && kotlin.math.abs(v) < 1e15) v.toLong().toString()
        else "%.8f".format(Locale.ROOT, v).trimEnd('0').trimEnd('.')

    private class Parser(val s: String) {
        var pos = 0
        private fun peek() = if (pos < s.length) s[pos] else '\u0000'

        fun expr(): Double {
            var v = term()
            while (true) {
                when (peek()) {
                    '+' -> { pos++; v += term() }
                    '-' -> { pos++; v -= term() }
                    else -> return v
                }
            }
        }

        private fun term(): Double {
            var v = power()
            while (true) {
                when (peek()) {
                    '*' -> { pos++; v *= power() }
                    '/' -> { pos++; v /= power() }
                    '%' -> { pos++; v %= power() }
                    else -> return v
                }
            }
        }

        private fun power(): Double {
            val b = unary()
            if (peek() == '^') { pos++; return Math.pow(b, power()) }
            return b
        }

        private fun unary(): Double {
            if (peek() == '-') { pos++; return -unary() }
            if (peek() == '+') { pos++; return unary() }
            return atom()
        }

        private fun atom(): Double {
            if (peek() == '(') {
                pos++
                val v = expr()
                if (peek() != ')') throw IllegalArgumentException()
                pos++
                return v
            }
            val start = pos
            while (peek().isDigit() || peek() == '.') pos++
            if (start == pos) throw IllegalArgumentException()
            return s.substring(start, pos).toDouble()
        }
    }
}
