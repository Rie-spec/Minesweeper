// LeaderboardActivity.kt
// Fetches and displays leaderboard from Railway server

package com.yourgame.ui

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.yourgame.R
import com.yourgame.network.ApiClient
import com.yourgame.network.LeaderboardEntry
import com.yourgame.network.SubmitScoreRequest
import kotlinx.coroutines.launch

class LeaderboardActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var errorText: TextView
    private lateinit var adapter: LeaderboardAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_leaderboard)

        recyclerView = findViewById(R.id.recyclerLeaderboard)
        progressBar = findViewById(R.id.progressBar)
        errorText = findViewById(R.id.tvError)

        recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = LeaderboardAdapter(emptyList())
        recyclerView.adapter = adapter

        loadLeaderboard()
    }

    private fun loadLeaderboard() {
        progressBar.visibility = View.VISIBLE
        errorText.visibility = View.GONE

        lifecycleScope.launch {
            try {
                val response = ApiClient.api.getLeaderboard(mode = "classic", limit = 20)
                progressBar.visibility = View.GONE

                if (response.isSuccessful && response.body()?.success == true) {
                    val entries = response.body()!!.data
                    adapter.updateData(entries)

                    if (entries.isEmpty()) {
                        errorText.text = "No scores yet. Be the first!"
                        errorText.visibility = View.VISIBLE
                    }
                } else {
                    showError("Failed to load leaderboard")
                }
            } catch (e: Exception) {
                progressBar.visibility = View.GONE
                showError("Network error: ${e.message}")
            }
        }
    }

    private fun showError(msg: String) {
        errorText.text = msg
        errorText.visibility = View.VISIBLE
    }

    // Call this after a game ends
    fun submitPlayerScore(username: String, score: Int, socketId: String) {
        lifecycleScope.launch {
            try {
                val response = ApiClient.api.submitScore(
                    SubmitScoreRequest(
                        username = username,
                        score = score,
                        game_mode = "classic",
                        socketId = socketId
                    )
                )

                if (response.isSuccessful && response.body()?.success == true) {
                    Toast.makeText(this@LeaderboardActivity, "Score submitted! 🏆", Toast.LENGTH_SHORT).show()
                    loadLeaderboard() // Refresh
                } else {
                    val error = response.body()?.error ?: "Submission failed"
                    Toast.makeText(this@LeaderboardActivity, "Error: $error", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@LeaderboardActivity, "Network error", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

// ─── RecyclerView Adapter ─────────────────────────────────────────────────────

class LeaderboardAdapter(private var entries: List<LeaderboardEntry>) :
    RecyclerView.Adapter<LeaderboardAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvRank: TextView = view.findViewById(R.id.tvRank)
        val tvUsername: TextView = view.findViewById(R.id.tvUsername)
        val tvScore: TextView = view.findViewById(R.id.tvScore)
    }

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ViewHolder {
        val view = android.view.LayoutInflater.from(parent.context)
            .inflate(R.layout.item_leaderboard, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val entry = entries[position]
        val medal = when (position) {
            0 -> "🥇"
            1 -> "🥈"
            2 -> "🥉"
            else -> "#${position + 1}"
        }
        holder.tvRank.text = medal
        holder.tvUsername.text = entry.username
        holder.tvScore.text = "%,d".format(entry.score)
    }

    override fun getItemCount() = entries.size

    fun updateData(newEntries: List<LeaderboardEntry>) {
        entries = newEntries
        notifyDataSetChanged()
    }
}