package com.example.myapplication

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.atomiccryptids.campsiteapp.Reservation
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Displays a conversation between a camper and a campsite owner
 * regarding a specific reservation.
 *
 * @param navController Controller for screen navigation.
 * @param reservation Reservation associated with the conversation.
 * @param recipientId UID of the other participant.
 *
 * The following code was written with assistance from OpenAI ChatGPT when prompted with:
 * "Please provide a framework for a UI screen between two users"
 */
@Composable
fun ConversationScreen(
    navController: NavController,
    reservation: Reservation,
    recipientId: String
) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""

    var recipientUsername by remember(recipientId) {
        mutableStateOf("Conversation")
    }

    LaunchedEffect(recipientId) {
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(recipientId)
            .get()
            .addOnSuccessListener { document ->
                recipientUsername =
                    document.getString("username") ?: "Unknown user"
            }
    }

    var messages by remember(reservation.id) {
        mutableStateOf<List<Message>>(emptyList())
    }

    var messageInput by remember(reservation.id) {
        mutableStateOf("")
    }

    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }

    val scrollState = rememberScrollState()


    LaunchedEffect(reservation.id, refresh) {
        loading = true
        error = ""

        MessageRepository.getConversation(
            reservationId = reservation.id,
            onResult = {
                messages = it
                loading = false
            },
            onError = {
                error = it
                loading = false
            }
        )
    }

    LaunchedEffect(messages.size) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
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
                enabled = !loading && !sending
            ) {
                Text("Refresh")
            }
        }

        Text(
            text = recipientUsername,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = reservation.campsiteName,
                    style = MaterialTheme.typography.titleLarge
                )

                Text(
                    text = "${formatUtcDate(reservation.startDateMillis)} - " +
                            formatUtcDate(reservation.endDateMillis),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.align(
                        Alignment.CenterHorizontally
                    )
                )
            } else if (messages.isEmpty() && error.isEmpty()) {
                Text("No messages yet.")
            }

            messages.forEach { message ->
                val isMine = message.senderId == uid

                Card(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .align(
                            if (isMine) Alignment.End
                            else Alignment.Start
                        ),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isMine)
                            MaterialTheme.colorScheme.primaryContainer
                        else
                            MaterialTheme.colorScheme.surface
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isMine) "You" else recipientUsername,
                            style = MaterialTheme.typography.labelMedium
                        )

                        Text(
                            text = message.message,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }

        if (error.isNotEmpty()) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error
            )
        }

        OutlinedTextField(
            value = messageInput,
            onValueChange = { messageInput = it },
            label = { Text("Write a message") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !sending,
            maxLines = 4
        )

        Button(
            modifier = Modifier.fillMaxWidth(),
            enabled = !sending &&
                    messageInput.isNotBlank() &&
                    uid.isNotBlank() &&
                    recipientId.isNotBlank() &&
                    reservation.id.isNotBlank(),
            onClick = {
                sending = true
                error = ""

                val message = Message(
                    senderId = uid,
                    recipientId = recipientId,
                    campsiteId = reservation.campsiteId,
                    reservationId = reservation.id,
                    message = messageInput.trim()
                )

                MessageRepository.sendMessage(
                    message = message,
                    onSuccess = {
                        messageInput = ""
                        sending = false
                        refresh++
                    },
                    onError = {
                        error = it
                        sending = false
                    }
                )
            }
        ) {
            Text(if (sending) "Sending..." else "Send")
        }
    }
}