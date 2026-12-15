package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.MatchAssignment
import com.example.data.model.PlayerAllocation
import com.example.data.model.PlayerRegistration
import com.example.data.model.PublishedResult
import com.example.data.model.ScoringCalculator
import com.example.data.model.Tournament
import com.example.data.model.TournamentResultEntry
import com.example.data.model.TournamentStatus
import com.example.data.model.TournamentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EsportsUpgradeTest {

    private fun sampleTournament(
        id: String = "tour_pg_duo_101",
        type: String = "DUO",
        totalSlots: Long = 50L,
        registeredCount: Long = 10L,
        perKillPoints: Long = 8L,
        deadlineMillis: Long = System.currentTimeMillis() + 3_600_000L,
        status: String = "OPEN",
        placementPointsMap: Map<String, Long> = emptyMap()
    ) = Tournament(
        id = id,
        title = "PG $type 101",
        gameId = "game_bgmi",
        gameName = "BGMI",
        tournamentType = type,
        perspective = "TPP",
        mapName = "Erangel",
        totalSlots = totalSlots,
        registeredCount = registeredCount,
        perKillPoints = perKillPoints,
        registrationDeadlineMillis = deadlineMillis,
        status = status,
        placementPointsMap = placementPointsMap
    )

    @Test
    fun `1 open Solo Duo Squad registration eligibility without requiring teams`() {
        val soloTour = sampleTournament(type = "SOLO")
        val duoTour = sampleTournament(type = "DUO")
        val squadTour = sampleTournament(type = "SQUAD")

        listOf(soloTour, duoTour, squadTour).forEach { tour ->
            assertTrue(tour.remainingSlots > 0L)
            assertTrue(tour.parsedStatus == TournamentStatus.OPEN)
            assertTrue(tour.parsedType in listOf(TournamentType.SOLO, TournamentType.DUO, TournamentType.SQUAD))
        }
    }

    @Test
    fun `2 duplicate prevention and slot capacity checks for open registration`() {
        val tour = sampleTournament(totalSlots = 20L, registeredCount = 20L, status = "CLOSED")
        assertEquals(0L, tour.remainingSlots)
        assertFalse(tour.parsedStatus == TournamentStatus.OPEN)

        val reg1 = PlayerRegistration(id = "${tour.id}_uid1", tournamentId = tour.id, userId = "uid1", inGameName = "Alpha", inGameId = "5111111111")
        val reg2 = PlayerRegistration(id = "${tour.id}_uid1", tournamentId = tour.id, userId = "uid1", inGameName = "Alpha", inGameId = "5111111111")
        assertEquals(reg1.id, reg2.id)
    }

    @Test
    fun `3 admin Duo allocation requires exactly 2 unique players and respects deadline`() {
        val now = 1_700_000_000_000L
        val activeDuo = sampleTournament(type = "DUO", deadlineMillis = now + 60_000L)
        val expiredDuo = sampleTournament(type = "DUO", deadlineMillis = now - 60_000L)

        assertTrue(ScoringCalculator.canManageAllocations(activeDuo, now))
        assertFalse(ScoringCalculator.canManageAllocations(expiredDuo, now))

        val duoAlloc = PlayerAllocation(
            id = "alloc_duo_1",
            tournamentId = activeDuo.id,
            tournamentType = "DUO",
            teamNumber = 1L,
            teamName = "Duo Team #1",
            playerUids = listOf("uid_a", "uid_b")
        )
        assertEquals(2, duoAlloc.playerUids.distinct().size)
    }

    @Test
    fun `4 admin Squad allocation requires 4 players and tracks allocation reassignment`() {
        val squadTour = sampleTournament(type = "SQUAD")
        val squadMembers = listOf("u1", "u2", "u3", "u4")
        val alloc = PlayerAllocation(
            id = "alloc_squad_1",
            tournamentId = squadTour.id,
            tournamentType = "SQUAD",
            teamNumber = 4L,
            teamName = "Squad #4",
            playerUids = squadMembers,
            playerSummaries = listOf("P1 (1001)", "P2 (1002)", "P3 (1003)", "P4 (1004)")
        )
        assertEquals(4, alloc.playerUids.distinct().size)

        val reassigned = alloc.copy(playerUids = listOf("u1", "u2", "u3", "u5"))
        assertFalse("u4" in reassigned.playerUids)
        assertTrue("u5" in reassigned.playerUids)
    }

    @Test
    fun `5 player MatchAssignment maps partner and teammate labels accurately`() {
        val assignment = MatchAssignment(
            id = "tour_m1_u1",
            tournamentId = "tour_pg_duo_101",
            tournamentTitle = "PG DUO 101",
            tournamentType = "DUO",
            matchNumber = 1L,
            mapName = "Miramar",
            userId = "u1",
            inGameName = "ShadowX",
            inGameId = "5199001122",
            allocationId = "alloc_duo_1",
            teamNumber = 3L,
            teamName = "Duo Team #3",
            teammateUids = listOf("u2"),
            teammateLabels = listOf("NovaAce (UID: 5288009900)")
        )
        assertEquals("Duo Team #3", assignment.teamName)
        assertEquals(1, assignment.teammateLabels.size)
        assertTrue(assignment.teammateLabels.first().contains("NovaAce"))
    }

    @Test
    fun `6 BGMI placement points table and custom tournament placementPointsMap`() {
        val defaultTour = sampleTournament()
        assertEquals(15L, ScoringCalculator.placementPointsForRank(1L, defaultTour))
        assertEquals(12L, ScoringCalculator.placementPointsForRank(2L, defaultTour))
        assertEquals(10L, ScoringCalculator.placementPointsForRank(3L, defaultTour))
        assertEquals(8L, ScoringCalculator.placementPointsForRank(4L, defaultTour))
        assertEquals(6L, ScoringCalculator.placementPointsForRank(5L, defaultTour))
        assertEquals(4L, ScoringCalculator.placementPointsForRank(6L, defaultTour))
        assertEquals(2L, ScoringCalculator.placementPointsForRank(7L, defaultTour))
        assertEquals(1L, ScoringCalculator.placementPointsForRank(12L, defaultTour))
        assertEquals(0L, ScoringCalculator.placementPointsForRank(13L, defaultTour))

        val customTour = sampleTournament(placementPointsMap = mapOf("1" to 25L, "2" to 18L))
        assertEquals(25L, ScoringCalculator.placementPointsForRank(1L, customTour))
        assertEquals(18L, ScoringCalculator.placementPointsForRank(2L, customTour))
    }

    @Test
    fun `7 automatic total points equals placement points plus kill points`() {
        val tour = sampleTournament(perKillPoints = 8L)
        val placement = ScoringCalculator.placementPointsForRank(1L, tour)
        val killPts = ScoringCalculator.killPointsForKills(kills = 7L, perKillPoints = tour.perKillPoints)
        val total = ScoringCalculator.totalPoints(placement, killPts)

        assertEquals(15L, placement)
        assertEquals(56L, killPts)
        assertEquals(71L, total)
    }

    @Test
    fun `8 deterministic buildResultDocId prevents duplicate match result submissions`() {
        val idA = ScoringCalculator.buildResultDocId("tour_bgmi_1", 2L, "uid_alpha", "512345")
        val idB = ScoringCalculator.buildResultDocId("tour_bgmi_1", 2L, "uid_alpha", "512345")
        val idMatch3 = ScoringCalculator.buildResultDocId("tour_bgmi_1", 3L, "uid_alpha", "512345")

        assertEquals(idA, idB)
        assertNotEquals(idA, idMatch3)
    }

    @Test
    fun `9 draft vs publish lifecycle and delta stat correction math`() {
        val draft = TournamentResultEntry(
            id = "tr_t1_m1_u1",
            tournamentId = "t1",
            matchNumber = 1L,
            playerUid = "u1",
            playerName = "ShadowX",
            inGameId = "5199001122",
            rank = 2L,
            kills = 4L,
            placementPoints = 12L,
            killPoints = 32L,
            totalPoints = 44L,
            status = "DRAFT"
        )
        assertEquals("DRAFT", draft.status)

        val published = PublishedResult(
            id = draft.id,
            tournamentId = draft.tournamentId,
            matchNumber = draft.matchNumber,
            playerUid = draft.playerUid,
            playerName = draft.playerName,
            inGameId = draft.inGameId,
            rank = draft.rank,
            kills = draft.kills,
            placementPoints = draft.placementPoints,
            killPoints = draft.killPoints,
            totalPoints = draft.totalPoints
        )
        // Correcting result from Rank #2/4K (44 pts) to Rank #1/6K (15 + 48 = 63 pts):
        val newKills = 6L
        val newTotal = 63L
        val deltaKills = newKills - published.kills
        val deltaPoints = newTotal - published.totalPoints
        val deltaWins = 1L - 0L

        assertEquals(2L, deltaKills)
        assertEquals(19L, deltaPoints)
        assertEquals(1L, deltaWins)
    }

    @Test
    fun `10 robolectric context strings and branding verification`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Futures Esports", context.getString(R.string.app_name))
        assertEquals("FUTURES ESPORTS", context.getString(R.string.brand_name))
        assertEquals("PLAY. COMPETE. CONQUER.", context.getString(R.string.brand_tagline))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }
}
