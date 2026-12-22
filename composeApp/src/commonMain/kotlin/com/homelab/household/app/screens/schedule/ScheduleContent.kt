package com.homelab.household.app.screens.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.homelab.household.app.components.AgendaRow
import com.homelab.household.app.components.BentoCard
import com.homelab.household.app.components.EmptyState
import com.homelab.household.app.components.EmptyStateAction
import com.homelab.household.app.components.EventDetailsSheet
import com.homelab.household.app.components.HearthBottomNav
import com.homelab.household.app.components.HearthScaffold
import com.homelab.household.app.components.NavTab
import com.homelab.household.app.components.PrimaryButton
import com.homelab.household.app.components.ScheduleNotice
import com.homelab.household.app.components.SecondaryButton
import com.homelab.household.app.components.SkeletonBlock
import com.homelab.household.app.components.SkeletonGroup
import com.homelab.household.app.components.UnreadCalendarsNotice
import com.homelab.household.app.icons.HearthIcon
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.calendar_connect
import com.homelab.household.app.resources.schedule_everyone
import com.homelab.household.app.resources.schedule_failed
import com.homelab.household.app.resources.schedule_next_week
import com.homelab.household.app.resources.schedule_next_week_failed
import com.homelab.household.app.resources.schedule_none_readable_line
import com.homelab.household.app.resources.schedule_none_readable_title
import com.homelab.household.app.resources.schedule_not_connected
import com.homelab.household.app.resources.schedule_not_connected_line
import com.homelab.household.app.resources.schedule_shares_nothing_line
import com.homelab.household.app.resources.schedule_shares_nothing_title
import com.homelab.household.app.resources.schedule_this_week
import com.homelab.household.app.resources.schedule_today
import com.homelab.household.app.resources.schedule_tomorrow
import com.homelab.household.app.resources.schedule_try_again
import com.homelab.household.app.resources.schedule_unreachable
import com.homelab.household.app.resources.tab_schedule
import com.homelab.household.app.screens.household.DashboardHeader
import com.homelab.household.app.theme.HearthShapes
import com.homelab.household.app.theme.HearthTheme
import com.homelab.household.app.theme.PreviewDayNight
import com.homelab.household.app.util.hexColor
import com.homelab.household.presentation.schedule.DayHeading
import com.homelab.household.presentation.schedule.DayName
import com.homelab.household.presentation.schedule.NextWeek
import com.homelab.household.presentation.schedule.ScheduleAction
import com.homelab.household.presentation.schedule.ScheduleDay
import com.homelab.household.presentation.schedule.ScheduleStatus
import com.homelab.household.presentation.schedule.ScheduleUiState
import com.homelab.household.presentation.schedule.ScheduleWeek
import com.homelab.household.presentation.schedule.WeekHeading
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.stringResource

/**
 * The household's week, and each week after it as the end of the list comes into view. The chips
 * stay put above the list, so whose events these are is never scrolled away.
 *
 * Stateless — [ScheduleScreen] owns the ViewModel.
 */
@Composable
fun ScheduleContent(
    state: ScheduleUiState,
    onAction: (ScheduleAction) -> Unit,
    tabs: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unanswered = state.status == ScheduleStatus.Unreachable || state.status == ScheduleStatus.Failed
    HearthScaffold(
        modifier = modifier,
        bottomBar = tabs,
        header = {
            Column {
                DashboardHeader(
                    section = stringResource(Res.string.tab_schedule),
                    member = state.you,
                    onProfile = { onAction(ScheduleAction.OpenProfile) },
                )
                if (!unanswered) MemberChips(state, onAction)
            }
        },
    ) { padding ->
        if (unanswered) {
            Unanswered(state.status, onAction, Modifier.padding(padding))
        } else {
            ScheduleList(state, onAction, padding)
        }
    }
    state.openEvent?.let { details ->
        EventDetailsSheet(
            details = details,
            onEdit = { onAction(ScheduleAction.EditEvent) },
            onDismiss = { onAction(ScheduleAction.CloseEvent) },
        )
    }
}

@Composable
private fun ScheduleList(
    state: ScheduleUiState,
    onAction: (ScheduleAction) -> Unit,
    padding: PaddingValues,
) {
    // Each chip has its own list, so each starts at its own today.
    val listState = rememberSaveable(state.chosen?.id, saver = LazyListState.Saver) { LazyListState() }
    LoadNextWeekAtTheEnd(state, listState, onAction)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        state = listState,
        contentPadding =
            PaddingValues(
                start = HearthTheme.spacing.xl,
                top = padding.calculateTopPadding(),
                end = HearthTheme.spacing.xl,
                bottom = padding.calculateBottomPadding() + HearthTheme.spacing.xl,
            ),
        verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.lg),
    ) {
        if (state.offersToConnect) {
            item(key = "connect") { ConnectCard(onAction) }
        }
        state.unread?.let { unread ->
            item(key = "unread") {
                UnreadCalendarsNotice(
                    unread = unread,
                    named = state.namesUnread,
                    onToggle = { onAction(ScheduleAction.ToggleUnreadable) },
                )
            }
        }
        when {
            state.status == ScheduleStatus.Loading -> item(key = "arriving") { ArrivingDays(state.arriving) }
            state.status == ScheduleStatus.NoneReadable -> item(key = "none-readable") { NoneReadable(onAction) }
            state.sharesNothing -> item(key = "shares-nothing") { SharesNothing(state.chosen?.name.orEmpty()) }
            else -> weeks(state, onAction)
        }
    }
}

private fun LazyListScope.weeks(
    state: ScheduleUiState,
    onAction: (ScheduleAction) -> Unit,
) {
    state.weeks.forEachIndexed { position, week ->
        when (week) {
            is ScheduleWeek.Quiet -> {
                item(key = quietKey(position)) { QuietWeek(week) }
            }

            is ScheduleWeek.Days -> {
                week.days.forEachIndexed { index, day ->
                    item(key = dayKey(position, index)) { DayCard(day, onAction) }
                }
            }
        }
    }
    when (val next = state.nextWeek) {
        NextWeek.Waiting -> {
            Unit
        }

        is NextWeek.Loading -> {
            item(key = "next-week") { ArrivingDays(listOf(next.firstDay), lines = LATER_LINES) }
        }

        is NextWeek.Failed -> {
            item(key = "next-week-failed") {
                ScheduleNotice(
                    text = stringResource(Res.string.schedule_next_week_failed, longDateWords(next.after)),
                    action = stringResource(Res.string.schedule_try_again),
                    onAction = { onAction(ScheduleAction.LoadNextWeek) },
                )
            }
        }
    }
}

private fun quietKey(position: Int) = "week-$position"

private fun dayKey(
    position: Int,
    index: Int,
) = "week-$position-$index"

/**
 * Asks for the next week once the last card is above the bottom bar. It looks for that card by its
 * key rather than for the end of the list: just after a week arrives, the layout still describes the
 * shorter list it replaced, whose end would be taken for this one's. A next week that failed is only
 * asked for again by its Try again.
 */
@Composable
private fun LoadNextWeekAtTheEnd(
    state: ScheduleUiState,
    listState: LazyListState,
    onAction: (ScheduleAction) -> Unit,
) {
    val act by rememberUpdatedState(onAction)
    val shows = state.status == ScheduleStatus.Ready && !state.sharesNothing && state.nextWeek == NextWeek.Waiting
    val lastKey =
        when (val last = state.weeks.lastOrNull().takeIf { shows }) {
            null -> null
            is ScheduleWeek.Quiet -> quietKey(state.weeks.lastIndex)
            is ScheduleWeek.Days -> dayKey(state.weeks.lastIndex, last.days.lastIndex)
        }
    LaunchedEffect(lastKey, listState) {
        if (lastKey == null) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            val bottom = layout.viewportEndOffset - layout.afterContentPadding
            layout.visibleItemsInfo.any { it.key == lastKey && it.offset < bottom }
        }.first { it }
        act(ScheduleAction.LoadNextWeek)
    }
}

/** Everyone, then each member in their own colour. */
@Composable
private fun MemberChips(
    state: ScheduleUiState,
    onAction: (ScheduleAction) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .horizontalScroll(rememberScrollState())
            // Less than the canvas draws: each chip brings the rest of its touch target with it.
            .padding(
                start = HearthTheme.spacing.xl,
                top = HearthTheme.spacing.xs,
                end = HearthTheme.spacing.xl,
                bottom = HearthTheme.spacing.sm,
            ),
        horizontalArrangement = Arrangement.spacedBy(HearthTheme.spacing.sm),
    ) {
        MemberFilterChip(
            label = stringResource(Res.string.schedule_everyone),
            colour = null,
            selected = state.chosen == null,
            onClick = { onAction(ScheduleAction.ChooseMember(null)) },
        )
        state.people.forEach { person ->
            MemberFilterChip(
                label = person.name,
                colour = person.avatarColor,
                selected = state.chosen?.id == person.id,
                onClick = { onAction(ScheduleAction.ChooseMember(person.id)) },
            )
        }
    }
}

/** Whose events show (canvas: MemberFilterChip). One is always chosen, as with radio buttons. */
@Composable
private fun MemberFilterChip(
    label: String,
    colour: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = HearthTheme.colors
    val type = HearthTheme.typography
    val spacing = HearthTheme.spacing
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.semantics { role = Role.RadioButton },
        shape = HearthShapes.pill,
        color = if (selected) colors.primary else colors.surface,
        contentColor = if (selected) colors.onPrimary else colors.textMuted,
        border = if (selected) null else BorderStroke(HearthTheme.size.hairline, colors.outline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = if (selected) spacing.lg else spacing.md, vertical = spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (colour != null) {
                Box(
                    modifier = Modifier
                        .size(spacing.md)
                        .background(hexColor(colour, fallback = colors.primary), CircleShape),
                )
            }
            Text(label, style = if (selected) type.labelStrong else type.caption)
        }
    }
}

/** A heading and its dates over a card (canvas: DayHeading). */
@Composable
private fun Section(
    heading: String?,
    dates: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = HearthTheme.colors
    val type = HearthTheme.typography
    Column(verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.sm)) {
        Row(
            modifier = Modifier
                .padding(start = HearthTheme.spacing.xs)
                .semantics(mergeDescendants = true) { heading() },
            horizontalArrangement = Arrangement.spacedBy(HearthTheme.spacing.sm),
        ) {
            if (heading == null) {
                Text(dates, style = type.heading, color = colors.textPrimary)
            } else {
                Text(
                    heading,
                    modifier = Modifier.alignByBaseline(),
                    style = type.heading,
                    color = colors.textPrimary,
                )
                Text(dates, modifier = Modifier.alignByBaseline(), style = type.monoSm, color = colors.textMuted)
            }
        }
        content()
    }
}

@Composable
private fun DaySection(
    heading: DayHeading,
    content: @Composable ColumnScope.() -> Unit,
) = Section(
    heading =
        when (heading.name) {
            DayName.Today -> stringResource(Res.string.schedule_today)
            DayName.Tomorrow -> stringResource(Res.string.schedule_tomorrow)
            DayName.Weekday -> weekdayWords(heading.date)
        },
    dates =
        if (heading.name == DayName.Weekday) shortDateWords(heading.date) else shortWeekdayDateWords(heading.date),
    content = content,
)

@Composable
private fun DayCard(
    day: ScheduleDay,
    onAction: (ScheduleAction) -> Unit,
) = DaySection(day.heading) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        day.rows.forEach { row ->
            AgendaRow(
                time = timeWords(row),
                title = row.title,
                place = placeWords(row),
                colours = row.colours,
                onClick = { onAction(ScheduleAction.OpenEvent(row.id, row.occurrenceStart)) },
            )
        }
    }
}

@Composable
private fun QuietWeek(week: ScheduleWeek.Quiet) =
    Section(
        heading =
            when (week.heading) {
                WeekHeading.ThisWeek -> stringResource(Res.string.schedule_this_week)
                WeekHeading.NextWeek -> stringResource(Res.string.schedule_next_week)
                WeekHeading.Dates -> null
            },
        dates = datesWords(week),
    ) {
        BentoCard(modifier = Modifier.fillMaxWidth()) {
            Text(quietWords(week), style = HearthTheme.typography.body, color = HearthTheme.colors.textMuted)
        }
    }

/** Days on their way: their headings are known, so only what is on them breathes. */
@Composable
private fun ArrivingDays(
    days: List<DayHeading>,
    lines: List<Float> = FIRST_LINES,
) {
    SkeletonGroup(verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.lg)) {
        days.forEachIndexed { position, day ->
            DaySection(day) {
                BentoCard(modifier = Modifier.fillMaxWidth()) {
                    (if (position == 0) lines else LATER_LINES).forEachIndexed { index, width ->
                        // A title, then the smaller line under it.
                        val title = index % 2 == 0
                        SkeletonBlock(
                            widthFraction = width,
                            height = if (title) HearthTheme.spacing.lg else HearthTheme.spacing.md,
                            position = position + index / 2,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectCard(onAction: (ScheduleAction) -> Unit) {
    val colors = HearthTheme.colors
    val type = HearthTheme.typography
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(HearthTheme.spacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.xxs),
            ) {
                Text(
                    stringResource(Res.string.schedule_not_connected),
                    style = type.bodyStrong,
                    color = colors.textPrimary,
                )
                Text(
                    stringResource(Res.string.schedule_not_connected_line),
                    style = type.caption,
                    color = colors.textMuted,
                )
            }
            PrimaryButton(
                text = stringResource(Res.string.calendar_connect),
                onClick = { onAction(ScheduleAction.ConnectCalendar) },
                lifted = false,
                compact = true,
            )
        }
    }
}

@Composable
private fun SharesNothing(name: String) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        EmptyState(
            icon = HearthIcon.Schedule,
            title = stringResource(Res.string.schedule_shares_nothing_title, name),
            line = stringResource(Res.string.schedule_shares_nothing_line, name),
        )
    }
}

@Composable
private fun NoneReadable(onAction: (ScheduleAction) -> Unit) {
    BentoCard(modifier = Modifier.fillMaxWidth()) {
        EmptyState(
            icon = HearthIcon.Warning,
            title = stringResource(Res.string.schedule_none_readable_title),
            line = stringResource(Res.string.schedule_none_readable_line),
            action =
                EmptyStateAction(
                    label = stringResource(Res.string.schedule_try_again),
                    onClick = { onAction(ScheduleAction.Retry) },
                    quiet = true,
                ),
        )
    }
}

/** The hub didn't answer, so there is no week to show and nobody to choose between. */
@Composable
private fun Unanswered(
    status: ScheduleStatus,
    onAction: (ScheduleAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(HearthTheme.spacing.lg, Alignment.CenterVertically),
    ) {
        Text(
            text =
                stringResource(
                    if (status == ScheduleStatus.Unreachable) {
                        Res.string.schedule_unreachable
                    } else {
                        Res.string.schedule_failed
                    },
                ),
            style = HearthTheme.typography.body,
            color = HearthTheme.colors.textMuted,
        )
        SecondaryButton(
            text = stringResource(Res.string.schedule_try_again),
            onClick = { onAction(ScheduleAction.Retry) },
        )
    }
}

/** How much of the card each skeleton line fills: a title, then its place. Uneven, so it reads as a wait. */
private val FIRST_LINES = listOf(0.45f, 0.70f, 0.35f, 0.60f, 0.50f, 0.55f)
private val LATER_LINES = listOf(0.40f, 0.65f)

@PreviewDayNight
@Composable
private fun ScheduleContentPreview(
    @PreviewParameter(ScheduleUiStateProvider::class) state: ScheduleUiState,
) {
    HearthTheme {
        ScheduleContent(
            state = state,
            onAction = {},
            tabs = { HearthBottomNav(selected = NavTab.Schedule, onSelect = {}, onNewChat = {}) },
        )
    }
}
