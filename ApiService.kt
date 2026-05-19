// ApiService.kt
// REST API calls to Railway server (leaderboard, chat history)

package com.yourgame.network

import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*

// ─── Data Models ──────────────────────────────────────────────────────────────

data class LeaderboardEntry(
    val username: String,
    val score: Int,
    val game_mode: String,
    val created_at: String
)

data class LeaderboardResponse(
    val success: Boolean,
    val data: List<LeaderboardEntry>
)

data class SubmitScoreRequest(
    val username: String,
    val score: Int,
    val game_mode: String = "classic",
    val socketId: String = ""
)

data class SubmitScoreResponse(
    val success: Boolean,
    val message: String? = null,
    val error: String? = null
)

data class RankResponse(
    val success: Boolean,
    val rank: Int
)

data class ChatHistoryMessage(
    val username: String,
    val message: String,
    val sent_at: String
)

data class ChatHistoryResponse(
    val success: Boolean,
    val data: List<ChatHistoryMessage>
)

// ─── Retrofit Interface ────────────────────────────────────────────────────────

interface GameApiService {

    @GET("leaderboard")
    suspend fun getLeaderboard(
        @Query("mode") mode: String = "classic",
        @Query("limit") limit: Int = 10
    ): Response<LeaderboardResponse>

    @POST("leaderboard")
    suspend fun submitScore(
        @Body request: SubmitScoreRequest
    ): Response<SubmitScoreResponse>

    @GET("leaderboard/rank")
    suspend fun getPlayerRank(
        @Query("username") username: String,
        @Query("mode") mode: String = "classic"
    ): Response<RankResponse>

    @GET("chat/history")
    suspend fun getChatHistory(
        @Query("roomId") roomId: String,
        @Query("limit") limit: Int = 50
    ): Response<ChatHistoryResponse>
}

// ─── Singleton Retrofit Client ────────────────────────────────────────────────

object ApiClient {

    private const val BASE_URL = "https://servergame-production-6008.up.railway.app" // 🔁 Replace with your Railway URL

    private val retrofit = Retrofit.Builder()
        .baseUrl(BASE_URL)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    val api: GameApiService = retrofit.create(GameApiService::class.java)
}
