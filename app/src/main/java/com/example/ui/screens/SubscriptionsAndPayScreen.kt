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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AmalLocalization
import com.example.data.model.Business
import com.example.data.model.BusinessPaymentVerification
import com.example.data.model.EthiopianPaymentMethod
import com.example.data.model.PlanTier
import com.example.data.model.SubscriptionRequest
import com.example.data.model.VerificationStatus
import com.example.ui.components.AmalEmptyStateCard
import com.example.ui.theme.AmalEmerald
import com.example.ui.theme.AmalForest
import com.example.ui.theme.AmalGold
import com.example.ui.theme.AmalPine
import com.example.ui.theme.AmalWarmOffWhite

@Composable
fun SubscriptionsAndPayScreen(
    business: Business?,
    subscriptionRequests: List<SubscriptionRequest>,
    paymentVerifications: List<BusinessPaymentVerification>,
    dailyFreeQuota: Int,
    onSubmitSubscriptionRequest: (
        business: Business,
        plan: PlanTier,
        method: EthiopianPaymentMethod,
        txRef: String,
        amountNote: String,
    ) -> Unit,
    onDowngradeToStandard: (Business) -> Unit,
    onLogDirectCustomerPayment: (
        businessId: String,
        channel: String,
        customerRef: String,
        amountEtb: Double,
    ) -> Unit,
) {
    if (business == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AmalWarmOffWhite)
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            AmalEmptyStateCard(
                icon = Icons.Default.AccountBalance,
                title = "Select or Register a Business",
                message = "Manage AMAL subscriptions and direct Ethiopian payment verifications once your business is registered.",
            )
        }
        return
    }

    var requestedPlan by remember { mutableStateOf(PlanTier.PREMIUM) }
    var selectedMethod by remember { mutableStateOf(EthiopianPaymentMethod.TELEBIRR) }
    var txRef by remember { mutableStateOf("") }
    var amountNote by remember { mutableStateOf("") }

    var directChannel by remember { mutableStateOf("TELEBIRR") }
    var customerRef by remember { mutableStateOf("") }
    var customerAmountText by remember { mutableStateOf("") }

    val currentTier = PlanTier.fromRaw(business.planTier)
    val todayKey = AmalLocalization.addisAbabaQuotaDayKey()
    val usedToday = paymentVerifications.count { it.businessId == business.id && it.quotaDayKey == todayKey }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmalWarmOffWhite),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Section A: AMAL Subscription Tiers (Separate from customer payments!)
        item {
            Surface(
                color = AmalForest,
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = AmalGold)
                        Text(
                            text = "AMAL Subscription: ${currentTier.title}",
                            style = MaterialTheme.typography.titleLarge,
                            color = AmalWarmOffWhite,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = currentTier.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmalWarmOffWhite.copy(alpha = 0.85f),
                    )
                    Text(
                        text = "Pricing & Standard plan policy are configurable per founder decision. Upgrades require manual Ethiopian bank verification (never auto-activated by screenshots).",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmalGold,
                    )
                    if (currentTier != PlanTier.STANDARD) {
                        OutlinedButton(
                            onClick = { onDowngradeToStandard(business) },
                            border = BorderStroke(1.dp, AmalWarmOffWhite.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmalWarmOffWhite),
                        ) {
                            Text("Downgrade to STANDARD")
                        }
                    }
                }
            }
        }

        // Manual Subscription Upgrade Request Form
        item {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFFD5DDD8)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Request Plan Upgrade (Manual Verification)",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmalForest,
                        fontWeight = FontWeight.Bold,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(PlanTier.PREMIUM, PlanTier.PREMIUM_PLUS)) { plan ->
                            FilterChip(
                                selected = plan == requestedPlan,
                                onClick = { requestedPlan = plan },
                                label = { Text(plan.title) },
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(EthiopianPaymentMethod.entries) { method ->
                            FilterChip(
                                selected = method == selectedMethod,
                                onClick = { selectedMethod = method },
                                label = { Text(method.label) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = txRef,
                        onValueChange = { txRef = it },
                        label = { Text("Bank / Telebirr Transaction Reference *") },
                        placeholder = { Text("e.g., FT26350ABCD") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = amountNote,
                        onValueChange = { amountNote = it },
                        label = { Text("Transfer Note / Configured Fee Reference") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            onSubmitSubscriptionRequest(business, requestedPlan, selectedMethod, txRef, amountNote)
                            txRef = ""
                            amountNote = ""
                        },
                        enabled = txRef.trim().length >= 3,
                        colors = ButtonDefaults.buttonColors(containerColor = AmalEmerald),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Submit for Admin Verification")
                    }
                }
            }
        }

        // Subscription Payment History
        if (subscriptionRequests.isNotEmpty()) {
            item {
                Text(
                    text = "Subscription Verification History",
                    style = MaterialTheme.typography.titleMedium,
                    color = AmalForest,
                )
            }
            items(subscriptionRequests, key = { it.id }) { req ->
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFFD5DDD8)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${req.requestedPlan} • ${EthiopianPaymentMethod.fromRaw(req.paymentMethod).label}",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmalForest,
                            )
                            Text(
                                text = "Ref: ${req.transactionRef}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AmalForest.copy(alpha = 0.72f),
                            )
                        }
                        Text(
                            text = VerificationStatus.fromRaw(req.status).label,
                            style = MaterialTheme.typography.labelMedium,
                            color = when (req.status) {
                                VerificationStatus.APPROVED.name -> AmalEmerald
                                VerificationStatus.REJECTED.name -> MaterialTheme.colorScheme.error
                                else -> AmalPine
                            },
                        )
                    }
                }
            }
        }

        // Section B: AMAL Pay (Separate Direct Customer-to-Business Verification Support)
        item {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, AmalPine.copy(alpha = 0.35f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Payments, contentDescription = null, tint = AmalPine)
                        Text(
                            text = "AMAL Pay — Direct Customer Payment Log",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmalForest,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "AMAL never holds or processes customer funds. Customers pay ${business.name} directly. Daily free verification quota ($usedToday/$dailyFreeQuota used on $todayKey, resets midnight Africa/Addis_Ababa).",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmalForest.copy(alpha = 0.76f),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("TELEBIRR", "CBE_BIRR", "CBE_BANK", "OTHER_BANK").forEach { ch ->
                            FilterChip(
                                selected = directChannel == ch,
                                onClick = { directChannel = ch },
                                label = { Text(ch.replace("_", " ")) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customerRef,
                        onValueChange = { customerRef = it },
                        label = { Text("Customer Transfer Ref *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = customerAmountText,
                        onValueChange = { customerAmountText = it },
                        label = { Text("Amount (ETB) *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            val amt = customerAmountText.toDoubleOrNull() ?: 0.0
                            onLogDirectCustomerPayment(business.id, directChannel, customerRef, amt)
                            customerRef = ""
                            customerAmountText = ""
                        },
                        enabled = customerRef.trim().length >= 2 && (customerAmountText.toDoubleOrNull() ?: -1.0) >= 0.0,
                        colors = ButtonDefaults.buttonColors(containerColor = AmalForest, contentColor = AmalGold),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Confirm Direct Payment Receipt")
                    }
                }
            }
        }

        items(paymentVerifications.take(10), key = { it.id }) { pv ->
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0xFFD5DDD8)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("${pv.channel} • ${pv.customerReference}", style = MaterialTheme.typography.titleSmall, color = AmalForest)
                        Text("${pv.quotaDayKey} • ${pv.tierUsed}", style = MaterialTheme.typography.labelSmall, color = AmalPine)
                    }
                    Text(
                        text = AmalLocalization.formatEtb(pv.amountEtb),
                        style = MaterialTheme.typography.titleSmall,
                        color = AmalEmerald,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}
