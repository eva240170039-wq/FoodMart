package com.example.foodmart

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class OrderDetailActivity : AppCompatActivity() {

    private lateinit var progress: ProgressBar
    private lateinit var content: LinearLayout
    private lateinit var itemsContainer: LinearLayout

    private lateinit var tvOrderId: TextView
    private lateinit var tvOrderDate: TextView
    private lateinit var tvStatus: TextView
    private lateinit var tvReceiverName: TextView
    private lateinit var tvReceiverPhone: TextView
    private lateinit var tvReceiverAddress: TextView
    private lateinit var tvSubtotal: TextView
    private lateinit var tvShipping: TextView
    private lateinit var tvTotal: TextView

    private lateinit var adminStatusContainer: LinearLayout
    private lateinit var spOrderStatus: Spinner
    private lateinit var btnSaveOrderStatus: Button
    private lateinit var btnCancelOrder: Button

    private val orderStatuses = arrayOf(
        "Menunggu diproses",
        "Diproses",
        "Selesai",
        "Dibatalkan"
    )

    private var currentOrderId: String = ""
    private var currentStatus: String = "Menunggu diproses"
    private var currentOwnerId: String = ""
    private var isAdmin = false

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_order_detail)

        progress = findViewById(R.id.detailOrderProgress)
        content = findViewById(R.id.detailOrderContent)
        itemsContainer = findViewById(R.id.detailOrderItemsContainer)

        tvOrderId = findViewById(R.id.tvDetailOrderId)
        tvOrderDate = findViewById(R.id.tvDetailOrderDate)
        tvStatus = findViewById(R.id.tvDetailOrderStatus)
        tvReceiverName = findViewById(R.id.tvDetailReceiverName)
        tvReceiverPhone = findViewById(R.id.tvDetailReceiverPhone)
        tvReceiverAddress = findViewById(R.id.tvDetailReceiverAddress)
        tvSubtotal = findViewById(R.id.tvDetailOrderSubtotal)
        tvShipping = findViewById(R.id.tvDetailOrderShipping)
        tvTotal = findViewById(R.id.tvDetailOrderTotal)

        adminStatusContainer = findViewById(R.id.adminStatusContainer)
        spOrderStatus = findViewById(R.id.spOrderStatus)
        btnSaveOrderStatus = findViewById(R.id.btnSaveOrderStatus)

        val statusAdapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            orderStatuses
        )

        statusAdapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        spOrderStatus.adapter = statusAdapter

        // Tombol pembatalan User
        btnCancelOrder = Button(this).apply {
            text = "Batalkan Pesanan"
            textSize = 15f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(211, 47, 47))
            visibility = View.GONE
            setPadding(20, 16, 20, 16)
        }

        val cancelButtonParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        cancelButtonParams.setMargins(20, 24, 20, 24)
        content.addView(btnCancelOrder, cancelButtonParams)

        btnCancelOrder.setOnClickListener {
            showCancelConfirmation()
        }

        findViewById<Button>(R.id.btnDetailOrderBack)
            .setOnClickListener {
                finish()
            }

        btnSaveOrderStatus.setOnClickListener {
            saveOrderStatus()
        }

        loadOrderDetail()
    }

    // =========================
    // MEMUAT DETAIL PESANAN
    // =========================

    private fun loadOrderDetail() {
        val orderId = intent.getStringExtra("orderId")

        if (orderId.isNullOrBlank()) {
            Toast.makeText(
                this,
                "ID pesanan tidak ditemukan",
                Toast.LENGTH_SHORT
            ).show()
            finish()
            return
        }

        currentOrderId = orderId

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

        progress.visibility = View.VISIBLE
        content.visibility = View.GONE

        db.collection("users")
            .document(userId)
            .get()
            .addOnSuccessListener { userDocument ->

                val role = userDocument.getString("role") ?: "user"
                isAdmin = role == "admin"

                db.collection("orders")
                    .document(orderId)
                    .get()
                    .addOnSuccessListener { document ->

                        progress.visibility = View.GONE

                        if (!document.exists()) {
                            Toast.makeText(
                                this,
                                "Pesanan tidak ditemukan",
                                Toast.LENGTH_SHORT
                            ).show()
                            finish()
                            return@addOnSuccessListener
                        }

                        val ownerId =
                            document.getString("userId") ?: ""

                        if (!isAdmin && ownerId != userId) {
                            Toast.makeText(
                                this,
                                "Kamu tidak memiliki akses ke pesanan ini",
                                Toast.LENGTH_SHORT
                            ).show()
                            finish()
                            return@addOnSuccessListener
                        }

                        currentOwnerId = ownerId

                        val receiverName =
                            document.getString("receiverName") ?: "-"

                        val receiverPhone =
                            document.getString("receiverPhone") ?: "-"

                        val receiverAddress =
                            document.getString("receiverAddress") ?: "-"

                        val status =
                            document.getString("status")
                                ?: "Menunggu diproses"

                        val subtotal =
                            document.getLong("subtotal") ?: 0L

                        val shipping =
                            document.getLong("shipping") ?: 0L

                        val total =
                            document.getLong("total") ?: 0L

                        val createdAt =
                            document.getTimestamp("createdAt")

                        val items =
                            document.get("items")
                                    as? List<Map<String, Any>>
                                ?: emptyList()

                        displayOrder(
                            orderId,
                            receiverName,
                            receiverPhone,
                            receiverAddress,
                            status,
                            subtotal,
                            shipping,
                            total,
                            createdAt,
                            items
                        )
                    }
                    .addOnFailureListener { error ->
                        progress.visibility = View.GONE

                        Toast.makeText(
                            this,
                            "Gagal memuat detail pesanan: ${error.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
            }
            .addOnFailureListener { error ->
                progress.visibility = View.GONE

                Toast.makeText(
                    this,
                    "Gagal memeriksa akun: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // =========================
    // MENAMPILKAN PESANAN
    // =========================

    private fun displayOrder(
        orderId: String,
        receiverName: String,
        receiverPhone: String,
        receiverAddress: String,
        status: String,
        subtotal: Long,
        shipping: Long,
        total: Long,
        createdAt: Timestamp?,
        items: List<Map<String, Any>>
    ) {
        content.visibility = View.VISIBLE

        currentStatus = status

        tvOrderId.text = "Pesanan #$orderId"
        tvOrderDate.text = "Tanggal: ${formatDate(createdAt)}"

        tvStatus.text = "Status: $status"
        updateStatusColor(status)

        if (isAdmin) {
            adminStatusContainer.visibility = View.VISIBLE

            val selectedIndex = orderStatuses.indexOf(status)

            spOrderStatus.setSelection(
                if (selectedIndex >= 0) selectedIndex else 0
            )
        } else {
            adminStatusContainer.visibility = View.GONE
        }

        updateCancelButtonVisibility()

        tvReceiverName.text = "Nama: $receiverName"
        tvReceiverPhone.text = "Nomor HP: $receiverPhone"
        tvReceiverAddress.text = "Alamat: $receiverAddress"

        itemsContainer.removeAllViews()

        if (items.isEmpty()) {
            val emptyText = TextView(this).apply {
                text = "Tidak ada detail produk."
                textSize = 14f
                setTextColor(Color.GRAY)
            }

            itemsContainer.addView(emptyText)
        } else {
            for (item in items) {
                addProductItem(item)
            }
        }

        tvSubtotal.text = "Subtotal: ${formatRupiah(subtotal)}"
        tvShipping.text = "Ongkir: ${formatRupiah(shipping)}"
        tvTotal.text = "Total Pembayaran: ${formatRupiah(total)}"
    }

    // =========================
    // TOMBOL BATAL USER
    // =========================

    private fun updateCancelButtonVisibility() {
        if (!isAdmin && currentStatus == "Menunggu diproses") {
            btnCancelOrder.visibility = View.VISIBLE
            btnCancelOrder.isEnabled = true
            btnCancelOrder.text = "Batalkan Pesanan"
        } else {
            btnCancelOrder.visibility = View.GONE
        }
    }

    // =========================
    // KONFIRMASI PEMBATALAN
    // =========================

    private fun showCancelConfirmation() {
        if (isAdmin) return

        if (currentStatus != "Menunggu diproses") {
            Toast.makeText(
                this,
                "Pesanan tidak dapat dibatalkan pada status ini",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Batalkan Pesanan?")
            .setMessage(
                "Pesanan akan dibatalkan dan stok produk dikembalikan. " +
                        "Apakah kamu yakin?"
            )
            .setNegativeButton("Tidak") { dialog, _ ->
                dialog.dismiss()
            }
            .setPositiveButton("Ya, Batalkan") { _, _ ->
                cancelOrder()
            }
            .show()
    }

    // =========================
    // MEMBACA PRODUK DALAM PESANAN
    // =========================

    private fun getProductQuantities(
        items: List<Map<String, Any>>
    ): Map<String, Long> {

        val quantities = mutableMapOf<String, Long>()

        for (item in items) {
            val productId = item["productId"]?.toString()
                ?: throw Exception(
                    "ID produk tidak ditemukan dalam detail pesanan"
                )

            val quantity = (item["quantity"] as? Number)?.toLong()
                ?: throw Exception(
                    "Jumlah produk tidak valid"
                )

            if (productId.isBlank() || quantity <= 0L) {
                throw Exception("Detail produk pesanan tidak valid")
            }

            quantities[productId] =
                (quantities[productId] ?: 0L) + quantity
        }

        if (quantities.isEmpty()) {
            throw Exception("Pesanan tidak memiliki produk")
        }

        return quantities
    }

    // =========================
    // RESTORE STOCK DAN KURANGI SOLD
    // =========================

    private fun restoreProducts(
        transaction: Transaction,
        productQuantities: Map<String, Long>
    ) {
        val productRefs = productQuantities.keys.map { productId ->
            db.collection("products").document(productId)
        }

        // Semua pembacaan harus selesai sebelum transaksi menulis.
        val productSnapshots = productRefs.map { ref ->
            transaction.get(ref)
        }

        for (i in productSnapshots.indices) {
            val snapshot = productSnapshots[i]
            val productRef = productRefs[i]
            val quantity = productQuantities[productRef.id] ?: 0L

            if (!snapshot.exists()) {
                throw Exception(
                    "Produk ${productRef.id} tidak ditemukan. Pembatalan gagal."
                )
            }

            val stock = snapshot.getLong("stock")
                ?: throw Exception("Data stock produk tidak valid")

            val sold = snapshot.getLong("sold")
                ?: throw Exception("Data sold produk tidak valid")

            if (sold < quantity) {
                throw Exception(
                    "Data penjualan ${snapshot.getString("name")} tidak valid. " +
                            "Stok tidak dapat dikembalikan."
                )
            }

            // Kembalikan stok dan kurangi sold.
            transaction.update(
                productRef,
                "stock", stock + quantity,
                "sold", sold - quantity
            )
        }
    }

    // =========================
    // PROSES BATAL USER
    // =========================

    private fun cancelOrder() {
        val userId = auth.currentUser?.uid

        if (userId == null) {
            Toast.makeText(
                this,
                "Silakan login kembali",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (isAdmin) {
            Toast.makeText(
                this,
                "Admin tidak dapat membatalkan melalui menu User",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        btnCancelOrder.isEnabled = false
        btnCancelOrder.text = "Mengembalikan stok..."

        val orderRef = db.collection("orders")
            .document(currentOrderId)

        db.runTransaction { transaction ->

            // Baca pesanan
            val orderSnapshot = transaction.get(orderRef)

            if (!orderSnapshot.exists()) {
                throw Exception("Pesanan tidak ditemukan")
            }

            val ownerId = orderSnapshot.getString("userId") ?: ""
            val status = orderSnapshot.getString("status")
                ?: "Menunggu diproses"

            if (ownerId != userId) {
                throw Exception("Kamu bukan pemilik pesanan ini")
            }

            if (status != "Menunggu diproses") {
                throw Exception(
                    "Pesanan sudah berubah status dan tidak dapat dibatalkan"
                )
            }

            val items = orderSnapshot.get("items")
                    as? List<Map<String, Any>>
                ?: throw Exception("Detail produk pesanan tidak ditemukan")

            val quantities = getProductQuantities(items)

            // Restore stok semua produk
            restoreProducts(transaction, quantities)

            // Ubah status pesanan dalam transaksi yang sama
            transaction.update(
                orderRef,
                "status",
                "Dibatalkan"
            )

            null
        }
            .addOnSuccessListener {
                currentStatus = "Dibatalkan"

                tvStatus.text = "Status: Dibatalkan"
                updateStatusColor("Dibatalkan")
                updateCancelButtonVisibility()

                Toast.makeText(
                    this,
                    "Pesanan dibatalkan. Stok berhasil dikembalikan.",
                    Toast.LENGTH_LONG
                ).show()
            }
            .addOnFailureListener { error ->
                btnCancelOrder.isEnabled = true
                btnCancelOrder.text = "Batalkan Pesanan"

                Toast.makeText(
                    this,
                    "Gagal membatalkan pesanan: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // =========================
    // WARNA STATUS
    // =========================

    private fun updateStatusColor(status: String) {
        when (status) {
            "Selesai" -> {
                tvStatus.setBackgroundColor(Color.rgb(232, 245, 233))
                tvStatus.setTextColor(Color.rgb(46, 125, 50))
            }

            "Dibatalkan" -> {
                tvStatus.setBackgroundColor(Color.rgb(255, 235, 238))
                tvStatus.setTextColor(Color.rgb(198, 40, 40))
            }

            "Diproses" -> {
                tvStatus.setBackgroundColor(Color.rgb(232, 240, 254))
                tvStatus.setTextColor(Color.rgb(21, 101, 192))
            }

            else -> {
                tvStatus.setBackgroundColor(Color.rgb(255, 243, 224))
                tvStatus.setTextColor(Color.rgb(230, 126, 0))
            }
        }
    }

    // =========================
    // SIMPAN STATUS ADMIN
    // =========================

    private fun saveOrderStatus() {
        if (!isAdmin) {
            Toast.makeText(
                this,
                "Hanya Admin yang dapat mengubah status pesanan",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val newStatus = spOrderStatus.selectedItem?.toString()
            ?: return

        if (newStatus == currentStatus) {
            Toast.makeText(
                this,
                "Status pesanan tidak berubah",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (currentStatus == "Dibatalkan") {
            Toast.makeText(
                this,
                "Pesanan yang sudah dibatalkan tidak dapat diubah kembali",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (newStatus == "Dibatalkan" && currentStatus == "Selesai") {
            Toast.makeText(
                this,
                "Pesanan yang sudah selesai tidak dapat dibatalkan",
                Toast.LENGTH_LONG
            ).show()
            spOrderStatus.setSelection(orderStatuses.indexOf(currentStatus))
            return
        }

        btnSaveOrderStatus.isEnabled = false
        btnSaveOrderStatus.text = "Menyimpan..."

        val orderRef = db.collection("orders")
            .document(currentOrderId)

        db.runTransaction { transaction ->

            val orderSnapshot = transaction.get(orderRef)

            if (!orderSnapshot.exists()) {
                throw Exception("Pesanan tidak ditemukan")
            }

            val oldStatus = orderSnapshot.getString("status")
                ?: "Menunggu diproses"

            if (oldStatus == "Dibatalkan") {
                throw Exception(
                    "Pesanan sudah dibatalkan dan tidak dapat diubah kembali"
                )
            }

            if (oldStatus != currentStatus) {
                throw Exception(
                    "Status pesanan telah berubah. Muat ulang detail pesanan."
                )
            }

            if (newStatus == "Dibatalkan") {

                if (oldStatus == "Selesai") {
                    throw Exception(
                        "Pesanan selesai tidak dapat dibatalkan"
                    )
                }

                val items = orderSnapshot.get("items")
                        as? List<Map<String, Any>>
                    ?: throw Exception("Detail produk pesanan tidak ditemukan")

                val quantities = getProductQuantities(items)

                // Restore stok dan kurangi sold
                restoreProducts(transaction, quantities)
            }

            // Update status pesanan
            transaction.update(
                orderRef,
                "status",
                newStatus
            )

            null
        }
            .addOnSuccessListener {
                currentStatus = newStatus

                tvStatus.text = "Status: $newStatus"
                updateStatusColor(newStatus)
                updateCancelButtonVisibility()

                btnSaveOrderStatus.isEnabled = true
                btnSaveOrderStatus.text = "Simpan Status"

                Toast.makeText(
                    this,
                    if (newStatus == "Dibatalkan") {
                        "Pesanan dibatalkan. Stok berhasil dikembalikan."
                    } else {
                        "Status pesanan berhasil diperbarui"
                    },
                    Toast.LENGTH_LONG
                ).show()
            }
            .addOnFailureListener { error ->
                btnSaveOrderStatus.isEnabled = true
                btnSaveOrderStatus.text = "Simpan Status"

                // Kembalikan spinner ke status sebelumnya
                spOrderStatus.setSelection(
                    orderStatuses.indexOf(currentStatus)
                        .coerceAtLeast(0)
                )

                Toast.makeText(
                    this,
                    "Gagal mengubah status: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // =========================
    // ITEM PRODUK
    // =========================

    private fun addProductItem(item: Map<String, Any>) {
        val name = item["name"]?.toString() ?: "Produk"
        val price = (item["price"] as? Number)?.toLong() ?: 0L
        val quantity = (item["quantity"] as? Number)?.toInt() ?: 0
        val subtotal = (item["subtotal"] as? Number)?.toLong()
            ?: (price * quantity)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 20)
            setBackgroundColor(Color.WHITE)
        }

        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )

        params.bottomMargin = 12

        val productName = TextView(this).apply {
            text = name
            textSize = 16f
            setTextColor(Color.rgb(51, 51, 51))
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        val productPrice = TextView(this).apply {
            text = "Harga: ${formatRupiah(price)}"
            textSize = 14f
            setTextColor(Color.GRAY)
            setPadding(0, 8, 0, 0)
        }

        val productQuantity = TextView(this).apply {
            text = "Jumlah: $quantity"
            textSize = 14f
            setTextColor(Color.GRAY)
            setPadding(0, 6, 0, 0)
        }

        val productSubtotal = TextView(this).apply {
            text = "Total produk: ${formatRupiah(subtotal)}"
            textSize = 14f
            setTextColor(Color.rgb(245, 124, 0))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 8, 0, 0)
        }

        card.addView(productName)
        card.addView(productPrice)
        card.addView(productQuantity)
        card.addView(productSubtotal)

        itemsContainer.addView(card, params)
    }

    // =========================
    // FORMAT RUPIAH
    // =========================

    private fun formatRupiah(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(
            Locale("id", "ID")
        )

        return "Rp ${formatter.format(amount)}"
    }

    // =========================
    // FORMAT TANGGAL
    // =========================

    private fun formatDate(timestamp: Timestamp?): String {
        if (timestamp == null) {
            return "Tanggal tidak tersedia"
        }

        val date: Date = timestamp.toDate()

        val formatter = SimpleDateFormat(
            "dd MMMM yyyy, HH:mm",
            Locale("id", "ID")
        )

        return formatter.format(date) + " WIB"
    }
}
