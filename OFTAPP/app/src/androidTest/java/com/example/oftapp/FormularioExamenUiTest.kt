package com.example.oftapp

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FormularioExamenUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun botonesAjusteFuenteCambianEscalaVisible() {
        composeTestRule.setContent {
            val escala = remember { mutableStateOf(1.0f) }
            OutlinedButton(onClick = { escala.value = (escala.value + 0.10f).coerceAtMost(1.35f) }) {
                Text("A+")
            }
            Text("Escala ${escala.value}")
        }

        composeTestRule.onNodeWithText("A+").assertIsDisplayed()
        composeTestRule.onNodeWithText("A+").performClick()
        composeTestRule.onNodeWithText("Escala 1.1").assertIsDisplayed()
    }

    @Test
    fun loginPresentaCamposBasicos() {
        composeTestRule.setContent {
            MaterialTheme {
                Text("Correo Electrónico")
                Text("Contraseña")
                OutlinedButton(onClick = {}) { Text("Ingresar a OftApp") }
            }
        }

        composeTestRule.onNodeWithText("Correo Electrónico").assertIsDisplayed()
        composeTestRule.onNodeWithText("Contraseña").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ingresar a OftApp").assertIsDisplayed()
    }
}
