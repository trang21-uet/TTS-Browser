package com.trangnx.ttsbrowser.ui.rules

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.extraction.Chapter
import com.trangnx.ttsbrowser.extraction.ContentFilter
import com.trangnx.ttsbrowser.extraction.RuleKind
import com.trangnx.ttsbrowser.extraction.RuleScope
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.AppTextField
import com.trangnx.ttsbrowser.ui.settings.ChoiceRow
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** A phrase to start from: long paragraphs are recognized by their beginning. */
private const val PHRASE_LENGTH = 80

/** The user held [paragraph] of [chapter] in the reader: hide just that text, or every paragraph with a phrase of it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HideParagraphSheet(
    chapter: Chapter,
    paragraph: String,
    onHide: (RuleScope, RuleKind, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(RuleKind.Paragraph) }
    var phrase by rememberSaveable { mutableStateOf(paragraph.take(PHRASE_LENGTH).trim()) }
    var scope by rememberSaveable { mutableStateOf(RuleScope.Story) }
    val value = if (kind == RuleKind.Phrase) phrase else paragraph
    val matches = remember(chapter, kind, value) { ContentFilter.matches(chapter, kind, value) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MaterialTheme.shapes.large.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                .padding(start = Spacing.xl, end = Spacing.xl, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Text(
                stringResource(R.string.hide_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            RuleExcerpt(paragraph)
            Column {
                ChoiceRow(stringResource(R.string.hide_exact), null, kind == RuleKind.Paragraph, enabled = true) { kind = RuleKind.Paragraph }
                ChoiceRow(stringResource(R.string.hide_phrase), null, kind == RuleKind.Phrase, enabled = true) { kind = RuleKind.Phrase }
            }
            if (kind == RuleKind.Phrase) {
                AppTextField(
                    value = phrase,
                    onValueChange = { phrase = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.hide_phrase_label),
                    supportingText = stringResource(R.string.rules_matches, matches.size),
                    singleLine = false,
                )
            }
            RuleScopeChips(scope, { scope = it })
            AppButton(
                stringResource(R.string.hide_action),
                onClick = {
                    onDismiss()
                    onHide(scope, kind, value)
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = matches.isNotEmpty(),
            )
        }
    }
}
