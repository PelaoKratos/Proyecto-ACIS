package com.example.proyecto_acis.ui.screens.cuenta

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.*

@Composable
internal fun CampoCuenta(etiqueta: String, valor: String, onCambio: (String) -> Unit,
    error: String? = null, enabled: Boolean = true, clave: Boolean = false,
    teclado: KeyboardType = KeyboardType.Text, ejemplo: String? = null) {
    var mostrar by remember { mutableStateOf(false) }
    OutlinedTextField(value = valor, onValueChange = onCambio, label = { Text(etiqueta) },
        modifier = Modifier.fillMaxWidth(), enabled = enabled, singleLine = true,
        isError = error != null, supportingText = { if (error != null) Text(error) else if (ejemplo != null) Text(ejemplo) },
        visualTransformation = if (clave && !mostrar) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (clave) KeyboardType.Password else teclado,
            capitalization = if (teclado == KeyboardType.Text && !clave) KeyboardCapitalization.Sentences else KeyboardCapitalization.None),
        trailingIcon = if (clave) { { TextButton(onClick = { mostrar = !mostrar }, enabled = enabled) { Text(if (mostrar) "Ocultar" else "Ver") } } } else null)
}
