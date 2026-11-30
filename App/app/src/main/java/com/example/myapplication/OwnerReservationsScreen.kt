package com.example.myapplication

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.atomiccryptids.campsiteapp.Campsite
import com.atomiccryptids.campsiteapp.Reservation
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration


//US 02.07.01 View list of active reservations as campsite owner
//US 02.07.02 View list of past reservations as campsite owner
//US 02.07.03 View list of cancelled reservations as campsite owner
//US 02.08.01 Reject reservation

/**
 * Displays reservations grouped by campsites belonging to the owner.
 *
 * Retrieves the owner's campsites and observes reservation updates
 * for each campsite. Removes listeners when the screen leaves
 * composition or the owner UID changes.
 *
 * Supports filtering by active, past, cancelled and rejected reservations.
 * Allows the owner to message campers or confirm rejection of an
 * eligible reservation through the CampsiteOwner model.
 *
 * Displays loading information and operation status messages.
 *
 * @param navController The controller used to navigate back.
 * @param owner The campsite owner whose campsites and reservations
 * are displayed.
 * @param onMessageCamper Callback receiving the reservation associated
 * with the camper the owner wants to contact.
 */


@Composable
fun OwnerReservationsScreen(
    navController: NavController,
    owner: CampsiteOwner,
    onMessageCamper: (Reservation) -> Unit
) {
    var items by remember(owner.uid) {
        mutableStateOf<List<Pair<Campsite, List<Reservation>>>>(emptyList())
    }

    var loaded by remember(owner.uid) { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("Active") }

    var pendingRejection by remember {
        mutableStateOf<Reservation?>(null)
    }

    var pendingCamperName by remember { mutableStateOf("") }
    var rejecting by remember { mutableStateOf(false) }

    DisposableEffect(owner.uid) {
        var active = true
        val listeners = mutableListOf<ListenerRegistration>()

        FirebaseFirestore.getInstance()
            .collection("campsites")
            .whereEqualTo("owner", owner.uid)
            .get()
            .addOnSuccessListener { snapshot ->
                if (!active) return@addOnSuccessListener

                val campsites = snapshot.documents
                    .mapNotNull { Campsite.fromDoc(it) }
                    .sortedBy { it.getName() }

                items = campsites.map {
                    it to emptyList<Reservation>()
                }

                if (campsites.isEmpty()) {
                    loaded = true
                }

                val awaitingFirstResult = campsites
                    .map { it.id }
                    .toMutableSet()

                campsites.forEach { campsite ->
                    val listener = Reservation.observe(
                        field = "campsiteId",
                        value = campsite.id,
                        onResult = { reservations ->
                            if (active) {
                                items = items.map { entry ->
                                    if (entry.first.id == campsite.id) {
                                        campsite to reservations
                                    } else {
                                        entry
                                    }
                                }

                                awaitingFirstResult.remove(campsite.id)
                                loaded = awaitingFirstResult.isEmpty()
                            }
                        },
                        onError = { error ->
                            if (active) {
                                status = error
                                awaitingFirstResult.remove(campsite.id)
                                loaded = awaitingFirstResult.isEmpty()
                            }
                        }
                    )

                    listeners.add(listener)
                }
            }
            .addOnFailureListener {
                if (active) {
                    status = "Error: ${it.message}"
                    loaded = true
                }
            }

        onDispose {
            active = false
            listeners.forEach { it.remove() }
        }
    }

    pendingRejection?.let { reservation ->
        AlertDialog(
            onDismissRequest = {
                if (!rejecting) pendingRejection = null
            },
            title = {
                Text("Reject reservation?")
            },
            text = {
                Text(
                    "${reservation.campsiteName}\n" +
                            "Camper: $pendingCamperName\n" +
                            "${formatUtcDate(reservation.startDateMillis)} – " +
                            "${formatUtcDate(reservation.endDateMillis)}\n\n" +
                            "The camper will receive a message and these dates " +
                            "will become available."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !rejecting,
                    onClick = {
                        rejecting = true
                        status = ""

                        owner.rejectReservation(reservation.id) { result ->
                            rejecting = false
                            status = result
                            pendingRejection = null
                        }
                    }
                ) {
                    Text(
                        if (rejecting) "Rejecting..."
                        else "Reject reservation"
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !rejecting,
                    onClick = {
                        pendingRejection = null
                    }
                ) {
                    Text("Keep reservation")
                }
            }
        )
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
        TextButton(onClick = { navController.popBackStack() }) {
            Text("Back")
        }

        Text(
            text = "Campsite reservations",
            style = MaterialTheme.typography.headlineLarge
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Active", "Past", "Cancelled", "Rejected").forEach { tab ->
                if (filter == tab) {
                    Button(onClick = { filter = tab }) {
                        Text(tab)
                    }
                } else {
                    OutlinedButton(onClick = { filter = tab }) {
                        Text(tab)
                    }
                }
            }
        }

        if (status.isNotBlank()) {
            Text(
                text = status,
                color = if (status.startsWith("Error:")) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
        }

        if (!loaded) {
            Text("Loading reservations...")
        } else if (items.isEmpty()) {
            Text("You have no campsites yet.")
        }

        val now = System.currentTimeMillis()

        items.forEach { (campsite, reservations) ->
            val shown = reservations.filter { reservation ->
                when (filter) {
                    "Past" ->
                        reservation.endDateMillis <= now &&
                                reservation.status in listOf(
                            Reservation.Status.ACTIVE,
                            Reservation.Status.COMPLETED
                        )

                    "Cancelled" ->
                        reservation.status == Reservation.Status.CANCELLED

                    "Rejected" ->
                        reservation.status == Reservation.Status.REJECTED

                    else ->
                        reservation.isActive() &&
                                reservation.endDateMillis > now
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = campsite.getName(),
                        style = MaterialTheme.typography.titleLarge
                    )

                    HorizontalDivider()

                    if (loaded && shown.isEmpty()) {
                        Text("No ${filter.lowercase()} reservations.")
                    }

                    shown.forEach { reservation ->
                        key(reservation.id) {
                            OwnerReservationRow(
                                reservation = reservation,
                                rejecting = rejecting,
                                onMessage = {
                                    onMessageCamper(reservation)
                                },
                                onReject = { camperName ->
                                    pendingCamperName = camperName
                                    pendingRejection = reservation
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Displays a reservation's dates, status and camper identity.
 *
 * Retrieves the camper's username from Firestore, using their UID
 * as a fallback when a username is unavailable.
 *
 * Shows a rejection button for eligible reservations and a messaging
 * button for active reservations that have not ended.
 *
 * @param reservation The reservation to display.
 * @param rejecting Whether a rejection is in progress, disabling
 * the rejection button.
 * @param onMessage Callback invoked when the owner selects Message camper.
 * @param onReject Callback receiving the displayed camper name when
 * the owner requests rejection.
 */
@Composable
private fun OwnerReservationRow(
    reservation: Reservation,
    rejecting: Boolean,
    onMessage: () -> Unit,
    onReject: (String) -> Unit
) {
    var camperUsername by remember(reservation.userId) {
        mutableStateOf(reservation.userId)
    }

    DisposableEffect(reservation.userId) {
        var active = true

        FirebaseFirestore.getInstance()
            .collection("users")
            .document(reservation.userId)
            .get()
            .addOnSuccessListener { document ->
                if (active) {
                    camperUsername = document.getString("username")
                        ?.takeIf { it.isNotBlank() }
                        ?: reservation.userId
                }
            }

        onDispose {
            active = false
        }
    }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "${formatUtcDate(reservation.startDateMillis)} – " +
                        formatUtcDate(reservation.endDateMillis),
                style = MaterialTheme.typography.titleMedium
            )

            Text("Camper: $camperUsername")

            Text(
                "Status: ${
                    reservation.status.name.lowercase()
                        .replaceFirstChar { it.uppercase() }
                }"
            )

            if (reservation.canBeRejected(System.currentTimeMillis())) {
                OutlinedButton(
                    enabled = !rejecting,
                    onClick = { onReject(camperUsername) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reject reservation")
                }
            }

            if (
                reservation.isActive() &&
                reservation.endDateMillis > System.currentTimeMillis()
            ) {
                Button(
                    onClick = onMessage,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Message camper")
                }
            }
        }
    }
}