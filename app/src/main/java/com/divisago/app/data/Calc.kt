package com.divisago.app.data

/**
 * Calculadora del conversor. Entiende + − × ÷ y %, con la semántica de las
 * calculadoras de bolsillo: "200 + 10%" = 220, "50%" = 0,5.
 * Internamente el punto es el separador decimal.
 */
object Calc {

    const val OPS = "+−×÷"

    sealed interface Result {
        data class Ok(val value: Double) : Result
        data class Err(val message: String) : Result
    }

    fun eval(expr: String): Result {
        if (expr.isBlank()) return Result.Ok(0.0)
        return try {
            val tokens = tokenize(expr.trimEnd { it in OPS })
            val p = Parser(tokens)
            val v = p.expression()
            when {
                v.isNaN() -> Result.Err("No es un número")
                v.isInfinite() -> Result.Err("¿Infinito?")
                else -> Result.Ok(v)
            }
        } catch (_: ArithmeticException) {
            Result.Err("No se puede dividir entre 0")
        } catch (_: Exception) {
            Result.Err("Expresión incorrecta")
        }
    }

    fun hasOperator(expr: String) = expr.drop(1).any { it in OPS }

    private sealed interface Tok {
        data class Num(val v: Double) : Tok
        data class Op(val c: Char) : Tok
        data object Pct : Tok
    }

    private fun tokenize(s: String): List<Tok> {
        val out = ArrayList<Tok>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isDigit() || c == '.' -> {
                    val start = i
                    while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                    out += Tok.Num(s.substring(start, i).let { if (it == ".") "0" else it }.toDouble())
                    continue
                }
                c in OPS || c == '-' -> out += Tok.Op(if (c == '-') '−' else c)
                c == '%' -> out += Tok.Pct
            }
            i++
        }
        return out
    }

    private class Parser(val t: List<Tok>) {
        var i = 0

        fun expression(): Double {
            var left = term()
            while (i < t.size) {
                val tk = t[i]
                if (tk !is Tok.Op || (tk.c != '+' && tk.c != '−')) break
                i++
                val (right, pct) = termWithPct()
                val r = if (pct) left * right / 100.0 else right
                left = if (tk.c == '+') left + r else left - r
            }
            if (i < t.size) throw IllegalArgumentException()
            return left
        }

        // Un término que puede acabar en % (para "a + b%").
        fun termWithPct(): Pair<Double, Boolean> {
            val start = i
            val v = factorRaw()
            if (i < t.size && t[i] is Tok.Pct && (i + 1 >= t.size || t[i + 1] is Tok.Op && ((t[i + 1] as Tok.Op).c == '+' || (t[i + 1] as Tok.Op).c == '−'))) {
                i++
                return v to true
            }
            i = start
            return term() to false
        }

        fun term(): Double {
            var left = factor()
            while (i < t.size) {
                val tk = t[i]
                if (tk !is Tok.Op || (tk.c != '×' && tk.c != '÷')) break
                i++
                val right = factor()
                left = if (tk.c == '×') left * right else {
                    if (right == 0.0) throw ArithmeticException()
                    left / right
                }
            }
            return left
        }

        fun factor(): Double {
            var v = factorRaw()
            while (i < t.size && t[i] is Tok.Pct) { v /= 100.0; i++ }
            return v
        }

        fun factorRaw(): Double {
            val tk = t.getOrNull(i) ?: throw IllegalArgumentException()
            return when (tk) {
                is Tok.Num -> { i++; tk.v }
                is Tok.Op -> if (tk.c == '−') { i++; -factorRaw() } else throw IllegalArgumentException()
                Tok.Pct -> throw IllegalArgumentException()
            }
        }
    }
}
