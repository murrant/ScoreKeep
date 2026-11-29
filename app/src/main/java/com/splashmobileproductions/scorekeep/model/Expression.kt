package com.splashmobileproductions.scorekeep.model

/**
 * Evaluates simple integer arithmetic typed into a score field, such as "15+10+5" or "-3*5".
 * Supports + - * / and parentheses. Returns null if the text is not a valid expression.
 */
object Expression {

    fun evaluate(text: String): Int? {
        val s = text.replace(" ", "").replace('×', '*').replace('−', '-').replace('÷', '/')
        if (s.isEmpty()) return null
        return try {
            val parser = Parser(s)
            val value = parser.expression()
            if (parser.pos != s.length) null else value.toInt()
        } catch (_: RuntimeException) {
            null
        }
    }

    private class Parser(val s: String) {
        var pos = 0

        fun expression(): Long {
            var value = term()
            while (pos < s.length) {
                when (s[pos]) {
                    '+' -> { pos++; value += term() }
                    '-' -> { pos++; value -= term() }
                    else -> return value
                }
            }
            return value
        }

        fun term(): Long {
            var value = factor()
            while (pos < s.length) {
                when (s[pos]) {
                    '*' -> { pos++; value *= factor() }
                    '/' -> { pos++; value /= factor() }
                    else -> return value
                }
            }
            return value
        }

        fun factor(): Long {
            if (pos >= s.length) error("unexpected end")
            return when (val c = s[pos]) {
                '+' -> { pos++; factor() }
                '-' -> { pos++; -factor() }
                '(' -> {
                    pos++
                    val v = expression()
                    if (pos >= s.length || s[pos] != ')') error("missing )")
                    pos++
                    v
                }
                else -> {
                    if (!c.isDigit()) error("unexpected $c")
                    val start = pos
                    while (pos < s.length && s[pos].isDigit()) pos++
                    s.substring(start, pos).toLong()
                }
            }
        }
    }
}
