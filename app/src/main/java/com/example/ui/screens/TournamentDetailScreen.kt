package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.PlayerAllocation
import com.example.data.model.PlayerRegistration
import com.example.data.model.Registration
import com.example.data.model.Tournament
import com.example.data.model.TournamentStatus
import com.example.data.model.TournamentType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.SpecChip
import com.example.ui.components.TournamentStatusBadge
import com.example.ui.components.bannerDrawableForKey
import com.example.ui.components.formatCountdown
import com.example.ui.components.formatEpochMillis
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TournamentDetailScreen(
    tournament: Tournament,
    profile: UserProfile?,
    existingLegacyRegistration: Registration?,
    existingOpenRegistration: PlayerRegistration?,
    registeredPlayersState: UiState<List<PlayerRegistration>>,
    allocationsState: UiState<List<PlayerAllocation>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onConfirmOpenRegistration: (
        inGameName: String,
        inGameId: String,
        onSuccess: () -> Unit
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showRegisterDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val status = tournament.parsedStatus
    val alreadyRegistered = existingOpenRegistration != null || existingLegacyRegistration != null
    val canJoin = !alreadyRegistered &&
        (status == TournamentStatus.OPEN || status == TournamentStatus.ALMOST_FULL) &&
        tournament.remainingSlots > 0L &&
        (tournament.registrationDeadlineMillis <= 0L || nowMillis <= tournament.registrationDeadlineMillis)

    val registeredPlayers = remember(registeredPlayersState) {
        ((registeredPlayersState as? UiState.Success)?.data ?: emptyList())
            .filter { it.status != "CANCELLED" && it.status != "REJECTED" }
    }
    val allocations = (allocationsState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            TopAppBar(
                title = { Text(tournament.tournamentCode, style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ObsidianBlack,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    navigationIconContentColor = ElectricBlue
                )
            )
        },
        bottomBar = {
            Surface(
                color = ObsidianCard,
                border = BorderStroke(1.dp, ObsidianBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = when {
                                existingOpenRegistration != null -> {
                                    val teamPart = if (existingOpenRegistration.assignedTeamName.isNotBlank()) {
                                        " • ${existingOpenRegistration.assignedTeamName}"
                                    } else ""
                                    "Slot #${existingOpenRegistration.slotNumber} • ${existingOpenRegistration.parsedStatus.displayLabel}$teamPart"
                                }
                                existingLegacyRegistration != null -> {
                                    "Slot #${existingLegacyRegistration.slotNumber} • ${existingLegacyRegistration.parsedStatus.displayLabel}"
                                }
                                else -> {
                                    "${tournament.remainingSlots} / ${tournament.totalSlots} Player Slots Left"
                                }
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = if (alreadyRegistered) LiveEmerald else ElectricBlue
                        )
                        Text(
                            text = "Open Entry: ${if (tournament.entryFeePoints == 0L) "Free" else "${tournament.entryFeePoints} pts"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }

                    Button(
                        onClick = { showRegisterDialog = true },
                        enabled = canJoin && !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("detail_join_tournament_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (alreadyRegistered) LiveEmerald else ElectricBlue,
                            contentColor = ObsidianBlack
                        )
                    ) {
                        Text(
                            text = when {
                                alreadyRegistered -> "REGISTERED"
                                tournament.remainingSlots <= 0L -> "SLOTS FULL"
                                canJoin -> "JOIN TOURNAMENT"
                                else -> status.displayLabel.uppercase()
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Banner & Countdown
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    Image(
                        painter = painterResource(id = bannerDrawableForKey(tournament.bannerKey)),
                        contentDescription = tournament.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, ObsidianBlack)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TournamentStatusBadge(status = status)
                            Surface(
                                color = NeonPurple.copy(alpha = 0.28f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, NeonPurple)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Schedule, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Starts in ${formatCountdown(tournament.startTimeMillis, nowMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = tournament.title,
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White
                        )
                        Text(
                            text = "${tournament.gameName} • Organized by ${tournament.organizerName}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Specs & Timeline Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SpecChip(icon = Icons.Default.Groups, text = tournament.parsedType.label)
                            SpecChip(icon = Icons.Default.VerifiedUser, text = tournament.perspective)
                            SpecChip(icon = Icons.Default.EmojiEvents, text = tournament.mapName)
                        }
                        DetailInfoRow("Registration Mode", "Open Individual Player Registration")
                        DetailInfoRow("Game Mode", tournament.mode.ifBlank { "Classic" })
                        DetailInfoRow("Match Start", formatEpochMillis(tournament.startTimeMillis))
                        DetailInfoRow("Reg. Deadline", formatEpochMillis(tournament.registrationDeadlineMillis))
                        DetailInfoRow("Player Slots", "${tournament.registeredCount} Registered / ${tournament.totalSlots} Total (${tournament.remainingSlots} Left)")
                        if (tournament.parsedType != TournamentType.SOLO) {
                            DetailInfoRow(
                                "Team Pairing",
                                if (tournament.parsedType == TournamentType.DUO) {
                                    "Admin pairs individual players into Duos (2 per team)"
                                } else {
                                    "Admin allocates individual players into Squads (4 per team)"
                                }
                            )
                        }
                    }
                }
            }

            // Prize & Reward Breakdown
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.EmojiEvents, null, tint = ChampionshipGold)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "PRIZE POOL: ${tournament.prizePoolPoints} POINTS",
                                style = MaterialTheme.typography.titleLarge,
                                color = ChampionshipGold
                            )
                        }
                        if (tournament.perKillPoints > 0L) {
                            Text(
                                text = "Per-Kill Bonus: ${tournament.perKillPoints} points per verified elimination",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ElectricBlue
                            )
                        }
                        tournament.prizeDistribution.forEach { tier ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, null, tint = ChampionshipGold, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(tier, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Surface(
                            color = ObsidianCardElevated,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.non_cash_notice),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }

            // Registered Players List (Live from Firestore)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Person, null, tint = ElectricBlue)
                                Spacer(Modifier.width(8.dp))
                                Text("REGISTERED PLAYERS (${registeredPlayers.size})", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
                            }
                            if (allocations.isNotEmpty()) {
                                Text("${allocations.size} Teams Formed", style = MaterialTheme.typography.labelSmall, color = LiveEmerald)
                            }
                        }

                        when (registeredPlayersState) {
                            is UiState.Loading -> {
                                CircularProgressIndicator(color = ElectricBlue, modifier = Modifier.size(22.dp))
                            }
                            is UiState.Error -> {
                                Text(registeredPlayersState.message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            is UiState.Success -> {
                                if (registeredPlayers.isEmpty()) {
                                    Text(
                                        text = "Be the first contender to register individually for ${tournament.title}.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                } else {
                                    registeredPlayers.forEach { reg ->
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
                                                    Text(
                                                        text = "#${reg.slotNumber} ${reg.inGameName} (@${reg.playerUsername})",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        text = "UID: ${reg.inGameId}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextSecondary
                                                    )
                                                }
                                                if (reg.assignedTeamName.isNotBlank()) {
                                                    Surface(
                                                        color = LiveEmerald.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    ) {
                                                        Text(
                                                            text = reg.assignedTeamName,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = LiveEmerald,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                } else {
                                                    Text(
                                                        text = if (tournament.parsedType == TournamentType.SOLO) reg.status else "Awaiting Pairing",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = WarningAmber
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Match Room Security Info
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Lock, null, tint = NeonPurple)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Match Room Credentials", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Room ID & Password remain hidden until admin release time and are accessible exclusively to confirmed participants in My Matches.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }

            // Description, Requirements & Rules
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("ABOUT TOURNAMENT", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
                        Text(tournament.description.ifBlank { "Competitive event hosted on FUTURES ESPORTS." }, style = MaterialTheme.typography.bodyMedium)

                        Text("ENTRY REQUIREMENTS", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
                        Text(tournament.entryRequirements, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Policy, null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("RULES & REGULATIONS", style = MaterialTheme.typography.titleMedium, color = WarningAmber)
                        }
                        Text(tournament.rules.ifBlank { "Fair play enforced. Submit match screenshots promptly." }, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    }
                }
            }
        }
    }

    if (showRegisterDialog) {
        OpenPlayerRegistrationDialog(
            tournament = tournament,
            profile = profile,
            isBusy = isBusy,
            onDismiss = { showRegisterDialog = false },
            onConfirm = { ign, gameId ->
                onConfirmOpenRegistration(ign, gameId) {
                    showRegisterDialog = false
                }
            }
        )
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Spacer(Modifier.width(12.dp))
        Text(text = value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun OpenPlayerRegistrationDialog(
    tournament: Tournament,
    profile: UserProfile?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    val defaultGameId = profile?.gamingIds?.get(tournament.gameName)
        ?: profile?.gamingIds?.values?.firstOrNull()
        ?: ""
    var inGameName by remember { mutableStateOf(profile?.username ?: "") }
    var inGameId by remember { mutableStateOf(defaultGameId) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Text("Join: ${tournament.title}", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${tournament.gameName} • ${tournament.parsedType.label} • Open Individual Entry",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ElectricBlue
                )

                if (tournament.parsedType != TournamentType.SOLO) {
                    Surface(
                        color = ObsidianCardElevated,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, NeonPurple.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = if (tournament.parsedType == TournamentType.DUO) {
                                "No team required! Register individually and admins will pair you into a Duo team before the match."
                            } else {
                                "No team required! Register individually and admins will allocate you into a 4-player Squad before the match."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = inGameName,
                    onValueChange = { inGameName = it },
                    label = { Text("${tournament.gameName} Username (IGN) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_ign_input")
                )

                OutlinedTextField(
                    value = inGameId,
                    onValueChange = { inGameId = it },
                    label = { Text("${tournament.gameName} Character ID (UID) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reg_game_id_input")
                )

                if (errorText != null) {
                    Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (inGameName.trim().length < 2) {
                        errorText = "Enter a valid in-game username (min 2 chars)."
                        return@Button
                    }
                    if (inGameId.trim().length < 2) {
                        errorText = "Enter your ${tournament.gameName} Character ID (UID)."
                        return@Button
                    }
                    errorText = null
                    onConfirm(inGameName.trim(), inGameId.trim())
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack),
                modifier = Modifier.testTag("confirm_registration_button")
            ) {
                if (isBusy) CircularProgressIndicator(Modifier.size(18.dp), color = ObsidianBlack)
                else Text("CONFIRM ENTRY", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
