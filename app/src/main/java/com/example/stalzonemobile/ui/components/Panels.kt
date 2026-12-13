package com.example.stalzonemobile.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.stalzonemobile.R
import com.example.stalzonemobile.ui.theme.Dimensions

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TitleBar(
    title: String,
    leading: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        navigationIcon = leading,
        actions = actions,
        expandedHeight = Dimensions.topBar,
    )
}

/** Подпись и значок раздела. */
internal data class SectionItem(
    val title: String,
    @get:DrawableRes val icon: Int,
)

@Composable
internal fun SectionBar(
    items: List<SectionItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    vertical: Boolean,
) {
    val palette = MaterialTheme.colorScheme
    if (vertical) {
        NavigationRail(containerColor = palette.surfaceContainer, modifier = Modifier.width(Dimensions.navigation)) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                items.forEachIndexed { index, item ->
                    NavigationRailItem(
                        selected = selected == index,
                        onClick = { onSelect(index) },
                        icon = { Symbol(item.icon) },
                        label = { Text(item.title, style = MaterialTheme.typography.labelLarge) },
                    )
                }
            }
        }
    } else {
        NavigationBar(containerColor = palette.surfaceContainer, modifier = Modifier.heightIn(min = Dimensions.navigation)) {
            items.forEachIndexed { index, item ->
                NavigationBarItem(
                    selected = selected == index,
                    onClick = { onSelect(index) },
                    icon = { Symbol(item.icon) },
                    label = { Text(item.title, style = MaterialTheme.typography.labelLarge) },
                )
            }
        }
    }
}

@Composable
internal fun EntryCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    image: @Composable () -> Unit,
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(Dimensions.normal),
            horizontalArrangement = Arrangement.spacedBy(Dimensions.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            image()
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Symbol(R.drawable.ic_chevron_right)
        }
    }
}

@Composable
internal fun Avatar(initial: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
        Box(Modifier.size(Dimensions.avatar), contentAlignment = Alignment.Center) {
            Text(initial, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
internal fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(modifier, shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(Dimensions.normal)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.displaySmall)
        }
    }
}

@Composable
internal fun ValueRow(
    label: String,
    value: String,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Dimensions.small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimensions.small),
    ) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}
