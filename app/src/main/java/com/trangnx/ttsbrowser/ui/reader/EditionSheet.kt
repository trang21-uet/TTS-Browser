package com.trangnx.ttsbrowser.ui.reader

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.RadioButtonChecked
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.repo.StoryEditions
import com.trangnx.ttsbrowser.extraction.Edition
import com.trangnx.ttsbrowser.ui.common.OptionsSheet
import com.trangnx.ttsbrowser.ui.common.OptionsSheetRow

/** "Phiên bản": the editions the story's site offers, the one being read marked. A tap opens the chapter in it. */
@Composable
internal fun EditionSheet(editions: StoryEditions, onChoose: (Edition) -> Unit, onDismiss: () -> Unit) {
    OptionsSheet(stringResource(R.string.reader_edition), onDismiss) {
        for (edition in editions.known) {
            val icon = if (edition.path == editions.current) Icons.Outlined.RadioButtonChecked else Icons.Outlined.RadioButtonUnchecked
            OptionsSheetRow(edition.label, icon) {
                onDismiss()
                onChoose(edition)
            }
        }
    }
}
