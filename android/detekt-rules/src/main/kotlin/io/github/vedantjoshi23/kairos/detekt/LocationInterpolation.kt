package io.github.vedantjoshi23.kairos.detekt

import io.gitlab.arturbosch.detekt.api.CodeSmell
import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.Debt
import io.gitlab.arturbosch.detekt.api.Entity
import io.gitlab.arturbosch.detekt.api.Issue
import io.gitlab.arturbosch.detekt.api.Rule
import io.gitlab.arturbosch.detekt.api.Severity
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtPostfixExpression
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtStringTemplateEntryWithExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.KtTreeVisitorVoid

/**
 * Flags location values that are interpolated into strings (CONST-CORE Law 5; STD-CODE
 * rule 5: exception and log messages never interpolate coordinates or location objects, so
 * they never reach logs or crash reports; rule 6: a custom rule flags string templates that
 * include location types).
 *
 * Reported:
 * - a string template entry (`"$x"`, `"${x.y}"`) whose value is a location anywhere in code;
 * - a location value passed to a log or exception sink in any other form: string
 *   concatenation, `String.format`/`.format` arguments, or `toString()` (Log.*, Timber.*,
 *   print/println, error/TODO, require/check messages, and Throwable constructors).
 *
 * A value is a location when, without type resolution (detekt runs on plain PSI here):
 * - it is a name whose nearest declaration in scope has a location type ([LOCATION_TYPES]);
 * - it is a name with no typed declaration in the file that reads as a location
 *   ([LOCATION_NAME]);
 * - it is a member access or call chain whose last member is a coordinate or location
 *   member ([LOCATION_MEMBERS]), e.g. `p.lat`, `fix.position`, `trip.destination`; or
 * - it constructs a location type, e.g. `LatLng(a, b)`.
 * A name whose nearest declaration has another type (e.g. `position: Int`) is not a location.
 */
class LocationInterpolation(config: Config = Config.empty) : Rule(config) {
    override val issue = Issue(
        id = "LocationInterpolation",
        severity = Severity.Security,
        description = "Coordinates and location objects never go into strings, logs or exception messages (Law 5; STD-CODE rules 5, 6).",
        debt = Debt.FIVE_MINS,
    )

    override fun visitStringTemplateExpression(expression: KtStringTemplateExpression) {
        super.visitStringTemplateExpression(expression)
        expression.entries.filterIsInstance<KtStringTemplateEntryWithExpression>().forEach { entry ->
            val value = entry.expression
            if (value != null && isLocation(value)) {
                report(CodeSmell(issue, Entity.from(entry), "Location value `${value.text}` is interpolated into a string (Law 5; STD-CODE rule 6)."))
            }
        }
    }

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val sink = sinkArguments(expression) ?: return
        for (argument in sink) {
            locationValues(argument).forEach { value ->
                report(CodeSmell(issue, Entity.from(value), "Location value `${value.text}` reaches a log or exception message (Law 5; STD-CODE rule 5)."))
            }
        }
    }

    /** The arguments of a log or exception call that end up in its message, or null if the call is no sink. */
    private fun sinkArguments(call: KtCallExpression): List<KtExpression>? {
        val name = call.calleeExpression?.text ?: return null
        val receiver = (call.parent as? KtQualifiedExpression)?.takeIf { it.selectorExpression == call }?.receiverExpression?.text
        val all = call.valueArguments.mapNotNull { it.getArgumentExpression() }
        return when {
            receiver != null && (receiver == "Log" || receiver.endsWith(".Log")) && name in LOG_LEVELS -> all
            receiver == "Timber" -> all
            receiver == null && name in PRINT_OR_ERROR -> all
            // The condition or value comes first; the message (often a trailing lambda) after it.
            receiver == null && name in LAZY_MESSAGE -> all.drop(1)
            // Message and cause only: a lambda argument is code, not message text.
            name.first().isUpperCase() && THROWABLE.matches(name) -> all.filter { it !is KtLambdaExpression }
            else -> null
        }
    }

    /** Location values inside [root], outside string templates (the template visitor reports those). */
    private fun locationValues(root: KtExpression): List<KtExpression> {
        val found = mutableListOf<KtExpression>()
        root.accept(object : KtTreeVisitorVoid() {
            override fun visitStringTemplateExpression(expression: KtStringTemplateExpression) = Unit

            // A nested lambda is code, not message text (a require/check message lambda is the root itself).
            override fun visitLambdaExpression(expression: KtLambdaExpression) {
                if (expression == root) super.visitLambdaExpression(expression)
            }

            override fun visitExpression(expression: KtExpression) {
                if (expression !is KtBinaryExpression && isLocation(expression)) {
                    found += expression
                } else {
                    super.visitExpression(expression)
                }
            }
        })
        return found
    }

    private fun isLocation(expression: KtExpression): Boolean = when (expression) {
        is KtParenthesizedExpression -> expression.expression?.let(::isLocation) ?: false
        is KtPostfixExpression -> expression.baseExpression?.let(::isLocation) ?: false
        is KtNameReferenceExpression -> isLocationName(expression, expression.getReferencedName())
        is KtQualifiedExpression -> when (val selector = expression.selectorExpression) {
            is KtNameReferenceExpression -> selector.getReferencedName() in LOCATION_MEMBERS
            // x.toString(), x.let { ... }: the value is x's.
            is KtCallExpression -> selector.calleeExpression?.text in PASS_THROUGH && isLocation(expression.receiverExpression)
            else -> false
        }
        // LatLng(a, b), Location(...): constructing a location value.
        is KtCallExpression -> expression.calleeExpression?.text in LOCATION_TYPES
        else -> false
    }

    /**
     * A name is a location when its nearest declaration in scope has a location type. With no
     * declaration in the file, or one without an explicit type, the name itself decides.
     */
    private fun isLocationName(at: KtNameReferenceExpression, name: String): Boolean {
        val type = declaredType(at, name)
        return if (type.isNullOrEmpty()) LOCATION_NAME.matches(name) else type in LOCATION_TYPES
    }

    companion object {
        /** Location value types: the kernel, the location api, the trip domain, Android and MapLibre. */
        val LOCATION_TYPES = setOf("LatLng", "LocationFixDto", "Fix", "Location", "GeoPoint", "LatLngBounds", "Point")

        /** Members whose value is a coordinate or a location object. */
        val LOCATION_MEMBERS = setOf("lat", "lon", "lng", "latitude", "longitude", "latLng", "position", "location", "destination", "fix", "lastFix")

        /** An undeclared name that reads as a location, e.g. `lat`, `latLng`, `lastFix`, `myLocation`. */
        val LOCATION_NAME = Regex("lat|lon|lng|latitude|longitude|latLng|location|fix|coords|position|destination|.*[a-z0-9](Location|LatLng|Fix|Position|Coords)")

        private val LOG_LEVELS = setOf("v", "d", "i", "w", "e", "wtf", "println")
        private val PRINT_OR_ERROR = setOf("print", "println", "error", "TODO")
        private val LAZY_MESSAGE = setOf("require", "check", "requireNotNull", "checkNotNull")
        private val PASS_THROUGH = setOf("toString", "let", "run", "also", "apply")
        private val THROWABLE = Regex("[A-Za-z]*(Exception|Error|Throwable)")
    }
}
