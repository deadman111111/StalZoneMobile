package com.example.stalzonemobile.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.example.stalzonemobile.R
import com.example.stalzonemobile.ui.theme.Dimensions
import com.example.stalzonemobile.ui.theme.StalZoneMobileTheme

@Composable
private fun Samples(content: @Composable ColumnScope.() -> Unit) {
    StalZoneMobileTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.width(412.dp).padding(Dimensions.normal),
                verticalArrangement = Arrangement.spacedBy(Dimensions.small),
                content = content,
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun ControlsPreview() {
    Samples {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimensions.small)) {
            ActionButton("Основная", {})
            ActionButton("Повторить", {}, icon = R.drawable.ic_refresh)
            ActionButton("Тональная", {}, style = ButtonStyle.Tonal)
            ActionButton("С рамкой", {}, style = ButtonStyle.Outlined)
            ActionButton("Текстовая", {}, style = ButtonStyle.Text)
            ActionButton("Недоступна", {}, enabled = false)
            ActionButton("Удалить", {}, style = ButtonStyle.Delete)
        }
        SwitchOption("Включено", true, {})
        SwitchOption("Выключено", false, {})
        RadioOption("Выбрано", true, {})
        RadioOption("Не выбрано", false, {})
        PeriodSelector(listOf("7 дней", "30 дней"), 0, {})
        AddButton("Новая сборка", {})
    }
}

@PreviewLightDark
@Composable
private fun FieldsPreview() {
    Samples {
        LabeledField(rememberTextFieldState(), "Ник игрока", placeholder = "Введите ник")
        LabeledField(rememberTextFieldState("Strelok 77!"), "Ник игрока", error = "Только латиница, цифры и «_»")
        SearchField("", {}, "Игрок, клан или предмет", {})
        SearchField("Strelok", {}, "Игрок", {})
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimensions.small)) {
            ChoiceChip("Все", true, {})
            ChoiceChip("Броня", false, {})
            ChoiceChip("Ghost_RU", false, {}, R.drawable.ic_history)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimensions.small)) {
            InfoBadge("1 248 000 ₽", BadgeKind.Price)
            InfoBadge("3D", BadgeKind.Success)
            InfoBadge("Регион RU", BadgeKind.Neutral)
        }
    }
}

@PreviewLightDark
@Composable
private fun CardsPreview() {
    Samples {
        Text("Strelok_77", style = MaterialTheme.typography.headlineLarge)
        EntryCard("Strelok_77", "Игрок · клан «Рассвет»", {}) { Avatar("S") }
        Text("Статистика", style = MaterialTheme.typography.headlineSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(Dimensions.small)) {
            StatTile("Убийства", "4 812", Modifier.weight(1f))
            StatTile("Смерти", "2 105", Modifier.weight(1f))
        }
        ValueRow("Урон", "32")
        HorizontalDivider()
        ValueRow("Дальность", "70 м")
    }
}

private val sections =
    listOf(
        SectionItem("Главная", R.drawable.ic_home),
        SectionItem("Игроки", R.drawable.ic_person),
        SectionItem("Кланы", R.drawable.ic_groups),
        SectionItem("Предметы", R.drawable.ic_inventory_2),
        SectionItem("Сборки", R.drawable.ic_construction),
    )

@PreviewLightDark
@Composable
private fun PanelsPreview() {
    StalZoneMobileTheme {
        Column(Modifier.width(412.dp)) {
            TitleBar("Игроки")
            SectionBar(sections, 1, {}, vertical = false)
            Box(Modifier.height(480.dp)) {
                SectionBar(sections, 1, {}, vertical = true)
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun FeedbackPreview() {
    Samples {
        LoadingCard()
        LoadingIndicator()
        Notice(NoticeKind.Offline, "Нет интернета", "Повторить", {})
        Notice(NoticeKind.Error, "Сервер не отвечает", "Повторить", {})
        Notice(NoticeKind.Error, "Сервер не отвечает", "Повторить", {}, "Попробуйте через минуту.")
        Notice(NoticeKind.Empty, "Ничего не найдено", "Сбросить фильтры", {}, "Попробуйте другое название.")
        ActionMessage("Сборка удалена", "Отменить", {})
    }
}

@PreviewLightDark
@Composable
private fun DialogPreview() {
    Samples {
        Surface(
            modifier = Modifier.width(360.dp).align(Alignment.CenterHorizontally),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(Modifier.padding(Dimensions.section)) {
                Text("Удалить сборку?", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Сборка будет удалена.",
                    modifier = Modifier.padding(top = Dimensions.normal, bottom = Dimensions.section),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(
                    modifier = Modifier.align(Alignment.End),
                    horizontalArrangement = Arrangement.spacedBy(Dimensions.small),
                ) {
                    ActionButton("Отмена", {}, style = ButtonStyle.Text)
                    ActionButton("Удалить", {}, style = ButtonStyle.Delete)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@PreviewLightDark
@Composable
private fun SheetPreview() {
    StalZoneMobileTheme {
        Surface(
            modifier = Modifier.width(412.dp),
            shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = CornerSize(0.dp), bottomEnd = CornerSize(0.dp)),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column {
                BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
                Column(Modifier.fillMaxWidth().padding(Dimensions.normal)) {
                    Text("Период", style = MaterialTheme.typography.titleLarge)
                    RadioOption("7 дней", true, {})
                    RadioOption("30 дней", false, {})
                }
            }
        }
    }
}
