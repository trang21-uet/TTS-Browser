package com.trangnx.ttsbrowser.ui.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.extraction.RuleKind
import com.trangnx.ttsbrowser.extraction.RuleScope
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** Which chapters a content rule is for: this story's or the whole site's. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RuleScopeChips(selected: RuleScope, onSelect: (RuleScope) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        for (scope in RuleScope.entries) {
            FilterChip(selected = scope == selected, onClick = { onSelect(scope) }, label = { Text(stringResource(scope.label)) })
        }
    }
}

internal val RuleScope.label: Int
    get() = when (this) {
        RuleScope.Story -> R.string.rule_scope_story
        RuleScope.Site -> R.string.rule_scope_site
    }

internal val RuleKind.label: Int
    get() = when (this) {
        RuleKind.Region -> R.string.rule_kind_region
        RuleKind.Exclude -> R.string.rule_kind_exclude
        RuleKind.Paragraph -> R.string.rule_kind_paragraph
        RuleKind.Phrase -> R.string.rule_kind_phrase
        RuleKind.Regex -> R.string.rule_kind_regex
        RuleKind.KeepEnds -> R.string.rules_clean_ends
    }
