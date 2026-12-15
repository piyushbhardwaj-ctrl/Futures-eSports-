package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.MatchRoom
import com.example.data.model.PlayerAllocation
import com.example.data.model.PlayerRegistration
import com.example.data.model.ScoringCalculator
import com.example.data.model.Tournament
import com.example.ui.components.EmptyArenaState
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.CrimsonDanger
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPlayerAllocationTab(
    tournaments: List<Tournament>,
    playerRegistrations: List<PlayerRegistration>,
    allocations: List<PlayerAllocation>,
    matches: List<MatchRoom>,
    isBusy: Boolean,
    onAssignDuoOrSquad: (
        tournament: Tournament,
        existingAllocationId: String?,
        teamNumber: Long,
        teamName: String,
        selectedRegs: List<PlayerRegistration>,
        matchNumber: Long,
        existingMatchRoom: MatchRoom?,
        onDone: () -> Unit
    ) -> Unit,
    onRemoveAllocation: (PlayerAllocation) -> Unit
) {
    val teamTournaments = remember(tournaments) {
        tournaments.filter { it.tournamentType.uppercase() in listOf("DUO", "SQUAD") }
    }
    var selectedTourId by remember(teamTournaments) {
        mutableStateOf(teamTournaments.firstOrNull()?.id.orEmpty())
    }
    val selectedTour = remember(teamTournaments, selectedTourId) {
        teamTournaments.firstOrNull { it.id == selectedTourId } ?: teamTournaments.firstOrNull()
    }
    var tourExpanded by remember { mutableStateOf(false) }

    var editingAllocation by remember { mutableStateOf<PlayerAllocation?>(null) }
    var selectedUids by remember { mutableStateOf<List<String>>(emptyList()) }
    var matchNumberText by remember { mutableStateOf("1") }
    var teamNumberText by remember { mutableStateOf("1") }
    var teamNameText by remember { mutableStateOf("") }

    val tourRegs = remember(selectedTour, playerRegistrations) {
        playerRegistrations.filter {
            it.tournamentId == selectedTour?.id && it.status !in listOf("CANCELLED", "REJECTED")
        }
    }
    val tourAllocs = remember(selectedTour, allocations) {
        allocations.filter { it.tournamentId == selectedTour?.id }.sortedBy { it.teamNumber }
    }
    val unallocatedRegs = remember(tourRegs) {
        tourRegs.filter { it.allocationId.isBlank() }
    }
    val allocatedRegs = remember(tourRegs) {
        tourRegs.filter { it.allocationId.isNotBlank() }
    }

    val requiredSize = if (selectedTour?.tournamentType.equals("DUO", true)) 2 else 4

    LaunchedEffect(selectedTour?.id, tourAllocs.size, editingAllocation?.id) {
        if (editingAllocation == null) {
            val nextNum = (tourAllocs.maxOfOrNull { it.teamNumber } ?: 0L) + 1L
            teamNumberText = nextNum.toString()
            val prefix = if (requiredSize == 2) "Duo Team" else "Squad"
            teamNameText = "$prefix #$nextNum"
        }
    }

    val selectableRegs = remember(tourRegs, editingAllocation) {
        val editingId = editingAllocation?.id
        tourRegs.filter { it.allocationId.isBlank() || (editingId != null && it.allocationId == editingId) }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (teamTournaments.isEmpty()) {
            item {
                EmptyArenaState(
                    icon = Icons.Default.Groups,
                    title = "No Duo or Squad tournaments found",
                    subtitle = "Create a DUO or SQUAD tournament first to allocate individual players into teams."
                )
            }
            return@LazyColumn
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("PLAYER ALLOCATION (DUO & SQUAD)", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
                    ExposedDropdownMenuBox(expanded = tourExpanded, onExpandedChange = { tourExpanded = !tourExpanded }) {
                        OutlinedTextField(
                            value = selectedTour?.let { "${it.title} (${it.tournamentType})" } ?: "Select Tournament",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Duo / Squad Tournament") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tourExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = tourExpanded, onDismissRequest = { tourExpanded = false }) {
                            teamTournaments.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text("${t.title} • ${t.tournamentType} (${t.registeredCount}/${t.totalSlots})") },
                                    onClick = {
                                        selectedTourId = t.id
                                        editingAllocation = null
                                        selectedUids = emptyList()
                                        tourExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    selectedTour?.let { tour ->
                        val deadlineOpen = ScoringCalculator.canManageAllocations(tour)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AllocationMetricPill("Registered", "${tourRegs.size}", ElectricBlue, Modifier.weight(1f))
                            AllocationMetricPill("Slots Left", "${tour.remainingSlots}", ChampionshipGold, Modifier.weight(1f))
                            AllocationMetricPill("Unallocated", "${unallocatedRegs.size}", WarningAmber, Modifier.weight(1f))
                            AllocationMetricPill("Teams", "${tourAllocs.size}", LiveEmerald, Modifier.weight(1f))
                        }
                        Text(
                            text = if (deadlineOpen) {
                                "Select $requiredSize individual players below to form a ${tour.parsedType.label} team."
                            } else {
                                "Registration deadline has passed — player allocations are locked."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (deadlineOpen) TextSecondary else WarningAmber
                        )
                    }
                }
            }
        }

        // Team Builder / Reassignment Card
        selectedTour?.let { tour ->
            val deadlineOpen = ScoringCalculator.canManageAllocations(tour)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCardElevated),
                    border = BorderStroke(1.dp, if (editingAllocation != null) ChampionshipGold else NeonPurple.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (editingAllocation != null) {
                                    "REASSIGN ${editingAllocation!!.teamName.uppercase()}"
                                } else {
                                    "CREATE ${tour.tournamentType} TEAM (${selectedUids.size}/$requiredSize)"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = if (editingAllocation != null) ChampionshipGold else NeonPurple
                            )
                            if (editingAllocation != null) {
                                TextButton(onClick = {
                                    editingAllocation = null
                                    selectedUids = emptyList()
                                }) {
                                    Text("Cancel Edit", color = CrimsonDanger)
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = teamNumberText,
                                onValueChange = { teamNumberText = it.filter(Char::isDigit) },
                                label = { Text("Team #") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = matchNumberText,
                                onValueChange = { matchNumberText = it.filter(Char::isDigit) },
                                label = { Text("Match #") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = teamNameText,
                            onValueChange = { teamNameText = it },
                            label = { Text("Team / Squad Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("allocation_team_name_input")
                        )

                        if (selectableRegs.isEmpty()) {
                            Text(
                                text = "No unallocated individual players available right now.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        } else {
                            Text(
                                text = "Tap $requiredSize players to select:",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricBlue
                            )
                            selectableRegs.forEach { reg ->
                                val isPicked = reg.userId in selectedUids
                                Surface(
                                    color = if (isPicked) ElectricBlue.copy(alpha = 0.14f) else ObsidianCard,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (isPicked) ElectricBlue else ObsidianBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = deadlineOpen) {
                                            selectedUids = if (isPicked) {
                                                selectedUids - reg.userId
                                            } else if (selectedUids.size < requiredSize) {
                                                selectedUids + reg.userId
                                            } else {
                                                selectedUids
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Slot #${reg.slotNumber} • ${reg.inGameName} (@${reg.playerUsername})",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "UID: ${reg.inGameId} • ${reg.status}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isPicked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = if (isPicked) "Selected" else "Select player",
                                            tint = if (isPicked) ElectricBlue else TextSecondary
                                        )
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = {
                                val regsToAssign = selectableRegs.filter { it.userId in selectedUids }
                                val matchNum = (matchNumberText.toLongOrNull() ?: 1L).coerceIn(1L, 100L)
                                val teamNum = (teamNumberText.toLongOrNull() ?: 1L).coerceIn(1L, 500L)
                                val linkedRoom = matches.firstOrNull { it.tournamentId == tour.id && it.matchNumber == matchNum }
                                onAssignDuoOrSquad(
                                    tour,
                                    editingAllocation?.id,
                                    teamNum,
                                    teamNameText,
                                    regsToAssign,
                                    matchNum,
                                    linkedRoom
                                ) {
                                    editingAllocation = null
                                    selectedUids = emptyList()
                                }
                            },
                            enabled = !isBusy && deadlineOpen && selectedUids.size == requiredSize,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("allocation_assign_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
                        ) {
                            Icon(Icons.Default.GroupAdd, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (editingAllocation != null) {
                                    "Save Team Reassignment (${selectedUids.size}/$requiredSize)"
                                } else {
                                    "Assign ${tour.parsedType.label} Team (${selectedUids.size}/$requiredSize)"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Created Teams List
        item {
            Text("ALLOCATED TEAMS (${tourAllocs.size})", style = MaterialTheme.typography.titleMedium, color = LiveEmerald)
        }
        if (tourAllocs.isEmpty()) {
            item {
                Text("No Duo/Squad teams have been created for this tournament yet.", color = TextSecondary)
            }
        } else {
            items(tourAllocs, key = { it.id }) { alloc ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, LiveEmerald.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Team #${alloc.teamNumber} • ${alloc.teamName}", style = MaterialTheme.typography.titleMedium, color = LiveEmerald)
                                Text(
                                    "Match #${alloc.matchNumber} • ${alloc.tournamentType} • ${alloc.playerUids.size} Players",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            Row {
                                IconButton(onClick = {
                                    editingAllocation = alloc
                                    teamNumberText = alloc.teamNumber.toString()
                                    matchNumberText = alloc.matchNumber.toString()
                                    teamNameText = alloc.teamName
                                    selectedUids = alloc.playerUids
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Reassign players", tint = ElectricBlue)
                                }
                                IconButton(onClick = { onRemoveAllocation(alloc) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove allocation", tint = CrimsonDanger)
                                }
                            }
                        }
                        alloc.playerSummaries.forEach { summary ->
                            Text("• $summary", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Separate Unallocated vs Allocated Summary
        item {
            Text("UNALLOCATED PLAYERS (${unallocatedRegs.size})", style = MaterialTheme.typography.titleMedium, color = WarningAmber)
        }
        if (unallocatedRegs.isEmpty()) {
            item { Text("All active players in this tournament are allocated.", color = LiveEmerald) }
        } else {
            items(unallocatedRegs, key = { "unalloc_${it.id}" }) { reg ->
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("#${reg.slotNumber} ${reg.inGameName} (@${reg.playerUsername})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text("UID: ${reg.inGameId}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Text("Unallocated", style = MaterialTheme.typography.labelSmall, color = WarningAmber)
                    }
                }
            }
        }

        if (allocatedRegs.isNotEmpty()) {
            item {
                Text("ALLOCATED PLAYERS (${allocatedRegs.size})", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
            }
            items(allocatedRegs, key = { "allocreg_${it.id}" }) { reg ->
                Surface(
                    color = ObsidianCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${reg.inGameName} (@${reg.playerUsername})", style = MaterialTheme.typography.bodyMedium)
                            Text("UID: ${reg.inGameId}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        Text(reg.assignedTeamName, style = MaterialTheme.typography.labelSmall, color = LiveEmerald, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun AllocationMetricPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = ObsidianCardElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}
