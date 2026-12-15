package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import com.example.data.model.LeaderboardEntry
import com.example.data.model.Team
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.ImageUtils
import com.example.ui.components.EmptyArenaState
import com.example.ui.components.UserAvatarImage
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeamsScreen(
    currentUserId: String,
    profile: UserProfile?,
    myTeamsState: UiState<List<Team>>,
    invitesState: UiState<List<Team>>,
    registeredPlayersState: UiState<List<LeaderboardEntry>>,
    isBusy: Boolean,
    onBack: () -> Unit,
    onCreateTeam: (name: String, tag: String, description: String, logoData: String) -> Unit,
    onInvitePlayer: (Team, String, String) -> Unit,
    onRespondInvite: (Team, Boolean) -> Unit,
    onRemoveMember: (Team, String, String) -> Unit,
    onDeleteTeam: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var showCreateDialog by remember { mutableStateOf(false) }
    var inviteTargetTeam by remember { mutableStateOf<Team?>(null) }

    val myTeams = (myTeamsState as? UiState.Success)?.data ?: emptyList()
    val invites = (invitesState as? UiState.Success)?.data ?: emptyList()
    val registeredPlayers = (registeredPlayersState as? UiState.Success)?.data ?: emptyList()

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            TopAppBar(
                title = { Text("TEAM MANAGEMENT", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ElectricBlue)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ObsidianBlack)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = ElectricBlue,
                contentColor = ObsidianBlack,
                modifier = Modifier.testTag("create_team_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Create Team")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Incoming Invitations
            if (invites.isNotEmpty()) {
                item {
                    Text("PENDING INVITATIONS", style = MaterialTheme.typography.titleMedium, color = ChampionshipGold)
                }
                items(invites, key = { "inv_${it.id}" }) { inv ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ObsidianCardElevated),
                        border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("[${inv.tag}] ${inv.name}", style = MaterialTheme.typography.titleMedium)
                            Text("Captain: ${inv.captainName} • ${inv.memberUids.size} members", color = TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { onRespondInvite(inv, true) },
                                    colors = ButtonDefaults.buttonColors(containerColor = LiveEmerald, contentColor = ObsidianBlack),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Accept", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onRespondInvite(inv, false) },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Decline", color = CrimsonDanger)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text("MY SQUADS & TEAMS", style = MaterialTheme.typography.titleMedium, color = ElectricBlue)
            }

            if (myTeams.isEmpty()) {
                item {
                    EmptyArenaState(
                        icon = Icons.Default.Groups,
                        title = "You are not in a team yet",
                        subtitle = "Create an optional clan roster or accept an invite to showcase squad stats on leaderboards.",
                        actionLabel = "Create Team",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                items(myTeams, key = { it.id }) { team ->
                    val isCaptain = team.captainUid == currentUserId
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                        border = BorderStroke(1.dp, ObsidianBorder),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                    ) {
                                        UserAvatarImage(avatarData = team.logoData, modifier = Modifier.fillMaxSize())
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("[${team.tag}] ${team.name}", style = MaterialTheme.typography.titleLarge)
                                        Text(
                                            text = if (isCaptain) "You are Captain" else "Captain: ${team.captainName}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricBlue
                                        )
                                    }
                                }
                                if (isCaptain) {
                                    IconButton(onClick = { onDeleteTeam(team.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Disband Team", tint = CrimsonDanger)
                                    }
                                }
                            }

                            if (team.description.isNotBlank()) {
                                Text(team.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Wins: ${team.wins}", color = ChampionshipGold, style = MaterialTheme.typography.labelLarge)
                                Text("Kills: ${team.totalKills}", color = ElectricBlue, style = MaterialTheme.typography.labelLarge)
                                Text("Points: ${team.tournamentPoints}", color = NeonPurple, style = MaterialTheme.typography.labelLarge)
                            }

                            Text("Roster (${team.memberUids.size}/6):", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                            team.memberUids.forEachIndexed { idx, memberUid ->
                                val memberName = team.memberNames.getOrNull(idx) ?: memberUid.take(8)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (memberUid == team.captainUid) "$memberName (Captain)" else memberName,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    if ((isCaptain && memberUid != team.captainUid) || (!isCaptain && memberUid == currentUserId)) {
                                        IconButton(
                                            onClick = { onRemoveMember(team, memberUid, memberName) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.PersonRemove, contentDescription = "Remove", tint = CrimsonDanger, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }

                            if (isCaptain) {
                                Button(
                                    onClick = { inviteTargetTeam = team },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
                                ) {
                                    Icon(Icons.Default.GroupAdd, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Invite Platform Player", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateTeamDialog(
            isBusy = isBusy,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, tag, desc, logo ->
                onCreateTeam(name, tag, desc, logo)
                showCreateDialog = false
            }
        )
    }

    inviteTargetTeam?.let { team ->
        InviteTeammateDialog(
            team = team,
            players = registeredPlayers.filter { it.userId !in team.memberUids && it.userId !in team.invitedUids },
            onDismiss = { inviteTargetTeam = null },
            onInvite = { player ->
                onInvitePlayer(team, player.userId, player.username)
                inviteTargetTeam = null
            }
        )
    }
}

@Composable
private fun CreateTeamDialog(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, String) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var tag by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var logoData by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            logoData = ImageUtils.uriToCompressedBase64(context, uri, 300) ?: ""
        }
    }
    val preview = remember(logoData) { ImageUtils.decodeBase64ToImageBitmap(logoData) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Create Esports Team") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Team Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("team_name_input")
                )
                OutlinedTextField(
                    value = tag,
                    onValueChange = { tag = it.take(8) },
                    label = { Text("Clan Tag (2-8 chars) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("team_tag_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Squad Bio / Requirements") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (logoData.isBlank()) "Pick Team Logo (Optional)" else "Logo Selected")
                }
                if (preview != null) {
                    Image(
                        bitmap = preview,
                        contentDescription = "Team logo",
                        modifier = Modifier.size(52.dp).clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }
                if (error != null) Text(error!!, color = CrimsonDanger)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().length < 2) {
                        error = "Team name must be at least 2 characters"
                        return@Button
                    }
                    if (tag.trim().length < 2) {
                        error = "Team tag must be at least 2 characters"
                        return@Button
                    }
                    onCreate(name.trim(), tag.trim().uppercase(), description.trim(), logoData)
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack),
                modifier = Modifier.testTag("confirm_create_team_button")
            ) {
                Text("Create Team", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun InviteTeammateDialog(
    team: Team,
    players: List<LeaderboardEntry>,
    onDismiss: () -> Unit,
    onInvite: (LeaderboardEntry) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(players, query) {
        players.filter {
            query.isBlank() ||
                it.username.contains(query, ignoreCase = true) ||
                it.fullName.contains(query, ignoreCase = true)
        }.take(12)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Invite to ${team.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search registered players...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text("No matching available platform players found.", color = TextSecondary)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        filtered.forEach { p ->
                            Surface(
                                color = ObsidianCardElevated,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onInvite(p) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(p.username, style = MaterialTheme.typography.titleMedium)
                                        Text("${p.primaryGame} • ${p.tournamentPoints} pts", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                    Text("INVITE", color = ElectricBlue, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
