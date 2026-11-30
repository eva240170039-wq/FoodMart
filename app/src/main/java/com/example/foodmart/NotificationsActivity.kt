
package com.example.foodmart

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Locale

class NotificationsActivity : AppCompatActivity() {

    private lateinit var btnBack: Button
    private lateinit var progress: ProgressBar
    private lateinit var emptyText: TextView
    private lateinit var container: LinearLayout

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private val dateFormat = SimpleDateFormat(
        "dd MMM yyyy, HH:mm",
        Locale("id", "ID")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_notifications)

        btnBack = findViewById(R.id.btnNotificationsBack)
        progress = findViewById(R.id.notificationsProgress)
        emptyText = findViewById(R.id.notificationsEmpty)
        container = findViewById(R.id.notificationsContainer)

        btnBack.setOnClickListener {
            finish()
        }

        loadNotifications()
    }

    private fun loadNotifications() {
        val user = auth.currentUser

        if (user == null) {
            emptyText.text = "Silakan login terlebih dahulu"
            emptyText.visibility = View.VISIBLE
            return
        }

        progress.visibility = View.VISIBLE
        emptyText.visibility = View.GONE
        container.removeAllViews()

        db.collection("notifications")
            .whereEqualTo("userId", user.uid)
            .get()
            .addOnSuccessListener { result ->

                progress.visibility = View.GONE

                if (result.isEmpty) {
                    emptyText.text = "Belum ada notifikasi"
                    emptyText.visibility = View.VISIBLE
                    return@addOnSuccessListener
                }

                // Urutkan notifikasi terbaru di sisi aplikasi
                val sortedDocuments = result.documents.sortedByDescending {
                    it.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                }

                for (document in sortedDocuments) {

                    val title = document.getString("title")
                        ?: "Notifikasi FoodMart"

                    val message = document.getString("message")
                        ?: ""

                    val type = document.getString("type")
                        ?: "general"

                    val isRead = document.getBoolean("isRead")
                        ?: false

                    val timestamp = document.getTimestamp("createdAt")

                    val dateText = timestamp?.let {
                        dateFormat.format(it.toDate())
                    } ?: "Baru saja"

                    addNotificationCard(
                        document.id,
                        title,
                        message,
                        type,
                        isRead,
                        dateText
                    )
                }
            }
            .addOnFailureListener { error ->

                progress.visibility = View.GONE

                emptyText.text = "Gagal memuat notifikasi"
                emptyText.visibility = View.VISIBLE

                Toast.makeText(
                    this,
                    error.message ?: "Terjadi kesalahan",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun addNotificationCard(
        notificationId: String,
        title: String,
        message: String,
        type: String,
        isRead: Boolean,
        dateText: String
    ) {

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 18, 18, 18)

            setBackgroundColor(
                if (isRead) Color.WHITE
                else Color.rgb(255, 241, 226)
            )

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )

            params.bottomMargin = 12
            layoutParams = params
        }

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleView = TextView(this).apply {
            text = title
            textSize = 16f
            setTextColor(Color.rgb(50, 50, 50))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        titleRow.addView(
            titleView,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        if (!isRead) {
            val badge = TextView(this).apply {
                text = "BARU"
                textSize = 10f
                setTextColor(Color.WHITE)
                setPadding(10, 5, 10, 5)
                setBackgroundColor(Color.rgb(245, 124, 0))
            }

            titleRow.addView(badge)
        }

        card.addView(titleRow)

        val messageView = TextView(this).apply {
            text = message
            textSize = 14f
            setTextColor(Color.rgb(100, 100, 100))
            setPadding(0, 10, 0, 0)
        }

        card.addView(messageView)

        val dateView = TextView(this).apply {
            text = dateText
            textSize = 12f
            setTextColor(Color.rgb(140, 140, 140))
            setPadding(0, 12, 0, 0)
        }

        card.addView(dateView)

        card.setOnClickListener {
            if (!isRead) {
                markAsRead(notificationId, card)
            }
        }

        container.addView(card)
    }

    private fun markAsRead(
        notificationId: String,
        card: View
    ) {

        db.collection("notifications")
            .document(notificationId)
            .update("isRead", true)
            .addOnSuccessListener {

                card.setBackgroundColor(Color.WHITE)

                Toast.makeText(
                    this,
                    "Notifikasi ditandai sudah dibaca",
                    Toast.LENGTH_SHORT
                ).show()

                loadNotifications()
            }
            .addOnFailureListener {

                Toast.makeText(
                    this,
                    "Gagal memperbarui notifikasi",
                    Toast.LENGTH_SHORT
                ).show()
            }
    }
}
