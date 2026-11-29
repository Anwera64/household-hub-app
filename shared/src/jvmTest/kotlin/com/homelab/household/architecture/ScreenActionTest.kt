package com.homelab.household.architecture

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * A screen's `Content` takes its state and one `onAction`: what the person does arrives as one
 * sealed `XxxAction`, named like the screen's UiState, and the ViewModel handles every case of it,
 * leaving the screen included (#28). So every composable named `*Content` under `screens/`, private
 * and internal ones too, takes at most one function-typed parameter, and that one is `onAction`.
 * Slots, the `@Composable` lambdas a screen draws into, are not actions and don't count.
 *
 * Screens that haven't moved yet are listed in [notMovedYet]. Each screen's issue takes its own
 * entries out, nothing is ever added, and a listed composable that already passes fails here, so
 * the list only shrinks.
 */
class ScreenActionTest {
    private val clientRootDir =
        File(System.getProperty("user.dir")).let { dir ->
            if (dir.name == "shared") dir.parentFile else dir
        }

    private val screensDir = File(clientRootDir, "composeApp/src/commonMain/kotlin/com/homelab/household/app/screens")

    /** `folder/Composable` for each `*Content` of a screen still on a lambda per action. */
    private val notMovedYet =
        setOf(
            "calendarchoose/CalendarChooseContent",
            "calendarconnect/CalendarConnectContent",
            "calendarconnect/GoogleCalendarSignInContent",
            "changepin/ChangePinContent",
            "changes/ChangesToCheckContent",
            "chats/ChatsContent",
            "firstrun/FirstRunContent",
            "invitecode/InviteCodeContent",
            "invitecreate/InviteCreateContent",
            "join/JoinContent",
            "launch/LaunchContent",
            "launch/OfflineContent",
            "leavehousehold/LeaveHouseholdContent",
            "localnetwork/LocalNetworkContent",
            "members/MembersContent",
            "memories/MemoriesContent",
            "pinapprove/PinApproveContent",
            "pinentry/PinEntryContent",
            "pinforgot/PinForgotContent",
            "placeholder/HomePlaceholderContent",
            "profile/ProfileContent",
            "profilepicker/ProfilePickerContent",
            "removemember/RemoveMemberContent",
            "resetpin/NewPinContent",
            "resetpin/ResetCodeContent",
            "secretunlock/SecretUnlockContent",
            "whenagentsact/WhenAgentsActContent",
        )

    private data class Content(
        val key: String,
        val functionParameters: List<String>,
    ) {
        val passes get() = functionParameters.isEmpty() || functionParameters == listOf("onAction")
    }

    private val contents by lazy {
        screensDir
            .walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file -> contentsIn(file) }
            .toList()
    }

    @Test
    fun `GIVEN the screens WHEN each Content composable is scanned THEN it takes one onAction and no other action lambda`() {
        assertTrue(contents.isNotEmpty(), "Expected *Content composables under ${screensDir.absolutePath}")

        val violations =
            contents
                .filter { it.key !in notMovedYet && !it.passes }
                .map { "${it.key} takes ${it.functionParameters.joinToString()}" }
        assertEquals(
            emptyList<String>(),
            violations,
            "A screen's Content takes its state and one onAction: a sealed XxxAction the ViewModel handles",
        )
    }

    @Test
    fun `GIVEN the screens not moved yet WHEN each is scanned THEN it still takes a lambda per action`() {
        val byKey = contents.associateBy { it.key }
        val stale =
            notMovedYet.filter { key -> byKey[key]?.passes ?: true }.sorted()
        assertEquals(
            emptyList<String>(),
            stale,
            "These take one onAction now, or are gone: take them out of the list, which only shrinks",
        )
    }

    private fun contentsIn(file: File): List<Content> {
        val source = withoutComments(file.readText())
        val folder = file.parentFile.toRelativeString(screensDir).replace(File.separatorChar, '/')
        return contentDeclaration.findAll(source).map { match ->
            val name = match.groupValues[1]
            val open = match.range.last
            val parameters = splitTopLevel(source.substring(open + 1, closingParenthesis(source, open)))
            Content(
                key = "$folder/$name",
                functionParameters = parameters.mapNotNull(::functionParameterName),
            )
        }.toList()
    }

    /** The parameter's name when it is an action lambda; a slot (`@Composable` lambda) is not one. */
    private fun functionParameterName(parameter: String): String? {
        val declaration = parameter.replace(annotationAtStart, "").trim()
        val colon = declaration.indexOf(':').takeIf { it > 0 } ?: return null
        val name = declaration.substring(0, colon).trim().split(Regex("""\s+""")).last()
        val type = typeOf(declaration.substring(colon + 1))
        return name.takeIf { "->" in type && "@Composable" !in type }
    }

    /** The type, without its default value. */
    private fun typeOf(rest: String): String {
        var depth = 0
        rest.forEachIndexed { index, char ->
            when (char) {
                '(', '<', '[', '{' -> depth++
                ')', '>', ']', '}' -> if (!(char == '>' && index > 0 && rest[index - 1] == '-')) depth--
                '=' -> if (depth == 0 && rest.getOrNull(index + 1) != '>') return rest.substring(0, index)
            }
        }
        return rest
    }

    private fun closingParenthesis(
        source: String,
        open: Int,
    ): Int {
        var depth = 0
        for (index in open until source.length) {
            when (source[index]) {
                '(' -> depth++
                ')' -> if (--depth == 0) return index
            }
        }
        error("No closing parenthesis after $open")
    }

    private fun splitTopLevel(parameters: String): List<String> {
        val parts = mutableListOf<String>()
        var depth = 0
        var start = 0
        parameters.forEachIndexed { index, char ->
            when (char) {
                '(', '<', '[', '{' -> depth++

                ')', ']', '}' -> depth--

                '>' -> if (parameters.getOrNull(index - 1) != '-') depth--

                ',' -> if (depth == 0) {
                    parts += parameters.substring(start, index)
                    start = index + 1
                }
            }
        }
        parts += parameters.substring(start)
        return parts.map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun withoutComments(source: String): String = source.replace(blockComment, "").replace(lineComment, "$1")

    private companion object {
        val contentDeclaration =
            Regex(
                """@Composable(?:\s+@\w+(?:\([^)]*\))?)*\s+(?:(?:private|internal|public)\s+)?""" +
                    """fun\s+(?:<[^>]*>\s*)?(\w+Content)\s*\(""",
            )
        val blockComment = Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL)
        val lineComment = Regex("""(^|\s)//[^\n]*""", RegexOption.MULTILINE)

        /** `@PreviewParameter(…)`, `@Suppress(…)` and the like on the parameter itself, not on its type. */
        val annotationAtStart = Regex("""^(\s*@\w+(\([^)]*\))?\s+)+""")
    }
}
