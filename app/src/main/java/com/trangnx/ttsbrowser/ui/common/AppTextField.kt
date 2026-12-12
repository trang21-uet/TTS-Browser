package com.trangnx.ttsbrowser.ui.common

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import com.trangnx.ttsbrowser.ui.theme.FocusOutlineWidth

/**
 * Filled, borderless field on the highest paper tone (surfaceContainerHighest) with rounded corners,
 * so it still shows on dialogs and floating bars, which use surfaceContainerHigh. No underline: focus
 * shows as the brown cursor and label color.
 * [error] replaces [supportingText] and turns the field red; say what is wrong and how to fix it.
 * [isError] alone turns it red when the message is shown beside the field instead of under it.
 * [focusOutline] draws a 2 dp primary outline while focused, for a short field that stands alone
 * (the chapter count of the download sheet) where the cursor alone is easy to miss.
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    supportingText: String? = null,
    error: String? = null,
    isError: Boolean = error != null,
    focusOutline: Boolean = false,
    textStyle: TextStyle = LocalTextStyle.current,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val helper = error ?: supportingText
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val outline = when {
        !focusOutline || !focused -> Modifier
        isError -> Modifier.border(FocusOutlineWidth, MaterialTheme.colorScheme.error, MaterialTheme.shapes.small)
        else -> Modifier.border(FocusOutlineWidth, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small)
    }
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.then(outline),
        enabled = enabled,
        textStyle = textStyle,
        interactionSource = interaction,
        singleLine = singleLine,
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Placeholder(it, singleLine) } },
        supportingText = helper?.let { { Text(it) } },
        isError = isError,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        shape = MaterialTheme.shapes.small,
        colors = appTextFieldColors(),
    )
}

/**
 * Same field over a [TextFieldValue], for callers that control the selection (the address bar
 * selects the whole URL on focus so typing replaces it).
 */
@Composable
fun AppTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    TextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = true,
        placeholder = placeholder?.let { { Placeholder(it, singleLine = true) } },
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        shape = MaterialTheme.shapes.small,
        colors = appTextFieldColors(),
    )
}

/** A single-line field keeps its height: a long placeholder is cut with "…" instead of wrapping. */
@Composable
private fun Placeholder(text: String, singleLine: Boolean) {
    if (singleLine) Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) else Text(text)
}

@Composable
private fun appTextFieldColors(): TextFieldColors {
    val container = MaterialTheme.colorScheme.surfaceContainerHighest
    return TextFieldDefaults.colors(
        focusedContainerColor = container,
        unfocusedContainerColor = container,
        disabledContainerColor = container,
        errorContainerColor = MaterialTheme.colorScheme.errorContainer,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
    )
}
