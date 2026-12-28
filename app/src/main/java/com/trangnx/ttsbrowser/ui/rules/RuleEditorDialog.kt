package com.trangnx.ttsbrowser.ui.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ContentFilter
import com.trangnx.ttsbrowser.extraction.ContentRule
import com.trangnx.ttsbrowser.extraction.RuleKind
import com.trangnx.ttsbrowser.extraction.RuleScope
import com.trangnx.ttsbrowser.ui.browser.message
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.AppTextField
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.common.FullScreenDialog
import com.trangnx.ttsbrowser.ui.common.MenuField
import com.trangnx.ttsbrowser.ui.common.MenuGroup
import com.trangnx.ttsbrowser.ui.common.MenuOption
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** Paragraphs shown of a preview: enough to see whether the rule does what was meant. */
private const val PREVIEW_PARAGRAPHS = 5

private val textKinds = listOf(RuleKind.Phrase, RuleKind.Paragraph, RuleKind.Regex)
private val pageKinds = listOf(RuleKind.Exclude, RuleKind.Region)

/** Adds a rule, or edits [rule], with what it does to the open [chapter] shown before saving. */
@Composable
internal fun RuleEditorDialog(viewModel: ContentRulesViewModel, chapter: Chapter, rule: ContentRule?, onClose: () -> Unit) {
    var kind by rememberSaveable { mutableStateOf(rule?.kind ?: RuleKind.Phrase) }
    var value by rememberSaveable { mutableStateOf(rule?.value.orEmpty()) }
    var scope by rememberSaveable { mutableStateOf(rule?.scope ?: RuleScope.Story) }
    val preview by viewModel.preview.collectAsStateWithLifecycle()
    DisposableEffect(viewModel) { onDispose { viewModel.clearPreview() } }
    val badRegex = kind == RuleKind.Regex && value.isNotBlank() && !ContentFilter.isValidRegex(value)
    val usable = value.isNotBlank() && !badRegex
    FullScreenDialog(
        title = stringResource(if (rule == null) R.string.rules_add else R.string.rules_edit),
        closeLabel = stringResource(R.string.action_close),
        onClose = onClose,
        actions = {
            // One row: with the keyboard open in landscape, two would leave no room for the field.
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (kind.onPage) {
                    AppButton(
                        stringResource(R.string.rules_try),
                        { viewModel.tryPageRule(chapter.url, kind, value.trim(), rule) },
                        Modifier.weight(1f),
                        variant = ButtonVariant.Secondary,
                        enabled = usable,
                        loading = preview == PagePreview.Loading,
                    )
                }
                AppButton(
                    stringResource(R.string.rules_save),
                    {
                        viewModel.save(chapter.url, scope, kind, value, replaces = rule)
                        onClose()
                    },
                    Modifier.weight(1f),
                    enabled = usable,
                )
            }
        },
    ) {
        MenuField(
            label = stringResource(R.string.rules_kind),
            selected = optionOf(kind),
            groups = listOf(
                MenuGroup(stringResource(R.string.rules_group_text), textKinds.map { optionOf(it) }),
                MenuGroup(stringResource(R.string.rules_group_page), pageKinds.map { optionOf(it) }),
            ),
            onSelect = {
                kind = RuleKind.valueOf(it.key)
                viewModel.clearPreview()
            },
        )
        AppTextField(
            value = value,
            onValueChange = {
                value = it
                viewModel.clearPreview()
            },
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(if (kind.onPage) R.string.rules_value_selector else R.string.rules_value_text),
            placeholder = stringResource(kind.example),
            error = if (badRegex) stringResource(R.string.rules_bad_regex) else null,
            singleLine = false,
        )
        RuleScopeChips(scope, { scope = it })
        if (kind.onPage) PageRulePreview(preview, chapter) else if (usable) TextRulePreview(chapter, kind, value)
    }
}

@Composable
private fun optionOf(kind: RuleKind) = MenuOption(kind.name, stringResource(kind.label))

private val RuleKind.example: Int
    get() = when (this) {
        RuleKind.Region -> R.string.rules_example_region
        RuleKind.Exclude -> R.string.rules_example_exclude
        RuleKind.Regex -> R.string.rules_example_regex
        else -> R.string.rules_example_phrase
    }

@Composable
private fun TextRulePreview(chapter: Chapter, kind: RuleKind, value: String) {
    val matches = remember(chapter, kind, value) { ContentFilter.matches(chapter, kind, value) }
    PreviewList(stringResource(R.string.rules_matches, matches.size), matches.map { chapter.paragraphs[it] })
}

/** What the page gives with the rule, next to what [chapter] was read with. */
@Composable
private fun PageRulePreview(preview: PagePreview?, chapter: Chapter) {
    when (preview) {
        null, PagePreview.Loading -> PreviewNote(stringResource(R.string.rules_try_hint))
        is PagePreview.Failed -> PreviewNote(stringResource(preview.reason.message), isError = true)
        is PagePreview.Read -> {
            val left = preview.chapter.paragraphs
            if (preview.regionMissed) PreviewNote(stringResource(R.string.rules_try_missed), isError = true)
            PreviewList(stringResource(R.string.rules_try_removed, (chapter.paragraphs - left.toSet()).size), chapter.paragraphs - left.toSet())
            PreviewList(stringResource(R.string.rules_try_left, left.size), left)
        }
    }
}

@Composable
private fun PreviewList(title: String, paragraphs: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        paragraphs.take(PREVIEW_PARAGRAPHS).forEach { RuleExcerpt(it) }
        val more = paragraphs.size - PREVIEW_PARAGRAPHS
        if (more > 0) PreviewNote(stringResource(R.string.rules_more, more))
    }
}

@Composable
private fun PreviewNote(text: String, isError: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
