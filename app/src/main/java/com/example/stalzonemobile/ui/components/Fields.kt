package com.example.stalzonemobile.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.example.stalzonemobile.R
import com.example.stalzonemobile.ui.theme.Dimensions

@Composable
internal fun LabeledField(
    state: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
) {
    OutlinedTextField(
        state = state,
        labelPosition = TextFieldLabelPosition.Attached(alwaysMinimize = true),
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        trailingIcon =
            if (error != null) {
                { Symbol(R.drawable.ic_error) }
            } else {
                null
            },
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = MaterialTheme.shapes.small,
    )
}

@Composable
internal fun SearchField(
    query: String,
    onChange: (String) -> Unit,
    placeholder: String,
    onSearch: () -> Unit,
) {
    val palette = MaterialTheme.colorScheme
    OutlinedTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().heightIn(min = Dimensions.field),
        placeholder = { Text(placeholder) },
        leadingIcon = { Symbol(R.drawable.ic_search) },
        trailingIcon =
            if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { onChange("") }) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear_search))
                    }
                }
            } else {
                null
            },
        shape = CircleShape,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        colors =
            OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.surfaceContainerHigh,
                unfocusedContainerColor = palette.surfaceContainerHigh,
                unfocusedBorderColor = palette.surfaceContainerHigh,
            ),
    )
}

@Composable
internal fun ChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    @DrawableRes icon: Int? = null,
) {
    val leading = if (selected) R.drawable.ic_check else icon
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = leading?.let { { Symbol(it) } },
        shape = MaterialTheme.shapes.small,
    )
}

/** Назначение компактной метки. */
internal enum class BadgeKind { Price, Success, Neutral }

@Composable
internal fun InfoBadge(
    text: String,
    kind: BadgeKind,
) {
    val palette = MaterialTheme.colorScheme
    val (background, foreground) =
        when (kind) {
            BadgeKind.Price -> palette.primaryContainer to palette.onPrimaryContainer
            BadgeKind.Success -> palette.tertiaryContainer to palette.tertiary
            BadgeKind.Neutral -> palette.surfaceContainerHigh to palette.onSurface
        }
    Surface(shape = MaterialTheme.shapes.small, color = background, contentColor = foreground) {
        Text(text, Modifier.padding(horizontal = Dimensions.small, vertical = Dimensions.tiny), style = MaterialTheme.typography.labelSmall)
    }
}
