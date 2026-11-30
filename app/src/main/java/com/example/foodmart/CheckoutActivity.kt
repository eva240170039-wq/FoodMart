
package com.example.foodmart

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.text.NumberFormat
import java.util.Locale

class CheckoutActivity : AppCompatActivity() {

    private lateinit var etReceiverName: EditText
    private lateinit var etReceiverPhone: EditText
    private lateinit var etReceiverAddress: EditText

    private lateinit var tvCheckoutItems: TextView
    private lateinit var tvCheckoutSubtotal: TextView
    private lateinit var tvCheckoutShipping: TextView
    private lateinit var tvCheckoutTotal: TextView

    private lateinit var btnBackCheckout: Button
    private lateinit var btnPlaceOrder: Button

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    // UID akun Admin penerima notifikasi pesanan masuk
    private val adminUid = "eMOlvq0OzbY69PxWD9wOz8Yi1As1"

    // Mode checkout
    private var isDirectCheckout = false
    private var directProduct: Product? = null
    private var directQuantity = 1

    private val rupiahFormat =
        NumberFormat.getCurrencyInstance(Locale("id", "ID"))

    private val notificationPermissionLauncher =
        registerForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (!granted) {
                Toast.makeText(
                    this,
                    "Izin notifikasi belum diberikan",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_checkout)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        loadDirectCheckoutData()

        NotificationHelper.createNotificationChannel(this)
        requestNotificationPermission()

        initViews()
        setupButtons()
        displayOrderSummary()
    }

    // Mengambil data produk jika Checkout berasal dari Beli Langsung
    private fun loadDirectCheckoutData() {
        isDirectCheckout = intent.getBooleanExtra("directCheckout", false)

        if (!isDirectCheckout) {
            return
        }

        directQuantity = intent.getIntExtra("directQuantity", 1)
            .coerceAtLeast(1)

        directProduct = Product(
            id = intent.getStringExtra("directProductId") ?: "",
            name = intent.getStringExtra("directProductName") ?: "",
            category = intent.getStringExtra("directProductCategory") ?: "",
            description = intent.getStringExtra("directProductDescription") ?: "",
            price = intent.getLongExtra("directProductPrice", 0L),
            imageUrl = intent.getStringExtra("directProductImageUrl") ?: "",
            initialStock = intent.getIntExtra("directProductStock", 0),
            sold = 0,
            stock = intent.getIntExtra("directProductStock", 0)
        )
    }

    // Beli Langsung = satu produk dari Detail Produk
    // Keranjang = isi CartManager
    private fun getCheckoutItems(): List<CartItem> {
        if (isDirectCheckout) {
            val product = directProduct ?: return emptyList()

            return listOf(
                CartItem(
                    product = product,
                    quantity = directQuantity
                )
            )
        }

        return CartManager.getItems()
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }
        }
    }

    private fun showOrderNotification(orderId: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                return
            }
        }

        NotificationHelper.showNotification(
            this,
            "Pesanan Berhasil Dibuat! 🛒",
            "Pesanan kamu berhasil disimpan. ID: $orderId"
        )
    }

    // Simpan notifikasi User dan Admin secara terpisah.
    // Kegagalan salah satu tidak membatalkan notifikasi yang lainnya.
    private fun saveOrderNotifications(
        userId: String,
        orderId: String,
        receiverName: String
    ) {
        val userNotification = hashMapOf<String, Any>(
            "userId" to userId,
            "title" to "Pesanan Berhasil Dibuat! 🛒",
            "message" to "Pesanan kamu berhasil dibuat dan sedang menunggu diproses. ID: $orderId",
            "type" to "order",
            "orderId" to orderId,
            "isRead" to false,
            "createdAt" to FieldValue.serverTimestamp()
        )

        val adminNotification = hashMapOf<String, Any>(
            "userId" to adminUid,
            "title" to "Pesanan Baru Masuk! 🛍️",
            "message" to "Pesanan baru dari $receiverName. ID: $orderId",
            "type" to "admin_order",
            "orderId" to orderId,
            "isRead" to false,
            "createdAt" to FieldValue.serverTimestamp()
        )

        var completedWrites = 0
        var failedWrites = 0

        fun finishAfterBothWrites() {
            completedWrites++

            if (completedWrites == 2) {
                if (failedWrites == 0) {
                    Toast.makeText(
                        this,
                        "Notifikasi User dan Admin berhasil dikirim",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(
                        this,
                        "Pesanan tersimpan. Sebagian notifikasi gagal dikirim.",
                        Toast.LENGTH_LONG
                    ).show()
                }

                finish()
            }
        }

        db.collection("notifications")
            .add(userNotification)
            .addOnSuccessListener {
                finishAfterBothWrites()
            }
            .addOnFailureListener { error ->
                failedWrites++
                finishAfterBothWrites()

                Toast.makeText(
                    this,
                    "Notifikasi User gagal: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }

        db.collection("notifications")
            .add(adminNotification)
            .addOnSuccessListener {
                finishAfterBothWrites()
            }
            .addOnFailureListener { error ->
                failedWrites++
                finishAfterBothWrites()

                Toast.makeText(
                    this,
                    "Notifikasi Admin gagal: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    private fun initViews() {
        etReceiverName = findViewById(R.id.etReceiverName)
        etReceiverPhone = findViewById(R.id.etReceiverPhone)
        etReceiverAddress = findViewById(R.id.etReceiverAddress)

        tvCheckoutItems = findViewById(R.id.tvCheckoutItems)
        tvCheckoutSubtotal = findViewById(R.id.tvCheckoutSubtotal)
        tvCheckoutShipping = findViewById(R.id.tvCheckoutShipping)
        tvCheckoutTotal = findViewById(R.id.tvCheckoutTotal)

        btnBackCheckout = findViewById(R.id.btnBackCheckout)
        btnPlaceOrder = findViewById(R.id.btnPlaceOrder)
    }

    private fun displayOrderSummary() {
        val items = getCheckoutItems()

        val itemDetails = items.map { item ->
            "${item.product.name}  x${item.quantity}  =  " +
                    rupiahFormat.format(
                        item.product.price * item.quantity
                    )
        }

        tvCheckoutItems.text = if (itemDetails.isEmpty()) {
            "Keranjang masih kosong"
        } else {
            itemDetails.joinToString("\n\n")
        }

        val subtotal = items.sumOf {
            it.product.price * it.quantity
        }

        val shipping = 0L
        val total = subtotal + shipping

        tvCheckoutSubtotal.text = rupiahFormat.format(subtotal)
        tvCheckoutShipping.text = rupiahFormat.format(shipping)
        tvCheckoutTotal.text = rupiahFormat.format(total)

        btnPlaceOrder.isEnabled = items.isNotEmpty()
    }

    private fun setupButtons() {
        btnBackCheckout.setOnClickListener {
            finish()
        }

        btnPlaceOrder.setOnClickListener {
            validateOrderForm()
        }
    }

    private fun validateOrderForm() {
        val name = etReceiverName.text.toString().trim()
        val phone = etReceiverPhone.text.toString().trim()
        val address = etReceiverAddress.text.toString().trim()

        if (getCheckoutItems().isEmpty()) {
            Toast.makeText(
                this,
                "Tidak ada produk untuk dipesan",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (name.isEmpty()) {
            etReceiverName.error = "Nama penerima wajib diisi"
            etReceiverName.requestFocus()
            return
        }

        if (phone.isEmpty()) {
            etReceiverPhone.error = "Nomor HP wajib diisi"
            etReceiverPhone.requestFocus()
            return
        }

        if (phone.length < 10) {
            etReceiverPhone.error = "Nomor HP tidak valid"
            etReceiverPhone.requestFocus()
            return
        }

        if (address.isEmpty()) {
            etReceiverAddress.error = "Alamat pengiriman wajib diisi"
            etReceiverAddress.requestFocus()
            return
        }

        val user = auth.currentUser

        if (user == null) {
            Toast.makeText(
                this,
                "Silakan login terlebih dahulu",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        saveOrder(
            userId = user.uid,
            receiverName = name,
            receiverPhone = phone,
            receiverAddress = address
        )
    }

    private fun saveOrder(
        userId: String,
        receiverName: String,
        receiverPhone: String,
        receiverAddress: String
    ) {
        val checkoutItems = getCheckoutItems().toList()

        if (checkoutItems.isEmpty()) {
            Toast.makeText(
                this,
                "Tidak ada produk untuk dipesan",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        btnPlaceOrder.isEnabled = false
        btnPlaceOrder.text = "Memproses Pesanan..."

        val orderRef = db.collection("orders").document()

        // Kelompokkan item berdasarkan productId
        val groupedItems = checkoutItems.groupBy {
            it.product.id
        }

        val productRefs = groupedItems.keys.associateWith { productId ->
            db.collection("products").document(productId)
        }

        val shipping = 0L

        db.runTransaction { transaction ->

            // Baca semua produk terlebih dahulu
            val productSnapshots = productRefs.mapValues { (_, ref) ->
                transaction.get(ref)
            }

            // Validasi stok semua produk
            for ((productId, groupedCheckoutItems) in groupedItems) {
                val snapshot = productSnapshots[productId]
                    ?: throw Exception("Data produk tidak ditemukan")

                if (!snapshot.exists()) {
                    throw Exception(
                        "Produk ${groupedCheckoutItems.first().product.name} tidak ditemukan"
                    )
                }

                val stock = snapshot.getLong("stock")
                    ?: throw Exception(
                        "Data stok produk ${groupedCheckoutItems.first().product.name} tidak valid"
                    )

                val requestedQuantity = groupedCheckoutItems.sumOf {
                    it.quantity.toLong()
                }

                if (requestedQuantity <= 0L) {
                    throw Exception("Jumlah produk tidak valid")
                }

                if (stock < requestedQuantity) {
                    throw Exception(
                        "Stok ${groupedCheckoutItems.first().product.name} tidak mencukupi. " +
                                "Stok tersedia: $stock"
                    )
                }
            }

            // Susun item pesanan berdasarkan data produk terbaru
            val orderItems = mutableListOf<Map<String, Any>>()
            var actualSubtotal = 0L

            for (checkoutItem in checkoutItems) {
                val productId = checkoutItem.product.id

                val snapshot = productSnapshots[productId]
                    ?: throw Exception("Produk tidak ditemukan")

                val currentPrice = snapshot.getLong("price")
                    ?: throw Exception("Harga produk tidak valid")

                val currentName = snapshot.getString("name")
                    ?: checkoutItem.product.name

                val currentCategory = snapshot.getString("category")
                    ?: checkoutItem.product.category

                val currentImageUrl = snapshot.getString("imageUrl")
                    ?: checkoutItem.product.imageUrl

                val quantity = checkoutItem.quantity.toLong()
                val itemSubtotal = currentPrice * quantity

                actualSubtotal += itemSubtotal

                val itemData = hashMapOf<String, Any>(
                    "productId" to productId,
                    "name" to currentName,
                    "category" to currentCategory,
                    "price" to currentPrice,
                    "quantity" to quantity,
                    "subtotal" to itemSubtotal,
                    "imageUrl" to currentImageUrl
                )

                orderItems.add(itemData)
            }

            val total = actualSubtotal + shipping

            // Kurangi stok dan tambahkan sold
            for ((productId, groupedCheckoutItems) in groupedItems) {
                val ref = productRefs[productId]
                    ?: throw Exception("Referensi produk tidak ditemukan")

                val snapshot = productSnapshots[productId]
                    ?: throw Exception("Produk tidak ditemukan")

                val oldStock = snapshot.getLong("stock")
                    ?: throw Exception("Stok produk tidak valid")

                val oldSold = snapshot.getLong("sold") ?: 0L

                val quantity = groupedCheckoutItems.sumOf {
                    it.quantity.toLong()
                }

                val newStock = oldStock - quantity
                val newSold = oldSold + quantity

                transaction.update(
                    ref,
                    "stock", newStock,
                    "sold", newSold
                )
            }

            // Simpan pesanan
            val orderData = hashMapOf<String, Any>(
                "orderId" to orderRef.id,
                "userId" to userId,
                "receiverName" to receiverName,
                "receiverPhone" to receiverPhone,
                "receiverAddress" to receiverAddress,
                "items" to orderItems,
                "subtotal" to actualSubtotal,
                "shipping" to shipping,
                "total" to total,
                "status" to "Menunggu diproses",
                "createdAt" to FieldValue.serverTimestamp()
            )

            transaction.set(orderRef, orderData)

            orderRef.id
        }
            .addOnSuccessListener { orderId ->

                // Hanya kosongkan CartManager jika checkout dari keranjang
                if (!isDirectCheckout) {
                    CartManager.clearCart()
                }

                Toast.makeText(
                    this,
                    "Pesanan berhasil dibuat!\nID: $orderId",
                    Toast.LENGTH_LONG
                ).show()

                // Notifikasi HP User
                showOrderNotification(orderId)

                // Simpan notifikasi Firestore untuk User dan Admin
                saveOrderNotifications(
                    userId = userId,
                    orderId = orderId,
                    receiverName = receiverName
                )
            }
            .addOnFailureListener { error ->

                btnPlaceOrder.isEnabled = getCheckoutItems().isNotEmpty()
                btnPlaceOrder.text = "Buat Pesanan"

                Toast.makeText(
                    this,
                    error.message ?: "Gagal membuat pesanan",
                    Toast.LENGTH_LONG
                ).show()
            }
    }
}
