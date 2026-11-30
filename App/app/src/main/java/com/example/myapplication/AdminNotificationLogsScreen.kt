package com.example.myapplication

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Displays all notification logs for administrative review, covering
 * owner broadcasts and individual notifications such as lottery results.
 *
 * Supports searching by sender, campsite, recipient group and message.
 *
 * @param navController Controller used to return to the admin dashboard.
 */
@Composable
fun AdminNotificationLogsScreen(navController: NavController) {
    var logs by remember {
        mutableStateOf<List<NotificationLog>>(emptyList())
    }

    var usernames by remember {
        mutableStateOf<Map<String, String>>(emptyMap())
    }

    var searchQuery by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        Notification.getAllNotificationLogs(
            onResult = { result ->
                logs = result
                isLoading = false

                val senderIds = result
                    .map { it.senderId }
                    .distinct()
                    .filter { it != "system" }

                for (senderId in senderIds) {
                    FirebaseFirestore.getInstance()
                        .collection("users")
                        .document(senderId)
                        .get()
                        .addOnSuccessListener { doc ->
                            val username = if (doc.exists()) {
                                doc.getString("username")
                                    ?: senderId
                            } else {
                                "Deleted user"
                            }

                            usernames = usernames +
                                    (senderId to username)
                        }
                }
            },
            onError = {
                error = it
                isLoading = false
            }
        )
    }

    val filteredLogs = logs.filter { log ->
        val query = searchQuery.trim()

        query.isEmpty() ||
                log.message.contains(query, ignoreCase = true) ||
                log.campsiteName.contains(query, ignoreCase = true) ||
                log.senderId.contains(query, ignoreCase = true) ||
                notificationGroupLabel(log.type)
                    .contains(query, ignoreCase = true) ||
                (usernames[log.senderId] ?: "")
                    .contains(query, ignoreCase = true)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(
            onClick = { navController.popBackStack() }
        ) {
            Text("Back")
        }

        Text(
            text = "Notification logs",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = "Review notifications sent to users.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search notifications") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "${filteredLogs.size} of ${logs.size} notifications",
            style = MaterialTheme.typography.bodyMedium
        )

        when {
            isLoading -> {
                CircularProgressIndicator()
            }

            error.isNotBlank() -> {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error
                )
            }

            logs.isEmpty() -> {
                Text("No notifications have been recorded.")
            }

            filteredLogs.isEmpty() -> {
                Text("No matching notifications.")
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement =
                        Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = filteredLogs,
                        key = { it.id }
                    ) { log ->
                        NotificationLogCard(
                            log = log,
                            senderName = if (log.senderId == "system") {
                                "System"
                            } else {
                                usernames[log.senderId]
                                    ?: log.senderId
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Displays an individual broadcast notification and its delivery results.
 *
 * @param log The notification record being displayed.
 * @param senderName The resolved username of the sender.
 */
@Composable
private fun NotificationLogCard(
    log: NotificationLog,
    senderName: String
) {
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = senderName,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "Campsite: ${
                    log.campsiteName.ifBlank { "Not recorded" }
                }",
                style = MaterialTheme.typography.bodyMedium
            )

            Text(
                text = "To: ${notificationGroupLabel(log.type)}",
                style = MaterialTheme.typography.bodyMedium
            )

            Text(
                text = formatNotificationLogDate(log.sentAt),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.background,
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(12.dp)
            ) {
                Text(
                    text = log.message,
                    style = MaterialTheme.typography.bodyLarge
                )
            }

            if (
                log.recipientCount != null &&
                log.sentCount != null &&
                log.skippedCount != null &&
                log.failedCount != null
            ) {
                HorizontalDivider()

                Text(
                    text = "Delivery results",
                    style = MaterialTheme.typography.titleMedium
                )

                Text("Intended recipients: ${log.recipientCount}")

                Text(
                    text = "Sent: ${log.sentCount}",
                    color = MaterialTheme.colorScheme.primary
                )

                Text("Opted out: ${log.skippedCount}")

                Text(
                    text = "Failed: ${log.failedCount}",
                    color = if (log.failedCount > 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
            } else {
                Text(
                    text = "Delivery statistics unavailable.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Converts a stored notification type into a readable recipient group.
 *
 * @param type The stored notification type.
 * @return A human-readable group name.
 */
private fun notificationGroupLabel(type: String): String {
    return when (type) {
        "entrants" -> "Lottery entrants"
        "waitlist" -> "Waiting list"
        "win" -> "Lottery winner"
        "lose" -> "Lottery non-winner"
        "moved" -> "Promoted from waiting list"
        else -> type.ifBlank { "Unknown group" }
    }
}

/**
 * Formats a notification timestamp for display.
 *
 * @param millis The timestamp in milliseconds.
 * @return A formatted date and time.
 */
private fun formatNotificationLogDate(millis: Long): String {
    if (millis <= 0L) {
        return "Date unavailable"
    }

    val formatter = SimpleDateFormat(
        "MMM dd, yyyy h:mm a",
        Locale.getDefault()
    )

    return formatter.format(Date(millis))
}