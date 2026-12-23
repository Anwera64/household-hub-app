package com.homelab.household.app.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.event_details_calendar
import com.homelab.household.app.resources.event_details_edit
import com.homelab.household.app.resources.event_details_notes
import com.homelab.household.app.resources.event_details_repeats
import com.homelab.household.app.resources.event_details_when
import com.homelab.household.app.resources.event_details_where
import com.homelab.household.app.resources.event_details_whose
import com.homelab.household.app.theme.HearthShapes
import com.homelab.household.app.theme.HearthTheme
import com.homelab.household.app.theme.PreviewDayNight
import com.homelab.household.app.util.MONTHS
import com.homelab.household.app.util.WEEKDAYS
import com.homelab.household.presentation.eventdetails.EventChange
import com.homelab.household.presentation.eventdetails.EventDetails
import com.homelab.household.presentation.household.HouseholdPerson
import org.jetbrains.compose.resources.stringResource

/** Tags the sheet's insides, so a test can tell its words from the same ones on the screen under it. */
internal const val EVENT_DETAILS_TAG = "event-details"

/** Tags what scrolls in the sheet once an event has more to say than the screen has room for. */
internal const val EVENT_DETAILS_SCROLL_TAG = "event-details-scroll"

/**
 * An event's details (canvas: EventDetailsSheet), over whichever screen it was tapped on. Nothing is
 * changed here: [onEdit] asks for the change in a chat, and an event you can't change says why instead.
 *
 * As tall as what it says and never taller than the screen: a long note scrolls, with the title above
 * it and Edit below it staying in view.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventDetailsSheet(
    details: EventDetails,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = HearthTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = HearthShapes.sheet,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        EventDetailsBody(details = details, onEdit = onEdit)
    }
}

@Composable
private fun EventDetailsBody(
    details: EventDetails,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = HearthTheme.spacing
    val scroll = rememberScrollState()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(EVENT_DETAILS_TAG),
    ) {
        Text(
            text = details.title,
            modifier = Modifier
                .padding(start = spacing.xxl, end = spacing.xxl, bottom = spacing.xl)
                .semantics { heading() },
            style = HearthTheme.typography.title,
            color = HearthTheme.colors.textPrimary,
        )
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fadeWhileMoreIsBelow(scroll, fade = spacing.xxxl, into = HearthTheme.colors.surface)
                .testTag(EVENT_DETAILS_SCROLL_TAG)
                .verticalScroll(scroll)
                .padding(horizontal = spacing.xxl)
                // Half of the gap over Edit scrolls away with a note that is longer than the sheet.
                .padding(bottom = if (details.change == EventChange.Allowed) spacing.md else spacing.none),
            verticalArrangement = Arrangement.spacedBy(spacing.xl),
        ) {
            DetailRows(details)
            details.notes?.let { Notes(it) }
        }
        Foot(details, onEdit)
    }
}

@Composable
private fun DetailRows(details: EventDetails) {
    Column(verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.md)) {
        DetailRow(stringResource(Res.string.event_details_when), whenWords(details))
        details.repeat?.let { repeat ->
            DetailRow(stringResource(Res.string.event_details_repeats), repeatWords(repeat, WEEKDAYS, MONTHS))
        }
        details.place?.let { DetailRow(stringResource(Res.string.event_details_where), it) }
        if (details.owners.isNotEmpty()) {
            DetailRow(stringResource(Res.string.event_details_whose)) { Owners(details.owners) }
        }
        if (details.calendars.isNotEmpty()) {
            DetailRow(stringResource(Res.string.event_details_calendar), listWords(details.calendars))
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
) = DetailRow(label) { DetailValue(value) }

/** What the row is about, and beside it, lined up with the other rows', what it says. */
@Composable
private fun DetailRow(
    label: String,
    modifier: Modifier = Modifier,
    value: @Composable () -> Unit,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(HearthTheme.spacing.lg),
    ) {
        Text(
            text = label,
            modifier = Modifier
                .width(HearthTheme.size.detailLabel)
                .alignByBaseline(),
            style = HearthTheme.typography.label,
            color = HearthTheme.colors.textMuted,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .alignByBaseline(),
        ) {
            value()
        }
    }
}

@Composable
private fun DetailValue(text: String) {
    Text(text = text, style = HearthTheme.typography.body, color = HearthTheme.colors.textPrimary)
}

/** Their faces, each over the edge of the one before, then their names. */
@Composable
private fun Owners(owners: List<HouseholdPerson>) {
    val surface = HearthTheme.colors.surface
    val ring = HearthTheme.size.avatarRing
    Row(
        horizontalArrangement = Arrangement.spacedBy(HearthTheme.spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(-HearthTheme.spacing.sm)) {
            owners.forEach { owner ->
                MemberAvatar(
                    name = owner.name,
                    colour = owner.avatarColor,
                    size = HearthTheme.size.iconMd,
                    glyph = HearthTheme.typography.glyphXs,
                    modifier = Modifier.drawBehind {
                        drawCircle(surface, radius = size.minDimension / 2 + ring.toPx())
                    },
                )
            }
        }
        DetailValue(listWords(owners.map { it.name }))
    }
}

@Composable
private fun Notes(notes: String) {
    Column(verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.sm)) {
        Text(
            text = stringResource(Res.string.event_details_notes),
            style = HearthTheme.typography.overline,
            color = HearthTheme.colors.textMuted,
        )
        DetailValue(notes)
    }
}

/** Edit, or why there is none. */
@Composable
private fun Foot(
    details: EventDetails,
    onEdit: () -> Unit,
) {
    val spacing = HearthTheme.spacing
    val sides = Modifier
        .fillMaxWidth()
        .padding(horizontal = spacing.xxl)
    val reason = reasonWords(details.change)
    if (reason == null) {
        SecondaryButton(
            text = stringResource(Res.string.event_details_edit),
            onClick = onEdit,
            modifier = sides.padding(top = spacing.md, bottom = spacing.xxxl),
        )
    } else {
        Column(modifier = sides.padding(top = spacing.xl, bottom = spacing.xxxl)) {
            HorizontalDivider(color = HearthTheme.colors.outlineSoft)
            Text(
                text = reason,
                modifier = Modifier.padding(top = spacing.md),
                style = HearthTheme.typography.caption,
                color = HearthTheme.colors.textMuted,
            )
        }
    }
}

/** Fades the foot of what scrolls [into] the sheet, until its end is reached. */
private fun Modifier.fadeWhileMoreIsBelow(
    scroll: ScrollState,
    fade: Dp,
    into: Color,
) = drawWithContent {
    drawContent()
    if (scroll.canScrollForward) {
        val top = size.height - fade.toPx()
        drawRect(
            brush = Brush.verticalGradient(listOf(into.copy(alpha = 0f), into), startY = top, endY = size.height),
            topLeft = Offset(0f, top),
        )
    }
}

@PreviewDayNight
@Composable
private fun EventDetailsBodyPreview(
    @PreviewParameter(EventDetailsProvider::class) details: EventDetails,
) {
    HearthTheme {
        Surface(color = HearthTheme.colors.surface) {
            EventDetailsBody(details = details, onEdit = {})
        }
    }
}
