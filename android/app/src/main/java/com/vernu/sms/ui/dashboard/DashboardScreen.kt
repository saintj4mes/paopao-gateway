package com.vernu.sms.ui.dashboard

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.vernu.sms.R
import com.vernu.sms.dtos.SimInfoDTO
import com.vernu.sms.helpers.AppNotice
import com.vernu.sms.helpers.ChannelLinks
import com.vernu.sms.helpers.NoticeAction
import com.vernu.sms.helpers.NoticeLevel
import com.vernu.sms.helpers.SmsPermissionHelp
import com.vernu.sms.ui.components.GatewayFooter
import com.vernu.sms.ui.components.GatewayPanel
import com.vernu.sms.ui.components.GatewaySwitchRow
import com.vernu.sms.ui.components.PanelDivider
import com.vernu.sms.ui.components.RestrictedSettingsSteps
import com.vernu.sms.ui.onboarding.OnboardingActivity
import com.vernu.sms.ui.theme.StatusColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    onNavigateToHealth: () -> Unit = {},
    viewModel: DashboardViewModel = viewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    // A notice can expire while the app is in the background
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.loadBanners()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.userMessage) {
        state.userMessage?.let { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            viewModel.consumeUserMessage()
        }
    }

    val permissions = rememberPermissionBanners(false)

    fun openReconnect() = context.startActivity(OnboardingActivity.addApiKeyIntent(context))

    // The main frame already applies the navigation bar
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_app_logo),
                            contentDescription = null,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "PaoPao Gateway",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))
            val notices = state.notices
            // Emits nothing when no banner shows, so the screen stays as it was
            if (state.isApiKeyRejected || permissions.hasRed || notices.isNotEmpty() || permissions.hasAmber) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.isApiKeyRejected) {
                        DashboardBanner(
                            tone = BannerTone.WARNING,
                            title = "Phone disconnected",
                            lines = emptyList(),
                            actionLabel = "Reconnect",
                            onAction = { openReconnect() }
                        )
                    }
                    RedPermissionCard(permissions)
                    notices.forEach { notice ->
                        key(notice.id) {
                            NoticeBanner(
                                notice = notice,
                                onClose = { viewModel.closeNotice(notice.id) },
                                onOpenDeviceHealth = onNavigateToHealth
                            )
                        }
                    }
                    AmberPermissionCard(permissions)
                }
            }
            DeviceIdentityHeader(deviceName = state.deviceName)
            DeviceControlsPanel(
                state = state,
                needsAttention = permissions.hasRed || state.isApiKeyRejected,
                onToggle = { viewModel.toggleGateway(it) },
                onNavigateToHealth = onNavigateToHealth
            )
            if (state.availableSims.isNotEmpty()) {
                // Own gap, so the label sits close to its card
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SIM cards",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    SimCardsSection(sims = state.availableSims)
                }
            }
            Box(modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp)) {
                GatewayFooter()
            }
        }
    }
}

@Composable
private fun DeviceIdentityHeader(deviceName: String) {
    val model = "${Build.BRAND.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
    val name = deviceName.trim()
    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(name.ifEmpty { model }, style = MaterialTheme.typography.headlineMedium)
        if (name.isNotEmpty() && !name.equals(model, ignoreCase = true)) {
            Text(
                text = model,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DeviceControlsPanel(
    state: DashboardState,
    needsAttention: Boolean,
    onToggle: (Boolean) -> Unit,
    onNavigateToHealth: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val (label, accent) = when {
        !state.isGatewayEnabled -> "Paused" to colors.onSurfaceVariant
        state.availableSims.isEmpty() -> "No SIM detected" to colors.error
        needsAttention -> "Needs attention" to colors.error
        else -> "Ready to send" to colors.secondary
    }
    GatewayPanel {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(modifier = Modifier.size(3.dp, 24.dp).background(accent, RoundedCornerShape(2.dp)))
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
        PanelDivider()
        GatewaySwitchRow(
            title = "SMS gateway",
            checked = state.isGatewayEnabled,
            enabled = !state.isTogglingGateway,
            onCheckedChange = onToggle
        )
        PanelDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onNavigateToHealth)
                .heightIn(min = 56.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Device health",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = colors.onSurfaceVariant)
        }
    }
}

internal enum class BannerTone { ERROR, WARNING, NEUTRAL }

// The card style of the permission warning, in red, amber or neutral
@Composable
internal fun DashboardBanner(
    tone: BannerTone,
    title: String?,
    lines: List<String>,
    actionLabel: String?,
    onAction: () -> Unit,
    onClose: (() -> Unit)? = null,
    filledAction: Boolean = true,
    steps: Boolean = false,
    onOpenGuide: () -> Unit = {}
) {
    var stepsShown by rememberSaveable { mutableStateOf(false) }
    val surface = MaterialTheme.colorScheme.surface
    val accent = when (tone) {
        BannerTone.ERROR -> MaterialTheme.colorScheme.error
        BannerTone.WARNING -> StatusColors.warning
        BannerTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val content = MaterialTheme.colorScheme.onSurface
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (tone == BannerTone.NEUTRAL) Icons.Default.Info else Icons.Default.Warning,
                    contentDescription = when (tone) {
                        BannerTone.ERROR -> "Error"
                        BannerTone.WARNING -> "Warning"
                        BannerTone.NEUTRAL -> null
                    },
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                // With no title, the first line sits beside the icon
                Text(
                    text = title ?: lines.firstOrNull().orEmpty(),
                    style = if (title != null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodySmall,
                    fontWeight = if (title != null) FontWeight.SemiBold else null,
                    color = content,
                    modifier = Modifier.weight(1f)
                )
                if (onClose != null) {
                    // Takes 20 dp in the row; the touch target spreads to 48 dp around it
                    Box(modifier = Modifier.size(20.dp).wrapContentSize(unbounded = true)) {
                        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close",
                                tint = content,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
            (if (title != null) lines else lines.drop(1)).forEach { line ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodySmall,
                    color = content
                )
            }
            // Collapsed by default, so the card stays short
            if (steps && stepsShown) {
                Spacer(modifier = Modifier.height(8.dp))
                RestrictedSettingsSteps()
            }
            if (actionLabel != null && filledAction) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(actionLabel)
                }
            } else if (actionLabel != null) {
                Spacer(modifier = Modifier.height(4.dp))
                TextButton(onClick = onAction, contentPadding = PaddingValues(0.dp)) {
                    Text(actionLabel)
                }
            }
            if (steps) {
                Row {
                    TextButton(
                        onClick = { stepsShown = !stepsShown },
                        colors = ButtonDefaults.textButtonColors(contentColor = content)
                    ) {
                        Text(if (stepsShown) "Hide steps" else "Show steps")
                    }
                    if (stepsShown && ChannelLinks.smsPermissionGuide != null) {
                        TextButton(
                            onClick = onOpenGuide,
                            colors = ButtonDefaults.textButtonColors(contentColor = content)
                        ) {
                            Text("Show me with screenshots")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NoticeBanner(notice: AppNotice, onClose: () -> Unit, onOpenDeviceHealth: () -> Unit) {
    val context = LocalContext.current
    fun open(intent: Intent) = try {
        context.startActivity(intent)
    } catch (e: Exception) {
        Toast.makeText(context, "Could not open the link", Toast.LENGTH_SHORT).show()
    }
    DashboardBanner(
        tone = when (notice.level) {
            NoticeLevel.ERROR -> BannerTone.ERROR
            NoticeLevel.WARNING -> BannerTone.WARNING
            NoticeLevel.INFO -> BannerTone.NEUTRAL
        },
        title = notice.title,
        lines = listOf(notice.text),
        actionLabel = notice.actionLabel?.takeIf { notice.action != null },
        onAction = {
            when (val action = notice.action) {
                is NoticeAction.Web -> open(
                    Intent(Intent.ACTION_VIEW, Uri.parse(action.url)).addCategory(Intent.CATEGORY_BROWSABLE)
                )
                NoticeAction.DeviceHealth -> onOpenDeviceHealth()
                NoticeAction.AddApiKey -> open(OnboardingActivity.addApiKeyIntent(context))
                NoticeAction.BatterySettings -> try {
                    context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                } catch (e: Exception) {
                    // Some phones have no such screen, as on the Device health screen
                    SmsPermissionHelp.openAppSettings(context)
                }
                null -> Unit
            }
        },
        onClose = if (notice.dismissible) onClose else null,
        filledAction = false
    )
}

@Composable
private fun SimCardsSection(sims: List<SimInfoDTO>) {
    GatewayPanel {
        sims.forEachIndexed { index, sim ->
            if (index > 0) PanelDivider()
            val slotNumber = (sim.simSlotIndex ?: index) + 1
            val carrier = sim.carrierName?.takeIf { it.isNotBlank() }
                ?: sim.displayName?.takeIf { it.isNotBlank() }
                ?: "Philippine SIM"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = carrier,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "SIM $slotNumber",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
