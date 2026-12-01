package com.example.oftapp.ui.components

import android.app.DatePickerDialog
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.oftapp.util.FechaNacimientoUtils
import java.util.Calendar

@Composable
fun FechaNacimientoField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Fecha de nacimiento (*)"
) {
    val context = LocalContext.current
    OutlinedTextField(
        value = FechaNacimientoUtils.aFormatoVisible(value),
        onValueChange = {},
        readOnly = true,
        label = { Text(label) },
        supportingText = { Text("Selecciona la fecha en el calendario; la edad se calcula automáticamente.") },
        trailingIcon = {
            IconButton(
                onClick = {
                    val inicial = value.takeIf(String::isNotBlank)
                        ?.let(FechaNacimientoUtils::parsear)
                        ?: Calendar.getInstance().apply { add(Calendar.YEAR, -30) }
                    DatePickerDialog(
                        context,
                        { _, year, month, day ->
                            onValueChange(FechaNacimientoUtils.desdeComponentes(year, month, day))
                        },
                        inicial.get(Calendar.YEAR),
                        inicial.get(Calendar.MONTH),
                        inicial.get(Calendar.DAY_OF_MONTH)
                    ).apply {
                        datePicker.maxDate = System.currentTimeMillis()
                    }.show()
                }
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = "Elegir fecha de nacimiento",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        },
        singleLine = true,
        modifier = modifier
    )
}
