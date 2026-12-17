package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.core.QrCodeEncoder
import com.example.ui.theme.AmalForest
import com.example.ui.theme.AmalForestDarkSurface
import com.example.ui.theme.AmalGold
import com.example.ui.theme.AmalMint
import com.example.ui.theme.AmalPine
import com.example.ui.theme.AmalWarmOffWhite
import java.io.File
import java.io.FileOutputStream

@Composable
fun RealQrCodeCanvas(
    url: String,
    modifier: Modifier = Modifier,
    darkColor: Color = AmalForest,
    lightColor: Color = AmalWarmOffWhite,
) {
    val matrix = remember(url) { QrCodeEncoder.encode(url) }
    Surface(
        color = lightColor,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(2.dp, AmalGold.copy(alpha = 0.65f)),
        modifier = modifier,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            val quiet = 2
            val total = matrix.size + quiet * 2
            val cellSize = minOf(size.width, size.height) / total.toFloat()
            val offsetX = (size.width - cellSize * total) / 2f
            val offsetY = (size.height - cellSize * total) / 2f

            drawRect(color = lightColor)
            for (r in 0 until matrix.size) {
                for (c in 0 until matrix.size) {
                    if (matrix.modules[r][c]) {
                        drawRect(
                            color = darkColor,
                            topLeft = Offset(
                                x = offsetX + (c + quiet) * cellSize,
                                y = offsetY + (r + quiet) * cellSize,
                            ),
                            size = Size(cellSize + 0.5f, cellSize + 0.5f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProductThumbnail(
    imageKey: String,
    contentDescription: String,
    lowBandwidthMode: Boolean,
    modifier: Modifier = Modifier,
) {
    if (lowBandwidthMode) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(AmalPine.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.RestaurantMenu,
                contentDescription = contentDescription,
                tint = AmalPine,
                modifier = Modifier.size(24.dp),
            )
        }
        return
    }

    when {
        imageKey.startsWith("content://") || imageKey.startsWith("http") -> {
            AsyncImage(
                model = Uri.parse(imageKey),
                contentDescription = contentDescription,
                modifier = modifier.clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop,
            )
        }
        imageKey == "platter" -> {
            Image(
                painter = painterResource(id = R.drawable.img_traditional_platter_1797543303548),
                contentDescription = contentDescription,
                modifier = modifier.clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop,
            )
        }
        imageKey == "hero" -> {
            Image(
                painter = painterResource(id = R.drawable.img_amal_hero_banner_1797543304589),
                contentDescription = contentDescription,
                modifier = modifier.clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop,
            )
        }
        else -> {
            Image(
                painter = painterResource(id = R.drawable.img_ethiopian_coffee_menu_1797543302350),
                contentDescription = contentDescription,
                modifier = modifier.clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
fun BentoKpiCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color = AmalMint,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = AmalForestDarkSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, AmalPine),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = AmalWarmOffWhite.copy(alpha = 0.72f),
                )
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = AmalWarmOffWhite,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
        }
    }
}

@Composable
fun AmalEmptyStateCard(
    icon: ImageVector,
    title: String,
    message: String,
    darkSurface: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    val bg = if (darkSurface) AmalForestDarkSurface else Color.White
    val border = if (darkSurface) AmalPine else Color(0xFFD5DDD8)
    val textColor = if (darkSurface) AmalWarmOffWhite else AmalForest
    Surface(
        color = bg,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = AmalGold,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = textColor,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor.copy(alpha = 0.74f),
            )
            if (action != null) {
                Spacer(modifier = Modifier.height(4.dp))
                action()
            }
        }
    }
}

fun shareQrCodeUrl(context: Context, businessName: String, url: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "$businessName — AMAL Digital Menu")
        putExtra(Intent.EXTRA_TEXT, "Scan or open $businessName's live digital menu on AMAL:\n$url")
    }
    context.startActivity(Intent.createChooser(sendIntent, "Share AMAL QR Menu Link"))
}

fun saveQrPngToCacheAndShare(context: Context, businessName: String, slug: String, url: String): Result<String> {
    return try {
        val bmp = QrCodeEncoder.renderBitmap(url, pixelSize = 900)
        val dir = File(context.cacheDir, "qr_exports").apply { mkdirs() }
        val file = File(dir, "amal-qr-$slug.png")
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        Result.success(file.absolutePath)
    } catch (e: Exception) {
        Result.failure(e)
    }
}
