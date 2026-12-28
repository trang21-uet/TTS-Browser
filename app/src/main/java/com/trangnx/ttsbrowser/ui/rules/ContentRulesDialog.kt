package com.trangnx.ttsbrowser.ui.rules

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ContentFilter
import com.trangnx.ttsbrowser.extraction.ContentRule
import com.trangnx.ttsbrowser.extraction.HiddenParagraph
import com.trangnx.ttsbrowser.extraction.RuleKind
import com.trangnx.ttsbrowser.extraction.RuleScope
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.common.CloseIcon
import com.trangnx.ttsbrowser.ui.common.FullScreenDialog
import com.trangnx.ttsbrowser.ui.settings.HintText
import com.trangnx.ttsbrowser.ui.settings.SettingsGroup
import com.trangnx.ttsbrowser.ui.settings.SwitchRow
import com.trangnx.ttsbrowser.ui.theme.MinRowHeight
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * "Lọc nội dung": the rules for the open [chapter], those of its story and of its site, and what they hide in
 * it. Tapping a rule edits it; [onPick] goes to the page to choose blocks there.
 */
@Composable
internal fun ContentRulesDialog(viewModel: ContentRulesViewModel, chapter: Chapter, onPick: () -> Unit, onClose: () -> Unit) {
    val flow = remember(viewModel, chapter.url) { viewModel.rulesFor(chapter.url) }
    val rules = flow.collectAsStateWithLifecycle(initialValue = null).value ?: return
    var editing by remember { mutableStateOf<ContentRule?>(null) }
    var adding by remember { mutableStateOf(false) }
    val hidden = remember(chapter, rules) { ContentFilter.hiddenIn(chapter, rules) }
    FullScreenDialog(
        title = stringResource(R.string.rules_title),
        closeLabel = stringResource(R.string.settings_back),
        onClose = onClose,
        closeIcon = CloseIcon.Back,
        actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                AppButton(stringResource(R.string.rules_pick), onPick, Modifier.weight(1f), variant = ButtonVariant.Secondary)
                AppButton(stringResource(R.string.rules_add), { adding = true }, Modifier.weight(1f))
            }
        },
    ) {
        SettingsGroup(title = null) {
            SwitchRow(
                stringResource(R.string.rules_clean_ends),
                stringResource(R.string.rules_clean_ends_hint),
                checked = rules.cleansEnds,
                enabled = true,
            ) { viewModel.setCleanEnds(chapter.url, it) }
        }
        val listed = rules.all.filter { it.kind != RuleKind.KeepEnds }
        for (scope in RuleScope.entries) {
            val inScope = listed.filter { it.scope == scope }
            if (scope == RuleScope.Site && inScope.isEmpty()) continue
            SettingsGroup(stringResource(scope.label)) {
                if (inScope.isEmpty()) HintText(stringResource(R.string.rules_empty), Modifier.padding(Spacing.sm))
                inScope.forEach { rule ->
                    RuleRow(rule, chapter, onEdit = { editing = rule }, onDelete = { viewModel.delete(chapter.url, rule) })
                }
            }
        }
        HiddenParagraphs(chapter, hidden)
    }
    val rule = editing
    if (adding || rule != null) {
        RuleEditorDialog(viewModel, chapter, rule) {
            adding = false
            editing = null
        }
    }
}

@Composable
private fun RuleRow(rule: ContentRule, chapter: Chapter, onEdit: () -> Unit, onDelete: () -> Unit) {
    val effect = if (rule.kind.onPage) {
        stringResource(R.string.rules_on_page)
    } else {
        stringResource(R.string.rules_matches, remember(rule, chapter) { ContentFilter.matches(chapter, rule.kind, rule.value).size })
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = MinRowHeight).clip(MaterialTheme.shapes.small).clickable(onClick = onEdit)
            .padding(start = Spacing.sm, top = Spacing.sm, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(rule.value, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(R.string.rules_row_detail, stringResource(rule.kind.label), effect),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, stringResource(R.string.rules_delete, rule.value)) }
    }
}

/** What the reader leaves out of this chapter and why, so a rule that takes too much is noticed. */
@Composable
private fun HiddenParagraphs(chapter: Chapter, hidden: List<HiddenParagraph>) {
    SettingsGroup(stringResource(R.string.rules_hidden_heading, hidden.size)) {
        Column(Modifier.padding(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            if (hidden.isEmpty()) HintText(stringResource(R.string.rules_hidden_none))
            hidden.forEach { (index, rule) ->
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    RuleExcerpt(chapter.paragraphs[index])
                    Text(
                        rule?.let { stringResource(R.string.rules_row_detail, stringResource(it.kind.label), it.value) }
                            ?: stringResource(R.string.rules_clean_ends),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
