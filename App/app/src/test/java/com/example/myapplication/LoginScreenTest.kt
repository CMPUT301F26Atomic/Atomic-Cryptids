package com.example.myapplication

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Records calls so tests can check what the screen sent to the repository. */
private class FakeAccountRepository : AccountRepository {
    val logins = mutableListOf<String>()
    val registrations = mutableListOf<Pair<String, String>>()

    override fun login(
        username: String,
        onSuccess: (AccountProfile) -> Unit,
        onError: (String) -> Unit
    ) { logins += username }

    override fun register(
        username: String,
        role: String,
        onSuccess: (AccountProfile) -> Unit,
        onError: (String) -> Unit
    ) { registrations += username to role }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h1000dp")
class LoginScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val repo = FakeAccountRepository()

    private fun show(state: AccountState = AccountState()) {
        rule.setContent { LoginScreen(state, AccountController(repo)) }
    }

    // The heading and the submit button share text, so match the clickable one.
    private fun submit(text: String) = rule.onNode(hasText(text) and hasClickAction())

    private fun goToRegister() {
        rule.onNodeWithText("Create a new account").performClick()
    }

    @Test
    fun loginMode_hidesPolicyAndCheckbox_andNeedsUsername() {
        show()
        rule.onNodeWithText("App Policy").assertDoesNotExist()
        rule.onNode(isToggleable()).assertDoesNotExist()
        submit("Log in").assertIsNotEnabled()

        rule.onNodeWithText("Username").performTextInput("sam")
        submit("Log in").assertIsEnabled()
    }

    @Test
    fun registerMode_showsPolicyLink_andCheckbox() {
        show()
        goToRegister()
        rule.onNodeWithText("App Policy").assertIsDisplayed()
        rule.onNode(isToggleable()).assertIsDisplayed().assertIsOff()
    }

    @Test
    fun registerMode_requiresCheckbox() {
        show()
        goToRegister()
        rule.onNodeWithText("Username").performTextInput("sam")
        submit("Create account").assertIsNotEnabled()

        rule.onNode(isToggleable()).performClick()
        submit("Create account").assertIsEnabled()

        rule.onNode(isToggleable()).performClick()
        submit("Create account").assertIsNotEnabled()
    }

    @Test
    fun togglingModes_resetsCheckbox() {
        show()
        goToRegister()
        rule.onNode(isToggleable()).performClick()
        rule.onNode(isToggleable()).assertIsOn()

        rule.onNodeWithText("Already registered? Log in").performClick()
        goToRegister()
        rule.onNode(isToggleable()).assertIsOff()
    }

    @Test
    fun register_sendsDefaultRole() {
        show()
        goToRegister()
        rule.onNodeWithText("Username").performTextInput("sam")
        rule.onNode(isToggleable()).performClick()
        submit("Create account").performClick()

        assertEquals(listOf("sam" to "camper"), repo.registrations)
        assertTrue(repo.logins.isEmpty())
    }

    @Test
    fun register_sendsSelectedRole() {
        show()
        goToRegister()
        rule.onNodeWithText("Username").performTextInput("sam")
        rule.onNodeWithText("Admin").performClick()
        rule.onNode(isToggleable()).performClick()
        submit("Create account").performClick()

        assertEquals(listOf("sam" to "admin"), repo.registrations)
    }

    @Test
    fun login_callsLogin_notRegister() {
        show()
        rule.onNodeWithText("Username").performTextInput("sam")
        submit("Log in").performClick()

        assertEquals(listOf("sam"), repo.logins)
        assertTrue(repo.registrations.isEmpty())
    }

    @Test
    fun busy_disablesSubmit_andInput() {
        show(AccountState(busy = true))
        rule.onNodeWithText("Username").assertIsNotEnabled()
        submit("Log in").assertIsNotEnabled()
    }

    @Test
    fun error_isShown() {
        show(AccountState(error = "Username taken"))
        rule.onNodeWithText("Username taken").assertIsDisplayed()
    }
}