package com.example.myapplication

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.atomiccryptids.campsiteapp.Campsite

/**
 * Displays an editable form containing an existing campsite's details.
 *
 * @param campsite The campsite being edited.
 * @param onBack Callback invoked when the owner leaves the editing screen.
 */
@Composable
fun EditOwnerCampsiteScreen(
    campsite: Campsite,
    owner: CampsiteOwner,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    var name by remember(campsite.id) {
        mutableStateOf(campsite.getName())
    }

    var location by remember(campsite.id) {
        mutableStateOf(campsite.getLocation())
    }

    var description by remember(campsite.id) {
        mutableStateOf(campsite.getDescription())
    }

    var capacity by remember(campsite.id) {
        mutableStateOf(campsite.getCapacity().toString())
    }

    var rules by remember(campsite.id) {
        mutableStateOf(campsite.getRules())
    }
    var tags by remember(campsite.id) {
        mutableStateOf(campsite.getTags().joinToString(", "))
    }

    var latitude by remember(campsite.id) {
        mutableStateOf(campsite.getLatitude())
    }

    var longitude by remember(campsite.id) {
        mutableStateOf(campsite.getLongitude())
    }

    var status by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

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

        Text(
            text = "Edit Campsite",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )

        Text(
            text = "Update your campsite information.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        CampsiteImageEditor(
            campsiteId = campsite.id
        )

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
                    text = "Campsite information",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Location") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = capacity,
                    onValueChange = { capacity = it },
                    label = { Text("Capacity") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = rules,
                    onValueChange = { rules = it },
                    label = { Text("Rules") },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Tags") },
                    supportingText = {
                        Text("Separate tags with commas")
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                CampsiteMap(
                    latitude = latitude,
                    longitude = longitude,
                    editable = true,
                    onLocationSelected = { lat, lon ->
                        latitude = lat
                        longitude = lon
                    }
                )

                Button(
                    onClick = {
                        val validCapacity = capacity.toIntOrNull()

                        val parsedTags = tags.split(",")
                            .map { it.trim() }
                            .filter { it.isNotBlank() }
                            .distinctBy { it.lowercase() }

                        if (parsedTags.isEmpty()) {
                            status = "Please enter at least one tag."
                            return@Button
                        }

                        val selectedLatitude = latitude
                        val selectedLongitude = longitude

                        if (selectedLatitude == null || selectedLongitude == null) {
                            status = "Please select a location on the map."
                            return@Button
                        }

                        if (name.isBlank() ||
                            location.isBlank() ||
                            description.isBlank()
                        ) {
                            status = "Name, location and description are required."
                            return@Button
                        }

                        if (validCapacity == null || validCapacity <= 0) {
                            status = "Capacity must be a positive whole number."
                            return@Button
                        }

                        val updatedFields = mapOf<String, Any>(
                            "name" to name.trim(),
                            "location" to location.trim(),
                            "description" to description,
                            "capacity" to validCapacity,
                            "rules" to rules,
                            "tags" to parsedTags,
                            "latitude" to selectedLatitude,
                            "longitude" to selectedLongitude
                        )

                        isSaving = true
                        status = "Saving..."

                        owner.updateCampsite(campsite.id, updatedFields) { result ->
                            isSaving = false

                            if (result == "Updated") {
                                onSaved()
                            } else {
                                status = result
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(if (isSaving) "Saving..." else "Save Changes")
                }

                if (status.isNotEmpty()) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}