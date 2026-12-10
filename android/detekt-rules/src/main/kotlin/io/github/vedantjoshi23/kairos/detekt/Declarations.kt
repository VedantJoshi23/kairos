package io.github.vedantjoshi23.kairos.detekt

import org.jetbrains.kotlin.com.intellij.psi.PsiElement
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtFunction
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtProperty

/*
 * Scope-aware declared types without type resolution: enough for LocationInterpolation to
 * tell `position: Int` from `position: LatLng`.
 */

/** The simple type of [name]'s nearest declaration from [at]: null if none is found, "" if it has no explicit type. */
internal fun declaredType(at: PsiElement, name: String): String? {
    var node: PsiElement? = at.parent
    while (node != null) {
        declarationIn(node, name, at.textOffset)?.let { return it }
        node = node.parent
    }
    return null
}

private fun declarationIn(node: PsiElement, name: String, before: Int): String? = when (node) {
    is KtFunction -> node.valueParameters.firstOrNull { it.name == name }?.let(::typeOf)
    is KtBlockExpression -> node.statements.filterIsInstance<KtProperty>().lastOrNull { it.name == name && it.textOffset < before }?.let(::typeOf)
    is KtClassOrObject -> node.primaryConstructorParameters.firstOrNull { it.name == name }?.let(::typeOf)
        ?: node.body?.properties?.firstOrNull { it.name == name }?.let(::typeOf)
    is KtFile -> node.declarations.filterIsInstance<KtProperty>().firstOrNull { it.name == name }?.let(::typeOf)
    else -> null
}

private fun typeOf(parameter: KtParameter): String = parameter.typeReference?.text?.let(::simpleTypeName).orEmpty()

private fun typeOf(property: KtProperty): String = (property.typeReference?.text ?: constructedType(property.initializer))?.let(::simpleTypeName).orEmpty()

private fun constructedType(initializer: KtExpression?): String? = (initializer as? KtCallExpression)?.calleeExpression?.text?.takeIf { it.first().isUpperCase() }

private fun simpleTypeName(type: String): String = type.substringBefore('<').removeSuffix("?").trim().substringAfterLast('.')
