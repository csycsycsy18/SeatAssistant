package dev.csyverse.seatassistant.monitor

internal class JsonParseException(message: String) : Exception(message)

/** Small dependency-free strict JSON reader for testable parsing of the read-only API payloads. */
internal object SimpleJson {
    fun parse(text: String): Any? = Parser(text.removePrefix("\uFEFF")).parseDocument()

    private class Parser(private val source: String) {
        private var index = 0
        private var depth = 0

        fun parseDocument(): Any? {
            skipWhitespace()
            val value = parseValue()
            skipWhitespace()
            if (index != source.length) fail("Trailing content at index $index")
            return value
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            if (index >= source.length) fail("Unexpected end of input")
            return when (val ch = source[index]) {
                '{' -> nested { parseObject() }
                '[' -> nested { parseArray() }
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> fail("Unexpected character '$ch' at index $index")
            }
        }

        private fun nested(block: () -> Any?): Any? {
            depth += 1
            if (depth > MAX_DEPTH) fail("JSON nesting is too deep")
            try {
                return block()
            } finally {
                depth -= 1
            }
        }

        private fun parseObject(): Map<String, Any?> {
            expect('{')
            index += 1
            val result = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                index += 1
                return result
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"') fail("Expected string key at index $index")
                val key = parseString()
                skipWhitespace()
                expect(':')
                index += 1
                result[key] = parseValue()
                skipWhitespace()
                when (val separator = peek()) {
                    ',' -> {
                        index += 1
                        continue
                    }

                    '}' -> {
                        index += 1
                        return result
                    }

                    else -> fail("Expected ',' or '}' at index $index, got '$separator'")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            index += 1
            val result = ArrayList<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                index += 1
                return result
            }
            while (true) {
                result.add(parseValue())
                skipWhitespace()
                when (val separator = peek()) {
                    ',' -> {
                        index += 1
                        continue
                    }

                    ']' -> {
                        index += 1
                        return result
                    }

                    else -> fail("Expected ',' or ']' at index $index, got '$separator'")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            index += 1
            val builder = StringBuilder()
            while (index < source.length) {
                val ch = source[index++]
                when (ch) {
                    '"' -> return builder.toString()
                    '\\' -> {
                        if (index >= source.length) fail("Unfinished escape sequence")
                        when (val escaped = source[index++]) {
                            '"' -> builder.append('"')
                            '\\' -> builder.append('\\')
                            '/' -> builder.append('/')
                            'b' -> builder.append('\b')
                            'f' -> builder.append('\u000C')
                            'n' -> builder.append('\n')
                            'r' -> builder.append('\r')
                            't' -> builder.append('\t')
                            'u' -> {
                                if (index + 4 > source.length) fail("Unfinished unicode escape")
                                val hex = source.substring(index, index + 4)
                                val code = hex.toIntOrNull(16) ?: fail("Invalid unicode escape")
                                builder.append(code.toChar())
                                index += 4
                            }

                            else -> fail("Invalid escape '\\$escaped'")
                        }
                    }

                    else -> {
                        if (ch.code < 0x20) fail("Unescaped control character in string")
                        builder.append(ch)
                    }
                }
            }
            fail("Unterminated string")
        }

        private fun parseNumber(): Number {
            val start = index
            if (peek() == '-') index += 1
            if (peek() == '0') {
                index += 1
            } else {
                if (peek() !in '1'..'9') fail("Invalid number at index $index")
                while (peek() in '0'..'9') index += 1
            }
            if (peek() == '.') {
                index += 1
                if (peek() !in '0'..'9') fail("Invalid fractional number at index $index")
                while (peek() in '0'..'9') index += 1
            }
            if (peek() == 'e' || peek() == 'E') {
                index += 1
                if (peek() == '+' || peek() == '-') index += 1
                if (peek() !in '0'..'9') fail("Invalid exponent at index $index")
                while (peek() in '0'..'9') index += 1
            }
            val token = source.substring(start, index)
            return token.toLongOrNull() ?: token.toDoubleOrNull() ?: fail("Invalid number '$token'")
        }

        private fun parseLiteral(text: String, value: Any?): Any? {
            if (!source.startsWith(text, index)) fail("Invalid literal at index $index")
            index += text.length
            return value
        }

        private fun skipWhitespace() {
            while (index < source.length && source[index] in " \t\r\n") index += 1
        }

        private fun peek(): Char = if (index < source.length) source[index] else '\u0000'

        private fun expect(ch: Char) {
            if (peek() != ch) fail("Expected '$ch' at index $index")
        }

        private fun fail(message: String): Nothing = throw JsonParseException(message)
    }

    private const val MAX_DEPTH = 128
}
