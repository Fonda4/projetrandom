package com.riftbound.vault.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.ImageQualityTier
import com.riftbound.vault.domain.model.RegionTheme
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.ui.theme.RegionMotifKind
import com.riftbound.vault.ui.theme.RegionPalettes
import kotlin.math.cos
import kotlin.math.sin

/**
 * Loads an official Riot region crest via Coil 3 (disk cached) with monochrome vector fallback
 * if offline prior to initial cache.
 */
@Composable
fun RegionCrestBadge(
    crestUrl: String,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
    contentDescription: String? = null
) {
    var failed by remember(crestUrl) { mutableStateOf(false) }
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (!failed && crestUrl.isNotBlank()) {
            val crestRequest = rememberCardImageRequest(
                rawUrl = crestUrl,
                tier = ImageQualityTier.THUMBNAIL
            )
            AsyncImage(
                model = crestRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                colorFilter = ColorFilter.tint(tint),
                onState = { state ->
                    failed = state is AsyncImagePainter.State.Error
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                painter = painterResource(R.drawable.ic_layers),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(size * 0.8f)
            )
        }
    }
}

/**
 * Subtle (~5% opacity) region-specific geometric vector pattern for headers.
 */
@Composable
fun RegionMotifBackground(
    motifKind: RegionMotifKind,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = Stroke(width = 1.4.dp.toPx())
        val c = tint.copy(alpha = 0.06f)
        val w = size.width
        val h = size.height
        when (motifKind) {
            RegionMotifKind.HEX_GRID -> {
                val r = 22.dp.toPx()
                for (ix in 0..3) {
                    val cx = w - (ix * r * 1.9f) - r
                    val cy = if (ix % 2 == 0) h * 0.35f else h * 0.7f
                    val path = Path()
                    for (k in 0..5) {
                        val ang = Math.toRadians((k * 60).toDouble())
                        val px = cx + (r * cos(ang)).toFloat()
                        val py = cy + (r * sin(ang)).toFloat()
                        if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                    }
                    path.close()
                    drawPath(path, c, style = stroke)
                }
            }
            RegionMotifKind.JADE_DIAMOND, RegionMotifKind.PETRICITE_CHEVRON -> {
                val step = 28.dp.toPx()
                for (i in 0..4) {
                    val x = w - i * step * 1.4f - step
                    val p = Path().apply {
                        moveTo(x, h * 0.12f)
                        lineTo(x + step * 0.6f, h * 0.5f)
                        lineTo(x, h * 0.88f)
                        lineTo(x - step * 0.6f, h * 0.5f)
                        close()
                    }
                    drawPath(p, c, style = stroke)
                }
            }
            RegionMotifKind.PETAL_ARC, RegionMotifKind.CELESTIAL_ORB, RegionMotifKind.SOLAR_DISC -> {
                drawCircle(c, radius = h * 0.62f, center = Offset(w * 0.88f, h * 0.48f), style = stroke)
                drawCircle(c, radius = h * 0.40f, center = Offset(w * 0.88f, h * 0.48f), style = stroke)
                drawCircle(c, radius = h * 0.18f, center = Offset(w * 0.88f, h * 0.48f), style = stroke)
            }
            RegionMotifKind.FROST_SHARD, RegionMotifKind.IRON_SPIRE -> {
                for (i in 0..4) {
                    val bx = w * (0.65f + i * 0.08f)
                    drawLine(c, Offset(bx, 0f), Offset(bx - 18.dp.toPx(), h), strokeWidth = 1.6.dp.toPx())
                }
            }
            RegionMotifKind.MIST_WAVE, RegionMotifKind.VOID_RIFT -> {
                for (row in 1..3) {
                    val y = h * row * 0.28f
                    val p = Path().apply {
                        moveTo(w * 0.45f, y)
                        quadraticTo(w * 0.65f, y - 14.dp.toPx(), w * 0.82f, y)
                        quadraticTo(w * 0.92f, y + 10.dp.toPx(), w, y - 4.dp.toPx())
                    }
                    drawPath(p, c, style = stroke)
                }
            }
        }
    }
}

/**
 * 2-column grid selector for all 10 Runeterra themes, displayed exclusively inside SettingsScreen.
 */
@Composable
fun RegionThemeGridSection(
    selectedTheme: RegionTheme,
    representativeArtworks: Map<RegionTheme, RiftCard>,
    onSelectTheme: (RegionTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    val rows = remember { RegionTheme.entries.chunked(2) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        rows.forEach { rowThemes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowThemes.forEach { theme ->
                    RegionThemeTile(
                        theme = theme,
                        artworkCard = representativeArtworks[theme],
                        selected = theme == selectedTheme,
                        onClick = { onSelectTheme(theme) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowThemes.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun RegionThemeTile(
    theme: RegionTheme,
    artworkCard: RiftCard?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val spec = remember(theme) { RegionPalettes.forTheme(theme) }
    val scheme = spec.colorScheme
    val shape = RoundedCornerShape(14.dp)

    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(
            width = if (selected) 2.2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else scheme.outline
        ),
        modifier = modifier
            .clip(shape)
            .semantics {
                this.selected = selected
                contentDescription = "Thème ${theme.displayName}, ${if (theme.isLight) "clair" else "sombre"}"
            }
            .clickable(role = Role.RadioButton) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Preview header with representative Room card artwork + AA scrim + Riot crest
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(82.dp)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(spec.chrome.headerGradientTop, spec.chrome.headerGradientMid)
                        )
                    )
            ) {
                if (artworkCard != null && artworkCard.imageUrl.isNotBlank()) {
                    val artworkRequest = rememberCardImageRequest(
                        rawUrl = artworkCard.imageUrl,
                        tier = ImageQualityTier.THUMBNAIL
                    )
                    AsyncImage(
                        model = artworkRequest,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    scheme.background.copy(alpha = 0.25f),
                                    scheme.surface.copy(alpha = 0.88f)
                                )
                            )
                        )
                )

                // Official Riot crest badge
                Surface(
                    color = scheme.primaryContainer,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(7.dp)
                        .size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        RegionCrestBadge(
                            crestUrl = theme.crestUrl,
                            tint = scheme.onPrimaryContainer,
                            size = 18.dp
                        )
                    }
                }

                // Selected checkmark
                if (selected) {
                    Surface(
                        color = scheme.primary,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(7.dp)
                            .size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Thème actif",
                                tint = scheme.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                // 3-dot palette preview
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(7.dp)
                ) {
                    listOf(scheme.primary, scheme.secondary, scheme.surface).forEach { dot ->
                        Surface(
                            color = dot,
                            shape = CircleShape,
                            border = BorderStroke(0.7.dp, scheme.outline),
                            modifier = Modifier.size(10.dp)
                        ) {}
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = theme.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = scheme.secondaryContainer,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (theme.isLight) "Clair" else "Sombre",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = theme.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
