package com.example.myapplication

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Allows administrators to view and search message logs
 * between campers and campsite owners.
 *
 * US 03.08.01 - View message logs.
 *
 * The following code was written with assistance from OpenAI, ChatGPT when prompted with:
 * "Please provide a framework for an admin message log screen"
 */
@Composable
fun AdminMessageLogsScreen(navController: NavController) {
    var messages by remember {
        mutableStateOf<List<Message>>(emptyList())
    }

    var usernames by remember {
        mutableStateOf<Map<String, String>>(emptyMap())
    }

    var campsiteNames by remember {
        mutableStateOf<Map<String, String>>(emptyMap())
    }

    var search by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }

    val db = FirebaseFirestore.getInstance()

    LaunchedEffect(refresh) {
        loading = true
        error = ""

        MessageRepository.getAllMessages(
            onResult = {
                messages = it
                loading = false
            },
            onError = {
                error = it
                loading = false
            }
        )

        db.collection("users")
            .get()
            .addOnSuccessListener { result ->
                usernames = result.documents.associate {
                    it.id to (it.getString("username") ?: it.id)
                }
            }
            .addOnFailureListener {
                error = "Could not load usernames: ${it.message}"
            }

        db.collection("campsites")
            .get()
            .addOnSuccessListener { result ->
                campsiteNames = result.documents.associate {
                    it.id to (it.getString("name") ?: it.id)
                }
            }
            .addOnFailureListener {
                error = "Could not load campsite names: ${it.message}"
            }
    }

    val filteredMessages = MessageUtils.searchMessages(
        messages = messages,
        search = search,
        usernames = usernames,
        campsiteNames = campsiteNames
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TextButton(onClick = {
                navController.popBackStack()
            }) {
                Text("Back")
            }

            TextButton(
                onClick = { refresh++ },
                enabled = !loading
            ) {
                Text("Refresh")
            }
        }

        Text(
            text = "Message logs",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = "View communication between campers and campsite owners.",
            style = MaterialTheme.typography.bodyMedium
        )

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Search messages") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        if (loading) {
            CircularProgressIndicator()
        }

        if (error.isNotEmpty()) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (!loading) {
            Text(
                text = "${filteredMessages.size} of ${messages.size} messages",
                style = MaterialTheme.typography.bodyMedium
            )

            if (filteredMessages.isEmpty()) {
                Text("No messages found.")
            }
        }

        filteredMessages.forEach { message ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = campsiteNames[message.campsiteId]
                            ?: message.campsiteId,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = "From: ${usernames[message.senderId] ?: message.senderId}"
                    )

                    Text(
                        text = "To: ${usernames[message.recipientId] ?: message.recipientId}"
                    )

                    Text(
                        text = SimpleDateFormat(
                            "MMM d, yyyy - h:mm a",
                            LocalLocale.current.platformLocale
                        ).format(Date(message.sentAt)),
                        style = MaterialTheme.typography.bodySmall
                    )

                    HorizontalDivider()

                    Text(
                        text = message.message,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        }
    }
}