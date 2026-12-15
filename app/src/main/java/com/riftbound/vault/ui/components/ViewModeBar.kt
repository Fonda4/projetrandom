package com.riftbound.vault.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.riftbound.vault.R
import com.riftbound.vault.ui.theme.HextechGold
import com.riftbound.vault.ui.theme.HextechGoldLight

enum class CardBrowserMode {
    GRID_DETAILED,
    GRID_COMPACT,
    CAROUSEL_3D
}

@Composable
fun ViewModeAndDensityBar(
    mode: CardBrowserMode,
    allowCarousel: Boolean,
    countLabel: String,
    onModeChange: (CardBrowserMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = countLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier.padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModeToggleIconButton(
                    iconRes = R.drawable.ic_catalog_grid,
                    label = "Grille détaillée (2 colonnes)",
                    selected = mode == CardBrowserMode.GRID_DETAILED,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onModeChange(CardBrowserMode.GRID_DETAILED)
                    }
                )
                ModeToggleIconButton(
                    iconRes = R.drawable.ic_grid_compact,
                    label = "Grille compacte (3 colonnes)",
                    selected = mode == CardBrowserMode.GRID_COMPACT,
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onModeChange(CardBrowserMode.GRID_COMPACT)
                    }
                )
                if (allowCarousel) {
                    ModeToggleIconButton(
                        iconRes = R.drawable.ic_view_carousel,
                        label = "Vitrine Classeur 3D",
                        selected = mode == CardBrowserMode.CAROUSEL_3D,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onModeChange(CardBrowserMode.CAROUSEL_3D)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeToggleIconButton(
    iconRes: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) HextechGold.copy(alpha = 0.22f) else Color.Transparent,
        shape = RoundedCornerShape(9.dp),
        border = if (selected) BorderStroke(1.dp, HextechGoldLight.copy(alpha = 0.6f)) else null
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
                .size(40.dp)
                .semantics { stateDescription = if (selected) "Actif" else "Inactif" }
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = if (selected) HextechGoldLight else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
