package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.LocalBar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.AmalCopy
import com.example.core.AmalLocalization
import com.example.data.model.AmalUiState
import com.example.data.model.BusinessType
import com.example.data.model.PlanTier
import com.example.data.model.PublicMenuSnapshot
import com.example.ui.components.AmalEmptyStateCard
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.RealQrCodeCanvas
import com.example.ui.theme.AmalEmerald
import com.example.ui.theme.AmalForest
import com.example.ui.theme.AmalGold
import com.example.ui.theme.AmalGoldSoft
import com.example.ui.theme.AmalPine
import com.example.ui.theme.AmalWarmOffWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicLandingAndMenuScreen(
    copy: AmalCopy,
    lowBandwidthMode: Boolean,
    publicMenusState: AmalUiState<List<PublicMenuSnapshot>>,
    onGetBusinessOnline: () -> Unit,
    onViewPublicMenu: (PublicMenuSnapshot) -> Unit,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedMenu by remember { mutableStateOf<PublicMenuSnapshot?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf("All") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmalWarmOffWhite),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // 1. Hero Section
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(AmalForest),
            ) {
                Column {
                    if (!lowBandwidthMode) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_amal_hero_banner_1797543304589),
                                contentDescription = "AMAL Hospitality Hero",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, AmalForest)
                                        )
                                    )
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            color = AmalGoldSoft.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, AmalGold.copy(alpha = 0.5f)),
                        ) {
                            Text(
                                text = copy.launchedFrom,
                                style = MaterialTheme.typography.labelSmall,
                                color = AmalGold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            )
                        }
                        Text(
                            text = copy.tagline,
                            style = MaterialTheme.typography.headlineLarge,
                            color = AmalWarmOffWhite,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = copy.positioning,
                            style = MaterialTheme.typography.bodyLarge,
                            color = AmalWarmOffWhite.copy(alpha = 0.85f),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = onGetBusinessOnline,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("cta_get_business_online"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AmalGold,
                                    contentColor = AmalForest,
                                ),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(
                                    text = copy.getBusinessOnline,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val first = (publicMenusState as? AmalUiState.Success)?.data?.firstOrNull()
                                    if (first != null) {
                                        selectedMenu = first
                                        onViewPublicMenu(first)
                                    }
                                },
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("cta_explore_amal"),
                                border = BorderStroke(1.dp, AmalWarmOffWhite.copy(alpha = 0.4f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = AmalWarmOffWhite),
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(copy.exploreAmal, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // 2. How AMAL Works + QR Demo
        item {
            Surface(
                color = Color.White,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFFD5DDD8)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RealQrCodeCanvas(
                        url = "https://amal.et/m/jimma-demo",
                        modifier = Modifier.size(104.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Digital Menu + QR MVP",
                            style = MaterialTheme.typography.titleMedium,
                            color = AmalForest,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "1. Register your hospitality business\n2. Add categories, ETB prices & photos\n3. Publish to amal.et/m/{slug} & print QR",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AmalForest.copy(alpha = 0.78f),
                        )
                    }
                }
            }
        }

        // 3. Supported Business Categories
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Built for Every Ethiopian Hospitality Business",
                    style = MaterialTheme.typography.titleLarge,
                    color = AmalForest,
                )
                val categories = listOf(
                    "Restaurants" to Icons.Default.Restaurant,
                    "Coffee Houses" to Icons.Default.Coffee,
                    "Hotels" to Icons.Default.Hotel,
                    "Juice Shops" to Icons.Default.LocalBar,
                    "Fast Food" to Icons.Default.Fastfood,
                    "Bakeries" to Icons.Default.BakeryDining,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(categories) { (label, icon) ->
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFFD5DDD8)),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(icon, contentDescription = null, tint = AmalEmerald, modifier = Modifier.size(18.dp))
                                Text(label, style = MaterialTheme.typography.labelLarge, color = AmalForest)
                            }
                        }
                    }
                }
            }
        }

        // 4. Live Public Menus Directory (amal.et/m/{slug})
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Published Public Menus (amal.et/m/{slug})",
                    style = MaterialTheme.typography.titleLarge,
                    color = AmalForest,
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    placeholder = { Text("Search Jimma cafes, restaurants, slugs…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )
            }
        }

        when (publicMenusState) {
            is AmalUiState.Loading -> {
                item {
                    AmalEmptyStateCard(
                        icon = Icons.Default.QrCode2,
                        title = "Loading public menus…",
                        message = "Fetching published AMAL menus safely.",
                    )
                }
            }
            is AmalUiState.Error -> {
                item {
                    AmalEmptyStateCard(
                        icon = Icons.Default.QrCode2,
                        title = "Unable to load public directory",
                        message = publicMenusState.message,
                    )
                }
            }
            is AmalUiState.Success -> {
                val filtered = publicMenusState.data.filter { menu ->
                    searchQuery.isBlank() ||
                        menu.businessName.contains(searchQuery, ignoreCase = true) ||
                        menu.slug.contains(searchQuery, ignoreCase = true) ||
                        menu.city.contains(searchQuery, ignoreCase = true)
                }
                if (filtered.isEmpty()) {
                    item {
                        AmalEmptyStateCard(
                            icon = Icons.Default.QrCode2,
                            title = "No published menus yet",
                            message = "Register your business and tap Publish Menu in the Menu & QR tab to launch your live amal.et/m/{slug} menu.",
                            action = {
                                Button(
                                    onClick = onGetBusinessOnline,
                                    colors = ButtonDefaults.buttonColors(containerColor = AmalEmerald),
                                ) {
                                    Text(copy.getBusinessOnline)
                                }
                            },
                        )
                    }
                } else {
                    items(filtered, key = { it.slug }) { menu ->
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, Color(0xFFD5DDD8)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedCategoryFilter = "All"
                                    selectedMenu = menu
                                    onViewPublicMenu(menu)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ProductThumbnail(
                                    imageKey = if (menu.businessType == BusinessType.TRADITIONAL.name) "platter" else "coffee",
                                    contentDescription = menu.businessName,
                                    lowBandwidthMode = lowBandwidthMode,
                                    modifier = Modifier.size(64.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = menu.businessName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AmalForest,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "amal.et/m/${menu.slug} • ${menu.city}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AmalEmerald,
                                    )
                                    Text(
                                        text = "${menu.parsedItems().size} menu items • ${BusinessType.fromRaw(menu.businessType).label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmalForest.copy(alpha = 0.68f),
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Open menu",
                                    tint = AmalPine,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Subscription Plans Overview (Configurable pricing — never invented)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Commercial Plans",
                    style = MaterialTheme.typography.titleLarge,
                    color = AmalForest,
                )
                PlanTier.entries.forEach { tier ->
                    Surface(
                        color = if (tier == PlanTier.PREMIUM_PLUS) AmalForest else Color.White,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(
                            1.dp,
                            if (tier == PlanTier.PREMIUM_PLUS) AmalGold else Color(0xFFD5DDD8),
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = tier.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (tier == PlanTier.PREMIUM_PLUS) AmalGold else AmalEmerald,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = "Pricing configurable per founder policy",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (tier == PlanTier.PREMIUM_PLUS) AmalWarmOffWhite.copy(alpha = 0.7f) else AmalForest.copy(alpha = 0.6f),
                                )
                            }
                            Text(
                                text = tier.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (tier == PlanTier.PREMIUM_PLUS) AmalWarmOffWhite else AmalForest,
                            )
                        }
                    }
                }
            }
        }

        // 6. FAQ & Contact Footer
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
                    Text(
                        text = "FAQ & Launch Support • Jimma, Oromia",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmalGold,
                    )
                    Text(
                        text = "• Do guests need an app? No — QR scans open amal.et/m/{slug} in any mobile browser.\n• Does AMAL hold customer funds? No — guests pay businesses directly via Telebirr, CBE Birr, or Ethiopian banks.\n• Need help onboarding? Visit Subscription & Help in Ops & Admin.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmalWarmOffWhite.copy(alpha = 0.85f),
                    )
                }
            }
        }
    }

    // Public Menu Modal Viewer (Zero PII, Zero Analytics, Mobile-first)
    val viewing = selectedMenu
    if (viewing != null) {
        ModalBottomSheet(
            onDismissRequest = { selectedMenu = null },
            containerColor = AmalWarmOffWhite,
        ) {
            val parsedItems = viewing.parsedItems()
            val categories = listOf("All") + parsedItems.map { it.categoryName }.distinct().filter { it.isNotBlank() }
            val visibleItems = parsedItems.filter {
                selectedCategoryFilter == "All" || it.categoryName == selectedCategoryFilter
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = AmalEmerald, modifier = Modifier.size(18.dp))
                            Text(
                                text = "amal.et/m/${viewing.slug}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmalEmerald,
                            )
                        }
                        Text(
                            text = viewing.businessName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = AmalForest,
                            fontWeight = FontWeight.Bold,
                        )
                        if (viewing.description.isNotBlank()) {
                            Text(
                                text = viewing.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AmalForest.copy(alpha = 0.78f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Default.LocationOn, contentDescription = null, tint = AmalPine, modifier = Modifier.size(16.dp))
                                Text(
                                    text = listOf(viewing.address, viewing.city).filter { it.isNotBlank() }.joinToString(", "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AmalForest,
                                )
                            }
                            if (viewing.contactPhone.isNotBlank()) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Default.Phone, contentDescription = null, tint = AmalPine, modifier = Modifier.size(16.dp))
                                    Text(viewing.contactPhone, style = MaterialTheme.typography.labelMedium, color = AmalForest)
                                }
                            }
                        }
                        if (viewing.paymentMethods.isNotEmpty()) {
                            Text(
                                text = "Direct Pay Accepted: ${viewing.paymentMethods.joinToString(" • ")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmalPine,
                            )
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { cat ->
                            FilterChip(
                                selected = cat == selectedCategoryFilter,
                                onClick = { selectedCategoryFilter = cat },
                                label = { Text(cat) },
                            )
                        }
                    }
                }

                items(visibleItems) { item ->
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color(0xFFD5DDD8)),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ProductThumbnail(
                                imageKey = item.imageKey,
                                contentDescription = item.name,
                                lowBandwidthMode = lowBandwidthMode,
                                modifier = Modifier.size(62.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmalForest,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (item.description.isNotBlank()) {
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AmalForest.copy(alpha = 0.72f),
                                    )
                                }
                                Text(
                                    text = if (item.available) "Available" else "Sold Out",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.available) AmalEmerald else MaterialTheme.colorScheme.error,
                                )
                            }
                            Text(
                                text = AmalLocalization.formatEtb(item.priceEtb),
                                style = MaterialTheme.typography.titleMedium,
                                color = AmalForest,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
