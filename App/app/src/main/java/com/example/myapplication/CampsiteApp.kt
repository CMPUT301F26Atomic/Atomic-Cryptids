package com.example.myapplication

import androidx.navigation.compose.currentBackStackEntryAsState
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import com.atomiccryptids.campsiteapp.Campsite
import com.atomiccryptids.campsiteapp.User
import com.atomiccryptids.campsiteapp.Reservation
import com.google.firebase.firestore.FirebaseFirestore

/**
 * Displays the application's login screen and manages navigation
 * between account, campsite, lottery, reservation and messaging screens.
 *
 * Observes the account state and displays the login screen when no
 * profile is available. After login, opens the user's role-specific screen.
 *
 * Creates the user object from the profile and active role, allowing
 * administrators to switch between role views.
 *
 * Passes selected campsites, campers and reservations to their respective
 * screens and handles navigation callbacks.
 *
 * @param session The view model containing the account controller,
 * selected campsite and selected camper, and providing logout behavior.
 */
@Composable
fun CampsiteApp(session: AppSessionViewModel) {
    val state by session.accounts.state.collectAsState()
    val profile = state.profile

    var activeRole by remember(profile) { mutableStateOf(profile?.role) }

    if (profile == null) {
        LoginScreen(state, session.accounts)
        return
    }
    val navController = rememberNavController()

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(currentRoute) {
        if (currentRoute == "admin" && profile.role == "admin") {
            activeRole = "admin"
        }
    }

    val user: User = remember(profile, activeRole) {
        when (activeRole) {
            "camper" -> Camper(profile.uid, profile.username)
            "campsite owner" -> CampsiteOwner(profile.uid, profile.username)
            "admin" -> Admin(profile.uid, profile.username)
            else -> error("Unknown role: ${profile.role}")
        }
    }
    var campsite by session::campsite
    var camper by session::selectedCamper
    var selectedReservation by remember {
        mutableStateOf<Reservation?>(null)
    }

    var messageRecipientId by remember {
        mutableStateOf("")
    }
    NavHost(navController = navController, startDestination = profile.route) {
        composable("home") { HomeScreen(user, navController) }
        composable("login") { LaunchedEffect(Unit) { session.logout() } }
        composable("camper") {
            if (user !is Camper) {
                LaunchedEffect(Unit) {
                    navController.navigate(profile.route) {
                        popUpTo(navController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }
            CamperScreen(
                navController,
                user,
                profile.role == "admin",
                onSelectCampsite = { selectedCampsite -> campsite = selectedCampsite }
            )
        }
        composable("camper-profile") {
            if (camper == null || user !is Admin) {
                LaunchedEffect(Unit) {
                    navController.navigate(profile.route) {
                        popUpTo(navController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }
            CamperProfileScreen(
                navController,
                camper as Camper
            )
        }
        composable("owner-campsite-details") {
            if (campsite == null || user !is CampsiteOwner) {
                LaunchedEffect(Unit) {
                    navController.navigate(profile.route) {
                        popUpTo(navController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }
            OwnerCampsiteDetailsScreen(
                campsite = campsite as Campsite,
                onBack = {
                    navController.popBackStack()
                },
                onEdit = {
                    navController.navigate("edit-owner-campsite")
                },
                onLotteryEntrants = {
                    navController.navigate("owner-lottery-entrants")
                },
                onWaitList = {
                    navController.navigate("owner-waitlist")
                }
            )
        }

        composable("owner-lottery-entrants") {
            if (campsite == null || user !is CampsiteOwner) {
                LaunchedEffect(Unit) {
                    navController.navigate(profile.route) {
                        popUpTo(navController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }
            OwnerLotteryEntrantsScreen(
                campsite = campsite as Campsite,
                owner = user as CampsiteOwner,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("owner-waitlist") {
            if (campsite == null || user !is CampsiteOwner) {
                LaunchedEffect(Unit) {
                    navController.navigate(profile.route) {
                        popUpTo(navController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }
            OwnerWaitlistScreen(
                campsite = campsite as Campsite,
                owner = user as CampsiteOwner,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        composable("edit-owner-campsite") {
            if (campsite == null || user !is CampsiteOwner) {
                LaunchedEffect(Unit) {
                    navController.navigate(profile.route) {
                        popUpTo(navController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }
            EditOwnerCampsiteScreen(
                campsite = campsite as Campsite,
                owner = user as CampsiteOwner,
                onBack = {
                    navController.popBackStack()
                },
                onSaved = {
                    val selectedId = (campsite as Campsite).id

                    (user as CampsiteOwner).getOwnedCampsites(
                        onResult = { updatedCampsites ->
                            val updatedCampsite = updatedCampsites.firstOrNull {
                                it.id == selectedId
                            }

                            if (updatedCampsite != null) {
                                campsite = updatedCampsite
                            }

                            navController.popBackStack()
                        },
                        onError = {
                            navController.popBackStack()
                        }
                    )
                }
            )
        }

        composable("owner") {
            if (user !is CampsiteOwner) {
                LaunchedEffect(Unit) {
                    navController.navigate(profile.route) {
                        popUpTo(navController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }
            OwnerScreen(
                navController,
                user,
                profile.role == "admin",
                onSelectCampsite = { selectedCampsite ->
                    campsite = selectedCampsite
                }
            )
        }

        composable("owner-sent-notifications") {
            if (user !is CampsiteOwner) {
                LaunchedEffect(Unit) {
                    navController.navigate(profile.route) {
                        popUpTo(navController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }
            OwnerSentNotificationsScreen(
                navController = navController,
                owner = user as CampsiteOwner
            )
        }

        composable("admin") {
            if (profile.role != "admin") {
                LaunchedEffect(Unit) {
                    navController.navigate(profile.route) {
                        popUpTo(navController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }

            if (user !is Admin) {
                return@composable
            }

            AdminScreen(
                navController,
                user,
                onSwitchRole = { newRole, route ->
                    activeRole = newRole
                    navController.navigate(route)
                },
                onSelectCamper = { selectedCamper -> camper = selectedCamper },
                onSelectCampsite = { selectedCampsite -> campsite = selectedCampsite }
            )
        }
        composable("campsite") {
            if (campsite == null) {
                LaunchedEffect(Unit) {
                    navController.navigate(profile.route) {
                        popUpTo(navController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }
            CampsiteScreen(
                navController,
                campsite as Campsite,
                user as User
            )
        }
        composable("lottery") {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
            LotteryScreen(
                ownerUid = uid,
                onBack = { navController.popBackStack() }
            )
        }
        composable("wins") {
            LotteryWinsScreen(
                navController,
                onSelectCampsite = { selectedCampsite -> campsite = selectedCampsite }
            )
        }
        composable("reserve") {
            if (campsite == null || user !is Camper) {
                LaunchedEffect(Unit) {
                    navController.navigate(profile.route) {
                        popUpTo(navController.graph.id) { inclusive = false }
                        launchSingleTop = true
                    }
                }
                return@composable
            }
            ReserveScreen(
                navController,
                campsite as Campsite
            )
        }
        composable("myreservations") {
            MyReservationsScreen(
                navController = navController,
                onMessageOwner = { reservation ->
                    FirebaseFirestore.getInstance()
                        .collection("campsites")
                        .document(reservation.campsiteId)
                        .get()
                        .addOnSuccessListener { document ->
                            val ownerId = document.getString("owner")

                            if (!ownerId.isNullOrBlank()) {
                                selectedReservation = reservation
                                messageRecipientId = ownerId
                                navController.navigate("conversation")
                            }
                        }
                        .addOnFailureListener {
                            android.widget.Toast.makeText(
                                navController.context,
                                "Could not retrieve campsite owner",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                }
            )
        }

        composable("adminmessagelogs") {
            if (user !is Admin) {
                LaunchedEffect(Unit) {
                    navController.popBackStack()
                }
                return@composable
            }

            AdminMessageLogsScreen(navController)
        }

        composable("adminnotificationlogs") {
            if (user !is Admin) {
                LaunchedEffect(Unit) {
                    navController.popBackStack()
                }
                return@composable
            }

            AdminNotificationLogsScreen(
                navController = navController
            )
        }


        composable("adminimagegallery") {
            if (user !is Admin) {
                LaunchedEffect(Unit) {
                    navController.popBackStack()
                }
                return@composable
            }

            AdminImageGalleryScreen(navController)
        }


        composable("mypastreservations") {
            MyPastReservationsScreen(navController)
        }
        composable("notifications") {
            NotificationsScreen(navController)
        }
        composable("ownerreservations") {
            OwnerReservationsScreen(
                navController,
                user as CampsiteOwner,
                onMessageCamper = { reservation ->
                    selectedReservation = reservation
                    messageRecipientId = reservation.userId
                    navController.navigate("conversation")
                }
            )
        }
        composable("inbox") {
            Inbox(
                navController = navController,
                camper = user as Camper,
                onOpenConversation = { message ->
                    FirebaseFirestore.getInstance()
                        .collection(Reservation.COLLECTION)
                        .document(message.reservationId)
                        .get()
                        .addOnSuccessListener { document ->
                            val reservation = document.data?.let {
                                Reservation.fromMap(document.id, it)
                            }

                            if (
                                reservation != null &&
                                reservation.userId == user.uid &&
                                reservation.isActive() &&
                                reservation.endDateMillis > System.currentTimeMillis()
                            ) {
                                selectedReservation = reservation

                                messageRecipientId =
                                    if (message.senderId == user.uid)
                                        message.recipientId
                                    else
                                        message.senderId

                                navController.navigate("conversation")
                            } else {
                                Toast.makeText(
                                    navController.context,
                                    "Reservation is no longer active",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                        .addOnFailureListener {
                            Toast.makeText(
                                navController.context,
                                "Could not open conversation",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                }
            )
        }

        composable("conversation") {
            val reservation = selectedReservation

            if (
                reservation == null ||
                messageRecipientId.isBlank() ||
                (user !is Camper && user !is CampsiteOwner)
            ) {
                LaunchedEffect(Unit) {
                    navController.popBackStack()
                }
                return@composable
            }

            ConversationScreen(
                navController = navController,
                reservation = reservation,
                recipientId = messageRecipientId
            )
        }
    }
}
