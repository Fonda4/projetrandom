package com.riftbound.vault.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.riftbound.vault.R
import com.riftbound.vault.domain.model.ImageQualityTier
import com.riftbound.vault.domain.model.RiftCard
import com.riftbound.vault.ui.theme.ArcaneDomainPalette
import com.riftbound.vault.ui.theme.HextechGoldLight
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.shimmer

/**
 * Displays Riftbound card artwork with Coil disk caching, optional shared [Shimmer] placeholder,
 * clean TCGplayer scan border cropping, and an informative offline/failure fallback card visual.
 */
@Composable
fun CardArtworkImage(
    card: RiftCard,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    clipShape: Shape? = null,
    sharedShimmer: Shimmer? = null,
    compactPlaceholder: Boolean = false,
    qualityTier: ImageQualityTier = ImageQualityTier.THUMBNAIL
) {
    val domainStyle = remember(card.domains) { ArcaneDomainPalette.forCard(card) }
    val backdropBrush = remember(card.id, card.domains) { ArcaneDomainPalette.cardBackgroundBrush(card) }
    var imageState by remember(card.imageUrl) {
        mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Loading(null))
    }

    Box(
        modifier = modifier.background(backdropBrush),
        contentAlignment = Alignment.Center
    ) {
        if (card.imageUrl.isNotBlank()) {
            val imageRequest = rememberCardImageRequest(
                rawUrl = card.imageUrl,
                tier = qualityTier
            )
            AsyncImage(
                model = imageRequest,
                contentDescription = contentDescription,
                contentScale = if (card.isLandscape) ContentScale.Fit else ContentScale.Crop,
                onState = { state -> imageState = state },
                modifier = Modifier
                    .fillMaxSize()
                    .cardImageFraming(
                        imageUrl = card.imageUrl,
                        clipShape = clipShape,
                        isLandscape = card.isLandscape
                    )
            )
        }

        val showShimmer = card.imageUrl.isNotBlank() && imageState is AsyncImagePainter.State.Loading
        val showErrorFallback = card.imageUrl.isBlank() || imageState is AsyncImagePainter.State.Error

        if (showShimmer) {
            val shimmerModifier = if (sharedShimmer != null) {
                Modifier.shimmer(sharedShimmer)
            } else {
                Modifier.shimmer()
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(shimmerModifier)
                    .background(domainStyle.surfaceTop.copy(alpha = 0.85f))
            )
        } else if (showErrorFallback) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compactPlaceholder) 6.dp else 12.dp)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_layers),
                    contentDescription = null,
                    tint = domainStyle.glow.copy(alpha = 0.85f),
                    modifier = Modifier.size(if (compactPlaceholder) 20.dp else 28.dp)
                )
                Text(
                    text = card.name,
                    style = if (compactPlaceholder) {
                        MaterialTheme.typography.labelSmall
                    } else {
                        MaterialTheme.typography.labelMedium
                    },
                    fontWeight = FontWeight.SemiBold,
                    color = HextechGoldLight,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp)
                )
                Text(
                    text = card.displayNumber,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFA8B8CE),
                    maxLines = 1
                )
            }
        }
    }
}
