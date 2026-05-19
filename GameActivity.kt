// GameActivity.kt
// Main game screen — connects multiplayer + chat via Socket.IO

package com.yourgame.ui

import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.yourgame.R
import com.yourgame.network.*

class GameActivity : AppCompatActivity(), GameEventListener {

    // UI
    private lateinit var tvStatus: TextView
    private lateinit var tvScore: TextView
    private lateinit var tvHealth: TextView
    private lateinit var tvPlayers: TextView
    private lateinit var chatList: ListView
    private lateinit var etMessage: EditText
    private lateinit var btnSend: Button
    private lateinit var btnMove: Button
    private lateinit var btnAttack: Button

    // Chat
    private val chatMessages = mutableListOf<String>()
    private lateinit var chatAdapter: ArrayAdapter<String>

    // Game state
    private var myScore = 0
    private var myHealth = 100
    private val playersInRoom = mutableMapOf<String, PlayerData>()

    // 🔁 Replace with actual values from your login/lobby screen
    private val username = "Player_${(1000..9999).random()}"
    private val roomId = "room_001"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_game)

        setupViews()
        connectToServer()
    }

    private fun setupViews() {
        tvStatus = findViewById(R.id.tvStatus)
        tvScore = findViewById(R.id.tvScore)
        tvHealth = findViewById(R.id.tvHealth)
        tvPlayers = findViewById(R.id.tvPlayers)
        chatList = findViewById(R.id.listChat)
        etMessage = findViewById(R.id.etMessage)
        btnSend = findViewById(R.id.btnSend)
        btnMove = findViewById(R.id.btnMove)
        btnAttack = findViewById(R.id.btnAttack)

        chatAdapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, chatMessages)
        chatList.adapter = chatAdapter

        // Send chat message
        btnSend.setOnClickListener {
            val msg = etMessage.text.toString().trim()
            if (msg.isNotEmpty()) {
                GameSocketManager.sendChatMessage(msg)
                etMessage.setText("")
            }
        }

        // Simulate player movement (replace with joystick/touch input)
        btnMove.setOnClickListener {
            val newX = (0..100).random().toFloat()
            val newY = (0..100).random().toFloat()
            GameSocketManager.sendPlayerMove(newX, newY)
        }

        // Simulate attack (replace with actual target selection)
        btnAttack.setOnClickListener {
            val target = playersInRoom.values.firstOrNull { it.socketId != GameSocketManager.getSocketId() }
            if (target != null) {
                GameSocketManager.sendAttack(target.socketId, damage = 15)
                addChat("⚔️ You attacked ${target.username}!")
            } else {
                addChat("No targets nearby!")
            }
        }
    }

    private fun connectToServer() {
        updateStatus("Connecting...")
        GameSocketManager.connect(username, this)
    }

    // ─── GameEventListener callbacks ─────────────────────────────────────────

    override fun onConnected() {
        runOnUiThread {
            updateStatus("Connected! Joining room...")
            GameSocketManager.joinRoom(roomId)
        }
    }

    override fun onDisconnected() {
        runOnUiThread { updateStatus("Disconnected ❌") }
    }

    override fun onRoomJoined(roomId: String, players: List<PlayerData>) {
        runOnUiThread {
            updateStatus("In room: $roomId ✅")
            players.forEach { playersInRoom[it.socketId] = it }
            updatePlayerCount()
            addChat("You joined as $username. ${players.size} players already here.")
        }
    }

    override fun onPlayerJoined(player: PlayerData) {
        runOnUiThread {
            playersInRoom[player.socketId] = player
            updatePlayerCount()
            addChat("${player.username} joined the room!")
        }
    }

    override fun onPlayerLeft(socketId: String, username: String) {
        runOnUiThread {
            playersInRoom.remove(socketId)
            updatePlayerCount()
            addChat("$username left the room.")
        }
    }

    override fun onPlayerMoved(socketId: String, position: Position) {
        // Update player position in your game world / canvas
        playersInRoom[socketId]?.let {
            playersInRoom[socketId] = it.copy(position = position)
        }
    }

    override fun onPlayerHit(attackerId: String, targetId: String, damage: Int, targetHealth: Int) {
        runOnUiThread {
            val attacker = playersInRoom[attackerId]?.username ?: attackerId
            val target = playersInRoom[targetId]?.username ?: targetId

            // Update health if I was hit
            if (targetId == GameSocketManager.getSocketId()) {
                myHealth = targetHealth
                tvHealth.text = "❤️ $myHealth"
            }

            addChat("💥 $attacker hit $target for $damage damage! ($targetHealth HP left)")
        }
    }

    override fun onPlayerEliminated(eliminatedId: String, byUsername: String) {
        runOnUiThread {
            val eliminated = playersInRoom[eliminatedId]?.username ?: eliminatedId
            playersInRoom.remove(eliminatedId)
            updatePlayerCount()
            addChat("☠️ $eliminated was eliminated by $byUsername!")

            if (eliminatedId == GameSocketManager.getSocketId()) {
                updateStatus("You were eliminated! 💀")
                btnAttack.isEnabled = false
                btnMove.isEnabled = false
            }
        }
    }

    override fun onScoreUpdated(score: Int) {
        runOnUiThread {
            myScore = score
            tvScore.text = "Score: $score"
        }
    }

    override fun onGameStarted(playerCount: Int) {
        runOnUiThread {
            updateStatus("Game started! 🎮 ($playerCount players)")
            addChat("🎮 Game started with $playerCount players!")
        }
    }

    override fun onNewMessage(message: ChatMessage) {
        runOnUiThread {
            addChat("[${message.username}]: ${message.message}")
        }
    }

    override fun onCheatDetected(reason: String) {
        runOnUiThread {
            Toast.makeText(this, "Action blocked: $reason", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onKicked(reason: String) {
        runOnUiThread {
            Toast.makeText(this, "Kicked: $reason", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onError(error: String) {
        runOnUiThread { updateStatus("Error: $error ❌") }
    }

    // ─── Helpers ──────────────────────────────────────────────────────────────

    private fun updateStatus(msg: String) {
        tvStatus.text = msg
    }

    private fun updatePlayerCount() {
        tvPlayers.text = "Players: ${playersInRoom.size + 1}"
    }

    private fun addChat(msg: String) {
        chatMessages.add(msg)
        chatAdapter.notifyDataSetChanged()
        chatList.setSelection(chatMessages.size - 1)
    }

    override fun onDestroy() {
        super.onDestroy()
        GameSocketManager.disconnect()
    }
}