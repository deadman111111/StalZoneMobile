package com.example.stalzonemobile.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stalzonemobile.R
import com.example.stalzonemobile.ui.theme.Dimensions

@Composable
internal fun ConfirmationDialog(
    title: String,
    message: String,
    confirm: String,
    cancel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            ActionButton(confirm, onConfirm, style = if (destructive) ButtonStyle.Delete else ButtonStyle.Primary)
        },
        dismissButton = { ActionButton(cancel, onDismiss, style = ButtonStyle.Text) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActionSheet(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = CornerSize(0.dp), bottomEnd = CornerSize(0.dp)),
    ) {
        Column(Modifier.fillMaxWidth().padding(Dimensions.normal), content = content)
    }
}

@Composable
internal fun ActionMessage(
    message: String,
    action: String,
    onAction: () -> Unit,
) {
    Snackbar(
        action = {
            TextButton(
                onClick = onAction,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.inversePrimary),
            ) { Text(action) }
        },
    ) { Text(message, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
internal fun LoadingCard() {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            Modifier.fillMaxWidth().padding(Dimensions.normal),
            verticalArrangement = Arrangement.spacedBy(Dimensions.medium),
        ) {
            listOf(0.6f, 0.9f, 0.75f).forEach { fraction ->
                Spacer(
                    Modifier
                        .fillMaxWidth(fraction)
                        .height(Dimensions.normal)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.extraSmall),
                )
            }
        }
    }
}

@Composable
internal fun LoadingIndicator(modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimensions.normal),
    ) {
        CircularProgressIndicator(Modifier.size(Dimensions.large))
        LinearProgressIndicator(Modifier.weight(1f))
    }
}

/** Вид уведомления о состоянии данных. */
internal enum class NoticeKind(
    @get:DrawableRes val icon: Int,
) {
    Offline(R.drawable.ic_wifi_off),
    Error(R.drawable.ic_cloud_off),
    Empty(R.drawable.ic_search_off),
}

@Composable
internal fun Notice(
    kind: NoticeKind,
    message: String,
    action: String,
    onClick: () -> Unit,
    details: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val error = kind == NoticeKind.Error
    val panelColor = if (error) colors.errorContainer else colors.surfaceContainerHigh
    val foreground = if (error) colors.onErrorContainer else colors.onSurface
    if (details == null) {
        Surface(color = panelColor, contentColor = foreground, shape = MaterialTheme.shapes.medium) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = Dimensions.medium),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimensions.small),
            ) {
                Symbol(kind.icon)
                Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick, colors = ButtonDefaults.textButtonColors(contentColor = if (error) foreground else colors.primary)) {
                    Text(action)
                }
            }
        }
    } else {
        Column(
            Modifier.fillMaxWidth().padding(Dimensions.section),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimensions.medium),
        ) {
            Surface(shape = CircleShape, color = panelColor, contentColor = foreground) {
                Box(Modifier.size(Dimensions.navigation), contentAlignment = Alignment.Center) { Symbol(kind.icon) }
            }
            Text(message, style = MaterialTheme.typography.headlineSmall)
            Text(details, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            val empty = kind == NoticeKind.Empty
            ActionButton(
                action,
                onClick,
                style = if (empty) ButtonStyle.Tonal else ButtonStyle.Primary,
                icon = if (empty) null else R.drawable.ic_refresh,
            )
        }
    }
}
