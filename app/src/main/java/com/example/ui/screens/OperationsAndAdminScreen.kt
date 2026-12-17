package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DeliveryDining
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalUserPrefs
import com.example.data.model.AmalUiState
import com.example.data.model.ApprovalStatus
import com.example.data.model.Business
import com.example.data.model.BusinessPaymentVerification
import com.example.data.model.SubscriptionRequest
import com.example.data.model.UserRole
import com.example.data.model.VerificationStatus
import com.example.ui.theme.AmalEmerald
import com.example.ui.theme.AmalForest
import com.example.ui.theme.AmalGold
import com.example.ui.theme.AmalGoldSoft
import com.example.ui.theme.AmalPine
import com.example.ui.theme.AmalWarmOffWhite

@Composable
fun OperationsAndAdminScreen(
    activeBusiness: Business?,
    currentUserId: String,
    currentUserEmail: String,
    isVerifiedPlatformAdmin: Boolean,
    localPrefs: LocalUserPrefs,
    subscriptionRequests: List<SubscriptionRequest>,
    paymentVerifications: List<BusinessPaymentVerification>,
    dailyFreeQuota: Int,
    adminBusinessesState: AmalUiState<List<Business>>,
    adminRequestsState: AmalUiState<List<SubscriptionRequest>>,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleLowBandwidth: (Boolean) -> Unit,
    onSwitchRole: (UserRole) -> Unit,
    onSubmitSubscriptionRequest: (Business, com.example.data.model.PlanTier, com.example.data.model.EthiopianPaymentMethod, String, String) -> Unit,
    onDowngradeToStandard: (Business) -> Unit,
    onLogDirectCustomerPayment: (String, String, String, Double) -> Unit,
    onAdminUpdateApproval: (Business, ApprovalStatus) -> Unit,
    onAdminReviewSubscription: (SubscriptionRequest, Boolean, String) -> Unit,
    onSignOut: () -> Unit,
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = buildList {
        add("Billing & Pay")
        add("Future Phases")
        if (isVerifiedPlatformAdmin) add("Admin")
        add("Settings")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmalWarmOffWhite),
    ) {
        TabRow(
            selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
            containerColor = AmalForest,
            contentColor = AmalGold,
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1) },
                )
            }
        }

        val currentLabel = tabs.getOrElse(selectedTab) { "Billing & Pay" }
        when (currentLabel) {
            "Billing & Pay" -> SubscriptionsAndPayScreen(
                business = activeBusiness,
                subscriptionRequests = subscriptionRequests,
                paymentVerifications = paymentVerifications,
                dailyFreeQuota = dailyFreeQuota,
                onSubmitSubscriptionRequest = onSubmitSubscriptionRequest,
                onDowngradeToStandard = onDowngradeToStandard,
                onLogDirectCustomerPayment = onLogDirectCustomerPayment,
            )
            "Future Phases" -> FutureModulesBlueprintScreen()
            "Admin" -> PlatformAdminConsoleScreen(
                currentUserId = currentUserId,
                adminBusinessesState = adminBusinessesState,
                adminRequestsState = adminRequestsState,
                onUpdateApproval = onAdminUpdateApproval,
                onReviewSubscription = onAdminReviewSubscription,
            )
            else -> SettingsAndHelpTab(
                currentUserEmail = currentUserEmail,
                isVerifiedAdmin = isVerifiedPlatformAdmin,
                localPrefs = localPrefs,
                onSelectLanguage = onSelectLanguage,
                onToggleLowBandwidth = onToggleLowBandwidth,
                onSwitchRole = onSwitchRole,
                onSignOut = onSignOut,
            )
        }
    }
}

@Composable
private fun FutureModulesBlueprintScreen() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmalWarmOffWhite),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "Stage 2 & Stage 3 Operating System",
                style = MaterialTheme.typography.titleLarge,
                color = AmalForest,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "These hospitality modules are visibly marked FUTURE until their dedicated backend workflows and QA tests are complete.",
                style = MaterialTheme.typography.bodyMedium,
                color = AmalForest.copy(alpha = 0.75f),
            )
        }

        item {
            FutureModuleCard(
                icon = Icons.Default.Restaurant,
                title = "Restaurant Management Dashboard",
                stageLabel = "FUTURE • Stage 2/3",
                items = listOf(
                    "Customer ordering & live kitchen queue",
                    "Table management & reservations",
                    "Inventory tracking & branch sales reports",
                ),
            )
        }
        item {
            FutureModuleCard(
                icon = Icons.Default.Hotel,
                title = "Hotel Management Dashboard",
                stageLabel = "FUTURE • Stage 3",
                items = listOf(
                    "Room categories & live availability calendar",
                    "Guest check-in, check-out & invoices",
                    "Housekeeping & integrated hotel dining",
                ),
            )
        }
        item {
            FutureModuleCard(
                icon = Icons.Default.WorkOutline,
                title = "Employee & Staff Workspace",
                stageLabel = "FUTURE • Stage 3",
                items = listOf(
                    "Role-scoped task assignments & branch roster",
                    "Attendance & shift status tracking",
                ),
            )
        }
        item {
            FutureModuleCard(
                icon = Icons.Default.DeliveryDining,
                title = "Delivery Operations Dashboard",
                stageLabel = "FUTURE • Stage 3",
                items = listOf(
                    "Assigned pickups & delivery status updates",
                    "Protected customer/business address handling",
                ),
            )
        }
    }
}

@Composable
private fun FutureModuleCard(
    icon: ImageVector,
    title: String,
    stageLabel: String,
    items: List<String>,
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, Color(0xFFD5DDD8)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(icon, contentDescription = null, tint = AmalPine)
                    Text(title, style = MaterialTheme.typography.titleMedium, color = AmalForest, fontWeight = FontWeight.Bold)
                }
                Surface(color = AmalGoldSoft, shape = RoundedCornerShape(50)) {
                    Text(
                        text = stageLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = AmalForest,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            items.forEach { bullet ->
                Text("• $bullet", style = MaterialTheme.typography.bodyMedium, color = AmalForest.copy(alpha = 0.78f))
            }
        }
    }
}

@Composable
private fun PlatformAdminConsoleScreen(
    currentUserId: String,
    adminBusinessesState: AmalUiState<List<Business>>,
    adminRequestsState: AmalUiState<List<SubscriptionRequest>>,
    onUpdateApproval: (Business, ApprovalStatus) -> Unit,
    onReviewSubscription: (SubscriptionRequest, Boolean, String) -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmalForest),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = AmalGold)
                Text(
                    text = "Platform Administration Console",
                    style = MaterialTheme.typography.titleLarge,
                    color = AmalWarmOffWhite,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = "All admin actions are logged immutably. Self-approval of own payments is blocked by Firestore rules & repository checks.",
                style = MaterialTheme.typography.bodySmall,
                color = AmalWarmOffWhite.copy(alpha = 0.75f),
            )
        }

        val pendingReqs = (adminRequestsState as? AmalUiState.Success)?.data
            ?.filter { it.status == VerificationStatus.PENDING_VERIFICATION.name }
            .orEmpty()

        item {
            Text(
                text = "Subscription Verification Queue (${pendingReqs.size})",
                style = MaterialTheme.typography.titleMedium,
                color = AmalGold,
            )
        }

        items(pendingReqs, key = { it.id }) { req ->
            val isSelfOwned = req.ownerId == currentUserId
            Surface(
                color = AmalPine,
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("${req.businessName} → ${req.requestedPlan}", style = MaterialTheme.typography.titleMedium, color = AmalWarmOffWhite)
                    Text("Ref: ${req.transactionRef} (${req.paymentMethod})", style = MaterialTheme.typography.bodySmall, color = AmalWarmOffWhite.copy(alpha = 0.8f))
                    if (isSelfOwned) {
                        Text(
                            text = "Compliance Guard: Cannot approve your own business payment.",
                            style = MaterialTheme.typography.labelSmall,
                            color = AmalGold,
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onReviewSubscription(req, true, "Verified by platform admin") },
                                colors = ButtonDefaults.buttonColors(containerColor = AmalEmerald),
                            ) {
                                Text("Approve")
                            }
                            OutlinedButton(
                                onClick = { onReviewSubscription(req, false, "Reference not matched") },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AmalWarmOffWhite),
                            ) {
                                Text("Reject")
                            }
                        }
                    }
                }
            }
        }

        val allBiz = (adminBusinessesState as? AmalUiState.Success)?.data.orEmpty()
        item {
            Text(
                text = "Registered Businesses (${allBiz.size})",
                style = MaterialTheme.typography.titleMedium,
                color = AmalGold,
            )
        }
        items(allBiz, key = { it.id }) { biz ->
            Surface(
                color = AmalPine.copy(alpha = 0.6f),
                shape = RoundedCornerShape(16.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(biz.name, style = MaterialTheme.typography.titleSmall, color = AmalWarmOffWhite)
                        Text("${biz.slug} • ${biz.planTier} • ${biz.approvalStatus}", style = MaterialTheme.typography.labelSmall, color = AmalWarmOffWhite.copy(alpha = 0.75f))
                    }
                    if (biz.approvalStatus == ApprovalStatus.SUSPENDED.name) {
                        Button(
                            onClick = { onUpdateApproval(biz, ApprovalStatus.APPROVED) },
                            colors = ButtonDefaults.buttonColors(containerColor = AmalEmerald),
                        ) { Text("Reinstate") }
                    } else {
                        OutlinedButton(
                            onClick = { onUpdateApproval(biz, ApprovalStatus.SUSPENDED) },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmalGold),
                        ) { Text("Suspend") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsAndHelpTab(
    currentUserEmail: String,
    isVerifiedAdmin: Boolean,
    localPrefs: LocalUserPrefs,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleLowBandwidth: (Boolean) -> Unit,
    onSwitchRole: (UserRole) -> Unit,
    onSignOut: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmalWarmOffWhite),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0xFFD5DDD8)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Settings, contentDescription = null, tint = AmalPine)
                        Text("Account & Localization", style = MaterialTheme.typography.titleMedium, color = AmalForest, fontWeight = FontWeight.Bold)
                    }
                    Text("Signed in: $currentUserEmail", style = MaterialTheme.typography.bodyMedium, color = AmalForest)
                    Text(
                        text = if (isVerifiedAdmin) "Privilege: Verified Platform Administrator" else "Access: Business Owner / Customer",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmalEmerald,
                    )
                    Text("Language (EN / አማርኛ / Afaan Oromo)", style = MaterialTheme.typography.labelLarge, color = AmalForest)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = localPrefs.language == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(lang.label) },
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Low-Bandwidth Mode", style = MaterialTheme.typography.titleSmall, color = AmalForest)
                            Text("Hides heavy photos for faster loading on 2G/3G networks", style = MaterialTheme.typography.bodySmall, color = AmalForest.copy(alpha = 0.7f))
                        }
                        Switch(
                            checked = localPrefs.lowBandwidthMode,
                            onCheckedChange = onToggleLowBandwidth,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onSwitchRole(UserRole.BUSINESS_OWNER) }) { Text("Owner Mode") }
                        OutlinedButton(onClick = { onSwitchRole(UserRole.CUSTOMER) }) { Text("Customer Mode") }
                    }
                }
            }
        }

        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}
