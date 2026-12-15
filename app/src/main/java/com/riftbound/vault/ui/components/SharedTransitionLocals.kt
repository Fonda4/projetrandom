@file:OptIn(ExperimentalSharedTransitionApi::class)

package com.riftbound.vault.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }
val LocalAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

private val CardHeroBoundsTransform = BoundsTransform { _, _ ->
    spring(
        dampingRatio = 0.84f,
        stiffness = Spring.StiffnessMediumLow
    )
}

@Composable
fun Modifier.cardHeroSharedElement(cardId: String): Modifier {
    val sharedScope = LocalSharedTransitionScope.current
    val animatedScope = LocalAnimatedVisibilityScope.current
    if (sharedScope == null || animatedScope == null) return this
    return with(sharedScope) {
        this@cardHeroSharedElement.sharedElement(
            sharedContentState = rememberSharedContentState(key = "card_art_$cardId"),
            animatedVisibilityScope = animatedScope,
            boundsTransform = CardHeroBoundsTransform
        )
    }
}
