package io.github.vedantjoshi23.kairos.detekt

import io.gitlab.arturbosch.detekt.api.Config
import io.gitlab.arturbosch.detekt.api.RuleSet
import io.gitlab.arturbosch.detekt.api.RuleSetProvider

/** The `kairos` rule set: project rules that the default detekt rules do not cover. */
class KairosRuleSetProvider : RuleSetProvider {
    override val ruleSetId: String = "kairos"

    override fun instance(config: Config): RuleSet = RuleSet(ruleSetId, listOf(LocationInterpolation(config)))
}
