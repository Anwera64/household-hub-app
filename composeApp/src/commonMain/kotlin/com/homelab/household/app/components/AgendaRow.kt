package com.homelab.household.app.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import com.homelab.household.app.theme.HearthShapes
import com.homelab.household.app.theme.HearthTheme
import com.homelab.household.app.theme.PreviewDayNight
import com.homelab.household.app.util.hexColor

/**
 * One event on a day's card (canvas: AgendaRow): when it is, what it is and where. The bar between
 * them is split evenly between the [colours] of the members it belongs to. [onClick] opens the event.
 */
@Composable
fun AgendaRow(
    time: String,
    title: String,
    place: String,
    colours: List<String>,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val colors = HearthTheme.colors
    val type = HearthTheme.typography
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
            .height(IntrinsicSize.Min)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(HearthTheme.spacing.md),
    ) {
        Text(
            text = time,
            modifier = Modifier
                .width(HearthTheme.size.touchTarget)
                .padding(top = HearthTheme.spacing.xxs),
            style = type.mono,
            color = colors.textMuted,
        )
        Column(
            modifier = Modifier
                .width(HearthTheme.spacing.xs)
                .fillMaxHeight()
                .clip(HearthShapes.pill),
        ) {
            colours.forEach { colour ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(hexColor(colour, fallback = colors.primary)),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.xxs),
        ) {
            Text(title, style = type.bodyStrong, color = colors.textPrimary)
            if (place.isNotEmpty()) Text(place, style = type.caption, color = colors.textMuted)
        }
    }
}

@PreviewDayNight
@Composable
private fun AgendaRowPreview() {
    ComponentPreview {
        AgendaRow("08:00", "Clinic run", "Hospital Clínic · Liam", colours = listOf("#C05638"))
        AgendaRow("All day", "Marta stays over", "Home · both", colours = listOf("#3C6E4E", "#C05638"))
    }
}
