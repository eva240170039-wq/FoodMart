
package com.example.foodmart

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class OrderHistoryActivity : AppCompatActivity() {

    private lateinit var historyOrdersContainer: LinearLayout
    private lateinit var historyEmpty: LinearLayout
    private lateinit var historyProgress: ProgressBar
    private lateinit var navAdd: LinearLayout

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var ordersListener: ListenerRegistration? = null
    private var isAdmin = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_order_history)

        historyOrdersContainer = findViewById(R.id.historyOrdersContainer)
        historyEmpty = findViewById(R.id.historyEmpty)
        historyProgress = findViewById(R.id.historyProgress)

        navAdd = findViewById(R.id.navAdd)

        findViewById<View>(R.id.btnHistoryBack).setOnClickListener {
            finish()
        }

        val navHome = findViewById<LinearLayout>(R.id.navHome)
        val navOrders = findViewById<LinearLayout>(R.id.navOrders)
        val navProfile = findViewById<LinearLayout>(R.id.navProfile)

        val orange = android.graphics.Color.parseColor("#F57C00")
        val gray = android.graphics.Color.parseColor("#777777")

        // Navigasi Home
        findViewById<ImageView>(R.id.iconNavHome).setColorFilter(gray)
        findViewById<TextView>(R.id.textNavHome).setTextColor(gray)

        // Navigasi Tambah
        findViewById<ImageView>(R.id.iconNavAdd).setColorFilter(gray)
        findViewById<TextView>(R.id.textNavAdd).setTextColor(gray)

        // Navigasi Pesanan aktif
        findViewById<ImageView>(R.id.iconNavOrders).setColorFilter(orange)
        findViewById<TextView>(R.id.textNavOrders).setTextColor(orange)

        // Navigasi Profil
        findViewById<ImageView>(R.id.iconNavProfile).setColorFilter(gray)
        findViewById<TextView>(R.id.textNavProfile).setTextColor(gray)

        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
        }

        navAdd.setOnClickListener {
            if (isAdmin) {
                startActivity(Intent(this, AddProductActivity::class.java))
            } else {
                Toast.makeText(
                    this,
                    "Menu hanya tersedia untuk Admin",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        navOrders.setOnClickListener {
            // Sudah berada di halaman Pesanan
        }

        navProfile.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        loadOrderHistory()
    }

    private fun loadOrderHistory() {
        val userId = auth.currentUser?.uid

        if (userId == null) {
            Toast.makeText(
                this,
                "Silakan login terlebih dahulu",
                Toast.LENGTH_SHORT
            ).show()
            finish()
            return
        }

        historyProgress.visibility = View.VISIBLE
        historyEmpty.visibility = View.GONE
        historyOrdersContainer.removeAllViews()

        // Periksa role akun
        db.collection("users")
            .document(userId)
            .get()
            .addOnSuccessListener { userDocument ->

                val role = (userDocument.getString("role") ?: "user")
                    .lowercase()

                isAdmin = role == "admin"

                // Menu Tambah hanya ditampilkan untuk Admin
                navAdd.visibility = if (isAdmin) {
                    View.VISIBLE
                } else {
                    View.GONE
                }

                // Admin mengambil semua pesanan
                // User hanya mengambil pesanan miliknya
                val orderQuery = if (isAdmin) {
                    db.collection("orders")
                } else {
                    db.collection("orders")
                        .whereEqualTo("userId", userId)
                }

                // Listener realtime agar status selalu diperbarui
                ordersListener?.remove()

                ordersListener = orderQuery.addSnapshotListener { documents, error ->

                    if (error != null) {
                        historyProgress.visibility = View.GONE

                        Toast.makeText(
                            this,
                            "Gagal memuat pesanan: ${error.message}",
                            Toast.LENGTH_LONG
                        ).show()
                        return@addSnapshotListener
                    }

                    if (documents == null) return@addSnapshotListener

                    historyProgress.visibility = View.GONE
                    historyOrdersContainer.removeAllViews()

                    if (documents.isEmpty) {
                        historyEmpty.visibility = View.VISIBLE
                        return@addSnapshotListener
                    }

                    historyEmpty.visibility = View.GONE

                    // Pesanan terbaru ditampilkan paling atas
                    val sortedOrders = documents.documents.sortedByDescending {
                        it.getTimestamp("createdAt")?.toDate()?.time ?: 0L
                    }

                    for (document in sortedOrders) {
                        val orderId = document.id
                        val total = document.getLong("total") ?: 0L
                        val status = document.getString("status")
                            ?: "Menunggu diproses"
                        val receiverName = document.getString("receiverName") ?: "-"
                        val items = document.get("items")
                                as? List<Map<String, Any>> ?: emptyList()

                        addOrderCard(
                            orderId,
                            receiverName,
                            total,
                            status,
                            items.size
                        )
                    }
                }
            }
            .addOnFailureListener { error ->
                historyProgress.visibility = View.GONE

                Toast.makeText(
                    this,
                    "Gagal memeriksa akun: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun addOrderCard(
        orderId: String,
        receiverName: String,
        total: Long,
        status: String,
        itemCount: Int
    ) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
            setBackgroundColor(android.graphics.Color.WHITE)
        }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.bottomMargin = 16

        val orderTitle = TextView(this).apply {
            text = "Pesanan #${orderId.takeLast(8)}"
            textSize = 17f
            setTextColor(android.graphics.Color.rgb(245, 124, 0))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        val receiver = TextView(this).apply {
            text = "Penerima: $receiverName"
            textSize = 14f
            setTextColor(android.graphics.Color.DKGRAY)
            setPadding(0, 12, 0, 0)
        }

        val itemText = TextView(this).apply {
            text = "Jumlah jenis produk: $itemCount"
            textSize = 14f
            setTextColor(android.graphics.Color.DKGRAY)
            setPadding(0, 8, 0, 0)
        }

        val totalText = TextView(this).apply {
            text = "Total: Rp ${
                String.format("%,d", total).replace(',', '.')
            }"
            textSize = 16f
            setTextColor(android.graphics.Color.rgb(245, 124, 0))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 12, 0, 0)
        }

        val statusText = TextView(this).apply {
            text = "Status: $status"
            textSize = 14f
            setPadding(0, 12, 0, 0)

            setTextColor(
                when (status) {
                    "Selesai" ->
                        android.graphics.Color.rgb(46, 125, 50)

                    "Dibatalkan" ->
                        android.graphics.Color.rgb(198, 40, 40)

                    "Diproses" ->
                        android.graphics.Color.rgb(25, 118, 210)

                    else ->
                        android.graphics.Color.rgb(245, 124, 0)
                }
            )
        }

        card.addView(orderTitle)
        card.addView(receiver)
        card.addView(itemText)
        card.addView(totalText)
        card.addView(statusText)

        // Klik kartu membuka Detail Pesanan
        card.setOnClickListener {
            val intent = Intent(
                this,
                OrderDetailActivity::class.java
            )
            intent.putExtra("orderId", orderId)
            startActivity(intent)
        }

        historyOrdersContainer.addView(card, params)
    }

    override fun onDestroy() {
        ordersListener?.remove()
        ordersListener = null
        super.onDestroy()
    }
}
