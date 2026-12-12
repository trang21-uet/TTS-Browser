package com.trangnx.ttsbrowser.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.trangnx.ttsbrowser.R
import com.trangnx.ttsbrowser.data.settings.SpeechSettings
import com.trangnx.ttsbrowser.ui.common.AppButton
import com.trangnx.ttsbrowser.ui.common.AppCard
import com.trangnx.ttsbrowser.ui.common.ButtonVariant
import com.trangnx.ttsbrowser.ui.common.InfoRow
import com.trangnx.ttsbrowser.ui.common.InfoTable
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerSize
import com.trangnx.ttsbrowser.ui.theme.InlineSpinnerStroke
import com.trangnx.ttsbrowser.ui.theme.Spacing

/** Gateway address, the Connect / Ghép nối lại button, and the pairing code while it waits. */
@Composable
internal fun ServerFields(
    settings: SpeechSettings,
    connection: ConnectionState,
    enabled: Boolean,
    onConnect: () -> Unit,
    onCancel: () -> Unit,
) {
    val paired = settings.vieneuServer.token.isNotBlank()
    Column(Modifier.padding(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        InfoTable(
            listOf(
                InfoRow(
                    stringResource(R.string.vieneu_server_address),
                    settings.vieneuServer.baseUrl.removePrefix("https://").trimEnd('/'),
                ),
            ),
        )
        when (connection) {
            is ConnectionState.Pairing -> PairingCodeCard(connection.code, onCancel)
            ConnectionState.Checking -> LinearProgressIndicator(Modifier.fillMaxWidth())
            ConnectionState.Idle -> if (paired) StatusText(stringResource(R.string.vieneu_pair_saved))
            is ConnectionState.Connected -> ConnectedPill(stringResource(R.string.vieneu_connected, connection.backend))
            is ConnectionState.Failed -> StatusText(connection.message.text(), isError = true)
        }
        val busy = connection == ConnectionState.Checking || connection is ConnectionState.Pairing
        if (!busy && paired) {
            AppButton(
                stringResource(R.string.vieneu_pair_again),
                onClick = onConnect,
                variant = ButtonVariant.Text,
                enabled = enabled,
            )
        } else if (!busy) {
            AppButton(
                stringResource(R.string.vieneu_pair_connect),
                onClick = onConnect,
                modifier = Modifier.fillMaxWidth(),
                enabled = enabled,
            )
        }
    }
}

/** The 6-digit code to compare with the gateway manager, while the PC has not answered yet. */
@Composable
private fun PairingCodeCard(code: String, onCancel: () -> Unit) {
    val shown = formatPairCode(code)
    AppCard(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.vieneu_pair_code_label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            shown,
            // Read digit by digit, not as "one hundred twenty-three".
            modifier = Modifier.padding(vertical = Spacing.xs).semantics { contentDescription = code.toList().joinToString(" ") },
            style = MaterialTheme.typography.headlineMedium,
        )
        StatusText(stringResource(R.string.vieneu_pair_code_hint))
        Row(Modifier.fillMaxWidth().padding(top = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(InlineSpinnerSize), strokeWidth = InlineSpinnerStroke)
            Box(Modifier.weight(1f))
            AppButton(stringResource(R.string.vieneu_pair_cancel), onClick = onCancel, variant = ButtonVariant.Secondary)
        }
    }
}

/** Connection OK: a small tinted label with a green tick. */
@Composable
private fun ConnectedPill(text: String) {
    Surface(shape = MaterialTheme.shapes.extraSmall, color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(
            Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}
