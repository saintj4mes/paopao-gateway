package com.vernu.sms.ui.onboarding.screens

import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.repeatOnLifecycle
import com.vernu.sms.helpers.DeviceLink
import com.vernu.sms.ui.onboarding.PairingQrBitmap
import com.vernu.sms.ui.onboarding.SignInPhase
import com.vernu.sms.ui.onboarding.SignInState
import com.vernu.sms.ui.onboarding.SignInViewModel
import com.vernu.sms.ui.onboarding.TRY_AGAIN
import com.vernu.sms.ui.theme.Orange600
import com.vernu.sms.ui.theme.StatusColors
import kotlinx.coroutines.delay

@Composable
fun SignInScreen(
    viewModel: SignInViewModel,
    // Called when no sign-in is in progress: after Cancel, when sign-in cannot be used, or when the
    // screen was restored after Android stopped the app. The flag is true in the last case.
    onLeave: (startedWithoutSignIn: Boolean) -> Unit,
    onContinue: (deviceId: String, deviceName: String) -> Unit
) {
    val state by viewModel.state.collectAsState()

    // Asks the server only while this screen can be seen
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setVisible(true)
                Lifecycle.Event.ON_STOP -> viewModel.setVisible(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.setVisible(false)
        }
    }

    // A user who scans or types the code on a computer does not come back to a dark phone
    val view = LocalView.current
    val waiting = state.phase == SignInPhase.WAITING
    DisposableEffect(waiting) {
        view.keepScreenOn = waiting
        onDispose { view.keepScreenOn = false }
    }

    // A normal start always comes with a sign-in in progress
    val startedWithoutSignIn = remember { state.phase == SignInPhase.IDLE && state.keyFallback == null }
    LaunchedEffect(state.phase) {
        if (state.phase == SignInPhase.IDLE) onLeave(startedWithoutSignIn)
    }
    val onCancel = { viewModel.cancel() }

    val continueOn = {
        onContinue(state.deviceId.orEmpty(), state.deviceName.orEmpty())
    }
    BackHandler {
        when (state.phase) {
            SignInPhase.DONE -> continueOn()
            SignInPhase.FINISHING -> Unit
            else -> onCancel()
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
        ) {
            when (state.phase) {
                SignInPhase.IDLE, SignInPhase.CREATING -> Busy("Preparing pairing QR & code…")
                SignInPhase.FINISHING -> Busy("Connecting your phone to PaoPao Connect…")
                SignInPhase.WAITING -> Waiting(state, onCancel)
                SignInPhase.DONE -> Done(state = state, onContinue = continueOn)
                SignInPhase.FINISH_FAILED -> Problem(
                    message = state.message,
                    actionLabel = TRY_AGAIN,
                    onAction = { viewModel.finish() },
                    onCancel = onCancel
                )
                SignInPhase.ENDED -> Problem(
                    message = state.message,
                    actionLabel = state.actionLabel,
                    onAction = { viewModel.start() },
                    onCancel = onCancel
                )
            }
        }
    }
}

@Composable
private fun Busy(text: String?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 140.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        text?.let {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun Waiting(state: SignInState, onCancel: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.primaryContainer,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.QrCode2,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Pair with PaoPao Connect",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary
            )
        }
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = "Connect this phone",
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
        color = colors.onBackground
    )
    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "Open Branch Studio → Notifications in PaoPao Connect, then click Scan QR from phone or enter the 8-character code below.",
        style = MaterialTheme.typography.bodyMedium,
        color = colors.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(20.dp))
    CodeBox(state)
    Spacer(modifier = Modifier.height(20.dp))
    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
        Text("Cancel")
    }
}

// Pairing QR + 8-character fallback code, live pulse, and server countdown.
@Composable
private fun CodeBox(state: SignInState) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val qrBitmap = remember(state.displayCode) {
        PairingQrBitmap.generate(state.displayCode, sizePx = 420)
    }
    val endsAt = state.codeEndsAtElapsedMs
    var nowMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    if (endsAt != null) {
        LaunchedEffect(endsAt, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    nowMs = SystemClock.elapsedRealtime()
                    delay(DeviceLink.nextTickMs(endsAt - nowMs) ?: break)
                }
            }
        }
    }
    val seconds = endsAt?.let { DeviceLink.countdownSeconds(it, nowMs) }?.takeIf { it > 0 }
    val warning = if (colors.background.luminance() > 0.5f) Orange600 else StatusColors.warning
    val shape = RoundedCornerShape(18.dp)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape),
        shape = shape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (qrBitmap != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 20.dp, start = 20.dp, end = 20.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Image(
                            bitmap = qrBitmap,
                            contentDescription = "Pairing QR code for ${state.displayCode}",
                            modifier = Modifier
                                .padding(10.dp)
                                .size(196.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Scan this QR in PaoPao Dashboard",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = colors.outlineVariant)
                    Text(
                        text = "OR ENTER 8-CHARACTER CODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp)
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = colors.outlineVariant)
                }
            }

            // The 8-character fallback code reads left to right in every language
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(
                        text = state.displayCode,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp,
                        color = colors.primary,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(state.displayCode))
                        Toast.makeText(context, "Pairing code copied", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copy pairing code",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(color = colors.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PulseDot()
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Waiting for approval in PaoPao Connect",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (seconds != null) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = DeviceLink.timeLeftText(seconds),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = if (DeviceLink.isTimeShort(seconds)) warning else colors.onSurfaceVariant,
                        modifier = Modifier.semantics { contentDescription = DeviceLink.timeLeftDescription(seconds) }
                    )
                }
            }
            if (endsAt != null && seconds != null) {
                val fraction = DeviceLink.timeLeftFraction(endsAt - nowMs, state.codeTotalMs)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(colors.surfaceVariant)
                        .clearAndSetSemantics {}
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .background(colors.primary)
                    )
                }
            }
        }
    }
}

// A dot with a ring that grows and fades. Still when the phone turns animations off.
@Composable
private fun PulseDot() {
    val primary = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    val animate = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
    Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
        if (animate) {
            val pulse = rememberInfiniteTransition(label = "pulse")
            val progress by pulse.animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(durationMillis = 1800, easing = LinearOutSlowInEasing)),
                label = "ring"
            )
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        val scale = 0.4f + progress
                        scaleX = scale
                        scaleY = scale
                        alpha = 0.8f * (1f - progress)
                    }
                    .border(2.dp, primary, CircleShape)
            )
        }
        Box(
            modifier = Modifier
                .size(9.dp)
                .background(primary, CircleShape)
        )
    }
}

@Composable
private fun Done(state: SignInState, onContinue: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = state.accountLabel ?: "your PaoPao business"
    val name = state.deviceName.orEmpty()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(88.dp)
                .background(colors.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = colors.secondary,
                modifier = Modifier.size(52.dp)
            )
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = if (state.reconnected) "Reconnected to $label" else "Connected to $label",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (state.reconnected) "This phone is \"$name\" again."
            else "This phone now appears as \"$name\" in Branch Studio → Notifications.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text("Continue")
        }
    }
}

@Composable
private fun Problem(message: String?, actionLabel: String, onAction: () -> Unit, onCancel: () -> Unit) {
    Spacer(modifier = Modifier.height(64.dp))
    Text(
        text = message ?: DeviceLink.UNEXPECTED,
        style = MaterialTheme.typography.bodyLarge
    )
    Spacer(modifier = Modifier.height(32.dp))
    Button(
        onClick = onAction,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Text(actionLabel)
    }
    Spacer(modifier = Modifier.height(8.dp))
    TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
        Text("Cancel")
    }
}
