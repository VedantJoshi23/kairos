package io.github.vedantjoshi23.kairos.detekt

import io.gitlab.arturbosch.detekt.test.lint
import kotlin.test.Test
import kotlin.test.assertEquals

class LocationInterpolationTest {
    private val rule = LocationInterpolation()

    private fun findings(body: String): List<Int> {
        val code = """
            package fx

            data class LatLng(val lat: Double, val lon: Double)
            data class Stop(val label: String, val position: LatLng)

            fun f(p: LatLng, s: Stop, position: Int, label: String) {
            $body
            }
        """.trimIndent()
        return rule.lint(code).map { it.location.source.line - 6 }
    }

    @Test fun flagsALocationObjectInATemplate() {
        assertEquals(listOf(1), findings("""android.util.Log.d("T", "at ${'$'}p")"""))
    }

    @Test fun flagsCoordinateMembersInATemplate() {
        assertEquals(listOf(1, 2), findings("val a = \"${'$'}{p.lat}\"\nval b = \"${'$'}{s.position}\""))
    }

    @Test fun flagsTheNonCompliantExampleOfStdCode() {
        // STD-CODE Examples: throw IllegalStateException("bad fix ${'$'}latLng")
        assertEquals(listOf(2), findings("val latLng = LatLng(1.0, 2.0)\nthrow IllegalStateException(\"bad fix ${'$'}latLng\")"))
    }

    @Test fun flagsConcatenationFormatAndToStringInLogsAndExceptions() {
        val body = listOf(
            """Log.w("T", "x " + p)""",
            """println(String.format("%f", p.lat))""",
            """require(true) { "x" + p.lon }""",
            """Log.i("T", p.toString())""",
            """throw IllegalArgumentException(LatLng(1.0, 2.0).toString())""",
            """Timber.d("%s", s.position)""",
        ).joinToString("\n")
        assertEquals(listOf(1, 2, 3, 4, 5, 6), findings(body))
    }

    @Test fun flagsUntypedNamesThatReadAsLocations() {
        assertEquals(listOf(1, 2), findings("val m = \"${'$'}lastFix\"\nval n = \"${'$'}{destination}\""))
    }

    @Test fun allowsValuesThatAreNotLocations() {
        val body = listOf(
            // position is declared as Int in this scope, label is a String member
            """val a = "Stop ${'$'}position ${'$'}{s.label} ${'$'}label"""",
            // formatting for display is not a log or an exception message
            """val b = "%.5f".format(p.lat)""",
            """android.util.Log.e("T", "failed: ${'$'}{label.length}")""",
            """require(p.lat in -90.0..90.0) { "latitude out of range" }""",
            // a lambda argument of a call named like an error is code, not message text
            """MapLoadError(error = null, onRetry = { println(label) }, card = { "${'$'}label" })""",
        ).joinToString("\n")
        assertEquals(emptyList(), findings(body))
    }

    @Test fun aNestedDeclarationShadowsTheParameter() {
        assertEquals(emptyList(), findings("listOf(1).forEach { position: Int -> println(\"${'$'}position\") }"))
        assertEquals(listOf(1), findings("listOf(p).forEach { q: LatLng -> println(\"${'$'}q\") }"))
    }
}
