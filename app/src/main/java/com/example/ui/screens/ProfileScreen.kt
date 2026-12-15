package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.LeaderboardEntry
import com.example.data.model.MatchAssignment
import com.example.data.model.MatchResult
import com.example.data.model.PlayerRegistration
import com.example.data.model.Registration
import com.example.data.model.ResultStatus
import com.example.data.model.Team
import com.example.data.model.UserProfile
import com.example.data.repository.ImageUtils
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

@Composable
fun ProfileScreen(
    profile: UserProfile?,
    isAdmin: Boolean,
    leaderboard: List<LeaderboardEntry>,
    myTeams: List<Team>,
    teamInvitesCount: Int,
    myRegistrations: List<Registration>,
    myPlayerRegistrations: List<PlayerRegistration> = emptyList(),
    myMatchAssignments: List<MatchAssignment> = emptyList(),
    myMatchResults: List<MatchResult>,
    isBusy: Boolean,
    onUpdateProfile: (
        fullName: String,
        username: String,
        mobileNumber: String,
        dateOfBirth: String,
        avatarData: String,
        gamingIds: Map<String, String>,
        rememberQuickLogin: Boolean
    ) -> Unit,
    onOpenTeams: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showEditDialog by remember { mutableStateOf(false) }

    val currentRank = remember(leaderboard, profile?.userId) {
        val idx = leaderboard.indexOfFirst { it.userId == profile?.userId }
        if (idx >= 0) "#${idx + 1}" else "Unranked"
    }
    val verifiedRewards = remember(myMatchResults) {
        myMatchResults.filter { it.parsedStatus == ResultStatus.APPROVED && it.calculatedPoints > 0L }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Player Identity Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.5f)),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, ElectricBlue, CircleShape)
                            ) {
                                UserAvatarImage(
                                    avatarData = profile?.avatarData ?: "",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = profile?.fullName ?: "Esports Player",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "@${profile?.username ?: "player"} • ID: ${(profile?.userId ?: "").take(8).uppercase()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricBlue
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Verified, null, tint = LiveEmerald, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = profile?.email ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit Profile", tint = ElectricBlue)
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // Stats 3x2 Grid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatMiniBox("JOINED", "${profile?.tournamentsJoined ?: 0}", ElectricBlue, Modifier.weight(1f))
                        StatMiniBox("MATCHES", "${profile?.matchesPlayed ?: 0}", NeonPurple, Modifier.weight(1f))
                        StatMiniBox("WINS", "${profile?.wins ?: 0}", ChampionshipGold, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatMiniBox("KILLS", "${profile?.totalKills ?: 0}", ElectricBlue, Modifier.weight(1f))
                        StatMiniBox("RANK", currentRank, LiveEmerald, Modifier.weight(1f))
                        StatMiniBox("POINTS", "${profile?.rankingPoints ?: 0}", ChampionshipGold, Modifier.weight(1f))
                    }
                }
            }
        }

        // 2. Quick Actions: Team Management & Admin Portal
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onOpenTeams,
                    modifier = Modifier.weight(1f).height(50.dp).testTag("open_teams_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ObsidianCardElevated, contentColor = ElectricBlue)
                ) {
                    Icon(Icons.Default.Groups, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    val badge = if (teamInvitesCount > 0) " ($teamInvitesCount)" else " (${myTeams.size})"
                    Text("Teams$badge", fontWeight = FontWeight.Bold)
                }

                if (isAdmin) {
                    Button(
                        onClick = onOpenAdmin,
                        modifier = Modifier.weight(1f).height(50.dp).testTag("profile_admin_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ChampionshipGold, contentColor = ObsidianBlack)
                    ) {
                        Icon(Icons.Default.AdminPanelSettings, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Admin Portal", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 3. Gaming IDs
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SportsEsports, null, tint = ElectricBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("GAMING IDENTIFIERS", style = MaterialTheme.typography.titleMedium)
                    }
                    val ids = profile?.gamingIds.orEmpty()
                    if (ids.isEmpty()) {
                        Text("Tap Edit to link your BGMI, Free Fire Max, Valorant, or CODM IDs.", color = TextSecondary)
                    } else {
                        ids.forEach { (game, gamerId) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(game, color = TextSecondary)
                                Text(gamerId, fontWeight = FontWeight.Bold, color = ElectricBlue)
                            }
                        }
                    }
                }
            }
        }

        // 4. Achievements & Reward History
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MilitaryTech, null, tint = ChampionshipGold)
                        Spacer(Modifier.width(8.dp))
                        Text("ACHIEVEMENTS & REWARDS", style = MaterialTheme.typography.titleMedium)
                    }
                    val badges = profile?.achievements.orEmpty().ifEmpty { listOf("Arena Recruit") }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(badges) { badge ->
                            Surface(
                                color = ChampionshipGold.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ChampionshipGold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    if (verifiedRewards.isNotEmpty()) {
                        verifiedRewards.take(5).forEach { reward ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${reward.tournamentTitle} (#${reward.placement})", style = MaterialTheme.typography.bodyMedium)
                                Text("+${reward.calculatedPoints} PTS", color = ChampionshipGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Text(
                            text = "Compete in verified matches to earn ranking points and championship rewards.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // 5. Assigned Duo/Squad Teams & Registration History
        if (myMatchAssignments.isNotEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCardElevated),
                    border = BorderStroke(1.dp, ChampionshipGold.copy(alpha = 0.5f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Groups, null, tint = ChampionshipGold)
                            Spacer(Modifier.width(8.dp))
                            Text("MY ASSIGNED DUO / SQUAD TEAMS", style = MaterialTheme.typography.titleMedium)
                        }
                        myMatchAssignments.take(5).forEach { assign ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${assign.tournamentTitle} • ${assign.teamName.ifBlank { "Team #${assign.teamNumber}" }}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ElectricBlue
                                )
                                val rosterText = (listOf("${assign.inGameName} (You)") + assign.teammateLabels).joinToString(", ")
                                Text(
                                    text = "Roster: $rosterText • Match #${assign.matchNumber}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                border = BorderStroke(1.dp, ObsidianBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.EmojiEvents, null, tint = NeonPurple)
                        Spacer(Modifier.width(8.dp))
                        Text("REGISTRATION HISTORY", style = MaterialTheme.typography.titleMedium)
                    }
                    if (myPlayerRegistrations.isEmpty() && myRegistrations.isEmpty()) {
                        Text("No tournament registrations yet.", color = TextSecondary)
                    } else {
                        myPlayerRegistrations.take(6).forEach { reg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${reg.tournamentTitle} (${reg.tournamentType} • Slot #${reg.slotNumber})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = reg.assignedTeamName.ifBlank { reg.status },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricBlue
                                )
                            }
                        }
                        myRegistrations.take(4).forEach { reg ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${reg.tournamentTitle} (Slot #${reg.slotNumber})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = reg.parsedStatus.displayLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricBlue
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Sign Out Button
        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sign_out_button"),
                border = BorderStroke(1.dp, CrimsonDanger),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = CrimsonDanger)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", color = CrimsonDanger, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showEditDialog && profile != null) {
        EditProfileDialog(
            profile = profile,
            isBusy = isBusy,
            onDismiss = { showEditDialog = false },
            onSave = { fullName, username, mobile, dob, avatar, gamingIds, remember ->
                onUpdateProfile(fullName, username, mobile, dob, avatar, gamingIds, remember)
                showEditDialog = false
            }
        )
    }
}

@Composable
private fun StatMiniBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = ObsidianCardElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun EditProfileDialog(
    profile: UserProfile,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Map<String, String>, Boolean) -> Unit
) {
    val context = LocalContext.current
    var fullName by remember { mutableStateOf(profile.fullName) }
    var username by remember { mutableStateOf(profile.username) }
    var mobile by remember { mutableStateOf(profile.mobileNumber) }
    var dob by remember { mutableStateOf(profile.dateOfBirth) }
    var bgmi by remember { mutableStateOf(profile.gamingIds["BGMI"] ?: "") }
    var ffm by remember { mutableStateOf(profile.gamingIds["Free Fire Max"] ?: "") }
    var valo by remember { mutableStateOf(profile.gamingIds["Valorant"] ?: "") }
    var codm by remember { mutableStateOf(profile.gamingIds["COD Mobile"] ?: "") }
    var avatarData by remember { mutableStateOf(profile.avatarData) }
    var rememberLogin by remember { mutableStateOf(profile.rememberQuickLogin) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            avatarData = ImageUtils.uriToCompressedBase64(context, uri, 360) ?: avatarData
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = { Text("Edit Player Profile") },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    OutlinedButton(
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Update Profile Picture")
                    }
                }
                item { OutlinedTextField(fullName, { fullName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(username, { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(mobile, { mobile = it }, label = { Text("Mobile Number") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(dob, { dob = it }, label = { Text("Date of Birth") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(bgmi, { bgmi = it }, label = { Text("BGMI ID") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(ffm, { ffm = it }, label = { Text("Free Fire Max UID") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(valo, { valo = it }, label = { Text("Valorant Riot ID") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item { OutlinedTextField(codm, { codm = it }, label = { Text("COD Mobile IGN") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Remember quick auto-login")
                        Switch(checked = rememberLogin, onCheckedChange = { rememberLogin = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val map = buildMap {
                        if (bgmi.isNotBlank()) put("BGMI", bgmi.trim())
                        if (ffm.isNotBlank()) put("Free Fire Max", ffm.trim())
                        if (valo.isNotBlank()) put("Valorant", valo.trim())
                        if (codm.isNotBlank()) put("COD Mobile", codm.trim())
                    }
                    onSave(fullName.trim(), username.trim(), mobile.trim(), dob.trim(), avatarData, map, rememberLogin)
                },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = ObsidianBlack)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
