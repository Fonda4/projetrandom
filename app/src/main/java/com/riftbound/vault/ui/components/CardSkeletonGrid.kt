package com.riftbound.vault.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.HextechSurfaceHigh
import com.riftbound.vault.ui.theme.HextechSurfaceVariant
import com.valentinilk.shimmer.Shimmer
import com.valentinilk.shimmer.ShimmerBounds
import com.valentinilk.shimmer.rememberShimmer
import com.valentinilk.shimmer.shimmer

@Composable
fun CardSkeletonGridItem(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    sharedShimmer: Shimmer? = null
) {
    val activeShimmer = sharedShimmer ?: rememberShimmer(shimmerBounds = ShimmerBounds.Window)
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .shimmer(activeShimmer)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(0.716f)
                    .background(HextechSurfaceVariant)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = if (compact) 6.dp else 10.dp, vertical = if (compact) 6.dp else 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(if (compact) 11.dp else 13.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(HextechSurfaceHigh)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .width(if (compact) 46.dp else 68.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(HextechSurfaceVariant)
                    )
                    if (!compact) {
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(HextechGold.copy(alpha = 0.25f))
                        )
                    }
                }
            }
        }
    }
}

fun LazyGridScope.cardSkeletonItems(
    count: Int = 8,
    compact: Boolean = false,
    progressText: String? = null,
    sharedShimmer: Shimmer? = null
) {
    if (!progressText.isNullOrBlank()) {
        item(key = "skeleton_caption", span = { GridItemSpan(maxLineSpan) }, contentType = "skeleton_caption") {
            Text(
                text = progressText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
    }
    items(count = count, key = { idx -> "skeleton_card_$idx" }, contentType = { "skeleton_card" }) {
        CardSkeletonGridItem(
            compact = compact,
            sharedShimmer = sharedShimmer,
            modifier = Modifier.padding(horizontal = if (compact) 2.dp else 8.dp)
        )
    }
}
