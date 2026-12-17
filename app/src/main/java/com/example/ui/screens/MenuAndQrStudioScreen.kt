package com.example.ui.screens

import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.AmalLocalization
import com.example.data.model.Business
import com.example.data.model.MenuCategory
import com.example.data.model.MenuProduct
import com.example.data.repository.AiMenuSuggestion
import com.example.ui.components.AmalEmptyStateCard
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.RealQrCodeCanvas
import com.example.ui.components.saveQrPngToCacheAndShare
import com.example.ui.components.shareQrCodeUrl
import com.example.ui.theme.AmalEmerald
import com.example.ui.theme.AmalForest
import com.example.ui.theme.AmalGold
import com.example.ui.theme.AmalPine
import com.example.ui.theme.AmalWarmOffWhite
import com.example.ui.viewmodel.AiTaskState

@Composable
fun MenuAndQrStudioScreen(
    business: Business?,
    categories: List<MenuCategory>,
    products: List<MenuProduct>,
    lowBandwidthMode: Boolean,
    menuAiState: AiTaskState<AiMenuSuggestion>,
    onGoToOwnerRegister: () -> Unit,
    onAddCategory: (businessId: String, name: String, description: String, currentCount: Int) -> Unit,
    onMoveCategory: (businessId: String, index: Int, up: Boolean) -> Unit,
    onDeleteCategory: (businessId: String, categoryId: String) -> Unit,
    onAddProduct: (
        businessId: String,
        categoryId: String,
        name: String,
        description: String,
        priceEtb: Double,
        imageKey: String,
        dietaryTag: String,
        currentCount: Int,
    ) -> Unit,
    onToggleProductAvailability: (businessId: String, product: MenuProduct) -> Unit,
    onMoveProduct: (businessId: String, index: Int, up: Boolean) -> Unit,
    onDeleteProduct: (businessId: String, productId: String) -> Unit,
    onPublishMenu: (business: Business, publish: Boolean) -> Unit,
    onRegenerateQr: (business: Business) -> Unit,
    onRecordPreviewMetric: (businessId: String, isQr: Boolean) -> Unit,
    onGenerateAiCopy: (businessName: String, businessType: String, rawDish: String) -> Unit,
) {
    val context = LocalContext.current
    var showAddCategory by remember { mutableStateOf(false) }
    var showAddProduct by remember { mutableStateOf(false) }
    var exportStatus by remember { mutableStateOf<String?>(null) }

    if (business == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AmalWarmOffWhite)
                .padding(20.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            AmalEmptyStateCard(
                icon = Icons.Default.QrCode2,
                title = "No Business Selected",
                message = "Register your restaurant, café, or hotel first to build categories, ETB pricing, and generate your live QR menu.",
                action = {
                    Button(
                        onClick = onGoToOwnerRegister,
                        colors = ButtonDefaults.buttonColors(containerColor = AmalEmerald),
                    ) {
                        Text("Register Business")
                    }
                },
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmalWarmOffWhite),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Real QR Studio Card
        item {
            Surface(
                color = AmalForest,
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = business.name,
                                style = MaterialTheme.typography.titleLarge,
                                color = AmalWarmOffWhite,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = business.publicMenuUrl,
                                style = MaterialTheme.typography.bodyMedium,
                                color = AmalGold,
                            )
                            Text(
                                text = if (business.menuPublished) "Status: PUBLISHED • QR v${business.qrVersion}" else "Status: DRAFT • Tap Publish",
                                style = MaterialTheme.typography.labelSmall,
                                color = AmalWarmOffWhite.copy(alpha = 0.78f),
                            )
                        }
                        RealQrCodeCanvas(
                            url = business.publicMenuUrl,
                            modifier = Modifier.size(116.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onPublishMenu(business, !business.menuPublished) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("publish_menu_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AmalGold,
                                contentColor = AmalForest,
                            ),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (business.menuPublished) "Sync / Unpublish" else "Publish Menu")
                        }
                        OutlinedButton(
                            onClick = { onRecordPreviewMetric(business.id, true) },
                            border = BorderStroke(1.dp, AmalWarmOffWhite.copy(alpha = 0.4f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmalWarmOffWhite),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Test Scan +1")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { shareQrCodeUrl(context, business.name, business.publicMenuUrl) },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, AmalPine),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmalWarmOffWhite),
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val res = saveQrPngToCacheAndShare(context, business.name, business.slug, business.publicMenuUrl)
                                exportStatus = res.fold(
                                    onSuccess = { path -> "Saved QR PNG: $path" },
                                    onFailure = { "Export error: ${it.localizedMessage}" },
                                )
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, AmalPine),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmalWarmOffWhite),
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PNG", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val webView = WebView(context)
                                val html = "<html><body style='font-family:sans-serif;text-align:center;padding:32px'><h1>${business.name}</h1><p>Scan for Digital Menu</p><p><strong>${business.publicMenuUrl}</strong></p></body></html>"
                                webView.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
                                val pm = context.getSystemService(PrintManager::class.java)
                                pm?.print("AMAL_QR_${business.slug}", webView.createPrintDocumentAdapter("AMAL_QR_${business.slug}"), PrintAttributes.Builder().build())
                            },
                            modifier = Modifier.weight(1f),
                            border = BorderStroke(1.dp, AmalPine),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmalWarmOffWhite),
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Print", maxLines = 1)
                        }
                        IconButton(onClick = { onRegenerateQr(business) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Regenerate QR Code", tint = AmalGold)
                        }
                    }

                    if (exportStatus != null) {
                        Text(
                            text = exportStatus.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = AmalGold,
                        )
                    }
                }
            }
        }

        // Categories Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Menu Categories (${categories.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = AmalForest,
                )
                Button(
                    onClick = { showAddCategory = true },
                    modifier = Modifier.testTag("add_category_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = AmalEmerald),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Category")
                }
            }
        }

        if (categories.isEmpty()) {
            item {
                AmalEmptyStateCard(
                    icon = Icons.Default.Add,
                    title = "Add Your First Category",
                    message = "Create categories like Traditional Coffee, Fasting Platters, or Fresh Juices.",
                )
            }
        } else {
            itemsIndexed(categories, key = { _, cat -> cat.id }) { idx, cat ->
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFFD5DDD8)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.name, style = MaterialTheme.typography.titleMedium, color = AmalForest)
                            if (cat.description.isNotBlank()) {
                                Text(cat.description, style = MaterialTheme.typography.bodySmall, color = AmalForest.copy(alpha = 0.7f))
                            }
                        }
                        IconButton(onClick = { onMoveCategory(business.id, idx, true) }, enabled = idx > 0) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move category up")
                        }
                        IconButton(onClick = { onMoveCategory(business.id, idx, false) }, enabled = idx < categories.lastIndex) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move category down")
                        }
                        IconButton(onClick = { onDeleteCategory(business.id, cat.id) }) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete category", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Products Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Products (${products.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = AmalForest,
                )
                Button(
                    onClick = { showAddProduct = true },
                    enabled = categories.isNotEmpty(),
                    modifier = Modifier.testTag("add_product_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = AmalForest, contentColor = AmalGold),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Product")
                }
            }
        }

        if (products.isEmpty()) {
            item {
                AmalEmptyStateCard(
                    icon = Icons.Default.PhotoLibrary,
                    title = "No Menu Items Yet",
                    message = "Add dishes or drinks with ETB prices, Photo Picker photos, and Gemini AI descriptions.",
                )
            }
        } else {
            val catNames = categories.associate { it.id to it.name }
            itemsIndexed(products, key = { _, p -> p.id }) { idx, product ->
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFFD5DDD8)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        ProductThumbnail(
                            imageKey = product.imageKey,
                            contentDescription = product.name,
                            lowBandwidthMode = lowBandwidthMode,
                            modifier = Modifier.size(64.dp),
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = product.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = AmalForest,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "${catNames[product.categoryId] ?: "General"} • ${AmalLocalization.formatEtb(product.priceEtb)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmalEmerald,
                            )
                            if (product.description.isNotBlank()) {
                                Text(
                                    text = product.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmalForest.copy(alpha = 0.72f),
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Switch(
                                checked = product.available,
                                onCheckedChange = { onToggleProductAvailability(business.id, product) },
                            )
                            Row {
                                IconButton(onClick = { onMoveProduct(business.id, idx, true) }, enabled = idx > 0) {
                                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move product up", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onDeleteProduct(business.id, product.id) }) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete product", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCategory) {
        AddCategoryDialog(
            onDismiss = { showAddCategory = false },
            onAdd = { name, desc ->
                onAddCategory(business.id, name, desc, categories.size)
                showAddCategory = false
            },
        )
    }

    if (showAddProduct) {
        AddProductDialog(
            business = business,
            categories = categories,
            menuAiState = menuAiState,
            onGenerateAiCopy = { rawDish -> onGenerateAiCopy(business.name, business.businessType, rawDish) },
            onDismiss = { showAddProduct = false },
            onAdd = { catId, name, desc, price, imgKey, tag ->
                onAddProduct(business.id, catId, name, desc, price, imgKey, tag, products.size)
                showAddProduct = false
            },
        )
    }
}

@Composable
private fun AddCategoryDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, description: String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Menu Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name *") },
                    placeholder = { Text("e.g., Traditional Coffee") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                )
            }
        },
        confirmButton = {
            Button(onClick = { onAdd(name, description) }, enabled = name.trim().isNotEmpty()) {
                Text("Add")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AddProductDialog(
    business: Business,
    categories: List<MenuCategory>,
    menuAiState: AiTaskState<AiMenuSuggestion>,
    onGenerateAiCopy: (String) -> Unit,
    onDismiss: () -> Unit,
    onAdd: (categoryId: String, name: String, description: String, priceEtb: Double, imageKey: String, dietaryTag: String) -> Unit,
) {
    var selectedCatId by remember { mutableStateOf(categories.firstOrNull()?.id.orEmpty()) }
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("120") }
    var dietaryTag by remember { mutableStateOf("") }
    var imageKey by remember { mutableStateOf("coffee") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            imageKey = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Menu Item") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Category", style = MaterialTheme.typography.labelMedium)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = cat.id == selectedCatId,
                            onClick = { selectedCatId = cat.id },
                            label = { Text(cat.name) },
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Product Name *") },
                    placeholder = { Text("e.g., Jimma Jebena Buna") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = { onGenerateAiCopy(name) },
                        enabled = name.isNotBlank() && menuAiState !is AiTaskState.Loading,
                        modifier = Modifier.weight(1f),
                    ) {
                        if (menuAiState is AiTaskState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("AI Polish Copy")
                    }
                }
                if (menuAiState is AiTaskState.Success) {
                    Surface(
                        color = AmalEmerald.copy(alpha = 0.1f),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("AI Suggestion Ready", style = MaterialTheme.typography.labelSmall, color = AmalEmerald)
                            Text(menuAiState.data.description, style = MaterialTheme.typography.bodySmall)
                            TextButton(
                                onClick = {
                                    name = menuAiState.data.title
                                    description = menuAiState.data.description
                                    dietaryTag = menuAiState.data.dietaryTag
                                },
                            ) {
                                Text("Apply Suggestion")
                            }
                        }
                    }
                } else if (menuAiState is AiTaskState.Error) {
                    Text(menuAiState.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Price (ETB) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dietaryTag,
                    onValueChange = { dietaryTag = it },
                    label = { Text("Tag (e.g., Fasting, Spicy, House Roast)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Product Photo (Zero-Permission Picker or Preset)", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = imageKey == "coffee", onClick = { imageKey = "coffee" }, label = { Text("Coffee") })
                    FilterChip(selected = imageKey == "platter", onClick = { imageKey = "platter" }, label = { Text("Platter") })
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pick Photo")
                    }
                }
            }
        },
        confirmButton = {
            val parsedPrice = priceText.toDoubleOrNull() ?: -1.0
            Button(
                onClick = { onAdd(selectedCatId, name, description, parsedPrice, imageKey, dietaryTag) },
                enabled = selectedCatId.isNotBlank() && name.trim().isNotEmpty() && parsedPrice >= 0.0,
            ) {
                Text("Save Item")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
