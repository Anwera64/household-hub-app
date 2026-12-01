package com.homelab.household.app.screens.conversation

import com.homelab.household.domain.model.ChatMessage
import com.homelab.household.domain.model.MessageRole
import com.homelab.household.presentation.chatsession.SecretPart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TranscriptRowTest {
    private fun message(
        id: String,
        role: MessageRole,
        content: String,
        secret: Boolean = false,
        withheld: Boolean = false,
    ) = ChatMessage(
        id = id,
        sessionId = "kitchen",
        role = role,
        content = content,
        isSecret = secret,
        withheld = withheld,
    )

    @Test
    fun `GIVEN a locked secret part WHEN its band leaves THEN it does not fade out`() {
        val rows = transcriptRows(
            messages = listOf(
                message("1", MessageRole.USER, "What's for dinner?"),
                message("2", MessageRole.ASSISTANT, "Pasta."),
                message("3", MessageRole.USER, "", secret = true, withheld = true),
                message("4", MessageRole.ASSISTANT, "", secret = true, withheld = true),
            ),
            secretParts = listOf(SecretPart(from = 2)),
            lookedOverCut = null,
        )

        val band = rows.filterIsInstance<TranscriptRow.LockedPart>().single()
        assertFalse(band.fadesOut)
    }

    @Test
    fun `GIVEN an ended secret part WHEN its messages leave THEN they fade out`() {
        val rows = transcriptRows(
            messages = listOf(
                message("1", MessageRole.USER, "What's for dinner?"),
                message("2", MessageRole.USER, "Hide the birthday cake", secret = true),
                message("3", MessageRole.ASSISTANT, "Noted.", secret = true),
                message("4", MessageRole.USER, "And the shopping list?"),
            ),
            secretParts = listOf(SecretPart(from = 1, until = 3)),
            lookedOverCut = null,
        )

        val partMessages = rows
            .filterIsInstance<TranscriptRow.Message>()
            .filter { it.message.isSecret }
        assertEquals(2, partMessages.size)
        assertTrue(partMessages.all { it.fades && it.fadesOut })
    }
}
