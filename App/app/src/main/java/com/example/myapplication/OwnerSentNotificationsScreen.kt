package com.example.myapplication

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shows an owner every notification they sent
 *
 * @param navController used to go back to the previous screen
 * @param owner the owner viewing their sent notifications
 */
@Composable
fun OwnerSentNotificationsScreen(navController: NavController, owner: CampsiteOwner) {
    var sentNotifications by remember { mutableStateOf(listOf<NotificationItem>()) }
    var sentStatus by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        Notification.getSentNotifications(
            owner.uid,
            { sentNotifications = it },
            { sentStatus = it }
        )
    }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Button(onClick = { navController.popBackStack() }) {
            Text("Back")
        }

        Text("Sent Notifications", fontSize = 32.sp)
        HorizontalDivider()

        if (sentNotifications.isEmpty()) {
            Text("You have not sent any notifications")
        }

        for (notification in sentNotifications) {
            var recipientGroup = "Waiting list"
            if (notification.type == "entrants") {
                recipientGroup = "Lottery entrants"
            }

            val sentDate = formatSentDate(notification.sentAt)

            Text(notification.message, fontSize = 18.sp)
            Text("To: $recipientGroup")
            Text(sentDate)
            HorizontalDivider()
        }

        Text(sentStatus)
    }
}

fun formatSentDate(millis: Long): String {
    val format = SimpleDateFormat("MMM dd, yyyy h:mm a", Locale.getDefault())
    return format.format(Date(millis))
}