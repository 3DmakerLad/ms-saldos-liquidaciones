package com.mssaldos.liquidaciones.ui.components

import android.view.KeyEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mssaldos.liquidaciones.ui.theme.MsSpacing

/**
 * Campo de código pensado para las tres formas de lectura:
 *  - Cámara (el código llega desde [ScannerPanel] y se escribe en `value`).
 *  - Lector Bluetooth HID: se comporta como un teclado que escribe el código y envía Enter.
 *    El campo queda enfocado y el Enter físico dispara [onSubmit] sin dejar espacio al Enter.
 *  - Teclado manual: botón para confirmar.
 *
 * Si [autoFocus] es true, pide el foco al aparecer para que el lector Bluetooth funcione de inmediato.
 */
@Composable
fun CodeInputField(
    value: String,
    onValueChange: (String) -> Unit,
    onSubmit: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Código",
    placeholder: String = "Escanea, escribe o usa el lector Bluetooth",
    buttonText: String = "Agregar",
    enabled: Boolean = true,
    autoFocus: Boolean = false
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    fun submit() {
        val code = value.trim()
        if (enabled && code.isNotEmpty()) {
            onSubmit(code)
            runCatching { focusRequester.requestFocus() }
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
                    if (isEnter && event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                        submit()
                        true
                    } else {
                        isEnter
                    }
                },
            label = { Text(label) },
            placeholder = { Text(placeholder) },
            singleLine = true,
            enabled = enabled,
            colors = msTextFieldColors(),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { submit() })
        )
        MsPrimaryButton(
            text = buttonText,
            onClick = { submit() },
            enabled = enabled && value.isNotBlank()
        )
    }
}
