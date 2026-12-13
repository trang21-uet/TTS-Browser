package com.trangnx.ttsbrowser.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.trangnx.ttsbrowser.ui.theme.Spacing

/**
 * Primary: the one main action of a screen (earth-brown fill). Tonal: a strong but secondary action,
 * such as the floating "Đọc" pill. Secondary: outlined alternative next to a primary. Text: low-key
 * actions in dialogs, banners and rows. Destructive: the confirm button of a delete dialog (error
 * fill), next to a Text "Giữ lại".
 */
enum class ButtonVariant { Primary, Tonal, Secondary, Text, Destructive }

/**
 * The app's button. Every variant is a full pill with the label in Be Vietnam Pro. [loading] keeps
 * the button's size, shows a spinner in place of the content and ignores taps, so a pending save
 * cannot be sent twice.
 */
@Composable
fun AppButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ButtonVariant = ButtonVariant.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    val tap = { if (!loading) onClick() }
    val padding = if (icon == null) ButtonDefaults.ContentPadding else ButtonDefaults.ButtonWithIconContentPadding
    val content: @Composable () -> Unit = { ButtonContent(text, icon, loading) }
    when (variant) {
        ButtonVariant.Primary -> Button(tap, modifier, enabled, contentPadding = padding) { content() }
        ButtonVariant.Tonal -> FilledTonalButton(tap, modifier, enabled, contentPadding = padding) { content() }
        // Ink on paper with a hairline, so the one brown Primary stays the only accent.
        ButtonVariant.Secondary -> OutlinedButton(
            tap, modifier, enabled,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            contentPadding = padding,
        ) { content() }
        ButtonVariant.Text -> TextButton(tap, modifier, enabled, contentPadding = textPadding(icon)) { content() }
        ButtonVariant.Destructive -> Button(
            tap, modifier, enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
            ),
            contentPadding = padding,
        ) { content() }
    }
}

private fun textPadding(icon: ImageVector?): PaddingValues =
    if (icon == null) ButtonDefaults.TextButtonContentPadding else ButtonDefaults.TextButtonWithIconContentPadding

@Composable
private fun ButtonContent(text: String, icon: ImageVector?, loading: Boolean) {
    Box(contentAlignment = Alignment.Center) {
        // The label stays laid out (just invisible) while loading so the button does not change width.
        Row(
            Modifier.alpha(if (loading) 0f else 1f),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
            Text(text)
        }
        if (loading) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
    }
}
