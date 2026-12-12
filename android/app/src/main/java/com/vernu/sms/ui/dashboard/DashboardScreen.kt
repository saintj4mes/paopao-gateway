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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                        Column {
                            Text(
                                text = "PaoPao Gateway",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "PaoPao Connect Store Bridge",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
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
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))
            val notices = state.notices
            // Emits nothing when no banner shows, so the screen stays as it was
            if (state.isApiKeyRejected || permissions.hasRed || notices.isNotEmpty() || permissions.hasAmber) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.isApiKeyRejected) {
                        DashboardBanner(
                            tone = BannerTone.WARNING,
                            title = "This device is disconnected",
                            lines = listOf("PaoPao Gateway can send messages after you reconnect this phone."),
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
            StoreReadinessCard(
                ready = state.isGatewayEnabled && !state.isApiKeyRejected && !permissions.hasRed && state.availableSims.isNotEmpty(),
                gatewayEnabled = state.isGatewayEnabled,
                simCount = state.availableSims.size
            )
            DeviceIdentityHeader(deviceName = state.deviceName)
            DeviceControlsCard(
                state = state,
                onToggle = { viewModel.toggleGateway(it) },
                onNavigateToHealth = onNavigateToHealth
            )
            if (state.availableSims.isNotEmpty()) {
                // Own gap, so the label sits close to its card
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Detected SIM cards",
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    SimCardsSection(sims = state.availableSims)
                }
            }
            Text(
                text = "Manage Smart Hybrid rules, SMS wording, and live test messages in PaoPao Connect → Branch Studio → Notifications.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/** Flat surface card shared by the dashboard sections. */
@Composable
private fun StoreReadinessCard(
    ready: Boolean,
    gatewayEnabled: Boolean,
    simCount: Int
) {
    val colors = MaterialTheme.colorScheme
    val container = if (ready) colors.secondaryContainer else colors.surfaceVariant
    val accent = if (ready) colors.secondary else colors.onSurfaceVariant
    val badgeText = when {
        ready -> "Ready to send SMS"
        !gatewayEnabled -> "Gateway paused"
        simCount == 0 -> "No SIM detected"
        else -> "Phone needs attention"
    }
    val helperText = when {
        ready -> "Connected to PaoPao Connect · Keep this phone plugged in on Wi-Fi or data."
        !gatewayEnabled -> "Turn on the gateway toggle below to resume store SMS alerts."
        simCount == 0 -> "Insert an active Philippine SIM with load or Unli-Text promo."
        else -> "Check the notices above so order alerts and OTPs send cleanly."
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = container),
        border = BorderStroke(1.dp, if (ready) accent.copy(alpha = 0.3f) else colors.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(accent, CircleShape)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = helperText,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FlatCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        border = BorderStroke(1.dp, hairlineColor()),
        content = content
    )
}

/** Hairline color for dividers and outlines, subtle in dark and light. */
@Composable
private fun hairlineColor(): Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)

@Composable
private fun InsetDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 1.dp,
        color = hairlineColor()
    )
}

@Composable
private fun DeviceControlsCard(
    state: DashboardState,
    onToggle: (Boolean) -> Unit,
    onNavigateToHealth: () -> Unit
) {
    FlatCard {
        GatewayStatusRow(
            enabled = state.isGatewayEnabled,
            busy = state.isTogglingGateway,
            onToggle = onToggle
        )
        InsetDivider()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onNavigateToHealth)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.HealthAndSafety,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Phone & battery health",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Check SMS permission, SIM signal, and background keep-alive",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Outlined phone glyph with no padding, so its drawn size is its laid-out size. */
private val TallPhoneOutline: ImageVector = ImageVector.Builder(
    name = "TallPhoneOutline",
    defaultWidth = 14.dp,
    defaultHeight = 22.dp,
    viewportWidth = 14f,
    viewportHeight = 22f
).addPath(
    pathData = addPathNodes(
        "M11 0H3C1.34 0 0 1.34 0 3v16c0 1.66 1.34 3 3 3h8c1.66 0 3-1.34 3-3V3c0-1.66-1.34-3-3-3z" +
        "m1.5 19c0 .83-.67 1.5-1.5 1.5H3c-.83 0-1.5-.67-1.5-1.5V3c0-.83.67-1.5 1.5-1.5h8" +
        "c.83 0 1.5.67 1.5 1.5v16zM5.5 18h3v1h-3z"
    ),
    fill = SolidColor(Color.Black)
).build()

/** Clean store phone identity header without raw backend ID clutter. */
@Composable
private fun DeviceIdentityHeader(deviceName: String) {
    val hardwareModel = "${Build.BRAND.replaceFirstChar { it.uppercase() }} ${Build.MODEL}"
    val customName = deviceName.trim()
    val displayName = customName.ifEmpty { hardwareModel }
    val showModel = customName.isNotEmpty() &&
                    customName.lowercase() != hardwareModel.lowercase()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = TallPhoneOutline,
            contentDescription = null,
            modifier = Modifier.size(24.dp, 36.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = displayName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (showModel) "$hardwareModel · Paired store phone" else "Paired store phone",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * The gateway state and the switch that changes it. A divider separates it from
 * the row below, and the copy avoids the word receive so the two never mix.
 */
@Composable
private fun GatewayStatusRow(
    enabled: Boolean,
    busy: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val statusColor = if (enabled) StatusColors.success
                      else MaterialTheme.colorScheme.onSurfaceVariant
    val statusText = if (enabled) "SMS bridge active" else "SMS bridge paused"
    val statusDetail = if (enabled) "Sending order alerts and sign-in codes from this SIM."
                       else "Paused — PaoPao Connect will fall back to Email."

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(statusColor, CircleShape)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = statusColor
            )
            Text(
                text = statusDetail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            enabled = !busy,
            modifier = Modifier.semantics { contentDescription = "Gateway" }
        )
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
    val container = if (tone == BannerTone.ERROR) MaterialTheme.colorScheme.errorContainer
                    else accent.copy(alpha = 0.12f).compositeOver(surface)
    val content = if (tone == BannerTone.ERROR) MaterialTheme.colorScheme.onErrorContainer
                  else MaterialTheme.colorScheme.onSurface
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = container),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MaterialTheme.colorScheme.onError)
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
    FlatCard {
        sims.forEachIndexed { index, sim ->
            if (index > 0) InsetDivider()
            val slotNumber = (sim.simSlotIndex ?: index) + 1
            val carrier = sim.carrierName?.takeIf { it.isNotBlank() }
                ?: sim.displayName?.takeIf { it.isNotBlank() }
                ?: "Philippine SIM"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.SimCard,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = carrier,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "SIM slot $slotNumber",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Ready",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = StatusColors.success
                )
            }
        }
    }
}
