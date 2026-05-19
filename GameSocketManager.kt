// GameSocketManager.kt
// Handles all real-time communication with the Railway server via Socket.IO

package com.yourgame.network

import android.util.Log
import io.socket.client.IO
import io.socket.client.Socket
import org.json.JSONObject
import java.net.URI

// Data classes
data class PlayerData(
    val socketId: String,
    val username: String,
    val position: Position = Position(0f, 0f),
    val health: Int = 100,
    val score: Int = 0
)

data class Position(val x: Float, val y: Float)

data class ChatMessage(
    val id: String,
    val username: String,
    val message: String,
    val timestamp: Long
)

// Callbacks (implement these in your Activity/Fragment)
interface GameEventListener {
    fun onConnected()
    fun onDisconnected()
    fun onRoomJoined(roomId: String, players: List<PlayerData>)
    fun onPlayerJoined(player: PlayerData)
    fun onPlayerLeft(socketId: String, username: String)
    fun onPlayerMoved(socketId: String, position: Position)
    fun onPlayerHit(attackerId: String, targetId: String, damage: Int, targetHealth: Int)
    fun onPlayerEliminated(eliminatedId: String, byUsername: String)
    fun onScoreUpdated(score: Int)
    fun onGameStarted(playerCount: Int)
    fun onNewMessage(message: ChatMessage)
    fun onCheatDetected(reason: String)
    fun onKicked(reason: String)
    fun onError(error: String)
}

object GameSocketManager {

    private const val TAG = "GameSocketManager"
    private const val SERVER_URL = "https://servergame-production-6008.up.railway.app" // 🔁 Replace with your Railway URL

    private var socket: Socket? = null
    private var listener: GameEventListener? = null
    private var currentRoomId: String? = null
    private var username: String = ""

    // ─── Connect to server ────────────────────────────────────────────────────
    fun connect(username: String, listener: GameEventListener) {
        this.username = username
        this.listener = listener

        try {
            val options = IO.Options.builder()
                .setReconnection(true)
                .setReconnectionAttempts(5)
                .setReconnectionDelay(1000)
                .setTimeout(10000)
                .build()

            socket = IO.socket(URI.create(SERVER_URL), options)
            setupEventListeners()
            socket?.connect()
        } catch (e: Exception) {
            Log.e(TAG, "Connection error: ${e.message}")
            listener.onError("Failed to connect: ${e.message}")
        }
    }

    // ─── Setup all socket event listeners ────────────────────────────────────
    private fun setupEventListeners() {
        socket?.apply {

            on(Socket.EVENT_CONNECT) {
                Log.d(TAG, "✅ Connected to server")
                listener?.onConnected()
            }

            on(Socket.EVENT_DISCONNECT) {
                Log.d(TAG, "🔌 Disconnected from server")
                listener?.onDisconnected()
            }

            on(Socket.EVENT_CONNECT_ERROR) { args ->
                val error = args.firstOrNull()?.toString() ?: "Unknown error"
                Log.e(TAG, "Connection error: $error")
                listener?.onError(error)
            }

            // ── Room joined ─────────────────────────────────────────────────
            on("roomJoined") { args ->
                val data = args[0] as JSONObject
                val roomId = data.getString("roomId")
                val playersArray = data.getJSONArray("players")

                val players = mutableListOf<PlayerData>()
                for (i in 0 until playersArray.length()) {
                    val p = playersArray.getJSONObject(i)
                    players.add(
                        PlayerData(
                            socketId = p.getString("socketId"),
                            username = p.getString("username"),
                            health = p.optInt("health", 100),
                            score = p.optInt("score", 0)
                        )
                    )
                }
                listener?.onRoomJoined(roomId, players)
            }

            // ── New player joined ───────────────────────────────────────────
            on("playerJoined") { args ->
                val data = args[0] as JSONObject
                val player = PlayerData(
                    socketId = data.getString("socketId"),
                    username = data.getString("username"),
                    health = data.optInt("health", 100),
                    score = data.optInt("score", 0)
                )
                listener?.onPlayerJoined(player)
            }

            // ── Player left ─────────────────────────────────────────────────
            on("playerLeft") { args ->
                val data = args[0] as JSONObject
                listener?.onPlayerLeft(
                    socketId = data.getString("socketId"),
                    username = data.optString("username", "Unknown")
                )
            }

            // ── Player moved ────────────────────────────────────────────────
            on("playerMoved") { args ->
                val data = args[0] as JSONObject
                val pos = data.getJSONObject("position")
                listener?.onPlayerMoved(
                    socketId = data.getString("socketId"),
                    position = Position(
                        x = pos.getDouble("x").toFloat(),
                        y = pos.getDouble("y").toFloat()
                    )
                )
            }

            // ── Player hit ──────────────────────────────────────────────────
            on("playerHit") { args ->
                val data = args[0] as JSONObject
                listener?.onPlayerHit(
                    attackerId = data.getString("attackerId"),
                    targetId = data.getString("targetId"),
                    damage = data.getInt("damage"),
                    targetHealth = data.getInt("targetHealth")
                )
            }

            // ── Player eliminated ───────────────────────────────────────────
            on("playerEliminated") { args ->
                val data = args[0] as JSONObject
                listener?.onPlayerEliminated(
                    eliminatedId = data.getString("eliminatedId"),
                    byUsername = data.optString("byUsername", "Unknown")
                )
            }

            // ── Score updated ───────────────────────────────────────────────
            on("scoreUpdated") { args ->
                val data = args[0] as JSONObject
                listener?.onScoreUpdated(data.getInt("score"))
            }

            // ── Game started ────────────────────────────────────────────────
            on("gameStarted") { args ->
                val data = args[0] as JSONObject
                listener?.onGameStarted(data.getInt("playerCount"))
            }

            // ── Chat message ────────────────────────────────────────────────
            on("newMessage") { args ->
                val data = args[0] as JSONObject
                listener?.onNewMessage(
                    ChatMessage(
                        id = data.optString("id", ""),
                        username = data.getString("username"),
                        message = data.getString("message"),
                        timestamp = data.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }

            // ── Anti-cheat events ───────────────────────────────────────────
            on("cheatDetected") { args ->
                val data = args[0] as JSONObject
                listener?.onCheatDetected(data.getString("reason"))
            }

            on("kicked") { args ->
                val data = args[0] as JSONObject
                listener?.onKicked(data.getString("reason"))
                disconnect()
            }
        }
    }

    // ─── Actions ──────────────────────────────────────────────────────────────

    fun joinRoom(roomId: String) {
        currentRoomId = roomId
        val data = JSONObject().apply {
            put("roomId", roomId)
            put("username", username)
        }
        socket?.emit("joinRoom", data)
    }

    fun sendPlayerMove(x: Float, y: Float) {
        val roomId = currentRoomId ?: return
        val data = JSONObject().apply {
            put("roomId", roomId)
            put("position", JSONObject().apply {
                put("x", x)
                put("y", y)
            })
        }
        socket?.emit("playerMove", data)
    }

    fun sendAttack(targetSocketId: String, damage: Int) {
        val roomId = currentRoomId ?: return
        val data = JSONObject().apply {
            put("roomId", roomId)
            put("type", "attack")
            put("data", JSONObject().apply {
                put("targetId", targetSocketId)
                put("damage", damage)
            })
        }
        socket?.emit("gameAction", data)
    }

    fun sendCollectItem(itemId: String, itemValue: Int) {
        val roomId = currentRoomId ?: return
        val data = JSONObject().apply {
            put("roomId", roomId)
            put("type", "collectItem")
            put("data", JSONObject().apply {
                put("itemId", itemId)
                put("itemValue", itemValue)
            })
        }
        socket?.emit("gameAction", data)
    }

    fun sendChatMessage(message: String) {
        val roomId = currentRoomId ?: return
        val data = JSONObject().apply {
            put("roomId", roomId)
            put("message", message)
        }
        socket?.emit("sendMessage", data)
    }

    fun isConnected(): Boolean = socket?.connected() ?: false

    fun getSocketId(): String = socket?.id() ?: ""

    fun disconnect() {
        socket?.disconnect()
        socket = null
        currentRoomId = null
        listener = null
    }
}
