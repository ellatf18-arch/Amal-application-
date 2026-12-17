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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AmalCopy
import com.example.core.AmalLocalization
import com.example.data.model.AmalUiState
import com.example.data.model.ApprovalStatus
import com.example.data.model.AuditLogEntry
import com.example.data.model.Business
import com.example.data.model.BusinessBranch
import com.example.data.model.BusinessPaymentVerification
import com.example.data.model.BusinessType
import com.example.data.model.MenuCategory
import com.example.data.model.MenuProduct
import com.example.data.model.PlanTier
import com.example.data.model.toUrlSlug
import com.example.ui.components.AmalEmptyStateCard
import com.example.ui.components.BentoKpiCard
import com.example.ui.theme.AmalForest
import com.example.ui.theme.AmalForestDarkSurface
import com.example.ui.theme.AmalGold
import com.example.ui.theme.AmalMint
import com.example.ui.theme.AmalPine
import com.example.ui.theme.AmalWarmOffWhite

@Composable
fun OwnerDashboardScreen(
    copy: AmalCopy,
    businessesState: AmalUiState<List<Business>>,
    activeBusiness: Business?,
    categories: List<MenuCategory>,
    products: List<MenuProduct>,
    branches: List<BusinessBranch>,
    paymentVerifications: List<BusinessPaymentVerification>,
    auditLogs: List<AuditLogEntry>,
    dailyFreeQuota: Int,
    showWizardInitially: Boolean,
    onDismissInitialWizardFlag: () -> Unit,
    onSelectBusiness: (String) -> Unit,
    onRegisterBusiness: (
        name: String,
        slug: String,
        type: BusinessType,
        description: String,
        city: String,
        address: String,
        phone: String,
        paymentMethods: List<String>,
        telebirr: String,
        cbe: String,
        branchCount: Long,
    ) -> Unit,
    onAddBranch: (businessId: String, name: String, city: String, address: String, phone: String, currentTotal: Long) -> Unit,
    onOpenMenuBuilder: () -> Unit,
    onOpenSubscriptions: () -> Unit,
) {
    var showRegisterWizard by remember(showWizardInitially) { mutableStateOf(showWizardInitially) }
    var showBranchDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmalForest),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header + Multi-Tenant Business Switcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Owner Portal",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AmalWarmOffWhite,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Tenant-isolated business cockpit",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmalWarmOffWhite.copy(alpha = 0.7f),
                    )
                }
                Button(
                    onClick = { showRegisterWizard = true },
                    modifier = Modifier.testTag("register_business_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmalGold,
                        contentColor = AmalForest,
                    ),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Default.AddBusiness, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("New Business")
                }
            }
        }

        val ownerBusinesses = (businessesState as? AmalUiState.Success)?.data.orEmpty()
        if (ownerBusinesses.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ownerBusinesses, key = { it.id }) { biz ->
                        FilterChip(
                            selected = biz.id == activeBusiness?.id,
                            onClick = { onSelectBusiness(biz.id) },
                            label = { Text(biz.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmalMint,
                                selectedLabelColor = AmalForest,
                                containerColor = AmalPine,
                                labelColor = AmalWarmOffWhite,
                            ),
                            border = null,
                        )
                    }
                }
            }
        }

        if (activeBusiness == null) {
            item {
                AmalEmptyStateCard(
                    icon = Icons.Default.AddBusiness,
                    title = "Launch Your First Business on AMAL",
                    message = "Complete the guided registration wizard to set up your business slug (amal.et/m/{slug}), payment channels, and Digital Menu + QR MVP.",
                    darkSurface = true,
                    action = {
                        Button(
                            onClick = { showRegisterWizard = true },
                            colors = ButtonDefaults.buttonColors(containerColor = AmalGold, contentColor = AmalForest),
                        ) {
                            Text(copy.registerBusiness)
                        }
                    },
                )
            }
        } else {
            val todayKey = AmalLocalization.addisAbabaQuotaDayKey()
            val todayVerifications = paymentVerifications.count {
                it.businessId == activeBusiness.id && it.quotaDayKey == todayKey
            }
            val freeRemaining = (dailyFreeQuota - todayVerifications).coerceAtLeast(0)

            // Bento KPI Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BentoKpiCard(
                            title = "Menu Views",
                            value = activeBusiness.menuViewsCount.toString(),
                            subtitle = if (activeBusiness.menuPublished) "Live: /m/${activeBusiness.slug}" else "Draft only",
                            icon = Icons.Default.Visibility,
                            accent = AmalMint,
                            modifier = Modifier.weight(1f),
                        )
                        BentoKpiCard(
                            title = "QR Scans",
                            value = activeBusiness.qrScansCount.toString(),
                            subtitle = "QR v${activeBusiness.qrVersion} active",
                            icon = Icons.Default.QrCodeScanner,
                            accent = AmalGold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BentoKpiCard(
                            title = "Catalog Size",
                            value = "${products.size} items",
                            subtitle = "${categories.size} categories",
                            icon = Icons.Default.Store,
                            accent = AmalMint,
                            modifier = Modifier.weight(1f),
                        )
                        BentoKpiCard(
                            title = "Plan Tier",
                            value = PlanTier.fromRaw(activeBusiness.planTier).title,
                            subtitle = ApprovalStatus.fromRaw(activeBusiness.approvalStatus).label,
                            icon = Icons.Default.WorkspacePremium,
                            accent = AmalGold,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // AMAL Pay Daily Quota & Direct Payments Card
            item {
                Surface(
                    color = AmalForestDarkSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, AmalPine),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Payments, contentDescription = null, tint = AmalGold)
                            Text(
                                text = "AMAL Pay Direct Payment Support",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmalWarmOffWhite,
                            )
                        }
                        Text(
                            text = "Customers pay you directly via ${activeBusiness.paymentMethods.joinToString(", ").ifBlank { "Telebirr / CBE" }}. Daily free verification quota ($freeRemaining/$dailyFreeQuota remaining) resets midnight Africa/Addis_Ababa.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmalWarmOffWhite.copy(alpha = 0.8f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenMenuBuilder,
                                colors = ButtonDefaults.buttonColors(containerColor = AmalMint, contentColor = AmalForest),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Manage Menu & QR")
                            }
                            OutlinedButton(
                                onClick = onOpenSubscriptions,
                                border = BorderStroke(1.dp, AmalGold),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AmalGold),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Subscriptions & Pay")
                            }
                        }
                    }
                }
            }

            // Multi-Branch Architecture Section
            item {
                Surface(
                    color = AmalForestDarkSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, AmalPine),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Branches (${activeBusiness.branchCount})",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmalWarmOffWhite,
                            )
                            TextButton(onClick = { showBranchDialog = true }) {
                                Text("+ Add Branch", color = AmalGold)
                            }
                        }
                        Text(
                            text = "Primary Location: ${activeBusiness.address.ifBlank { "Main Branch" }}, ${activeBusiness.city}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmalWarmOffWhite.copy(alpha = 0.8f),
                        )
                        branches.forEach { branch ->
                            Surface(
                                color = AmalPine.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                ) {
                                    Text(branch.name, style = MaterialTheme.typography.titleSmall, color = AmalWarmOffWhite)
                                    Text(
                                        "${branch.address}, ${branch.city} • ${branch.phone}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AmalWarmOffWhite.copy(alpha = 0.72f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recent Activity / Audit Logs
            item {
                Surface(
                    color = AmalForestDarkSurface,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, AmalPine),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.History, contentDescription = null, tint = AmalMint)
                            Text(
                                text = "Recent Owner Activity",
                                style = MaterialTheme.typography.titleMedium,
                                color = AmalWarmOffWhite,
                            )
                        }
                        if (auditLogs.isEmpty()) {
                            Text(
                                text = "No activity logged yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AmalWarmOffWhite.copy(alpha = 0.65f),
                            )
                        } else {
                            auditLogs.take(5).forEach { log ->
                                Text(
                                    text = "• ${log.summary}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AmalWarmOffWhite.copy(alpha = 0.86f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showRegisterWizard) {
        GuidedBusinessRegistrationDialog(
            onDismiss = {
                showRegisterWizard = false
                onDismissInitialWizardFlag()
            },
            onSubmit = { name, slug, type, desc, city, addr, phone, methods, tb, cbe, branchesCount ->
                onRegisterBusiness(name, slug, type, desc, city, addr, phone, methods, tb, cbe, branchesCount)
                showRegisterWizard = false
                onDismissInitialWizardFlag()
            },
        )
    }

    if (showBranchDialog && activeBusiness != null) {
        AddBranchDialog(
            onDismiss = { showBranchDialog = false },
            onAdd = { name, city, address, phone ->
                onAddBranch(activeBusiness.id, name, city, address, phone, activeBusiness.branchCount)
                showBranchDialog = false
            },
        )
    }
}

@Composable
private fun GuidedBusinessRegistrationDialog(
    onDismiss: () -> Unit,
    onSubmit: (
        name: String,
        slug: String,
        type: BusinessType,
        description: String,
        city: String,
        address: String,
        phone: String,
        paymentMethods: List<String>,
        telebirr: String,
        cbe: String,
        branchCount: Long,
    ) -> Unit,
) {
    var step by remember { mutableIntStateOf(1) }
    var selectedType by remember { mutableStateOf(BusinessType.CAFE) }
    var name by remember { mutableStateOf("") }
    var slug by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Jimma, Oromia") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+251") }
    var telebirr by remember { mutableStateOf("") }
    var cbe by remember { mutableStateOf("") }
    var useTelebirr by remember { mutableStateOf(true) }
    var useCbeBirr by remember { mutableStateOf(true) }
    var useCbeBank by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register Business (Step $step/3)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (step) {
                    1 -> {
                        Text("1. Select Business Category & Identity", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(BusinessType.entries) { bt ->
                                FilterChip(
                                    selected = bt == selectedType,
                                    onClick = { selectedType = bt },
                                    label = { Text(bt.label) },
                                )
                            }
                        }
                        OutlinedTextField(
                            value = name,
                            onValueChange = {
                                name = it
                                if (slug.isBlank() || slug == name.dropLast(1).toUrlSlug()) {
                                    slug = it.toUrlSlug()
                                }
                            },
                            label = { Text("Business Name *") },
                            placeholder = { Text("e.g., Kaffa Buna House") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = slug,
                            onValueChange = { slug = it.toUrlSlug() },
                            label = { Text("Public URL Slug (amal.et/m/...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Short Description") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    2 -> {
                        Text("2. Location & Contact Details", style = MaterialTheme.typography.labelLarge)
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text("City / Region *") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Street / Neighborhood") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Business Phone") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    else -> {
                        Text("3. Direct Customer Payment Channels & Review", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = useTelebirr, onClick = { useTelebirr = !useTelebirr }, label = { Text("Telebirr") })
                            FilterChip(selected = useCbeBirr, onClick = { useCbeBirr = !useCbeBirr }, label = { Text("CBE Birr") })
                            FilterChip(selected = useCbeBank, onClick = { useCbeBank = !useCbeBank }, label = { Text("CBE Bank") })
                        }
                        if (useTelebirr) {
                            OutlinedTextField(
                                value = telebirr,
                                onValueChange = { telebirr = it },
                                label = { Text("Telebirr Account / Merchant ID") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (useCbeBirr || useCbeBank) {
                            OutlinedTextField(
                                value = cbe,
                                onValueChange = { cbe = it },
                                label = { Text("CBE Account Number") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text(
                            text = "Starts on STANDARD plan. Public menu route: amal.et/m/${slug.ifBlank { name.toUrlSlug() }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (step < 3) {
                Button(
                    onClick = { step++ },
                    enabled = if (step == 1) name.trim().length >= 2 else city.trim().length >= 2,
                ) {
                    Text("Next")
                }
            } else {
                Button(
                    onClick = {
                        val methods = buildList {
                            if (useTelebirr) add("Telebirr")
                            if (useCbeBirr) add("CBE Birr")
                            if (useCbeBank) add("Commercial Bank of Ethiopia")
                        }
                        onSubmit(
                            name,
                            slug.ifBlank { name.toUrlSlug() },
                            selectedType,
                            description,
                            city,
                            address,
                            phone,
                            methods,
                            telebirr,
                            cbe,
                            1L,
                        )
                    },
                    enabled = name.trim().length >= 2 && city.trim().length >= 2,
                ) {
                    Text("Complete Registration")
                }
            }
        },
        dismissButton = {
            if (step > 1) {
                TextButton(onClick = { step-- }) { Text("Back") }
            } else {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun AddBranchDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, city: String, address: String, phone: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("Jimma, Oromia") }
    var address by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("+251") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Business Branch") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Branch Name *") }, singleLine = true)
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City *") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, city, address, phone) },
                enabled = name.trim().length >= 2 && city.trim().length >= 2,
            ) {
                Text("Add Branch")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
