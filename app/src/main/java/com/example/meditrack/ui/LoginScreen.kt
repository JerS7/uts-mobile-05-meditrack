package com.example.meditrack.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.meditrack.R
import com.example.meditrack.auth.GoogleAuthOutcome
import com.example.meditrack.auth.GoogleSignInHelper
import com.example.meditrack.ui.theme.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Identity confirmation screen shown before entering MediTrack when no Google session is saved.
 * Once signed in, the session is stored locally so the user stays signed in offline.
 */
@Composable
fun LoginScreen(
    onSignedIn: (email: String, displayName: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val cancelledText = stringResource(R.string.login_cancelled)
    val unavailableText = stringResource(R.string.login_google_unavailable)

    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        busy = false
        when (val outcome = GoogleSignInHelper.parseAccountPickerResult(result.resultCode, result.data)) {
            is GoogleAuthOutcome.Success -> {
                errorMessage = null
                onSignedIn(outcome.email, outcome.displayName)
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
                        onSignedIn(outcome.email, outcome.displayName)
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

    Box(
        modifier = modifier.fillMaxSize().background(PageGradient).systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp)
                .testTag("login-screen"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            MedicalBanner {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier.size(68.dp)
                            .background(Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        CapsuleIcon(Mint, Modifier.size(42.dp))
                    }
                    Text(
                        stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        stringResource(R.string.home_app_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            SoftCard(padding = 24.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconBadge(MediTrackIcons.Person, Teal, TealContainer, 44.dp, 22.dp)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.login_title), style = MaterialTheme.typography.titleLarge)
                        Text(stringResource(R.string.login_subtitle), style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }

                Text(
                    stringResource(R.string.login_offline_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                OutlinedButton(
                    onClick = ::startGoogleSignIn,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("google-sign-in-button"),
                    shape = FieldShape,
                    border = BorderStroke(1.5.dp, TealLight),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color.White,
                        contentColor = TextPrimary,
                    ),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.2.dp, color = Teal)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.login_signing_in), style = MaterialTheme.typography.labelLarge)
                    } else {
                        GoogleGMark(Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            stringResource(R.string.login_with_google),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary,
                        )
                    }
                }

                if (errorMessage != null) {
                    Row(
                        Modifier.fillMaxWidth()
                            .background(MissedContainer.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SmallIcon(MediTrackIcons.Info, MissedRed, 16.dp)
                        Text(errorMessage!!, style = MaterialTheme.typography.bodySmall, color = MissedRed)
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth()
                    .background(TealContainer.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SmallIcon(MediTrackIcons.Shield, Teal, 20.dp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(R.string.home_disclaimer), style = MaterialTheme.typography.bodySmall, color = TealInk)
                    Text(stringResource(R.string.login_privacy_note), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun GoogleGMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.20f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        // Four-colour Google "G" ring + horizontal bar.
        drawArc(Color(0xFFEA4335), startAngle = -145f, sweepAngle = 105f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFFFBBC05), startAngle = 155f, sweepAngle = 60f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFF34A853), startAngle = 45f, sweepAngle = 110f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFF4285F4), startAngle = -5f, sweepAngle = 52f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, size.height * 0.50f),
            end = Offset(size.width - inset * 0.5f, size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Butt,
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LoginScreenPreview() {
    MediTrackTheme { LoginScreen(onSignedIn = { _, _ -> }) }
}
