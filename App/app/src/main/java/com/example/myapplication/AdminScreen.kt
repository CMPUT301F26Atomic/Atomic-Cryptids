package com.example.myapplication

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.navigation.NavController
import com.atomiccryptids.campsiteapp.Campsite
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.LaunchedEffect
import com.atomiccryptids.campsiteapp.User

/**
 * Screen for admin
 *
 * Option to view profiles of campers
 *
 * @param navController controller object for navigating between screens
 * @param user object for user accessing
 * @param onSelectCamper Callback invoked when a camper profile is selected.
 * @param onSelectCampsite Callback invoked when a campsite is selected.
 */
@Composable
fun AdminScreen(
    navController: NavController,
    admin: Admin,
    onSwitchRole: (String, String) -> Unit,
    onSelectCamper: (Camper) -> Unit,
    onSelectCampsite: (Campsite) -> Unit
) {

    var message by remember { mutableStateOf("") }
    var campers by remember { mutableStateOf<List<Camper>?>(null) }
    var campsites by remember { mutableStateOf<List<Campsite>?>(null) }
    var profileToDelete by remember { mutableStateOf<Camper?>(null) }
    var campsiteToDelete by remember { mutableStateOf<Campsite?>(null) }
    var owners by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var ownerToDelete by remember { mutableStateOf<Pair<String, String>?>(null) }
    var isDeleting by remember { mutableStateOf(false) }
    var admins by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var adminToDelete by remember { mutableStateOf<Pair<String, String>?>(null) }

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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    navController.navigate("login") {
                        popUpTo(0)
                    }
                }
            ) {
                Text("Back")
            }

            TextButton(
                onClick = {
                    onSwitchRole("camper", "camper")
                }
            ) {
                Text("Switch to camper")
            }

            TextButton(
                onClick = {
                    onSwitchRole("campsite owner", "owner")
                }
            ) {
                Text("Switch to campsite owner")
            }
        }

        Text(
            text = "Admin dashboard",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = "Manage camper profiles, campsite owners and campsite listings.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        Button(
            onClick = {
                navController.navigate("adminmessagelogs")
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Message logs")
        }

        Button(
            onClick = {
                navController.navigate("adminimagegallery")
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("viewUploadedImages")
        ) {
            Text("Image gallery")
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
                    text = "Camper profiles",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Browse registered campers.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Button(
                    onClick = {
                        message = ""
                        admin.getCampers(
                            onResult = {
                                campers = it
                                message = "Found ${it.size} camper profiles"
                            },
                            onError = {
                                message = it
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("viewCampers")
                ) {
                    Text("View camper profiles")
                }

                if (message.isNotEmpty()) {
                    Text(message)
                }

                //The following block was written with assistance from OpenAI Chatgpt
                //when prompted with : How do I allow an admin to view camper profile information

                campers?.forEach { camper ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileImageView(
                                uid = camper.uid,
                                size = 48.dp
                            )

                            OutlinedButton(
                                onClick = {
                                    onSelectCamper(camper)
                                    navController.navigate("camper-profile")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("camper")
                            ) {
                                Text(
                                    camper.getName().ifBlank { camper.username }
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    navController.navigate("adminnotificationlogs")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("viewNotificationLogs")
                            ) {
                                Text("View notification logs")
                            }


                            TextButton(
                                onClick = {
                                    profileToDelete = camper
                                },
                                enabled = !isDeleting
                            ) {
                                Text(
                                    text = "Remove",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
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
                    text = "Campsite owners",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Browse registered campsite owners.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Button(
                    onClick = {
                        message = ""
                        admin.getOwners(
                            onResult = {
                                owners = it
                                message = "Found ${it.size} campsite owners"
                            },
                            onError = {
                                message = it
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("viewOwners")
                ) {
                    Text("View campsite owners")
                }

                owners?.forEach { owner ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            contentColor = MaterialTheme.colorScheme.onBackground
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            ProfileImageView(
                                uid = owner.first,
                                size = 48.dp
                            )
                            Text(
                                text = owner.second.ifBlank { "Owner ${owner.first.take(8)}" },
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )

                            TextButton(
                                onClick = {
                                    ownerToDelete = owner
                                },
                                enabled = !isDeleting
                            ) {

                                Text(
                                    text = "Remove",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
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
                    text = "Administrators",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Browse other administrator profiles.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Button(
                    onClick = {
                        message = ""
                        admin.getAdmins(
                            onResult = {
                                admins = it
                                message = "Found ${it.size} administrators"
                            },
                            onError = {
                                message = it
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("viewAdmins")
                ) {
                    Text("View administrators")
                }

                admins?.forEach { administrator ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor =
                                MaterialTheme.colorScheme.background
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileImageView(
                                uid = administrator.first,
                                size = 48.dp
                            )

                            Text(
                                text = administrator.second,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )

                            TextButton(
                                onClick = {
                                    adminToDelete = administrator
                                },
                                enabled = !isDeleting
                            ) {
                                Text(
                                    text = "Remove",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

        adminToDelete?.let { administrator ->
            AlertDialog(
                onDismissRequest = {
                    if (!isDeleting) adminToDelete = null
                },
                title = {
                    Text("Remove administrator?")
                },
                text = {
                    Text(
                        "Are you sure you want to remove ${administrator.second}? " +
                                "Their associated records and campsites will also be removed."
                    )
                },
                confirmButton = {
                    TextButton(
                        enabled = !isDeleting,
                        onClick = {
                            isDeleting = true

                            admin.removeAdmin(
                                adminId = administrator.first,
                                onSuccess = {
                                    admins = admins?.filter {
                                        it.first != administrator.first
                                    }

                                    campsites = campsites?.filter {
                                        it.getOwner() != administrator.first
                                    }

                                    adminToDelete = null
                                    isDeleting = false
                                    message = "Administrator profile removed"
                                },
                                onError = {
                                    message = it
                                    adminToDelete = null
                                    isDeleting = false
                                }
                            )
                        }
                    ) {
                        Text(
                            "Remove",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !isDeleting,
                        onClick = { adminToDelete = null }
                    ) {
                        Text("Cancel")
                    }
                }
            )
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
                    text = "Campsites",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                Text(
                    text = "Browse campsite listings.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Button(
                    onClick = {
                        message = ""
                        admin.searchCampsites({ campsites = it }, {message = it})
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("viewCampsites")
                ) {
                    Text("View campsites")
                }

                if (message.isNotEmpty()) {
                    Text(message)
                }

                campsites?.forEach { campsite ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            contentColor = MaterialTheme.colorScheme.onBackground
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        onSelectCampsite(campsite)
                                        navController.navigate("campsite")
                                    },
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = campsite.getName(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Text(
                                    text = campsite.getLocation(),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }

                            TextButton(
                                onClick = {
                                    campsiteToDelete = campsite
                                },
                                enabled = !isDeleting
                            ) {
                                Text(
                                    text = "Remove",
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }

    }

    profileToDelete?.let { camper ->
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) profileToDelete = null
            },
            title = {
                Text("Remove profile?")
            },
            text = {
                Text(
                    "Are you sure you want to remove ${
                        camper.getName().ifBlank { "this camper" }
                    }?"
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        isDeleting = true

                        admin.removeCamper(
                            camper = camper,
                            onSuccess = {
                                campers = campers?.filter {
                                    it.id != camper.id
                                }
                                profileToDelete = null
                                isDeleting = false
                                message = "Camper profile removed"
                            },
                            onError = {
                                message = it
                                profileToDelete = null
                                isDeleting = false
                            }
                        )
                    }
                ) {
                    Text(
                        "Remove",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = { profileToDelete = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    ownerToDelete?.let { owner ->
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) ownerToDelete = null
            },
            title = {
                Text("Remove campsite owner?")
            },
            text = {
                Text(
                    "Are you sure you want to remove ${
                        owner.second.ifBlank { "this owner" }
                    }? All of their campsites will also be removed."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        isDeleting = true

                        admin.removeOwner(
                            ownerId = owner.first,
                            onSuccess = {
                                owners = owners?.filter { it.first != owner.first }
                                campsites = campsites?.filter { it.getOwner() != owner.first }
                                ownerToDelete = null
                                isDeleting = false
                                message = "Owner and their campsites removed"
                            },
                            onError = {
                                message = it
                                ownerToDelete = null
                                isDeleting = false
                            }
                        )
                    }
                ) {
                    Text(
                        "Remove",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = { ownerToDelete = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    campsiteToDelete?.let { campsite ->
        AlertDialog(
            onDismissRequest = {
                if (!isDeleting) campsiteToDelete = null
            },
            title = {
                Text("Remove campsite?")
            },
            text = {
                Text(
                    "Are you sure you want to remove ${campsite.getName()}?"
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = {
                        isDeleting = true

                        admin.removeCampsite(
                            campsite = campsite,
                            onSuccess = {
                                campsites = campsites?.filter {
                                    it.id != campsite.id
                                }
                                campsiteToDelete = null
                                isDeleting = false
                                message = "Campsite removed"
                            },
                            onError = {
                                message = it
                                campsiteToDelete = null
                                isDeleting = false
                            }
                        )
                    }
                ) {
                    Text(
                        "Remove",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeleting,
                    onClick = { campsiteToDelete = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

}