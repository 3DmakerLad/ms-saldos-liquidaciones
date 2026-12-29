package com.mssaldos.liquidaciones.ui.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mssaldos.liquidaciones.R
import com.mssaldos.liquidaciones.domain.model.FeedbackKind
import com.mssaldos.liquidaciones.domain.model.UiFeedback
import com.mssaldos.liquidaciones.ui.components.FeedbackBanner
import com.mssaldos.liquidaciones.ui.components.MsCard
import com.mssaldos.liquidaciones.ui.components.MsPrimaryButton
import com.mssaldos.liquidaciones.ui.components.SectionLabel
import com.mssaldos.liquidaciones.ui.components.msTextFieldColors
import com.mssaldos.liquidaciones.ui.theme.MsGoldLight
import com.mssaldos.liquidaciones.ui.theme.MsSpacing

/**
 * Pantalla de inicio de sesión (2 roles: Administrador / Empleado).
 * Funciona sin internet: valida contra la base local con contraseñas cifradas (PBKDF2).
 */
@Composable
fun LoginScreen(
    onLoggedIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LoginViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val notice by viewModel.notice.collectAsStateWithLifecycle()
    val textColors = msTextFieldColors()

    // Cuando el login es exitoso (o ya había sesión), el NavHost entra al Dashboard.
    LaunchedEffect(currentUser?.id) {
        if (currentUser != null) {
            viewModel.clearNotice()
            onLoggedIn()
        }
    }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = MsSpacing.xxl, vertical = MsSpacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(MsSpacing.md))

            // TODO: reemplazar logo_ms.png placeholder por el logo real (mismo nombre de archivo).
            Image(
                painter = painterResource(id = R.drawable.logo_ms),
                contentDescription = stringResource(id = R.string.app_name),
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(168.dp)
            )

            Spacer(modifier = Modifier.height(MsSpacing.md))

            Text(
                text = stringResource(id = R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(MsSpacing.xs))
            Text(
                text = "CONTROL DE INVENTARIO Y VENTAS",
                style = MaterialTheme.typography.labelSmall,
                color = MsGoldLight,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(MsSpacing.xxl))

            if (notice != null) {
                FeedbackBanner(
                    feedback = UiFeedback(notice.orEmpty(), FeedbackKind.INFO),
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { viewModel.clearNotice() }) {
                    Text(
                        text = "Cerrar aviso",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(MsSpacing.sm))
            }

            MsCard(modifier = Modifier.fillMaxWidth()) {
                SectionLabel(text = "Iniciar sesión")
                Spacer(modifier = Modifier.height(MsSpacing.md))

                OutlinedTextField(
                    value = state.username,
                    onValueChange = viewModel::onUsernameChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Usuario") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Person, contentDescription = null)
                    },
                    singleLine = true,
                    enabled = !state.loading,
                    colors = textColors,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Ascii,
                        imeAction = ImeAction.Next
                    )
                )

                Spacer(modifier = Modifier.height(MsSpacing.sm))

                OutlinedTextField(
                    value = state.password,
                    onValueChange = viewModel::onPasswordChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Contraseña") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Lock, contentDescription = null)
                    },
                    trailingIcon = {
                        IconButton(onClick = viewModel::togglePasswordVisibility) {
                            Icon(
                                imageVector = if (state.passwordVisible) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (state.passwordVisible) "Ocultar contraseña" else "Mostrar contraseña"
                            )
                        }
                    },
                    singleLine = true,
                    enabled = !state.loading,
                    colors = textColors,
                    visualTransformation = if (state.passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { viewModel.login() })
                )

                if (state.error != null) {
                    Spacer(modifier = Modifier.height(MsSpacing.sm))
                    Text(
                        text = state.error.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(MsSpacing.lg))

                MsPrimaryButton(
                    text = "Ingresar",
                    onClick = viewModel::login,
                    modifier = Modifier.fillMaxWidth(),
                    loading = state.loading,
                    enabled = !state.loading
                )
            }

            Spacer(modifier = Modifier.height(MsSpacing.lg))

            MsCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(MsSpacing.md)
            ) {
                SectionLabel(text = "Credenciales de prueba")
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Text(
                    text = "Administrador:  admin / admin123",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Empleado:  empleado / empleado123",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Text(
                    text = "Solo para probar la app. Cambia las contraseñas en Ajustes → Usuarios.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(MsSpacing.lg))

            Text(
                text = stringResource(id = R.string.app_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
