package com.example.ui.screens.admin

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.PlayerAllocation
import com.example.data.model.PlayerRegistration
import com.example.data.model.ResultAuditLog
import com.example.data.model.ScoringCalculator
import com.example.data.model.Tournament
import com.example.data.model.TournamentResultEntry
import com.example.data.repository.ImageUtils
import com.example.ui.components.EmptyArenaState
import com.example.ui.components.formatEpochMillis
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
fun AdminUploadResultsTab(
    tournaments: List<Tournament>,
    playerRegistrations: List<PlayerRegistration>,
    allocations: List<PlayerAllocation>,
    tournamentResults: List<TournamentResultEntry>,
    resultAuditLogs: List<ResultAuditLog>,
    isBusy: Boolean,
    onSaveDraft: (
        existingResultId: String?,
        tournament: Tournament,
        matchNumber: Long,
        category: String,
        mapName: String,
        matchDateMillis: Long,
        playerUid: String,
        playerName: String,
        teamName: String,
        allocationId: String,
        inGameId: String,
        rank: Long,
        kills: Long,
        placementPointsOverride: Long?,
        killPointsOverride: Long?,
        screenshotData: String,
        onSaved: (TournamentResultEntry) -> Unit
    ) -> Unit,
    onPublishResults: (List<TournamentResultEntry>, () -> Unit) -> Unit,
    onDeleteResult: (TournamentResultEntry) -> Unit
) {
    val context = LocalContext.current
    var selectedTourId by remember(tournaments) { mutableStateOf(tournaments.firstOrNull()?.id.orEmpty()) }
    val selectedTour = remember(tournaments, selectedTourId) {
        tournaments.firstOrNull { it.id == selectedTourId } ?: tournaments.firstOrNull()
    }
    var tourDropdownExpanded by remember { mutableStateOf(false) }

    var matchNumberText by remember { mutableStateOf("1") }
    var category by remember(selectedTour?.id) { mutableStateOf(selectedTour?.tournamentType ?: "SQUAD") }
    var mapName by remember(selectedTour?.id) { mutableStateOf(selectedTour?.mapName ?: "Erangel") }
    var mapDropdownExpanded by remember { mutableStateOf(false) }
    var matchDateMillis by remember(selectedTour?.id) {
        mutableLongStateOf(selectedTour?.startTimeMillis?.takeIf { it > 0L } ?: System.currentTimeMillis())
    }
    var showDatePicker by remember { mutableStateOf(false) }

    // Entry form fields
    var editingResultId by remember { mutableStateOf<String?>(null) }
    var selectedPlayerUid by remember { mutableStateOf("") }
    var selectedAllocationId by remember { mutableStateOf("") }
    var playerName by remember { mutableStateOf("") }
    var teamName by remember { mutableStateOf("") }
    var inGameId by remember { mutableStateOf("") }
    var rankText by remember { mutableStateOf("1") }
    var killsText by remember { mutableStateOf("0") }
    var placementPtsText by remember { mutableStateOf("15") }
    var killPtsText by remember { mutableStateOf("0") }
    var manualPointsOverride by remember { mutableStateOf(false) }
    var screenshotData by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }
    var showPreviewDialog by remember { mutableStateOf(false) }

    val bgmiMaps = listOf("Erangel", "Miramar", "Sanhok", "Vikendi", "Livik", "Karakin", "Bermuda", "Ascent", "Isolated")

    val currentMatchNum = (matchNumberText.toLongOrNull() ?: 1L).coerceIn(1L, 100L)
    val parsedRank = (rankText.toLongOrNull() ?: 1L).coerceIn(1L, 100L)
    val parsedKills = (killsText.toLongOrNull() ?: 0L).coerceIn(0L, 99L)

    LaunchedEffect(parsedRank, parsedKills, selectedTour?.id, manualPointsOverride) {
        if (!manualPointsOverride) {
            placementPtsText = ScoringCalculator.placementPointsForRank(parsedRank, selectedTour).toString()
            killPtsText = ScoringCalculator.killPointsForKills(parsedKills, selectedTour?.perKillPoints ?: 8L).toString()
        }
    }

    val computedPlacementPts = placementPtsText.toLongOrNull() ?: 0L
    val computedKillPts = killPtsText.toLongOrNull() ?: 0L
    val computedTotalPts = ScoringCalculator.totalPoints(computedPlacementPts, computedKillPts)

    val registeredParticipants = remember(selectedTour, playerRegistrations) {
        playerRegistrations.filter {
            it.tournamentId == selectedTour?.id && it.status !in listOf("CANCELLED", "REJECTED")
        }
    }
    val matchResults = remember(selectedTour, currentMatchNum, tournamentResults) {
        tournamentResults
            .filter { it.tournamentId == selectedTour?.id && it.matchNumber == currentMatchNum }
            .sortedBy { it.rank }
    }
    val draftResults = remember(matchResults) { matchResults.filter { it.status == "DRAFT" } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            screenshotData = ImageUtils.uriToCompressedBase64(context, uri, 540) ?: ""
        }
    }
    val previewBitmap = remember(screenshotData) { ImageUtils.decodeBase64ToImageBitmap(screenshotData) }

    fun resetForm() {
        editingResultId = null
        selectedPlayerUid = ""
        selectedAllocationId = ""
        playerName = ""
        teamName = ""
        inGameId = ""
        rankText = "1"
        killsText = "0"
        manualPointsOverride = false
        placementPtsText = ScoringCalculator.placementPointsForRank(1L, selectedTour).toString()
        killPtsText = "0"
        screenshotData = ""
        formError = null
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (tournaments.isEmpty()) {
            item {
                EmptyArenaState(
                    icon = Icons.Default.EmojiEvents,
                    title = "No tournaments available",
                    subtitle = "Create or seed a tournament first to upload match results."
                )
            }
            return@LazyColumn
        }

        // A. Tournament Selection Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("UPLOAD RESULTS — TOURNAMENT SELECTION", style = MaterialTheme.typography.titleMedium, color = ChampionshipGold)

                    ExposedDropdownMenuBox(expanded = tourDropdownExpanded, onExpandedChange = { tourDropdownExpanded = !tourDropdownExpanded }) {
                        OutlinedTextField(
                            value = selectedTour?.let { "${it.title} (${it.tournamentCode})" } ?: "Select Tournament",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Tournament") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = tourDropdownExpanded) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = tourDropdownExpanded, onDismissRequest = { tourDropdownExpanded = false }) {
                            tournaments.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text("${t.title} • ${t.gameName} (${t.tournamentType})") },
                                    onClick = {
                                        selectedTourId = t.id
                                        category = t.tournamentType
                                        mapName = t.mapName
                                        tourDropdownExpanded = false
                                        resetForm()
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = matchNumberText,
                            onValueChange = { matchNumberText = it.filter(Char::isDigit) },
                            label = { Text("Match #") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        ExposedDropdownMenuBox(
                            expanded = mapDropdownExpanded,
                            onExpandedChange = { mapDropdownExpanded = !mapDropdownExpanded },
                            modifier = Modifier.weight(1.6f)
                        ) {
                            OutlinedTextField(
                                value = mapName,
                                onValueChange = { mapName = it },
                                label = { Text("Match Map") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = mapDropdownExpanded) },
                                singleLine = true,
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = mapDropdownExpanded, onDismissRequest = { mapDropdownExpanded = false }) {
                                bgmiMaps.forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m) },
                                        onClick = { mapName = m; mapDropdownExpanded = false }
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("SOLO", "DUO", "SQUAD").forEach { cat ->
                            OutlinedButton(
                                onClick = { category = cat },
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, if (category == cat) ElectricBlue else ObsidianBorder)
                            ) {
                                Text(cat, color = if (category == cat) ElectricBlue else TextSecondary)
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CalendarMonth, null, tint = ElectricBlue, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Match Date: ${formatEpochMillis(matchDateMillis)}")
                    }

                    selectedTour?.let { tour ->
                        Text(
                            text = "Scoring Config: Per-Kill = ${tour.perKillPoints} pts • #1=15, #2=12, #3=10, #4=8, #5=6, #6=4, #7=2, #8-12=1",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricBlue
                        )
                    }
                }
            }
        }

        // Registered Participants Quick-Select Strip
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "REGISTERED PARTICIPANTS (${registeredParticipants.size}) — TAP TO AUTO-FILL",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricBlue
                    )
                    if (registeredParticipants.isEmpty()) {
                        Text(
                            text = "No open player registrations recorded for this tournament yet. You can still enter player name & BGMI UID manually below.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(registeredParticipants, key = { it.id }) { reg ->
                                val isChosen = selectedPlayerUid == reg.userId
                                Surface(
                                    color = if (isChosen) ElectricBlue.copy(alpha = 0.2f) else ObsidianCardElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (isChosen) ElectricBlue else ObsidianBorder),
                                    modifier = Modifier.clickable {
                                        selectedPlayerUid = reg.userId
                                        selectedAllocationId = reg.allocationId
                                        playerName = reg.inGameName
                                        teamName = reg.assignedTeamName
                                        inGameId = reg.inGameId
                                    }
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(reg.inGameName, style = MaterialTheme.typography.labelLarge)
                                        Text(
                                            text = "UID: ${reg.inGameId}${if (reg.assignedTeamName.isNotBlank()) " • ${reg.assignedTeamName}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // B & C. Upload / Edit Match Results Entry Form + Auto Calculation
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCardElevated),
                border = BorderStroke(1.dp, if (editingResultId != null) WarningAmber else ElectricBlue.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (editingResultId != null) "EDIT MATCH RESULT" else "ENTER MATCH RESULT",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (editingResultId != null) WarningAmber else ElectricBlue
                        )
                        if (editingResultId != null) {
                            TextButton(onClick = { resetForm() }) {
                                Text("Clear / New", color = CrimsonDanger)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = playerName,
                        onValueChange = { playerName = it },
                        label = { Text("Player Name (or Solo Winner) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("upload_result_player_name")
                    )

                    if (category != "SOLO") {
                        OutlinedTextField(
                            value = teamName,
                            onValueChange = { teamName = it },
                            label = { Text("Corresponding Team / Squad Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("upload_result_team_name")
                        )
                    }

                    OutlinedTextField(
                        value = inGameId,
                        onValueChange = { inGameId = it },
                        label = { Text("BGMI Character ID (UID) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("upload_result_uid")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = rankText,
                            onValueChange = { rankText = it.filter(Char::isDigit) },
                            label = { Text("Rank / Pos *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("upload_result_rank")
                        )
                        OutlinedTextField(
                            value = killsText,
                            onValueChange = { killsText = it.filter(Char::isDigit) },
                            label = { Text("Total Kills *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("upload_result_kills")
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = placementPtsText,
                            onValueChange = {
                                manualPointsOverride = true
                                placementPtsText = it.filter(Char::isDigit)
                            },
                            label = { Text("Placement Pts") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = killPtsText,
                            onValueChange = {
                                manualPointsOverride = true
                                killPtsText = it.filter(Char::isDigit)
                            },
                            label = { Text("Kill Pts") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        color = ObsidianCard,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("AUTO-CALCULATED TOTAL POINTS", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                Text("$computedPlacementPts (Placement) + $computedKillPts (Kills)", style = MaterialTheme.typography.labelSmall, color = ElectricBlue)
                            }
                            Text(
                                text = "$computedTotalPts PTS",
                                style = MaterialTheme.typography.titleLarge,
                                color = ChampionshipGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (manualPointsOverride) {
                        TextButton(onClick = { manualPointsOverride = false }) {
                            Text("Reset to Tournament Auto-Calculation", color = ElectricBlue)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.AddPhotoAlternate, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (screenshotData.isBlank()) "Upload Match Result Screenshot" else "Replace Match Screenshot")
                    }

                    if (previewBitmap != null) {
                        Image(
                            bitmap = previewBitmap,
                            contentDescription = "Match result screenshot",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }

                    if (formError != null) {
                        Text(formError!!, color = CrimsonDanger, style = MaterialTheme.typography.bodyMedium)
                    }

                    // D. Result Management Action Buttons
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val tour = selectedTour ?: return@Button
                                val r = rankText.toLongOrNull()
                                val k = killsText.toLongOrNull()
                                if (playerName.trim().length < 2) {
                                    formError = "Enter player or team name."
                                    return@Button
                                }
                                if (inGameId.trim().length < 2) {
                                    formError = "Enter BGMI Character ID (UID)."
                                    return@Button
                                }
                                if (r == null || r !in 1L..100L) {
                                    formError = "Rank must be 1 to 100."
                                    return@Button
                                }
                                if (k == null || k !in 0L..99L) {
                                    formError = "Kills must be 0 to 99."
                                    return@Button
                                }
                                formError = null
                                onSaveDraft(
                                    editingResultId,
                                    tour,
                                    currentMatchNum,
                                    category,
                                    mapName,
                                    matchDateMillis,
                                    selectedPlayerUid,
                                    playerName,
                                    teamName,
                                    selectedAllocationId,
                                    inGameId,
                                    r,
                                    k,
                                    if (manualPointsOverride) computedPlacementPts else null,
                                    if (manualPointsOverride) computedKillPts else null,
                                    screenshotData
                                ) {
                                    resetForm()
                                }
                            },
                            enabled = !isBusy,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_draft_result_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
                        ) {
                            Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("SAVE AS DRAFT", fontWeight = FontWeight.Bold)
                        }

                        OutlinedButton(
                            onClick = { showPreviewDialog = true },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("preview_results_button"),
                            border = BorderStroke(1.dp, NeonPurple)
                        ) {
                            Icon(Icons.Default.Preview, null, tint = NeonPurple, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PREVIEW RESULTS", color = NeonPurple, fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = {
                            val toPublish = draftResults.ifEmpty { matchResults }
                            onPublishResults(toPublish) { }
                        },
                        enabled = !isBusy && matchResults.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("publish_results_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = LiveEmerald, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Default.Publish, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (draftResults.isNotEmpty()) {
                                "PUBLISH RESULTS (${draftResults.size} DRAFTS)"
                            } else {
                                "PUBLISH RESULTS (${matchResults.size} ENTRIES)"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Match Results Table (Edit / Delete / Publish per entry)
        item {
            Text(
                text = "MATCH #$currentMatchNum ENTRIES (${matchResults.size})",
                style = MaterialTheme.typography.titleMedium,
                color = ChampionshipGold
            )
        }
        if (matchResults.isEmpty()) {
            item {
                Text("No draft or published entries for Match #$currentMatchNum yet.", color = TextSecondary)
            }
        } else {
            items(matchResults, key = { it.id }) { res ->
                val isDraft = res.status == "DRAFT"
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, if (isDraft) WarningAmber.copy(alpha = 0.6f) else LiveEmerald.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${res.rank} • ${res.playerName}${if (res.teamName.isNotBlank()) " (${res.teamName})" else ""}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "UID: ${res.inGameId} • ${res.category} • ${res.mapName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                            Surface(
                                color = (if (isDraft) WarningAmber else LiveEmerald).copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = res.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isDraft) WarningAmber else LiveEmerald,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = "Kills: ${res.kills} • Placement: ${res.placementPoints} + Kill: ${res.killPoints} = ${res.totalPoints} PTS",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ChampionshipGold,
                            fontWeight = FontWeight.SemiBold
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    editingResultId = res.id
                                    selectedPlayerUid = res.playerUid
                                    selectedAllocationId = res.allocationId
                                    playerName = res.playerName
                                    teamName = res.teamName
                                    inGameId = res.inGameId
                                    rankText = res.rank.toString()
                                    killsText = res.kills.toString()
                                    manualPointsOverride = true
                                    placementPtsText = res.placementPoints.toString()
                                    killPtsText = res.killPoints.toString()
                                    screenshotData = res.screenshotData
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Edit, null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("EDIT RESULTS", color = ElectricBlue)
                            }
                            OutlinedButton(
                                onClick = { onDeleteResult(res) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Delete, null, tint = CrimsonDanger, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("DELETE RESULTS", color = CrimsonDanger)
                            }
                        }
                    }
                }
            }
        }

        // E. Result Upload & Correction Audit History
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.History, null, tint = NeonPurple, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("RESULT AUDIT HISTORY (${resultAuditLogs.size})", style = MaterialTheme.typography.titleMedium, color = NeonPurple)
            }
        }
        items(resultAuditLogs.take(15), key = { it.id }) { log ->
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text("${log.action} • Match #${log.matchNumber}", style = MaterialTheme.typography.labelLarge, color = ElectricBlue)
                    Text(log.summary, style = MaterialTheme.typography.bodyMedium)
                    Text("Admin: ${log.actorEmail}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = matchDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { matchDateMillis = it }
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showPreviewDialog) {
        AlertDialog(
            onDismissRequest = { showPreviewDialog = false },
            containerColor = ObsidianCard,
            title = { Text("Preview Match #$currentMatchNum Standings") },
            text = {
                if (matchResults.isEmpty()) {
                    Text("Save at least one draft result to preview match standings.", color = TextSecondary)
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(matchResults, key = { "prev_${it.id}" }) { r ->
                            Surface(
                                color = ObsidianCardElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("#${r.rank} ${r.playerName}", fontWeight = FontWeight.Bold)
                                        Text("${r.kills} Kills • ${r.status}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    Text("${r.totalPoints} PTS", color = ChampionshipGold, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (matchResults.isNotEmpty()) {
                    Button(
                        onClick = {
                            onPublishResults(draftResults.ifEmpty { matchResults }) {
                                showPreviewDialog = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = LiveEmerald, contentColor = ObsidianBlack)
                    ) {
                        Text("PUBLISH NOW", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showPreviewDialog = false }) { Text("Close") }
            }
        )
    }
}
