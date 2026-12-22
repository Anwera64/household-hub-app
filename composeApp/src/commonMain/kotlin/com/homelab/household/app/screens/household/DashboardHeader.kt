package com.homelab.household.app.screens.household

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.homelab.household.app.components.ComponentPreview
import com.homelab.household.app.components.MemberAvatar
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.app_name
import com.homelab.household.app.resources.dashboard_section
import com.homelab.household.app.resources.profile_open
import com.homelab.household.app.theme.HearthTheme
import com.homelab.household.app.theme.PreviewDayNight
import com.homelab.household.presentation.household.HouseholdPerson
import org.jetbrains.compose.resources.stringResource

/**
 * The top of a dashboard (canvas: DashboardHeader): the app, which [section] this is, and your own
 * avatar, which opens your profile. It is a bar, so it pads the window's insets itself.
 */
@Composable
fun DashboardHeader(
    section: String,
    member: HouseholdPerson?,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = HearthTheme.colors
    val type = HearthTheme.typography
    val profile = stringResource(Res.string.profile_open)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
            )
            .padding(
                start = HearthTheme.spacing.xl,
                top = HearthTheme.spacing.xxl,
                end = HearthTheme.spacing.xl,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(HearthTheme.spacing.xs),
        ) {
            Text(stringResource(Res.string.app_name), style = type.heading, color = colors.textPrimary)
            Text(
                stringResource(Res.string.dashboard_section, section),
                style = type.heading,
                color = colors.textMuted,
            )
        }
        MemberAvatar(
            name = member?.name.orEmpty(),
            colour = member?.avatarColor.orEmpty(),
            size = HearthTheme.size.touchTarget,
            glyph = type.glyphMd,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onProfile)
                .semantics { contentDescription = profile },
        )
    }
}

@PreviewDayNight
@Composable
private fun DashboardHeaderPreview() {
    ComponentPreview {
        DashboardHeader(
            section = "Schedule",
            member = HouseholdPerson(id = "emma", name = "Emma", avatarColor = "#3C6E4E", isYou = true),
            onProfile = {},
        )
    }
}
