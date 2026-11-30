package com.example.myapplication

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.atomiccryptids.campsiteapp.Campsite
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore

/**
 * UI screen for lotteries
 *
 * @param ownerUid the id of the user that is currently logged in
 * @param onBack function triggered to navigate back to previous screen
 */
@Composable
fun LotteryScreen(
    ownerUid: String,
    onBack: () -> Unit = {}
) {
    var allCampsites by remember(ownerUid) {
        mutableStateOf<List<Campsite>>(emptyList())
    } //list of campsites for dropdown

    var lotteries by remember(ownerUid) {
        mutableStateOf<List<DocumentSnapshot>>(emptyList())
    }

    var sitesLoaded by remember(ownerUid) {
        mutableStateOf(false)
    }

    var lotteriesLoaded by remember(ownerUid) {
        mutableStateOf(false)
    }

    var tab by remember { mutableStateOf("My lotteries") }
    var status by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    //if null make new lottery, if not edit existing
    // Creation now uses its own tab; this state identifies a settings edit.
    var editing by remember {
        mutableStateOf<DocumentSnapshot?>(null)
    }

    var editingDates by remember {
        mutableStateOf<DocumentSnapshot?>(null)
    }

    var removing by remember {
        mutableStateOf<Pair<String, Campsite>?>(null)
    }

    val db = FirebaseFirestore.getInstance()

    // fetch campsite
    DisposableEffect(ownerUid) {
        val campsiteListener = db.collection("campsites")
            .whereEqualTo("owner", ownerUid) //only use campsites belonging to user
            .addSnapshotListener { snapshot, error ->
                sitesLoaded = true

                if (error != null) {
                    status = "Error: ${error.message}"
                } else if (snapshot != null) {
                    allCampsites = snapshot.documents.mapNotNull { doc ->
                        //loop through all elements returned by firebase, skip all null values
                        val rawName = doc.getString("name") ?: ""
                        val cleanName = rawName.trim() //remove whitespace and other bullshit
                        if (cleanName.isBlank()) return@mapNotNull null //reject campsite without name

                        Campsite.fromDoc(doc)
                    }
                }
            }

        // Load all lotteries so owners can discover and join shared lotteries.
        val lotteryListener = db.collection("lotteries")
            .addSnapshotListener { snapshot, error ->
                lotteriesLoaded = true

                if (error != null) {
                    status = "Error: ${error.message}"
                } else if (snapshot != null) {
                    lotteries = snapshot.documents.sortedBy {
                        it.getLong("registrationEndDate") ?: Long.MAX_VALUE
                    }
                }
            }

        onDispose {
            campsiteListener.remove()
            lotteryListener.remove()
        }
    }

    // check if editing
    editing?.let { lottery ->
        LotterySettingsDialog(
            lottery = lottery,
            busy = busy,
            onDismiss = {
                if (!busy) editing = null
            },
            onSave = { winners, capacity, waitlist ->
                busy = true
                status = ""

                SharedLotteryRepository.updateSettings(
                    ownerUid = ownerUid,
                    lotteryId = lottery.id,
                    winners = winners,
                    capacity = capacity,
                    waitlistCapacity = waitlist
                ) { result ->
                    status = result
                    busy = false

                    if (!result.startsWith("Error:")) {
                        editing = null
                    }
                }
            }
        )
    }

    // Only the original creator can open this from the lottery card.
    // The repository checks ownership again before saving.
    editingDates?.let { lottery ->
        EditLotteryDatesDialog(
            lottery = lottery,
            busy = busy,
            onDismiss = {
                if (!busy) editingDates = null
            },
            onSave = { start, end ->
                busy = true
                status = ""

                SharedLotteryRepository.updateDates(
                    ownerUid = ownerUid,
                    lotteryId = lottery.id,
                    start = start,
                    end = end
                ) { result ->
                    status = result
                    busy = false

                    if (!result.startsWith("Error:")) {
                        editingDates = null
                    }
                }
            }
        )
    }

    removing?.let { (lotteryId, campsite) ->
        AlertDialog(
            onDismissRequest = {
                if (!busy) removing = null
            },
            title = {
                Text("Remove your campsite?")
            },
            text = {
                Text(
                    "Remove ${campsite.getName()} from this lottery? " +
                            "Other owners' campsites, entrants and draw " +
                            "settings will stay in place."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        busy = true
                        status = ""

                        SharedLotteryRepository.changeCampsite(
                            ownerUid = ownerUid,
                            lotteryId = lotteryId,
                            campsiteId = campsite.id,
                            add = false
                        ) { result ->
                            status = result
                            busy = false
                            removing = null
                        }
                    }
                ) {
                    Text(
                        if (busy) "Removing..."
                        else "Remove campsite"
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !busy,
                    onClick = { removing = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    //UI
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("Back")
        }

        Text(
            text = "Campsite lotteries",
            style = MaterialTheme.typography.headlineLarge
        )

        Text(
            "List your campsites alongside campsites " +
                    "from other owners in one shared draw."
        )

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "My lotteries",
                "Join a lottery",
                "Create lottery"
            ).forEach { label ->
                FilterChip(
                    selected = tab == label,
                    enabled = !busy,
                    onClick = {
                        tab = label
                        status = ""
                    },
                    label = {
                        Text(label)
                    }
                )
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

        if (!sitesLoaded || !lotteriesLoaded) {
            Text("Loading...")
        } else if (tab == "Create lottery") {
            NewSharedLotteryForm(
                campsites = allCampsites,
                busy = busy
            ) { selected, winners, capacity, waitlist, start, end ->
                busy = true
                status = ""

                SharedLotteryRepository.create(
                    ownerUid = ownerUid,
                    campsiteIds = selected,
                    winners = winners,
                    capacity = capacity,
                    waitlistCapacity = waitlist,
                    start = start,
                    end = end
                ) { result ->
                    status = result
                    busy = false

                    if (!result.startsWith("Error:")) {
                        tab = "My lotteries"
                    }
                }
            }
        } else {
            val myCampsiteIds = allCampsites.map { it.id }.toSet()

            val visibleLotteries = lotteries.filter { lottery ->
                val ids = lottery.sharedCampsiteIds()

                if (tab == "My lotteries") {
                    lottery.getString("ownerId") == ownerUid ||
                            ids.any { it in myCampsiteIds }
                } else {
                    SharedLotteryPolicy.canChange(
                        drawCompleted =
                            lottery.getBoolean("drawCompleted") == true,
                        registrationEnd =
                            lottery.getLong("registrationEndDate"),
                        now = System.currentTimeMillis()
                    )
                }
            }

            if (visibleLotteries.isEmpty()) {
                Text(
                    if (tab == "My lotteries") {
                        "You have not created or joined any lotteries."
                    } else {
                        "No open lotteries available."
                    }
                )
            }

            visibleLotteries.forEach { lottery ->
                key(lottery.id) {
                    SharedLotteryCard(
                        lottery = lottery,
                        mine = allCampsites,
                        ownerUid = ownerUid,
                        busy = busy,
                        onAdd = { campsite ->
                            busy = true
                            status = ""

                            SharedLotteryRepository.changeCampsite(
                                ownerUid = ownerUid,
                                lotteryId = lottery.id,
                                campsiteId = campsite.id,
                                add = true
                            ) { result ->
                                status = result
                                busy = false
                            }
                        },
                        onRemove = { campsite ->
                            removing = lottery.id to campsite
                        },
                        onEdit = {
                            editing = lottery
                        },
                        onEditDates = {
                            editingDates = lottery
                        }
                    )
                }
            }
        }
    }
}

private fun DocumentSnapshot.sharedCampsiteIds(): List<String> {
    return (get("campsiteIds") as? List<*>)
        ?.filterIsInstance<String>()
        .orEmpty()
}

@Composable
private fun SharedLotteryCard(
    lottery: DocumentSnapshot,
    mine: List<Campsite>,
    ownerUid: String,
    busy: Boolean,
    onAdd: (Campsite) -> Unit,
    onRemove: (Campsite) -> Unit,
    onEdit: () -> Unit,
    onEditDates: () -> Unit
) {
    val ids = lottery.sharedCampsiteIds()
    val included = mine.filter { it.id in ids }
    val available = mine.filterNot { it.id in ids }

    val end = lottery.getLong("registrationEndDate")
    val completed = lottery.getBoolean("drawCompleted") == true
    val isCreator = lottery.getString("ownerId") == ownerUid

    val editable = SharedLotteryPolicy.canChange(
        drawCompleted = completed,
        registrationEnd = end,
        now = System.currentTimeMillis()
    )

    var showAdd by remember { mutableStateOf(false) }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Lottery ${lottery.id.take(8)}",
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                if (isCreator) {
                    "Created by you"
                } else {
                    "Created by another campsite owner"
                }
            )

            val startText = lottery.getLong("registrationStartDate")
                ?.let { formatUtcDate(it) }
                ?: "Unknown"

            val endText = end
                ?.let { formatUtcDate(it) }
                ?: "Unknown"

            Text("Registration opens: $startText")
            Text("Registration closes / draw due: $endText (UTC)")

            Text(
                "Winners: ${lottery.getLong("numberOfWinners") ?: 0} • " +
                        "Capacity: ${lottery.getLong("capacity") ?: 0}"
            )

            Text("${ids.size} campsites total • ${included.size} yours")

            Text(
                when {
                    completed -> "Draw completed"
                    editable -> "Open for campsite changes"
                    else -> "Closed for campsite changes"
                }
            )

            Text(
                text = "All campsites share this lottery's registration " +
                        "period, entrant pool and draw.",
                style = MaterialTheme.typography.bodySmall
            )

            included.forEach { campsite ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = campsite.getName(),
                        modifier = Modifier.weight(1f)
                    )

                    TextButton(
                        enabled = editable && !busy,
                        onClick = { onRemove(campsite) }
                    ) {
                        Text("Remove")
                    }
                }
            }

            if (ids.size > included.size) {
                Text("Other owners' campsites cannot be changed here.")
            }

            // Counts and capacity remain locked while other owners participate.
            if (isCreator && included.size == ids.size) {
                TextButton(
                    enabled = editable && !busy,
                    onClick = onEdit
                ) {
                    Text("Edit counts and capacity")
                }
            }

            // The original creator can edit dates even after other owners join.
            if (isCreator) {
                TextButton(
                    enabled = editable && !busy,
                    onClick = onEditDates
                ) {
                    Text("Edit lottery dates")
                }
            }

            if (mine.isEmpty()) {
                Text("Create a campsite first to join this lottery.")
            }

            // dropdown menu
            Box {
                OutlinedButton(
                    enabled = editable &&
                            !busy &&
                            available.isNotEmpty(),
                    onClick = { showAdd = true }
                ) {
                    Text("Add my campsite")
                }

                DropdownMenu(
                    expanded = showAdd && !busy,
                    onDismissRequest = { showAdd = false }
                ) {
                    available.forEach { campsite ->
                        DropdownMenuItem(
                            text = {
                                Text(campsite.getName())
                            },
                            onClick = {
                                showAdd = false
                                onAdd(campsite)
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewSharedLotteryForm(
    campsites: List<Campsite>,
    busy: Boolean,
    onCreate: (List<String>, Int, Int, Int?, Long, Long) -> Unit
) {
    var selectedCampsites by remember {
        mutableStateOf<Set<String>>(emptySet())
    } //specific campsite used in current lottery

    var winnersInput by remember {
        mutableStateOf("")
    } //num of winners

    var capacityInput by remember {
        mutableStateOf("")
    } //max people in the lottery

    var waitlistCapacityInput by remember {
        mutableStateOf("")
    }

    var regStartDateMillis by remember {
        mutableStateOf<Long?>(null)
    } //registration window open

    var regEndDateMillis by remember {
        mutableStateOf<Long?>(null)
    } //registration window close

    var showRegPicker by remember { mutableStateOf(false) }
    var isConfirming by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Text(
        text = "Create a lottery",
        style = MaterialTheme.typography.titleLarge
    )

    if (campsites.isEmpty()) {
        Text("Create a campsite before creating a lottery.")
    }

    campsites.forEach { campsite ->
        Row {
            Checkbox(
                checked = campsite.id in selectedCampsites,
                enabled = !busy,
                onCheckedChange = { checked ->
                    selectedCampsites = if (checked) {
                        selectedCampsites + campsite.id
                    } else {
                        selectedCampsites - campsite.id
                    }

                    isConfirming = false
                }
            )

            Text(
                text = campsite.getName(),
                modifier = Modifier.padding(top = 12.dp)
            )
        }
    }

    //number of winners text box
    OutlinedTextField(
        value = winnersInput,
        onValueChange = {
            winnersInput = it
            isConfirming = false
        },
        enabled = !busy,
        label = {
            Text("Number of winners")
        }
    )

    OutlinedTextField(
        value = capacityInput,
        onValueChange = {
            capacityInput = it
            isConfirming = false
        },
        enabled = !busy,
        label = {
            Text("Lottery capacity")
        }
    )

    OutlinedTextField(
        value = waitlistCapacityInput,
        onValueChange = {
            waitlistCapacityInput = it
            isConfirming = false
        },
        enabled = !busy,
        label = {
            Text("Waitlist capacity (blank = unlimited)")
        }
    )

    OutlinedButton(
        enabled = !busy,
        onClick = { showRegPicker = true }
    ) {
        Text(
            if (
                regStartDateMillis != null &&
                regEndDateMillis != null
            ) {
                "${formatUtcDate(regStartDateMillis!!)} – " +
                        "${formatUtcDate(regEndDateMillis!!)} (UTC)"
            } else {
                "Choose registration period"
            }
        )
    }

    Text(
        "The draw becomes due when registration closes. " +
                "Owners joining later use the same settings."
    )

    if (showRegPicker) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = regStartDateMillis,
            initialSelectedEndDateMillis = regEndDateMillis
        )

        DatePickerDialog(
            onDismissRequest = {
                showRegPicker = false
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        regStartDateMillis =
                            rangeState.selectedStartDateMillis

                        regEndDateMillis =
                            rangeState.selectedEndDateMillis

                        showRegPicker = false
                        isConfirming = false
                    }
                ) {
                    Text("Use dates")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRegPicker = false }
                ) {
                    Text("Cancel")
                }
            }
        ) {
            DateRangePicker(
                state = rangeState,
                modifier = Modifier.heightIn(max = 500.dp)
            )
        }
    }

    if (error.isNotBlank()) {
        Text(
            text = error,
            color = MaterialTheme.colorScheme.error
        )
    }

    Button(
        enabled = !busy && campsites.isNotEmpty(),
        onClick = {
            val winnersCount = winnersInput.toIntOrNull()
            val capacityCount = capacityInput.toIntOrNull()
            val waitlistCount = waitlistCapacityInput.toIntOrNull()
            val currentIds = campsites.map { it.id }.toSet()

            error = when {
                selectedCampsites.isEmpty() ||
                        !currentIds.containsAll(selectedCampsites) ->
                    "Select your campsites."

                winnersCount == null || winnersCount <= 0 ->
                    "Winner count must be positive."

                capacityCount == null || capacityCount <= 0 ->
                    "Capacity must be positive."

                waitlistCapacityInput.isNotBlank() &&
                        (waitlistCount == null || waitlistCount < 0) ->
                    "Enter a non-negative waitlist capacity."

                regStartDateMillis == null ||
                        regEndDateMillis == null ||
                        regStartDateMillis!! >= regEndDateMillis!! ||
                        regEndDateMillis!! <= System.currentTimeMillis() ->
                    "Choose valid dates with a future closing date."

                else -> ""
            }

            if (error.isEmpty()) {
                if (isConfirming) {
                    onCreate(
                        selectedCampsites.toList(),
                        winnersCount!!,
                        capacityCount!!,
                        waitlistCount,
                        regStartDateMillis!!,
                        regEndDateMillis!!
                    )
                } else {
                    isConfirming = true
                }
            }
        }
    ) {
        Text(
            when {
                busy -> "Saving..."
                isConfirming -> "Confirm creation"
                else -> "Create lottery"
            }
        )
    }
}

@Composable
private fun LotterySettingsDialog(
    lottery: DocumentSnapshot,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Int?) -> Unit
) {
    var winnersInput by remember(lottery.id) {
        mutableStateOf(
            lottery.getLong("numberOfWinners")
                ?.toString()
                .orEmpty()
        )
    }

    var capacityInput by remember(lottery.id) {
        mutableStateOf(
            lottery.getLong("capacity")
                ?.toString()
                .orEmpty()
        )
    }

    var waitlistCapacityInput by remember(lottery.id) {
        mutableStateOf(
            lottery.getLong("waitlistCapacity")
                ?.toString()
                .orEmpty()
        )
    }

    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = {
            if (!busy) onDismiss()
        },
        title = {
            Text("Lottery settings")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Use Edit lottery dates to change the shared schedule. " +
                            "Counts and capacities cannot change while " +
                            "other owners participate."
                )

                OutlinedTextField(
                    value = winnersInput,
                    onValueChange = { winnersInput = it },
                    enabled = !busy,
                    label = {
                        Text("Winners")
                    }
                )

                OutlinedTextField(
                    value = capacityInput,
                    onValueChange = { capacityInput = it },
                    enabled = !busy,
                    label = {
                        Text("Capacity")
                    }
                )

                OutlinedTextField(
                    value = waitlistCapacityInput,
                    onValueChange = { waitlistCapacityInput = it },
                    enabled = !busy,
                    label = {
                        Text("Waitlist (blank = unlimited)")
                    }
                )

                if (error.isNotEmpty()) {
                    Text(
                        text = error,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy,
                onClick = {
                    val winnersCount = winnersInput.toIntOrNull()
                    val capacityCount = capacityInput.toIntOrNull()
                    val waitlistCount = waitlistCapacityInput.toIntOrNull()

                    if (
                        winnersCount == null ||
                        winnersCount <= 0 ||
                        capacityCount == null ||
                        capacityCount <= 0 ||
                        (
                                waitlistCapacityInput.isNotBlank() &&
                                        (waitlistCount == null || waitlistCount < 0)
                                )
                    ) {
                        error = "Enter valid counts."
                    } else {
                        onSave(
                            winnersCount,
                            capacityCount,
                            waitlistCount
                        )
                    }
                }
            ) {
                Text(if (busy) "Saving..." else "Save")
            }
        },
        dismissButton = {
            TextButton(
                enabled = !busy,
                onClick = onDismiss
            ) {
                Text("Cancel")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditLotteryDatesDialog(
    lottery: DocumentSnapshot,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Long, Long) -> Unit
) {
    val dates = rememberDateRangePickerState(
        initialSelectedStartDateMillis =
            lottery.getLong("registrationStartDate"),
        initialSelectedEndDateMillis =
            lottery.getLong("registrationEndDate")
    )

    val start = dates.selectedStartDateMillis
    val end = dates.selectedEndDateMillis

    DatePickerDialog(
        onDismissRequest = {
            if (!busy) onDismiss()
        },
        confirmButton = {
            TextButton(
                enabled = !busy &&
                        start != null &&
                        end != null &&
                        start < end &&
                        end > System.currentTimeMillis(),
                onClick = {
                    onSave(start!!, end!!)
                }
            ) {
                Text(
                    if (busy) "Saving..."
                    else "Save for all participants"
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !busy,
                onClick = onDismiss
            ) {
                Text("Cancel")
            }
        }
    ) {
        Text(
            text = "Change the registration period and draw due date " +
                    "for everyone in this lottery.",
            modifier = Modifier.padding(16.dp)
        )

        DateRangePicker(
            state = dates,
            modifier = Modifier.heightIn(max = 450.dp)
        )
    }
}