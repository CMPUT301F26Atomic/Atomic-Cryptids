package com.example.myapplication

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

/**
 * Displays the login and account registration form.
 *
 * Login requires a username. Registration additionally requires a role
 * selection and acceptance of the App Policy.
 *
 * Submits login and registration requests through AccountController.
 * Displays errors and a progress indicator from the account state,
 * and disables form controls while a request is in progress.
 *
 * Preserves form values across recompositions and supported state
 * restoration using rememberSaveable.
 *
 * @param state The current account state containing loading status,
 * error information and the logged-in profile.
 * @param accounts The controller handling login, registration and
 * clearing displayed errors.
 */
@Composable
fun LoginScreen(state: AccountState, accounts: AccountController) {
    var creating by rememberSaveable { mutableStateOf(false) }
    var username by rememberSaveable { mutableStateOf("") }
    var role by rememberSaveable { mutableStateOf("camper") }
    var acceptedPolicy by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            if (creating) "Create account" else "Log in",
            style = MaterialTheme.typography.headlineMedium
        )
        Text("Your account is linked to this app's Firebase UID.")

        OutlinedTextField(
            value = username,
            onValueChange = {
                username = it
                accounts.clearError()
            },
            label = { Text("Username") },
            singleLine = true,
            enabled = !state.busy,
            modifier = Modifier.fillMaxWidth()
        )

        if (creating) {
            Text("Choose your role")
            AccountPolicy.roles.forEach { option ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = role == option,
                        onClick = { role = option; accounts.clearError() },
                        enabled = !state.busy
                    )
                    TextButton(
                        onClick = { role = option; accounts.clearError() },
                        enabled = !state.busy
                    ) {
                        Text(
                            when (option) {
                                "camper" -> "Camper"
                                "admin" -> "Admin"
                                else -> "Campsite owner"
                            }
                        )
                    }
                }
            }

            AppPolicyLink()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = acceptedPolicy,
                    onCheckedChange = { acceptedPolicy = it },
                    enabled = !state.busy
                )
                Text("I have read and agree to the App Policy")
            }
        }

        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error)
        }
        if (state.busy) CircularProgressIndicator()

        Button(
            enabled = !state.busy && username.isNotBlank() &&
                    (!creating || acceptedPolicy),
            onClick = {
                if (creating) accounts.register(username, role)
                else accounts.login(username)
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (creating) "Create account" else "Log in")
        }

        TextButton(
            enabled = !state.busy,
            onClick = {
                creating = !creating
                acceptedPolicy = false
                accounts.clearError()
            }
        ) {
            Text(
                if (creating) "Already registered? Log in"
                else "Create a new account"
            )
        }
    }
}

