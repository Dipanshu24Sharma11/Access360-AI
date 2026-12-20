package com.access360.ai

/**
 * Small offline arithmetic helper. This is deliberately limited to basic arithmetic;
 * it is not a general-purpose AI model or a substitute for checking schoolwork.
 */
object QuestionSolver {
    fun solve(text: String): String? {
        val normalized = text
            .replace("×", "*").replace("x", "*").replace("÷", "/")
            .replace("−", "-").replace(",", "")
        val candidates = Regex("""[0-9().+*/%\-\s]{3,}""").findAll(normalized)
        for (candidate in candidates) {
            val expression = candidate.value.trim()
            if (!expression.any { it in "+*/%-" }) continue
            if (expression.length > 100) continue
            try {
                val value = ExpressionParser(expression).parse()
                if (value.isFinite()) {
                    val formatted = if (value % 1.0 == 0.0) value.toLong().toString()
                        else String.format(java.util.Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
                    return "$expression = $formatted"
                }
            } catch (_: Exception) { }
        }
        return null
    }

    private class ExpressionParser(private val source: String) {
        private var index = 0
        fun parse(): Double {
            val value = expression()
            skipSpaces()
            require(index == source.length)
            return value
        }
        private fun expression(): Double {
            var value = term()
            while (true) {
                skipSpaces()
                value = when {
                    take('+') -> value + term()
                    take('-') -> value - term()
                    else -> return value
                }
            }
        }
        private fun term(): Double {
            var value = factor()
            while (true) {
                skipSpaces()
                value = when {
                    take('*') -> value * factor()
                    take('/') -> value / factor()
                    take('%') -> value % factor()
                    else -> return value
                }
            }
        }
        private fun factor(): Double {
            skipSpaces()
            if (take('+')) return factor()
            if (take('-')) return -factor()
            if (take('(')) {
                val value = expression()
                skipSpaces()
                require(take(')'))
                return value
            }
            val start = index
            while (index < source.length && (source[index].isDigit() || source[index] == '.')) index++
            require(index > start)
            return source.substring(start, index).toDouble()
        }
        private fun take(char: Char): Boolean {
            if (index < source.length && source[index] == char) { index++; return true }
            return false
        }
        private fun skipSpaces() { while (index < source.length && source[index].isWhitespace()) index++ }
    }
}
