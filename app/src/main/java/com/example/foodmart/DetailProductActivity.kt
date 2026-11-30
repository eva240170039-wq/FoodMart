
package com.example.foodmart

import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File
import java.text.NumberFormat
import java.util.Locale

class DetailProductActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private lateinit var auth: FirebaseAuth

    private lateinit var ivDetailProduct: ImageView
    private lateinit var tvDetailName: TextView
    private lateinit var tvDetailCategory: TextView
    private lateinit var tvDetailPrice: TextView
    private lateinit var tvDetailDescription: TextView
    private lateinit var tvDetailStock: TextView
    private lateinit var tvSelectedQuantity: TextView

    private lateinit var btnMinusQuantity: Button
    private lateinit var btnPlusQuantity: Button
    private lateinit var btnAddToCart: Button
    private lateinit var btnBuyNow: Button

    private var productId: String = ""
    private var availableStock: Int = 0
    private var selectedQuantity: Int = 1
    private var isAdmin: Boolean = false

    private var currentProduct: Product? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detail_product)

        window.statusBarColor = android.graphics.Color.rgb(255, 248, 240)

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            window.decorView.systemUiVisibility =
                window.decorView.systemUiVisibility or
                        View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        db = FirebaseFirestore.getInstance()
        auth = FirebaseAuth.getInstance()

        ivDetailProduct = findViewById(R.id.ivDetailProduct)
        tvDetailName = findViewById(R.id.tvDetailName)
        tvDetailCategory = findViewById(R.id.tvDetailCategory)
        tvDetailPrice = findViewById(R.id.tvDetailPrice)
        tvDetailDescription = findViewById(R.id.tvDetailDescription)
        tvDetailStock = findViewById(R.id.tvDetailStock)
        tvSelectedQuantity = findViewById(R.id.tvSelectedQuantity)

        btnMinusQuantity = findViewById(R.id.btnMinusQuantity)
        btnPlusQuantity = findViewById(R.id.btnPlusQuantity)
        btnAddToCart = findViewById(R.id.btnAddToCart)
        btnBuyNow = findViewById(R.id.btnBuyNow)

        val btnEdit = findViewById<Button>(R.id.btnEditFromDetail)
        val btnBack = findViewById<Button>(R.id.btnBackDetail)

        // Kunci tombol Edit sejak awal
        btnEdit.visibility = View.GONE
        btnEdit.isEnabled = false

        productId = intent.getStringExtra("productId") ?: ""

        if (productId.isBlank()) {
            Toast.makeText(
                this,
                "ID produk tidak ditemukan",
                Toast.LENGTH_SHORT
            ).show()
            finish()
            return
        }

        verifyAdminAccess(btnEdit)

        btnEdit.setOnClickListener {
            if (isAdmin && auth.currentUser != null) {
                val editIntent = Intent(
                    this,
                    EditProductActivity::class.java
                )
                editIntent.putExtra("productId", productId)
                startActivity(editIntent)
            }
        }

        btnBack.setOnClickListener {
            finish()
        }

        btnMinusQuantity.setOnClickListener {
            if (selectedQuantity > 1) {
                selectedQuantity--
                updateQuantityDisplay()
            }
        }

        btnPlusQuantity.setOnClickListener {
            if (selectedQuantity < availableStock) {
                selectedQuantity++
                updateQuantityDisplay()
            } else {
                Toast.makeText(
                    this,
                    "Jumlah tidak boleh melebihi stok tersedia",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        btnAddToCart.setOnClickListener {
            addSelectedProductToCart()
        }

        // Tombol Beli Langsung
        btnBuyNow.setOnClickListener {
            buySelectedProductNow()
        }

        updateQuantityDisplay()
    }

    // Verifikasi Admin menggunakan UID akun aktif
    private fun verifyAdminAccess(btnEdit: Button) {
        isAdmin = false
        btnEdit.visibility = View.GONE
        btnEdit.isEnabled = false

        val currentUser = auth.currentUser ?: return
        val uid = currentUser.uid

        db.collection("users")
            .document(uid)
            .get()
            .addOnSuccessListener { document ->

                if (isFinishing || isDestroyed) return@addOnSuccessListener

                if (!document.exists() || document.id != uid) {
                    isAdmin = false
                    btnEdit.visibility = View.GONE
                    btnEdit.isEnabled = false
                    return@addOnSuccessListener
                }

                val role = document.getString("role")
                    ?.trim()
                    ?.lowercase(Locale.ROOT)

                isAdmin = role == "admin"

                if (isAdmin) {
                    btnEdit.visibility = View.VISIBLE
                    btnEdit.isEnabled = true
                } else {
                    btnEdit.visibility = View.GONE
                    btnEdit.isEnabled = false
                }
            }
            .addOnFailureListener {
                isAdmin = false
                btnEdit.visibility = View.GONE
                btnEdit.isEnabled = false
            }
    }

    override fun onResume() {
        super.onResume()

        if (productId.isNotEmpty()) {
            loadProductDetail()
        }
    }

    private fun loadProductDetail() {
        db.collection("products")
            .document(productId)
            .get()
            .addOnSuccessListener { document ->

                if (document.exists()) {
                    val product = document.toObject(Product::class.java)

                    if (product != null) {
                        product.id = document.id
                        currentProduct = product

                        tvDetailName.text = product.name
                        tvDetailCategory.text = product.category
                        tvDetailDescription.text = product.description

                        val formatter =
                            NumberFormat.getCurrencyInstance(Locale("id", "ID"))
                        tvDetailPrice.text = formatter.format(product.price)

                        availableStock = product.stock.coerceAtLeast(0)

                        selectedQuantity = if (availableStock > 0) {
                            selectedQuantity.coerceIn(1, availableStock)
                        } else {
                            0
                        }

                        tvDetailStock.text = when {
                            availableStock <= 0 -> "Stok produk habis"
                            availableStock <= 5 ->
                                "Stok tersisa: $availableStock (Menipis)"
                            else ->
                                "Stok tersedia: $availableStock"
                        }

                        tvDetailStock.setTextColor(
                            when {
                                availableStock <= 0 ->
                                    android.graphics.Color.rgb(211, 47, 47)
                                availableStock <= 5 ->
                                    android.graphics.Color.rgb(239, 108, 0)
                                else ->
                                    android.graphics.Color.rgb(56, 142, 60)
                            }
                        )

                        ivDetailProduct.setImageResource(
                            android.R.drawable.ic_menu_gallery
                        )

                        if (product.imageUrl.isNotEmpty()) {
                            val imageFile = File(product.imageUrl)

                            if (imageFile.exists()) {
                                val bitmap = BitmapFactory.decodeFile(
                                    imageFile.absolutePath
                                )

                                if (bitmap != null) {
                                    ivDetailProduct.setImageBitmap(bitmap)
                                }
                            }
                        }

                        updateQuantityDisplay()
                    }
                } else {
                    Toast.makeText(
                        this,
                        "Produk tidak ditemukan",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                }
            }
            .addOnFailureListener { error ->
                Toast.makeText(
                    this,
                    "Gagal memuat detail: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // =========================
    // TAMBAH KE KERANJANG
    // =========================
    private fun addSelectedProductToCart() {
        val product = currentProduct

        if (product == null) {
            Toast.makeText(
                this,
                "Data produk belum siap",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (product.id.isBlank()) {
            Toast.makeText(
                this,
                "ID produk tidak valid",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (availableStock <= 0) {
            Toast.makeText(
                this,
                "Stok produk habis",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (selectedQuantity <= 0 || selectedQuantity > availableStock) {
            Toast.makeText(
                this,
                "Jumlah pembelian tidak valid",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val existingItem = CartManager.getItems().find {
            it.product.id == product.id
        }

        val currentCartQuantity = existingItem?.quantity ?: 0

        if (currentCartQuantity + selectedQuantity > availableStock) {
            Toast.makeText(
                this,
                "Stok tidak cukup. Jumlah di keranjang: $currentCartQuantity",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val added = CartManager.addProduct(product, selectedQuantity)

        if (added) {
            Toast.makeText(
                this,
                "${product.name} berhasil ditambahkan ke keranjang ($selectedQuantity)",
                Toast.LENGTH_LONG
            ).show()
        } else {
            Toast.makeText(
                this,
                "Gagal menambahkan produk ke keranjang",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // =========================
    // BELI LANGSUNG
    // =========================
    private fun buySelectedProductNow() {
        val product = currentProduct

        if (product == null) {
            Toast.makeText(
                this,
                "Data produk belum siap",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (product.id.isBlank()) {
            Toast.makeText(
                this,
                "ID produk tidak valid",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (availableStock <= 0) {
            Toast.makeText(
                this,
                "Stok produk habis",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        if (selectedQuantity <= 0 || selectedQuantity > availableStock) {
            Toast.makeText(
                this,
                "Jumlah pembelian tidak valid",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        // Checkout khusus produk ini.
        // Tidak memasukkan produk ke CartManager.
        // Tidak mengubah isi keranjang.
        val checkoutIntent = Intent(
            this,
            CheckoutActivity::class.java
        ).apply {
            putExtra("directCheckout", true)
            putExtra("directProductId", product.id)
            putExtra("directProductName", product.name)
            putExtra("directProductCategory", product.category)
            putExtra("directProductDescription", product.description)
            putExtra("directProductPrice", product.price)
            putExtra("directProductImageUrl", product.imageUrl)
            putExtra("directProductStock", product.stock)
            putExtra("directQuantity", selectedQuantity)
        }

        startActivity(checkoutIntent)
    }

    // =========================
    // TAMPILAN JUMLAH
    // =========================
    private fun updateQuantityDisplay() {
        tvSelectedQuantity.text = selectedQuantity.toString()

        btnMinusQuantity.isEnabled = selectedQuantity > 1

        btnPlusQuantity.isEnabled =
            availableStock > 0 && selectedQuantity < availableStock

        btnAddToCart.isEnabled =
            availableStock > 0 && currentProduct != null

        btnBuyNow.isEnabled =
            availableStock > 0 && currentProduct != null

        if (availableStock <= 0) {
            tvSelectedQuantity.text = "0"
            btnAddToCart.isEnabled = false
            btnBuyNow.isEnabled = false
            btnPlusQuantity.isEnabled = false
            btnMinusQuantity.isEnabled = false
        }
    }
}
