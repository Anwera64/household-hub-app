package com.homelab.household.app.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import com.homelab.household.app.icons.HearthIcon
import com.homelab.household.app.icons.HearthIconImage
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.notice_hide
import com.homelab.household.app.resources.notice_see_which
import com.homelab.household.app.resources.notice_unread_member
import com.homelab.household.app.resources.notice_unread_person
import com.homelab.household.app.resources.notice_unread_several
import com.homelab.household.app.resources.notice_unread_yours
import com.homelab.household.app.theme.HearthShapes
import com.homelab.household.app.theme.HearthTheme
import com.homelab.household.app.theme.PreviewDayNight
import com.homelab.household.presentation.household.UnreadCalendars
import com.homelab.household.presentation.household.UnreadPerson
import org.jetbrains.compose.resources.stringResource

/**
 * Something is missing from the events around it, and the rest can be trusted (canvas:
 * ScheduleNotice). A line between two hairlines rather than a card, so it never reads as an event.
 *
 * [names] are lines under the text. When [action] opens and closes them, [expanded] says which way
 * they are, and [otherAction] is its other label: the button keeps the room of the wider one, so the
 * text beside it doesn't wrap anew on a tap.
 */
@Composable
fun ScheduleNotice(
    text: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {},
    names: List<String> = emptyList(),
    expanded: Boolean? = null,
    otherAction: String? = null,
) {
    val colors = HearthTheme.colors
    val type = HearthTheme.typography
    val spacing = HearthTheme.spacing
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = HearthTheme.size.hairline, color = colors.outlineSoft)
        Column(modifier = Modifier.padding(horizontal = spacing.xs, vertical = spacing.sm)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = HearthTheme.size.touchTarget),
                horizontalArrangement = Arrangement.spacedBy(spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HearthIconImage(
                    icon = HearthIcon.Warning,
                    contentDescription = null,
                    size = HearthTheme.size.iconSm,
                    tint = colors.textMuted,
                )
                Text(text, modifier = Modifier.weight(1f), style = type.caption, color = colors.textMuted)
                if (action != null) NoticeButton(action, onAction, expanded, otherAction)
            }
            if (names.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(start = HearthTheme.size.iconSm + spacing.sm, bottom = spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    names.forEach { Text(it, style = type.caption, color = colors.textMuted) }
                }
            }
        }
        HorizontalDivider(thickness = HearthTheme.size.hairline, color = colors.outlineSoft)
    }
}

@Composable
private fun NoticeButton(
    label: String,
    onClick: () -> Unit,
    expanded: Boolean?,
    otherLabel: String?,
) {
    val style = HearthTheme.typography.labelStrong
    TextButton(
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = HearthTheme.size.touchTarget)
            .semantics {
                val toggle = {
                    onClick()
                    true
                }
                when (expanded) {
                    true -> collapse(action = toggle)
                    false -> expand(action = toggle)
                    null -> Unit
                }
            },
        shape = HearthShapes.button,
        colors = ButtonDefaults.textButtonColors(contentColor = HearthTheme.colors.primary),
        contentPadding = PaddingValues(horizontal = HearthTheme.spacing.none),
    ) {
        Box(contentAlignment = Alignment.CenterEnd) {
            if (otherLabel != null) {
                Text(
                    text = otherLabel,
                    modifier = Modifier
                        .alpha(0f)
                        .clearAndSetSemantics {},
                    style = style,
                )
            }
            Text(label, style = style)
        }
    }
}

/** Which calendars' events are missing: the one named, or how many, with See which to name them all. */
@Composable
fun UnreadCalendarsNotice(
    unread: UnreadCalendars,
    named: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (unread) {
        is UnreadCalendars.One -> {
            ScheduleNotice(
                text =
                    if (unread.isYours) {
                        stringResource(Res.string.notice_unread_yours, unread.calendar)
                    } else {
                        stringResource(Res.string.notice_unread_member, unread.owner, unread.calendar)
                    },
                modifier = modifier,
            )
        }

        is UnreadCalendars.Several -> {
            val seeWhich = stringResource(Res.string.notice_see_which)
            val hide = stringResource(Res.string.notice_hide)
            val people =
                unread.people.map { person ->
                    stringResource(Res.string.notice_unread_person, person.name, person.calendars.joinToString(", "))
                }
            ScheduleNotice(
                text = stringResource(Res.string.notice_unread_several, unread.count),
                modifier = modifier,
                action = if (named) hide else seeWhich,
                onAction = onToggle,
                names = if (named) people else emptyList(),
                expanded = named,
                otherAction = if (named) seeWhich else hide,
            )
        }
    }
}

@PreviewDayNight
@Composable
private fun ScheduleNoticePreview() {
    val several =
        UnreadCalendars.Several(
            count = 3,
            people = listOf(UnreadPerson("Emma", listOf("Home")), UnreadPerson("Liam", listOf("Work", "Gym"))),
        )
    ComponentPreview {
        UnreadCalendarsNotice(UnreadCalendars.One("Work", owner = "Liam", isYours = false), named = false, onToggle = {
        })
        UnreadCalendarsNotice(several, named = false, onToggle = {})
        UnreadCalendarsNotice(several, named = true, onToggle = {})
    }
}
