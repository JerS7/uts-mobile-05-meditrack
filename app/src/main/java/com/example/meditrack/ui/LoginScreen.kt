package com.example.meditrack.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.meditrack.R
import com.example.meditrack.auth.GoogleAuthOutcome
import com.example.meditrack.auth.GoogleSignInHelper
import com.example.meditrack.auth.LocalAuthOutcome
import com.example.meditrack.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(
    onGoogleSignedIn: (email: String, displayName: String?) -> Unit,
    onEmailSignIn: (email: String, password: String) -> LocalAuthOutcome = { _, _ -> LocalAuthOutcome.AccountNotFound },
    onEmailRegister: (email: String, password: String, displayName: String?) -> LocalAuthOutcome = { _, _, _ -> LocalAuthOutcome.InvalidEmail },
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()

    var isRegister by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val cancelledText = stringResource(R.string.login_cancelled)
    val unavailableText = stringResource(R.string.login_google_unavailable)
    val errInvalidEmail = stringResource(R.string.login_error_invalid_email)
    val errShortPassword = stringResource(R.string.login_error_short_password)
    val errEmailTaken = stringResource(R.string.login_error_email_taken)
    val errNotFound = stringResource(R.string.login_error_not_found)
    val errWrongPassword = stringResource(R.string.login_error_wrong_password)

    fun submitEmailAuth() {
        if (busy) return
        focus.clearFocus()
        val outcome = if (isRegister) {
            onEmailRegister(email, password, name.takeIf { it.isNotBlank() })
        } else {
            onEmailSignIn(email, password)
        }
        errorMessage = when (outcome) {
            is LocalAuthOutcome.Success -> null
            LocalAuthOutcome.InvalidEmail -> errInvalidEmail
            LocalAuthOutcome.PasswordTooShort -> errShortPassword
            LocalAuthOutcome.EmailAlreadyRegistered -> errEmailTaken
            LocalAuthOutcome.AccountNotFound -> errNotFound
            LocalAuthOutcome.WrongPassword -> errWrongPassword
        }
    }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        busy = false
        when (val outcome = GoogleSignInHelper.parseAccountPickerResult(result.resultCode, result.data)) {
            is GoogleAuthOutcome.Success -> {
                errorMessage = null
                onGoogleSignedIn(outcome.email, outcome.displayName)
            }
            else -> errorMessage = cancelledText
        }
    }

    fun launchAccountPicker() {
        try {
            accountPickerLauncher.launch(GoogleSignInHelper.createGoogleAccountPickerIntent())
        } catch (_: ActivityNotFoundException) {
            busy = false
            errorMessage = unavailableText
        } catch (_: Exception) {
            busy = false
            errorMessage = unavailableText
        }
    }

    fun startGoogleSignIn() {
        if (busy) return
        focus.clearFocus()
        errorMessage = null
        val activity = context.findActivity()
        if (activity == null) {
            errorMessage = unavailableText
            return
        }
        busy = true
        scope.launch {
            try {
                when (val outcome = GoogleSignInHelper.signInWithCredentialManager(activity)) {
                    is GoogleAuthOutcome.Success -> {
                        busy = false
                        onGoogleSignedIn(outcome.email, outcome.displayName)
                    }
                    GoogleAuthOutcome.Cancelled -> {
                        busy = false
                        errorMessage = cancelledText
                    }
                    GoogleAuthOutcome.UseSystemAccountPicker -> {
                        launchAccountPicker()
                    }
                }
            } catch (cancelled: CancellationException) {
                busy = false
                throw cancelled
            } catch (_: Exception) {
                launchAccountPicker()
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = CardSurface,
        unfocusedContainerColor = CardSurface,
        focusedBorderColor = Teal,
        unfocusedBorderColor = TrackBackground,
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PageGradient)
            .systemBarsPadding()
            .imePadding()
            .testTag("login-screen"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(72.dp)
                    .shadow(12.dp, RoundedCornerShape(22.dp), ambientColor = TealDeep.copy(alpha = 0.16f), spotColor = TealDeep.copy(alpha = 0.26f))
                    .background(BrandGradient, RoundedCornerShape(22.dp)),
                contentAlignment = Alignment.Center,
            ) {
                CapsuleIcon(WarmPeach, Modifier.size(42.dp), shell = CardSurface)
            }

            Spacer(Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 28.sp,
                    letterSpacing = (-0.5).sp,
                ),
                color = TextPrimary,
                modifier = Modifier.semantics { heading() },
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = stringResource(if (isRegister) R.string.register_subtitle else R.string.login_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (isRegister) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(50); errorMessage = null },
                        label = { Text(stringResource(R.string.field_login_name)) },
                        singleLine = true,
                        shape = FieldShape,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth().testTag("login-name-field"),
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; errorMessage = null },
                    label = { Text(stringResource(R.string.field_login_email)) },
                    singleLine = true,
                    shape = FieldShape,
                    colors = fieldColors,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("login-email-field"),
                )

                val toggleDesc = stringResource(if (showPassword) R.string.login_hide_password else R.string.login_show_password)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMessage = null },
                    label = { Text(stringResource(R.string.field_login_password)) },
                    singleLine = true,
                    shape = FieldShape,
                    colors = fieldColors,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(
                            onClick = { showPassword = !showPassword },
                            modifier = Modifier.semantics { contentDescription = toggleDesc },
                        ) {
                            SmallIcon(MediTrackIcons.Eye, if (showPassword) Teal else TextSecondary, 18.dp)
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { submitEmailAuth() }),
                    modifier = Modifier.fillMaxWidth().testTag("login-password-field"),
                )
            }

            AnimatedVisibility(
                visible = errorMessage != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140)),
            ) {
                Text(
                    text = errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MissedRed,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }

            Spacer(Modifier.height(18.dp))

            PrimaryButton(
                text = stringResource(if (isRegister) R.string.action_register_email else R.string.action_login_email),
                icon = null,
                enabled = !busy,
                onClick = ::submitEmailAuth,
                modifier = Modifier.fillMaxWidth().testTag("email-submit-button"),
            )

            TextButton(
                onClick = {
                    isRegister = !isRegister
                    errorMessage = null
                },
                enabled = !busy,
            ) {
                Text(
                    text = stringResource(if (isRegister) R.string.login_switch_to_signin else R.string.login_switch_to_register),
                    style = MaterialTheme.typography.labelLarge,
                    color = Teal,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HorizontalDivider(Modifier.weight(1f), color = TrackBackground)
                Text(
                    text = stringResource(R.string.login_or_divider),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
                HorizontalDivider(Modifier.weight(1f), color = TrackBackground)
            }

            Spacer(Modifier.height(6.dp))

            GoogleSignInButton(
                busy = busy,
                onClick = ::startGoogleSignIn,
            )
        }
    }
}

@Composable
private fun GoogleSignInButton(
    busy: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = !busy,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("google-sign-in-button"),
        shape = FieldShape,
        border = BorderStroke(1.dp, TrackBackground),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = CardSurface,
            contentColor = TextPrimary,
        ),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Teal)
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.login_signing_in),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
            )
        } else {
            Image(
                imageVector = rememberGoogleLogoVector(),
                contentDescription = null,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.login_with_google),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = TextPrimary,
            )
        }
    }
}

@Composable
private fun rememberGoogleLogoVector(): ImageVector = remember {
    ImageVector.Builder(
        name = "GoogleLogo",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(
            "M22.56 12.25c0-.78-.07-1.53-.2-2.25H12v4.26h5.92c-.26 1.37-1.04 2.53-2.21 3.31v2.77h3.57c2.08-1.92 3.28-4.74 3.28-8.09z",
        ).toNodes(),
        fill = SolidColor(Color(0xFF4285F4)),
    ).addPath(
        pathData = PathParser().parsePathString(
            "M12 23c2.97 0 5.46-.98 7.28-2.66l-3.57-2.77c-.98.66-2.23 1.06-3.71 1.06-2.86 0-5.29-1.93-6.16-4.53H2.18v2.84C3.99 20.53 7.7 23 12 23z",
        ).toNodes(),
        fill = SolidColor(Color(0xFF34A853)),
    ).addPath(
        pathData = PathParser().parsePathString(
            "M5.84 14.09c-.22-.66-.35-1.36-.35-2.09s.13-1.43.35-2.09V7.07H2.18C1.43 8.55 1 10.22 1 12s.43 3.45 1.18 4.93l2.85-2.22.81-.62z",
        ).toNodes(),
        fill = SolidColor(Color(0xFFFBBC05)),
    ).addPath(
        pathData = PathParser().parsePathString(
            "M12 5.38c1.62 0 3.06.56 4.21 1.64l3.15-3.15C17.45 2.09 14.97 1 12 1 7.7 1 3.99 3.47 2.18 7.07l3.66 2.84c.87-2.6 3.3-4.53 6.16-4.53z",
        ).toNodes(),
        fill = SolidColor(Color(0xFFEA4335)),
    ).build()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LoginScreenPreview() {
    MediTrackTheme { LoginScreen(onGoogleSignedIn = { _, _ -> }) }
}
