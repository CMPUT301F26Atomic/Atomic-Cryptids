package com.example.myapplication

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import androidx.compose.runtime.DisposableEffect


/**
 * Displays the camper's messages grouped into conversations.
 *
 * Observes message updates through MessageRepository and removes the
 * listener when the screen leaves composition or the camper UID changes.
 *
 * Retrieves participant usernames and campsite names from Firestore.
 * Each conversation card displays the participant, campsite, message
 * timestamp and a preview of the message.
 *
 * Displays loading, empty and error states for message retrieval.
 *
 * @param navController The controller used to navigate back.
 * @param camper The camper whose UID is used to retrieve messages
 * and identify the other participant in each conversation.
 * @param onOpenConversation Callback receiving the message associated
 * with the selected conversation.
 */
@Composable
fun Inbox(
    navController: NavController,
    camper: Camper,
    onOpenConversation: (Message) -> Unit
) {

    var receivedMessages by remember {
        mutableStateOf<List<Message>?>(null)
    }

    var error by remember { mutableStateOf("") }

    DisposableEffect(camper.uid) {
        val stopListening = MessageRepository.observeUserMessages(
            userId = camper.uid,
            onResult = {
                receivedMessages = it
                error = ""
            },
            onError = {
                error = it
            }
        )

        onDispose {
            stopListening()
        }
    }

    val conversations = MessageUtils.groupConversations(
        receivedMessages.orEmpty()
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
        TextButton(onClick = { navController.popBackStack() }) {
            Text("Back")
        }

        Text(
            text = "Messages",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = "View your conversations.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        if (error.isNotEmpty()) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error
            )
        } else if (receivedMessages == null) {
            Text("Loading messages...")
        } else if (receivedMessages.isNullOrEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "No messages.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        conversations.forEach { message ->
            val otherUserId = if (message.senderId == camper.uid)
                message.recipientId
            else
                message.senderId

            var username by remember(otherUserId) {
                mutableStateOf("Unknown user")
            }

            var campsiteName by remember(message.campsiteId) {
                mutableStateOf("Unknown campsite")
            }

            LaunchedEffect(otherUserId) {
                FirebaseFirestore.getInstance()
                    .collection("users")
                    .document(otherUserId)
                    .get()
                    .addOnSuccessListener { document ->
                        username = document.getString("username")
                            ?: "Unknown user"
                    }
            }

            LaunchedEffect(message.campsiteId) {
                FirebaseFirestore.getInstance()
                    .collection("campsites")
                    .document(message.campsiteId)
                    .get()
                    .addOnSuccessListener { document ->
                        campsiteName = document.getString("name")
                            ?: "Unknown campsite"
                    }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onOpenConversation(message)
                    },
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = SimpleDateFormat(
                            "MMM d, yyyy - h:mm a",
                            LocalLocale.current.platformLocale
                        ).format(Date(message.sentAt)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = username,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Text(
                        text = campsiteName,
                        style = MaterialTheme.typography.titleMedium
                    )

                    Text(
                        text = if (message.senderId == camper.uid)
                            "You: ${message.message}"
                        else
                            message.message,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2
                    )
                }
            }
        }
    }

}