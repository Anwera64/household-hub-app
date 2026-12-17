package com.homelab.household.app.screens.conversation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.homelab.household.app.components.AgentCard
import com.homelab.household.app.components.AgentOwnerChip
import com.homelab.household.app.components.SecondaryButton
import com.homelab.household.app.icons.HearthIcon
import com.homelab.household.app.resources.Res
import com.homelab.household.app.resources.agent_owner_built_in
import com.homelab.household.app.resources.agent_owner_member
import com.homelab.household.app.resources.agent_owner_yours
import com.homelab.household.app.resources.agent_picker_caption
import com.homelab.household.app.resources.agent_picker_failed_line
import com.homelab.household.app.resources.agent_picker_failed_title
import com.homelab.household.app.resources.agent_picker_failed_unknown_line
import com.homelab.household.app.resources.agent_picker_title
import com.homelab.household.app.resources.agent_picker_unreachable_known_line
import com.homelab.household.app.resources.agent_picker_unreachable_line
import com.homelab.household.app.resources.agent_picker_unreachable_title
import com.homelab.household.app.resources.conversation_try_again
import com.homelab.household.app.theme.HearthShapes
import com.homelab.household.app.theme.HearthTheme
import com.homelab.household.presentation.chatsession.AgentChoice
import com.homelab.household.presentation.chatsession.AgentOwner
import com.homelab.household.presentation.chatsession.AgentsProblem
import org.jetbrains.compose.resources.stringResource

/** The block that says the list didn't come, with its own Try again. */
internal const val AGENT_PICKER_FAILED_TAG = "agent-picker-failed"

/**
 * Who a new chat talks to: the catalogue's cards in a sheet that rises from under the thumb, with
 * the agent already chosen ticked.
 *
 * Nothing in it is dimmed — the list is only what can be picked. When the list did not come, the
 * chosen agent is still there and still works, and the sheet says so and offers to ask again
 * rather than blocking the chat. With nobody chosen ([currentAgentName] blank) it says only why,
 * without naming anyone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgentPickerSheet(
    agents: List<AgentChoice>,
    selectedAgentId: String?,
    problem: AgentsProblem?,
    currentAgentName: String,
    onSelect: (String) -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = HearthTheme.colors
    val type = HearthTheme.typography
    val spacing = HearthTheme.spacing

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = HearthShapes.sheet,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) },
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = spacing.xxl)
                .padding(bottom = spacing.lg),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Text(stringResource(Res.string.agent_picker_title), style = type.title, color = colors.textPrimary)
            Text(stringResource(Res.string.agent_picker_caption), style = type.caption, color = colors.textMuted)
        }
        LazyColumn(
            contentPadding =
                PaddingValues(start = spacing.xl, end = spacing.xl, bottom = spacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            items(agents, key = { it.id }) { agent ->
                AgentCard(
                    name = agent.name,
                    avatar = agent.avatar,
                    tagline = agent.tagline,
                    owner = ownerChip(agent.owner),
                    permissions = agent.tools.map { stringResource(toolPermissionLabel(it)) },
                    selected = agent.id == selectedAgentId,
                    onClick = { onSelect(agent.id) },
                )
            }
            if (problem != null) {
                item(key = "failed") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(AGENT_PICKER_FAILED_TAG),
                        shape = HearthShapes.bento,
                        color = colors.surfaceAlt,
                        border = BorderStroke(HearthTheme.size.hairline, colors.outlineSoft),
                    ) {
                        Column(
                            modifier = Modifier.padding(spacing.lg),
                            verticalArrangement = Arrangement.spacedBy(spacing.md),
                        ) {
                            val (title, line) = problemWords(problem, currentAgentName)
                            Text(
                                title,
                                style = type.bodyStrong,
                                color = colors.textPrimary,
                            )
                            Text(
                                line,
                                style = type.caption,
                                color = colors.textMuted,
                            )
                            SecondaryButton(
                                text = stringResource(Res.string.conversation_try_again),
                                onClick = onRetry,
                                icon = HearthIcon.Retry,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The failed block's title and line: why the list didn't come, naming the agent if there is one. */
@Composable
private fun problemWords(
    problem: AgentsProblem,
    currentAgentName: String,
): Pair<String, String> {
    val known = currentAgentName.isNotBlank()
    return when (problem) {
        AgentsProblem.Unreachable -> {
            if (known) {
                stringResource(Res.string.agent_picker_failed_title) to
                    stringResource(Res.string.agent_picker_unreachable_known_line, currentAgentName)
            } else {
                stringResource(Res.string.agent_picker_unreachable_title) to
                    stringResource(Res.string.agent_picker_unreachable_line)
            }
        }

        AgentsProblem.NoList -> {
            stringResource(Res.string.agent_picker_failed_title) to
                if (known) {
                    stringResource(Res.string.agent_picker_failed_line, currentAgentName)
                } else {
                    stringResource(Res.string.agent_picker_failed_unknown_line)
                }
        }
    }
}

@Composable
private fun ownerChip(owner: AgentOwner): AgentOwnerChip? =
    when (owner) {
        AgentOwner.BuiltIn -> AgentOwnerChip.BuiltIn(stringResource(Res.string.agent_owner_built_in))
        AgentOwner.Yours -> AgentOwnerChip.Yours(stringResource(Res.string.agent_owner_yours))
        is AgentOwner.Member -> AgentOwnerChip.Member(stringResource(Res.string.agent_owner_member, owner.firstName))
        AgentOwner.Unknown -> null
    }
