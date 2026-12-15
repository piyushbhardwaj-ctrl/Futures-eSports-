package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Announcement
import com.example.data.model.Game
import com.example.data.model.LeaderboardEntry
import com.example.data.model.PlayerRegistration
import com.example.data.model.Registration
import com.example.data.model.Tournament
import com.example.data.model.TournamentStatus
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyArenaState
import com.example.ui.components.FuturesEsportsLogo
import com.example.ui.components.TournamentCard
import com.example.ui.components.TournamentStatusBadge
import com.example.ui.components.UserAvatarImage
import com.example.ui.components.bannerDrawableForKey
import com.example.ui.theme.ChampionshipGold
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianCardElevated
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay

enum class HomeFilter(val label: String) {
    ALL("All"),
    SOLO("Solo"),
    DUO("Duo"),
    SQUAD("Squad"),
    FREE_ENTRY("Free Entry"),
    UPCOMING("Upcoming"),
    LIVE("Live"),
    COMPLETED("Completed")
}

@Composable
fun HomeScreen(
    profile: UserProfile?,
    isAdmin: Boolean,
    unreadNotificationCount: Int,
    tournamentsState: UiState<List<Tournament>>,
    gamesState: UiState<List<Game>>,
    announcementsState: UiState<List<Announcement>>,
    leaderboardState: UiState<List<LeaderboardEntry>>,
    myRegistrations: List<Registration>,
    myPlayerRegistrations: List<PlayerRegistration> = emptyList(),
    onOpenTournament: (Tournament) -> Unit,
    onOpenTournamentsTab: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenAdmin: () -> Unit,
    onSeedCatalog: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf(HomeFilter.ALL) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val joinedTournamentIds = remember(myRegistrations, myPlayerRegistrations) {
        (myRegistrations.filter { it.status != "CANCELLED" && it.status != "REJECTED" }.map { it.tournamentId } +
            myPlayerRegistrations.filter { it.status != "CANCELLED" && it.status != "REJECTED" }.map { it.tournamentId }).toSet()
    }

    val tournaments = (tournamentsState as? UiState.Success)?.data ?: emptyList()
    val games = (gamesState as? UiState.Success)?.data ?: emptyList()
    val announcements = (announcementsState as? UiState.Success)?.data ?: emptyList()
    val topPlayers = (leaderboardState as? UiState.Success)?.data?.take(5) ?: emptyList()

    val featured = remember(tournaments) {
        tournaments.filter { it.featured }.ifEmpty { tournaments.take(3) }
    }

    val filteredTournaments = remember(tournaments, selectedFilter) {
        when (selectedFilter) {
            HomeFilter.ALL -> tournaments
            HomeFilter.SOLO -> tournaments.filter { it.tournamentType.equals("SOLO", true) }
            HomeFilter.DUO -> tournaments.filter { it.tournamentType.equals("DUO", true) }
            HomeFilter.SQUAD -> tournaments.filter { it.tournamentType.equals("SQUAD", true) }
            HomeFilter.FREE_ENTRY -> tournaments.filter { it.entryFeePoints == 0L }
            HomeFilter.UPCOMING -> tournaments.filter {
                it.parsedStatus in listOf(TournamentStatus.OPEN, TournamentStatus.ALMOST_FULL)
            }
            HomeFilter.LIVE -> tournaments.filter { it.parsedStatus == TournamentStatus.LIVE }
            HomeFilter.COMPLETED -> tournaments.filter { it.parsedStatus == TournamentStatus.COMPLETED }
        }
    }

    val liveTournaments = remember(tournaments) {
        tournaments.filter { it.parsedStatus == TournamentStatus.LIVE }
    }
    val completedTournaments = remember(tournaments) {
        tournaments.filter { it.parsedStatus == TournamentStatus.COMPLETED }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // 1. Header Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FuturesEsportsLogo()

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isAdmin) {
                        IconButton(
                            onClick = onOpenAdmin,
                            modifier = Modifier.testTag("home_admin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Admin Dashboard",
                                tint = ChampionshipGold
                            )
                        }
                    }

                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("home_notifications_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadNotificationCount > 0) {
                                    Badge(containerColor = ElectricBlue, contentColor = ObsidianBlack) {
                                        Text(unreadNotificationCount.coerceAtMost(99).toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = "Notifications",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, ElectricBlue, CircleShape)
                            .clickable(onClick = onOpenProfile)
                            .testTag("home_profile_avatar")
                    ) {
                        UserAvatarImage(
                            avatarData = profile?.avatarData ?: "",
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // 2. Featured Hero Carousel
        if (featured.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(
                        title = "FEATURED ARENA",
                        actionText = "All Events",
                        onAction = onOpenTournamentsTab
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(featured, key = { it.id }) { tour ->
                            FeaturedBannerCard(
                                tournament = tour,
                                onClick = { onOpenTournament(tour) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Category Filter Strip
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(HomeFilter.entries) { filter ->
                    val selected = selectedFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                text = filter.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricBlue,
                            selectedLabelColor = ObsidianBlack,
                            containerColor = ObsidianCard,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = ObsidianBorder,
                            selectedBorderColor = ElectricBlue
                        )
                    )
                }
            }
        }

        // 4. Tournament Feed (filtered)
        item {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader(
                    title = if (selectedFilter == HomeFilter.ALL) "UPCOMING & ACTIVE TOURNAMENTS" else "${selectedFilter.label.uppercase()} TOURNAMENTS",
                    actionText = "Explore",
                    onAction = onOpenTournamentsTab,
                    paddingHorizontal = false
                )

                when (tournamentsState) {
                    is UiState.Loading -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = ElectricBlue)
                        }
                    }
                    is UiState.Error -> {
                        EmptyArenaState(
                            icon = Icons.Default.SportsEsports,
                            title = "Unable to load tournaments",
                            subtitle = tournamentsState.message
                        )
                    }
                    is UiState.Success -> {
                        if (filteredTournaments.isEmpty()) {
                            EmptyArenaState(
                                icon = Icons.Default.EmojiEvents,
                                title = "No ${selectedFilter.label.lowercase()} tournaments yet",
                                subtitle = if (isAdmin && tournaments.isEmpty()) {
                                    "Initialize the official FUTURES ESPORTS season catalog into Cloud Firestore."
                                } else {
                                    "Try another category filter or check back soon for new lobbies."
                                },
                                actionLabel = if (isAdmin && tournaments.isEmpty()) "Initialize Arena Catalog" else null,
                                onAction = if (isAdmin && tournaments.isEmpty()) onSeedCatalog else null
                            )
                        }
                    }
                }
            }
        }

        if (filteredTournaments.isNotEmpty()) {
            items(filteredTournaments.take(6), key = { it.id }) { tour ->
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    TournamentCard(
                        tournament = tour,
                        isJoined = tour.id in joinedTournamentIds,
                        nowMillis = nowMillis,
                        onCardClick = { onOpenTournament(tour) },
                        onJoinClick = { onOpenTournament(tour) }
                    )
                }
            }
        }

        // 5. Popular Games Strip
        if (games.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeader(title = "POPULAR GAMES")
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(games, key = { it.id }) { game ->
                            Card(
                                modifier = Modifier
                                    .width(152.dp)
                                    .clickable(onClick = onOpenTournamentsTab),
                                colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, ObsidianBorder)
                            ) {
                                Column {
                                    Image(
                                        painter = painterResource(id = bannerDrawableForKey(game.bannerKey)),
                                        contentDescription = game.name,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(74.dp),
                                        contentScale = ContentScale.Crop
                                    )
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text(
                                            text = game.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = game.genre,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ElectricBlue,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. Live & Recent Winners / Top-Ranked Players
        if (liveTournaments.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionHeader(title = "LIVE NOW", paddingHorizontal = false)
                    liveTournaments.forEach { live ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenTournament(live) },
                            colors = CardDefaults.cardColors(containerColor = ObsidianCardElevated),
                            border = BorderStroke(1.dp, LiveEmerald.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(live.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${live.gameName} • ${live.mapName} • ${live.prizePoolPoints} PTS",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = ChampionshipGold
                                    )
                                }
                                TournamentStatusBadge(status = TournamentStatus.LIVE)
                            }
                        }
                    }
                }
            }
        }

        if (topPlayers.isNotEmpty() || completedTournaments.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "TOP RANKED PLAYERS & RECENT WINNERS", paddingHorizontal = false)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ObsidianBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            topPlayers.forEachIndexed { idx, player ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            color = if (idx == 0) ChampionshipGold else ObsidianCardElevated,
                                            shape = CircleShape,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "#${idx + 1}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (idx == 0) ObsidianBlack else ElectricBlue,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(player.username, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${player.primaryGame} • ${player.wins} Wins • ${player.totalKills} Kills",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${player.tournamentPoints} PTS",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = ChampionshipGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (completedTournaments.isNotEmpty()) {
                                Surface(
                                    color = ObsidianBlack,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.EmojiEvents,
                                            contentDescription = null,
                                            tint = ChampionshipGold,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Recent Event: ${completedTournaments.first().title} (${completedTournaments.first().prizePoolPoints} PTS Pool)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 7. Announcements & Updates
        if (announcements.isNotEmpty()) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SectionHeader(title = "ANNOUNCEMENTS & UPDATES", paddingHorizontal = false)
                    announcements.take(4).forEach { ann ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(
                                1.dp,
                                if (ann.pinned) ElectricBlue.copy(alpha = 0.6f) else ObsidianBorder
                            )
                        ) {
                            Row(modifier = Modifier.padding(14.dp)) {
                                Icon(
                                    imageVector = Icons.Default.Campaign,
                                    contentDescription = null,
                                    tint = if (ann.pinned) ChampionshipGold else NeonPurple,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = ann.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            color = NeonPurple.copy(alpha = 0.18f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = ann.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeonPurple,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = ann.body,
                                        style = MaterialTheme.typography.bodyMedium,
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
}

@Composable
private fun SectionHeader(
    title: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    paddingHorizontal: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (paddingHorizontal) Modifier.padding(horizontal = 16.dp) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionText != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(text = actionText, color = ElectricBlue, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun FeaturedBannerCard(
    tournament: Tournament,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(304.dp)
            .height(164.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.linearGradient(listOf(ElectricBlue, NeonPurple))
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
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
                            colors = listOf(
                                ObsidianBlack.copy(alpha = 0.25f),
                                ObsidianBlack.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        color = ElectricBlue,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "FEATURED • ${tournament.gameName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianBlack,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    TournamentStatusBadge(status = tournament.parsedStatus)
                }

                Column {
                    Text(
                        text = tournament.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${tournament.parsedType.label} • ${tournament.mapName} • ${tournament.remainingSlots} Slots Left",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        Text(
                            text = "${tournament.prizePoolPoints} PTS",
                            style = MaterialTheme.typography.titleMedium,
                            color = ChampionshipGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
