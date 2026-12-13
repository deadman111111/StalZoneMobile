package com.example.stalzonemobile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.stalzonemobile.ui.components.ActionButton
import com.example.stalzonemobile.ui.components.Avatar
import com.example.stalzonemobile.ui.components.BadgeKind
import com.example.stalzonemobile.ui.components.ChoiceChip
import com.example.stalzonemobile.ui.components.EntryCard
import com.example.stalzonemobile.ui.components.InfoBadge
import com.example.stalzonemobile.ui.components.LabeledField
import com.example.stalzonemobile.ui.components.StatTile
import com.example.stalzonemobile.ui.theme.Dimensions
import com.example.stalzonemobile.ui.theme.StalZoneMobileTheme
import org.junit.Rule
import org.junit.Test

/** Проверки общих компонентов в обеих темах. */
class ComponentsTest {
    @get:Rule
    val compose = createComposeRule()

    /** Проверяет ввод, выбор чипа и доступность кнопки в светлой теме. */
    @Test
    fun lightComponents() = checkComponents(false)

    /** Проверяет те же состояния в тёмной теме. */
    @Test
    fun darkComponents() = checkComponents(true)

    private fun checkComponents(dark: Boolean) {
        compose.setContent {
            var selected by remember { mutableStateOf(false) }
            StalZoneMobileTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(Dimensions.normal), verticalArrangement = Arrangement.spacedBy(Dimensions.medium)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Dimensions.small)) {
                            ActionButton("Повторить", {}, icon = R.drawable.ic_refresh)
                            ActionButton("Недоступна", {}, enabled = false)
                        }
                        LabeledField(rememberTextFieldState(), "Ник игрока", placeholder = "Введите ник")
                        LabeledField(rememberTextFieldState("Strelok 77!"), "Ник игрока", error = "Только латиница, цифры и «_»")
                        ChoiceChip("Все", selected, { selected = !selected })
                        EntryCard("Strelok_77", "Игрок · клан «Рассвет»", {}) { Avatar("S") }
                        StatTile("Убийства", "4 812")
                        InfoBadge("3D", BadgeKind.Success)
                    }
                }
            }
        }
        compose.onNodeWithText("Недоступна").assertIsNotEnabled()
        compose.onNodeWithText("Введите ник").assertIsDisplayed()
        compose.onNodeWithText("Все").performClick().assertIsSelected()
        compose.onNodeWithText("Только латиница, цифры и «_»").assertIsDisplayed()
        compose.captureScreen(if (dark) "components-dark" else "components-light")
        compose.onAllNodes(hasSetTextAction())[0].performTextInput("Ghost_RU")
        compose.onNodeWithText("Ghost_RU").assertIsDisplayed()
    }
}
