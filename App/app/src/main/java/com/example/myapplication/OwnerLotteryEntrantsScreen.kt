package com.example.myapplication

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.atomiccryptids.campsiteapp.Campsite

/**
 * Shows the people who entered a campsite's lottery.
 * The list is loaded when the screen opens.
 *
 * Outstanding issues: the list doesn't update by itself if campers join or
 * leave while the screen is open.
 *
 * @param campsite The campsite whose lottery entrants are shown.
 * @param owner The owner viewing the entrants.
 * @param onBack Callback invoked when the owner returns to the previous screen.
 */
@Composable
fun OwnerLotteryEntrantsScreen(
    campsite: Campsite,
    owner: CampsiteOwner,
    onBack: () -> Unit
) {
    var entrants by remember { mutableStateOf<List<String>>(emptyList()) }
    var usernames by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var entrantsStatus by remember { mutableStateOf("") }
    var notificationMessage by remember { mutableStateOf("") }
    var sendStatus by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }

    LaunchedEffect(campsite.id) {
        owner.getLotteryEntrants(
            campsite,
            { entrants = it },
            { entrantsStatus = it },
        )
    }

    LaunchedEffect(entrants) {
        owner.getUsernames(entrants) {
            usernames = it
        }
    }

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
        TextButton(onClick = onBack) {
            Text("Back")
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Lottery Entrants",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = campsite.getName(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${entrants.size}",
                    style = MaterialTheme.typography.headlineLarge
                )

                Text(
                    text = "People in lottery",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Notify Lottery Entrants",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = notificationMessage,
                    onValueChange = { notificationMessage = it },
                    label = { Text("Message") },
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        isSending = true
                        sendStatus = ""

                        owner.sendNotification(
                            entrants,
                            "entrants",
                            notificationMessage,
                            campsite.getName()
                        ) { result ->
                            sendStatus = result
                            isSending = false

                            if (result.startsWith("Sent:")) {
                                notificationMessage = ""
                            }
                        }
                    },
                    enabled = !isSending &&
                            notificationMessage.isNotBlank() &&
                            entrants.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isSending) "Sending..."
                        else "Send Notification"
                    )
                }

                if (sendStatus.isNotEmpty()) {
                    Text(
                        text = sendStatus,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Participants",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                if (entrants.isEmpty()) {
                    Text(
                        text = "No one is in the lottery.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                for (uid in entrants) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            contentColor = MaterialTheme.colorScheme.onBackground
                        )
                    ) {
                        Text(
                            text = usernames[uid] ?: uid,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (entrantsStatus.isNotEmpty()) {
                    Text(
                        text = entrantsStatus,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}