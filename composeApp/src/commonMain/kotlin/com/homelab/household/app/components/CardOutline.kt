package com.homelab.household.app.components

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.homelab.household.app.theme.HearthShapes
import com.homelab.household.app.theme.HearthTheme

/**
 * The hairline around a card, following its corners (canvas: `edge="hairline"`): for a card on a
 * ground of its own colour, and for the quiet row a card becomes once it is answered.
 */
@Composable
internal fun Modifier.cardOutline(): Modifier =
    border(HearthTheme.size.hairline, HearthTheme.colors.outlineSoft, HearthShapes.bento)
