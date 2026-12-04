package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FootballRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Требуется вход через Google")

  private fun currentDisplayName(): String {
    val user = auth.currentUser
    val name = user?.displayName?.trim().orEmpty()
    return when {
      name.isNotEmpty() -> name.take(60)
      else -> "Игрок"
    }
  }

  private fun newSafeId(prefix: String): String =
    "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(16)}"

  private fun deterministicTeamId(rawName: String): String {
    val normalized = rawName.trim().lowercase().replace(Regex("\\s+"), " ")
    val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
    val hex = digest.joinToString("") { "%02x".format(it) }.take(32)
    return "team_$hex"
  }

  private fun <T> Flow<T>.guardFirestoreErrors(
    operation: OperationType,
    path: String,
    uid: String,
  ): Flow<T> = catch { error ->
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val toLog = firestoreError ?: (error as? Exception)
    if (toLog != null && auth.currentUser?.uid == uid) {
      handleFirestoreError(toLog, operation, path)
    }
    throw error
  }

  fun observeUserProfile(): Flow<UserProfile?> = flow {
    val uid = requireUserId()
    val path = "users/$uid"
    emitAll(
      db.collection("users").document(uid)
        .snapshots()
        .map { snap ->
          snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .guardFirestoreErrors(OperationType.GET, path, uid)
    )
  }

  fun observeTeams(): Flow<List<Team>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("teams")
        .whereEqualTo("visibility", "public")
        .snapshots()
        .map { snap ->
          snap.toObjects(Team::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.name.lowercase() }
        }
        .guardFirestoreErrors(OperationType.LIST, "teams", uid)
    )
  }

  fun observePlayers(): Flow<List<Player>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("players")
        .whereEqualTo("visibility", "public")
        .snapshots()
        .map { snap ->
          snap.toObjects(Player::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.jerseyNumber }
        }
        .guardFirestoreErrors(OperationType.LIST, "players", uid)
    )
  }

  fun observeLeagues(): Flow<List<League>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("leagues")
        .whereEqualTo("visibility", "public")
        .snapshots()
        .map { snap ->
          snap.toObjects(League::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .guardFirestoreErrors(OperationType.LIST, "leagues", uid)
    )
  }

  fun observeLeagueRequests(): Flow<List<LeagueRequest>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("league_requests")
        .whereEqualTo("visibility", "public")
        .snapshots()
        .map { snap ->
          snap.toObjects(LeagueRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .guardFirestoreErrors(OperationType.LIST, "league_requests", uid)
    )
  }

  fun observeMatches(): Flow<List<FootballMatch>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("matches")
        .whereEqualTo("visibility", "public")
        .snapshots()
        .map { snap ->
          snap.toObjects(FootballMatch::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedWith(
              compareBy<FootballMatch>(
                {
                  when (MatchStatus.safeValueOf(it.status)) {
                    MatchStatus.LIVE -> 0
                    MatchStatus.PLANNED -> 1
                    MatchStatus.FINISHED -> 2
                  }
                },
                { it.roundNumber },
                { -(it.updatedAt?.seconds ?: 0L) },
              )
            )
        }
        .guardFirestoreErrors(OperationType.LIST, "matches", uid)
    )
  }

  fun observeMatchEvents(): Flow<List<MatchEvent>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("match_events")
        .whereEqualTo("visibility", "public")
        .snapshots()
        .map { snap ->
          snap.toObjects(MatchEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.minute }
        }
        .guardFirestoreErrors(OperationType.LIST, "match_events", uid)
    )
  }

  fun observeMatchComments(matchId: String): Flow<List<MatchComment>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("match_comments")
        .whereEqualTo("visibility", "public")
        .whereEqualTo("matchId", matchId)
        .snapshots()
        .map { snap ->
          snap.toObjects(MatchComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.createdAt?.seconds ?: 0L }
        }
        .guardFirestoreErrors(OperationType.LIST, "match_comments", uid)
    )
  }

  suspend fun ensureUserProfile(): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val docRef = db.collection("users").document(uid)
    return try {
      val snap = docRef.get().await()
      if (!snap.exists()) {
        val payload =
          mapOf(
            "userId" to uid,
            "displayName" to currentDisplayName(),
            "xp" to 100L,
            "level" to 1L,
            "teamsCreated" to 0L,
            "leaguesCreated" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        docRef.set(payload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun updateDisplayName(newName: String): Result<Unit> {
    val trimmed = newName.trim()
    if (trimmed.length !in 1..60) {
      return Result.failure(IllegalArgumentException("Имя должно быть от 1 до 60 символов"))
    }
    var path = "users"
    return try {
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid)
      path = docRef.path
      docRef.update(
        mapOf(
          "displayName" to trimmed,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun createTeam(
    name: String,
    city: String,
    crestColorHex: String,
    crestIcon: CrestIcon,
    logoBase64: String?,
    ownerDisplayName: String,
  ): Result<String> {
    val trimmedName = name.trim().replace(Regex("\\s+"), " ")
    val trimmedCity = city.trim()
    if (trimmedName.length !in 2..40) {
      return Result.failure(IllegalArgumentException("Название команды: от 2 до 40 символов"))
    }
    if (trimmedCity.length !in 1..40) {
      return Result.failure(IllegalArgumentException("Город: от 1 до 40 символов"))
    }
    val safeLogo = logoBase64?.takeIf { it.isNotBlank() && it.length <= 80_000 }
    val normalized = trimmedName.lowercase()
    val teamId = deterministicTeamId(trimmedName)
    var path = "teams/$teamId"

    return try {
      val uid = requireUserId()
      ensureUserProfile().getOrThrow()
      val teamRef = db.collection("teams").document(teamId)
      val userRef = db.collection("users").document(uid)
      path = teamRef.path

      db.runTransaction { tx ->
        val existingTeam = tx.get(teamRef)
        if (existingTeam.exists()) {
          throw IllegalStateException("Команда «$trimmedName» уже зарегистрирована другим пользователем!")
        }
        val userSnap = tx.get(userRef)
        val oldTeams = userSnap.getLong("teamsCreated") ?: 0L
        if (oldTeams >= 1L) {
          throw IllegalStateException("Вы уже создали свою команду. Каждый пользователь может зарегистрировать только 1 команду.")
        }

        val teamPayload =
          mapOf(
            "ownerId" to uid,
            "ownerName" to ownerDisplayName.ifBlank { currentDisplayName() }.take(60),
            "name" to trimmedName,
            "normalizedName" to normalized,
            "city" to trimmedCity,
            "crestColorHex" to crestColorHex,
            "crestIcon" to crestIcon.name,
            "logoBase64" to safeLogo,
            "visibility" to "public",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null } as Map<String, Any>

        tx.set(teamRef, teamPayload)

        if (userSnap.exists()) {
          val oldXp = userSnap.getLong("xp") ?: 0L
          val newXp = oldXp + 50L
          val newLevel = (newXp / 150L) + 1L
          tx.update(
            userRef,
            mapOf(
              "xp" to newXp,
              "level" to newLevel.coerceAtMost(100L),
              "teamsCreated" to (oldTeams + 1L),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        teamId
      }.await()

      Result.success(teamId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      val mapped =
        if (e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true) {
          IllegalStateException("Не удалось создать команду: возможно, имя «$trimmedName» занято или у вас уже есть команда.")
        } else {
          e
        }
      handleFirestoreError(mapped, OperationType.CREATE, path)
      Result.failure(mapped)
    }
  }

  suspend fun updateTeam(
    teamId: String,
    city: String,
    crestColorHex: String,
    crestIcon: CrestIcon,
    logoBase64: String?,
    clearLogo: Boolean = false,
  ): Result<Unit> {
    val trimmedCity = city.trim()
    if (trimmedCity.length !in 1..40) {
      return Result.failure(IllegalArgumentException("Город: от 1 до 40 символов"))
    }
    var path = "teams/$teamId"
    return try {
      requireUserId()
      val teamRef = db.collection("teams").document(teamId)
      path = teamRef.path
      val updates = mutableMapOf<String, Any>(
        "city" to trimmedCity,
        "crestColorHex" to crestColorHex,
        "crestIcon" to crestIcon.name,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (clearLogo) {
        updates["logoBase64"] = FieldValue.delete()
      } else if (!logoBase64.isNullOrBlank() && logoBase64.length <= 80_000) {
        updates["logoBase64"] = logoBase64
      }
      teamRef.update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteTeam(teamId: String): Result<Unit> {
    val path = "teams/$teamId"
    return try {
      val uid = requireUserId()
      val teamRef = db.collection("teams").document(teamId)
      val userRef = db.collection("users").document(uid)
      db.runTransaction { tx ->
        val teamSnap = tx.get(teamRef)
        val userSnap = tx.get(userRef)
        if (teamSnap.exists()) {
          tx.delete(teamRef)
        }
        if (userSnap.exists()) {
          val oldTeams = userSnap.getLong("teamsCreated") ?: 0L
          val updatedCount = (oldTeams - 1L).coerceAtLeast(0L)
          tx.update(
            userRef,
            mapOf(
              "teamsCreated" to updatedCount,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun addPlayer(
    teamId: String,
    name: String,
    jerseyNumber: Int,
    position: PlayerPosition,
    rating: Int,
    photoBase64: String? = null,
  ): Result<Unit> {
    val trimmedName = name.trim()
    if (trimmedName.length !in 2..40) {
      return Result.failure(IllegalArgumentException("Имя игрока: от 2 до 40 символов"))
    }
    if (jerseyNumber !in 1..99) {
      return Result.failure(IllegalArgumentException("Номер футболки: от 1 до 99"))
    }
    val safeRating = rating.coerceIn(50, 99)
    val safePhoto = photoBase64?.takeIf { it.isNotBlank() && it.length <= 80_000 }
    val playerId = newSafeId("pl")
    val path = "players/$playerId"
    return try {
      val uid = requireUserId()
      val payload =
        mapOf(
          "teamId" to teamId,
          "ownerId" to uid,
          "name" to trimmedName,
          "jerseyNumber" to jerseyNumber.toLong(),
          "position" to position.name,
          "rating" to safeRating.toLong(),
          "photoBase64" to safePhoto,
          "visibility" to "public",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
      db.collection("players").document(playerId).set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updatePlayer(
    playerId: String,
    name: String,
    jerseyNumber: Int,
    position: PlayerPosition,
    rating: Int,
    photoBase64: String? = null,
    clearPhoto: Boolean = false,
  ): Result<Unit> {
    val trimmedName = name.trim()
    if (trimmedName.length !in 2..40) {
      return Result.failure(IllegalArgumentException("Имя игрока: от 2 до 40 символов"))
    }
    if (jerseyNumber !in 1..99) {
      return Result.failure(IllegalArgumentException("Номер футболки: от 1 до 99"))
    }
    val path = "players/$playerId"
    return try {
      requireUserId()
      val updates = mutableMapOf<String, Any>(
        "name" to trimmedName,
        "jerseyNumber" to jerseyNumber.toLong(),
        "position" to position.name,
        "rating" to rating.coerceIn(50, 99).toLong(),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (clearPhoto) {
        updates["photoBase64"] = FieldValue.delete()
      } else if (!photoBase64.isNullOrBlank() && photoBase64.length <= 80_000) {
        updates["photoBase64"] = photoBase64
      }
      db.collection("players").document(playerId).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deletePlayer(playerId: String): Result<Unit> {
    val path = "players/$playerId"
    return try {
      requireUserId()
      db.collection("players").document(playerId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun createLeague(
    name: String,
    season: String,
    format: LeagueFormat,
    roundsMode: RoundsMode,
    initialTeamIds: List<String>,
    ownerDisplayName: String,
  ): Result<String> {
    val trimmedName = name.trim()
    val trimmedSeason = season.trim().ifBlank { "2026" }
    if (trimmedName.length !in 2..80) {
      return Result.failure(IllegalArgumentException("Название турнира: от 2 до 80 символов"))
    }
    val leagueId = newSafeId("lg")
    val path = "leagues/$leagueId"
    return try {
      val uid = requireUserId()
      val teamList = initialTeamIds.distinct().take(32)
      val payload =
        mapOf(
          "ownerId" to uid,
          "ownerName" to ownerDisplayName.ifBlank { currentDisplayName() }.take(60),
          "name" to trimmedName,
          "season" to trimmedSeason.take(30),
          "format" to format.name,
          "roundsMode" to roundsMode.name,
          "teamIds" to teamList,
          "status" to LeagueStatus.OPEN.name,
          "visibility" to "public",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.runTransaction { tx ->
        val userRef = db.collection("users").document(uid)
        val userSnap = tx.get(userRef)
        tx.set(db.collection("leagues").document(leagueId), payload)
        if (userSnap.exists()) {
          val oldXp = userSnap.getLong("xp") ?: 0L
          val newXp = oldXp + 60L
          val newLevel = ((newXp / 150L) + 1L).coerceAtMost(100L)
          val oldLeagues = userSnap.getLong("leaguesCreated") ?: 0L
          tx.update(
            userRef,
            mapOf(
              "xp" to newXp,
              "level" to newLevel,
              "leaguesCreated" to (oldLeagues + 1L),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }.await()
      Result.success(leagueId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun addTeamToLeague(league: League, teamId: String): Result<Unit> {
    if (league.teamIds.contains(teamId)) return Result.success(Unit)
    if (league.teamIds.size >= 32) {
      return Result.failure(IllegalStateException("Максимум 32 команды в турнире"))
    }
    val path = "leagues/${league.id}"
    return try {
      requireUserId()
      val updated = (league.teamIds + teamId).distinct()
      db.collection("leagues").document(league.id).update(
        mapOf(
          "teamIds" to updated,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun requestJoinLeague(league: League, team: Team): Result<Unit> {
    val reqId = "req_${league.id}_${team.id}".take(120)
    val path = "league_requests/$reqId"
    return try {
      val uid = requireUserId()
      if (team.ownerId != uid) {
        return Result.failure(IllegalStateException("Можно подавать заявку только от своей команды"))
      }
      if (league.teamIds.contains(team.id)) {
        return Result.failure(IllegalStateException("Команда уже участвует в этом турнире"))
      }
      val existing = db.collection("league_requests").document(reqId).get().await()
      if (existing.exists()) {
        return Result.failure(IllegalStateException("Заявка от этой команды уже отправлена"))
      }
      val payload =
        mapOf(
          "leagueId" to league.id,
          "leagueOwnerId" to league.ownerId,
          "leagueName" to league.name,
          "teamId" to team.id,
          "teamOwnerId" to uid,
          "teamName" to team.name,
          "status" to RequestStatus.PENDING.name,
          "visibility" to "public",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      db.collection("league_requests").document(reqId).set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun reviewJoinRequest(
    request: LeagueRequest,
    league: League,
    accept: Boolean,
  ): Result<Unit> {
    val path = "league_requests/${request.id}"
    return try {
      requireUserId()
      val batch = db.batch()
      val reqRef = db.collection("league_requests").document(request.id)
      batch.update(
        reqRef,
        mapOf(
          "status" to if (accept) RequestStatus.ACCEPTED.name else RequestStatus.REJECTED.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (accept && !league.teamIds.contains(request.teamId) && league.teamIds.size < 32) {
        val leagueRef = db.collection("leagues").document(league.id)
        batch.update(
          leagueRef,
          mapOf(
            "teamIds" to (league.teamIds + request.teamId).distinct(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun createSingleMatch(
    league: League,
    homeTeam: Team,
    awayTeam: Team,
    roundLabel: String,
    roundNumber: Int = 1,
    matchDate: String? = null,
    matchTime: String? = null,
    stadium: String? = null,
  ): Result<String> {
    if (homeTeam.id == awayTeam.id) {
      return Result.failure(IllegalArgumentException("Выберите две разные команды"))
    }
    val safeDate = matchDate?.trim()?.takeIf { it.isNotEmpty() }?.take(20)
    val safeTime = matchTime?.trim()?.takeIf { it.isNotEmpty() }?.take(10)
    val safeStadium = stadium?.trim()?.takeIf { it.isNotEmpty() }?.take(60)
    val safeRoundNum = roundNumber.coerceIn(1, 64).toLong()
    val matchId = newSafeId("m")
    val path = "matches/$matchId"
    return try {
      val uid = requireUserId()
      val payload =
        mapOf(
          "leagueId" to league.id,
          "leagueOwnerId" to uid,
          "leagueName" to league.name.take(80),
          "homeTeamId" to homeTeam.id,
          "awayTeamId" to awayTeam.id,
          "homeTeamName" to homeTeam.name,
          "awayTeamName" to awayTeam.name,
          "homeScore" to 0L,
          "awayScore" to 0L,
          "status" to MatchStatus.PLANNED.name,
          "roundNumber" to safeRoundNum,
          "roundLabel" to roundLabel.trim().ifBlank { "Тур $safeRoundNum" }.take(40),
          "minute" to 0L,
          "matchDate" to safeDate,
          "matchTime" to safeTime,
          "stadium" to safeStadium,
          "visibility" to "public",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
      val batch = db.batch()
      batch.set(db.collection("matches").document(matchId), payload)
      if (league.status == LeagueStatus.OPEN.name) {
        batch.update(
          db.collection("leagues").document(league.id),
          mapOf(
            "status" to LeagueStatus.ACTIVE.name,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(matchId)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateMatchSchedule(
    matchId: String,
    matchDate: String?,
    matchTime: String?,
    stadium: String?,
    roundNumber: Int? = null,
    roundLabel: String? = null,
  ): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      requireUserId()
      val updates = mutableMapOf<String, Any>(
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      val cleanDate = matchDate?.trim().orEmpty().take(20)
      val cleanTime = matchTime?.trim().orEmpty().take(10)
      val cleanStadium = stadium?.trim().orEmpty().take(60)
      updates["matchDate"] = if (cleanDate.isNotEmpty()) cleanDate else FieldValue.delete()
      updates["matchTime"] = if (cleanTime.isNotEmpty()) cleanTime else FieldValue.delete()
      updates["stadium"] = if (cleanStadium.isNotEmpty()) cleanStadium else FieldValue.delete()
      if (roundNumber != null) {
        updates["roundNumber"] = roundNumber.coerceIn(1, 64).toLong()
      }
      val cleanLabel = roundLabel?.trim().orEmpty().take(40)
      if (cleanLabel.isNotEmpty()) {
        updates["roundLabel"] = cleanLabel
      }
      db.collection("matches").document(matchId).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun generateRoundRobinSchedule(
    league: League,
    teams: List<Team>,
  ): Result<Int> {
    if (teams.size < 2) {
      return Result.failure(IllegalArgumentException("Нужно минимум 2 команды для календаря"))
    }
    val path = "leagues/${league.id}"
    return try {
      val uid = requireUserId()
      val isDouble = RoundsMode.safeValueOf(league.roundsMode) == RoundsMode.DOUBLE
      val slots = teams.toMutableList<Team?>()
      if (slots.size % 2 != 0) slots.add(null)
      val size = slots.size
      val roundsPerLeg = size - 1
      val totalRounds = roundsPerLeg * if (isDouble) 2 else 1

      val batch = db.batch()
      var createdCount = 0

      for (roundIdx in 1..totalRounds) {
        val baseRound = (roundIdx - 1) % roundsPerLeg + 1
        for (i in 1..(size / 2)) {
          var home = slots[i - 1]
          var away = slots[size - i]
          if (home != null && away != null) {
            if ((baseRound + i) % 2 == 0) {
              val tmp = home; home = away; away = tmp
            }
            if (roundIdx > roundsPerLeg) {
              val tmp = home; home = away; away = tmp
            }
            val matchId = newSafeId("m")
            val payload =
              mapOf(
                "leagueId" to league.id,
                "leagueOwnerId" to uid,
                "leagueName" to league.name,
                "homeTeamId" to home.id,
                "awayTeamId" to away.id,
                "homeTeamName" to home.name,
                "awayTeamName" to away.name,
                "homeScore" to 0L,
                "awayScore" to 0L,
                "status" to MatchStatus.PLANNED.name,
                "roundNumber" to roundIdx.toLong(),
                "roundLabel" to "Тур $roundIdx",
                "minute" to 0L,
                "visibility" to "public",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              )
            batch.set(db.collection("matches").document(matchId), payload)
            createdCount++
          }
        }
        val last = slots.last()
        for (j in size - 1 downTo 2) {
          slots[j] = slots[j - 1]
        }
        slots[1] = last
      }

      batch.update(
        db.collection("leagues").document(league.id),
        mapOf(
          "status" to LeagueStatus.ACTIVE.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(createdCount)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun generateCupBracket(
    league: League,
    teams: List<Team>,
  ): Result<Int> {
    val bracketSize =
      when {
        teams.size >= 32 -> 32
        teams.size >= 16 -> 16
        teams.size >= 8 -> 8
        teams.size >= 4 -> 4
        teams.size >= 2 -> 2
        else -> return Result.failure(IllegalArgumentException("Для кубка нужно 2, 4, 8, 16 или 32 команды"))
      }
    val seeded = teams.take(bracketSize)
    val (roundNumber, roundLabel) =
      when (bracketSize) {
        32 -> 1L to CupStage.ROUND_OF_32.labelRu
        16 -> 2L to CupStage.ROUND_OF_16.labelRu
        8 -> 3L to CupStage.QUARTER_FINAL.labelRu
        4 -> 4L to CupStage.SEMI_FINAL.labelRu
        else -> 5L to CupStage.FINAL.labelRu
      }
    val path = "leagues/${league.id}"
    return try {
      val uid = requireUserId()
      val batch = db.batch()
      var count = 0
      for (i in 0 until (bracketSize / 2)) {
        val home = seeded[i]
        val away = seeded[bracketSize - 1 - i]
        val matchId = newSafeId("cup")
        val payload =
          mapOf(
            "leagueId" to league.id,
            "leagueOwnerId" to uid,
            "leagueName" to league.name.take(80),
            "homeTeamId" to home.id,
            "awayTeamId" to away.id,
            "homeTeamName" to home.name,
            "awayTeamName" to away.name,
            "homeScore" to 0L,
            "awayScore" to 0L,
            "status" to MatchStatus.PLANNED.name,
            "roundNumber" to roundNumber,
            "roundLabel" to roundLabel,
            "minute" to 0L,
            "visibility" to "public",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        batch.set(db.collection("matches").document(matchId), payload)
        count++
      }
      batch.update(
        db.collection("leagues").document(league.id),
        mapOf(
          "status" to LeagueStatus.ACTIVE.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(count)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun startMatch(matchId: String): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      requireUserId()
      db.collection("matches").document(matchId).update(
        mapOf(
          "status" to MatchStatus.LIVE.name,
          "minute" to 1L,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateMatchMinute(matchId: String, minute: Int): Result<Unit> {
    val path = "matches/$matchId"
    return try {
      requireUserId()
      db.collection("matches").document(matchId).update(
        mapOf(
          "minute" to minute.coerceIn(1, 130).toLong(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun recordMatchEvent(
    match: FootballMatch,
    teamId: String,
    teamName: String,
    playerId: String,
    playerName: String,
    secondaryPlayerName: String?,
    eventType: MatchEventType,
    minute: Int,
  ): Result<Unit> {
    if (MatchStatus.safeValueOf(match.status) != MatchStatus.LIVE) {
      return Result.failure(IllegalStateException("Сначала запустите матч (LIVE)"))
    }
    val safePlayerName = playerName.trim().ifBlank { "Игрок команды" }.take(40)
    val safeSecondary = secondaryPlayerName?.trim()?.takeIf { it.isNotBlank() }?.take(40)
    val safeMinute = minute.coerceIn(1, 130).toLong()
    val eventId = newSafeId("ev")
    val path = "match_events/$eventId"

    return try {
      val uid = requireUserId()
      val batch = db.batch()
      val eventPayload =
        mapOf(
          "matchId" to match.id,
          "leagueId" to match.leagueId,
          "leagueOwnerId" to uid,
          "teamId" to teamId,
          "teamName" to teamName.take(40),
          "playerId" to playerId.take(128),
          "playerName" to safePlayerName,
          "secondaryPlayerName" to safeSecondary,
          "eventType" to eventType.name,
          "minute" to safeMinute,
          "visibility" to "public",
          "createdAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>

      batch.set(db.collection("match_events").document(eventId), eventPayload)

      val matchUpdates = mutableMapOf<String, Any>(
        "minute" to maxOf(match.minute, safeMinute).coerceAtMost(130L),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (eventType == MatchEventType.GOAL) {
        if (teamId == match.homeTeamId) {
          matchUpdates["homeScore"] = FieldValue.increment(1L)
        } else if (teamId == match.awayTeamId) {
          matchUpdates["awayScore"] = FieldValue.increment(1L)
        }
      }
      batch.update(db.collection("matches").document(match.id), matchUpdates)
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun finishMatch(
    match: FootballMatch,
    league: League?,
    allLeagueMatches: List<FootballMatch>,
    penaltyWinnerTeamId: String?,
  ): Result<Unit> {
    val path = "matches/${match.id}"
    return try {
      val uid = requireUserId()
      val batch = db.batch()
      val updates = mutableMapOf<String, Any>(
        "status" to MatchStatus.FINISHED.name,
        "minute" to maxOf(match.minute, 90L).coerceAtMost(130L),
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (!penaltyWinnerTeamId.isNullOrBlank()) {
        updates["penaltyWinnerTeamId"] = penaltyWinnerTeamId
      }
      batch.update(db.collection("matches").document(match.id), updates)

      // Auto-advance Cup Bracket if all matches in this round are now finished
      if (league != null && LeagueFormat.safeValueOf(league.format) == LeagueFormat.CUP) {
        val currentRoundMatches =
          allLeagueMatches.filter { it.roundNumber == match.roundNumber }
        val updatedRoundMatches =
          currentRoundMatches.map { m ->
            if (m.id == match.id) {
              m.copy(
                status = MatchStatus.FINISHED.name,
                penaltyWinnerTeamId = penaltyWinnerTeamId,
              )
            } else {
              m
            }
          }
        val allFinishedInRound =
          updatedRoundMatches.isNotEmpty() &&
            updatedRoundMatches.all { MatchStatus.safeValueOf(it.status) == MatchStatus.FINISHED }
        val nextRoundExists =
          allLeagueMatches.any { it.roundNumber == match.roundNumber + 1L }

        if (allFinishedInRound && !nextRoundExists) {
          val winners =
            updatedRoundMatches.mapNotNull { m ->
              when {
                m.homeScore > m.awayScore -> m.homeTeamId to m.homeTeamName
                m.awayScore > m.homeScore -> m.awayTeamId to m.awayTeamName
                m.penaltyWinnerTeamId == m.homeTeamId -> m.homeTeamId to m.homeTeamName
                m.penaltyWinnerTeamId == m.awayTeamId -> m.awayTeamId to m.awayTeamName
                else -> m.homeTeamId to m.homeTeamName
              }
            }
          if (winners.size >= 2 && winners.size % 2 == 0) {
            val nextRoundNum = match.roundNumber + 1L
            val nextLabel =
              when (winners.size) {
                16 -> CupStage.ROUND_OF_16.labelRu
                8 -> CupStage.QUARTER_FINAL.labelRu
                4 -> CupStage.SEMI_FINAL.labelRu
                2 -> CupStage.FINAL.labelRu
                else -> "Раунд $nextRoundNum"
              }
            for (i in 0 until winners.size step 2) {
              val home = winners[i]
              val away = winners[i + 1]
              val nextMatchId = newSafeId("cup")
              batch.set(
                db.collection("matches").document(nextMatchId),
                mapOf(
                  "leagueId" to league.id,
                  "leagueOwnerId" to uid,
                  "leagueName" to league.name,
                  "homeTeamId" to home.first,
                  "awayTeamId" to away.first,
                  "homeTeamName" to home.second,
                  "awayTeamName" to away.second,
                  "homeScore" to 0L,
                  "awayScore" to 0L,
                  "status" to MatchStatus.PLANNED.name,
                  "roundNumber" to nextRoundNum,
                  "roundLabel" to nextLabel,
                  "minute" to 0L,
                  "visibility" to "public",
                  "createdAt" to FieldValue.serverTimestamp(),
                  "updatedAt" to FieldValue.serverTimestamp(),
                ),
              )
            }
          } else if (winners.size == 1 && updatedRoundMatches.size == 1) {
            batch.update(
              db.collection("leagues").document(league.id),
              mapOf(
                "status" to LeagueStatus.FINISHED.name,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
        }
      }

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun finishLeague(leagueId: String): Result<Unit> {
    val path = "leagues/$leagueId"
    return try {
      requireUserId()
      db.collection("leagues").document(leagueId).update(
        mapOf(
          "status" to LeagueStatus.FINISHED.name,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun sendMatchComment(
    matchId: String,
    authorDisplayName: String,
    message: String,
  ): Result<Unit> {
    val trimmed = message.trim()
    if (trimmed.length !in 1..300) {
      return Result.failure(IllegalArgumentException("Сообщение: от 1 до 300 символов"))
    }
    val commentId = newSafeId("cmt")
    val path = "match_comments/$commentId"
    return try {
      val uid = requireUserId()
      val payload =
        mapOf(
          "matchId" to matchId,
          "authorId" to uid,
          "authorName" to authorDisplayName.ifBlank { currentDisplayName() }.take(60),
          "message" to trimmed,
          "visibility" to "public",
          "createdAt" to FieldValue.serverTimestamp(),
        )
      db.collection("match_comments").document(commentId).set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w("FootballRepo", "Comment failed", e)
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteMatchComment(commentId: String): Result<Unit> {
    val path = "match_comments/$commentId"
    return try {
      requireUserId()
      db.collection("match_comments").document(commentId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }
}
