package com.example.foodmart

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import android.widget.LinearLayout
import android.widget.Button
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class HomeActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var productAdapter: ProductAdapter

    private lateinit var progressLoading: ProgressBar
    private lateinit var tvEmptyProducts: TextView
    private lateinit var tvErrorProducts: TextView
    private lateinit var rvProducts: RecyclerView

    private val allProducts = ArrayList<Product>()
    private val productList = ArrayList<Product>()
    private var selectedCategory: String? = null

    private var productListener: ListenerRegistration? = null

    // Menyimpan role pengguna yang sedang login
    private var userRole: String = "user"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        NotificationHelper.createNotificationChannel(this)

        // Mengatur warna Status Bar FoodMart
        window.statusBarColor =
            android.graphics.Color.rgb(255, 248, 240)

        // Menggunakan ikon Status Bar berwarna gelap
        if (android.os.Build.VERSION.SDK_INT >=
            android.os.Build.VERSION_CODES.M
        ) {
            window.decorView.systemUiVisibility =
                window.decorView.systemUiVisibility or
                        View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Mengambil role dari LoginActivity/MainActivity
        userRole = intent.getStringExtra("USER_ROLE")
            ?.lowercase()
            ?.trim() ?: "user"

        rvProducts = findViewById(R.id.rvProducts)
        progressLoading = findViewById(R.id.progressLoading)
        tvEmptyProducts = findViewById(R.id.tvEmptyProducts)
        tvErrorProducts = findViewById(R.id.tvErrorProducts)

        // Tombol Keranjang
        val btnOpenCart =
            findViewById<Button>(R.id.btnOpenCart)

        // Tombol Notifikasi
        val btnOpenNotifications =
            findViewById<Button>(R.id.btnOpenNotifications)

        // Search Produk
        val etSearch =
            findViewById<EditText>(R.id.etSearch)

        // Kategori Makanan
        val tvCategoryFood =
            findViewById<TextView>(R.id.tvCategoryFood)

        // Kategori Minuman
        val tvCategoryDrink =
            findViewById<TextView>(R.id.tvCategoryDrink)

        // Bottom Navigation
        val navHome =
            findViewById<LinearLayout>(R.id.navHome)

        val navAdd =
            findViewById<LinearLayout>(R.id.navAdd)

        val navOrders =
            findViewById<LinearLayout>(R.id.navOrders)

        val navProfile =
            findViewById<LinearLayout>(R.id.navProfile)

        // =========================
        // ROLE ADMIN DAN USER
        // =========================

        if (userRole != "admin") {
            // Menu Tambah Produk hanya untuk Admin
            navAdd.visibility = View.GONE
        } else {
            navAdd.visibility = View.VISIBLE
        }

        // =========================
        // WARNA NAVIGASI AKTIF HOME
        // =========================

        val orange = android.graphics.Color.parseColor("#F57C00")
        val gray = android.graphics.Color.parseColor("#777777")

        // Home aktif - Oranye
        findViewById<ImageView>(R.id.iconNavHome)
            .setColorFilter(orange)

        findViewById<TextView>(R.id.textNavHome)
            .setTextColor(orange)

        // Tambah - Abu-abu
        findViewById<ImageView>(R.id.iconNavAdd)
            .setColorFilter(gray)

        findViewById<TextView>(R.id.textNavAdd)
            .setTextColor(gray)

        // Pesanan - Abu-abu
        findViewById<ImageView>(R.id.iconNavOrders)
            .setColorFilter(gray)

        findViewById<TextView>(R.id.textNavOrders)
            .setTextColor(gray)

        // Profil - Abu-abu
        findViewById<ImageView>(R.id.iconNavProfile)
            .setColorFilter(gray)

        findViewById<TextView>(R.id.textNavProfile)
            .setTextColor(gray)

        // Membuka halaman Detail Produk
        productAdapter = ProductAdapter(productList) { product ->
            val intent = Intent(
                this,
                DetailProductActivity::class.java
            )
            intent.putExtra("productId", product.id)
            startActivity(intent)
        }

        // Menampilkan produk dalam 2 kolom
        rvProducts.layoutManager = GridLayoutManager(this, 2)
        rvProducts.adapter = productAdapter
        rvProducts.isNestedScrollingEnabled = true

        // Menambahkan produk contoh satu kali
        addSampleProducts()

        // Mengambil produk dari Firestore
        loadProducts()

        // Fitur pencarian produk
        etSearch.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(
                s: CharSequence?,
                start: Int,
                count: Int,
                after: Int
            ) {
            }

            override fun onTextChanged(
                s: CharSequence?,
                start: Int,
                before: Int,
                count: Int
            ) {
                searchProducts(s.toString())
            }

            override fun afterTextChanged(s: Editable?) {
            }
        })

        // Filter kategori Makanan
        tvCategoryFood.setOnClickListener {
            selectedCategory =
                if (selectedCategory == "Makanan") null else "Makanan"

            searchProducts(etSearch.text.toString())
        }

        // Filter kategori Minuman
        tvCategoryDrink.setOnClickListener {
            selectedCategory =
                if (selectedCategory == "Minuman") null else "Minuman"

            searchProducts(etSearch.text.toString())
        }

        // Bottom Navigation Home
        navHome.setOnClickListener {
            // Tetap di halaman Home
        }

        // Bottom Navigation Tambah Produk
        navAdd.setOnClickListener {
            // Hanya Admin yang boleh membuka halaman Tambah Produk
            if (userRole == "admin") {
                startActivity(
                    Intent(this, AddProductActivity::class.java)
                )
            } else {
                Toast.makeText(
                    this,
                    "Akses hanya untuk Admin",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // Bottom Navigation Pesanan
        navOrders.setOnClickListener {
            startActivity(
                Intent(this, OrderHistoryActivity::class.java)
            )
        }

        // Bottom Navigation Profil
        navProfile.setOnClickListener {
            startActivity(
                Intent(this, ProfileActivity::class.java)
            )
        }

        // Membuka halaman Keranjang
        btnOpenCart.setOnClickListener {
            startActivity(
                Intent(this, CartActivity::class.java)
            )
        }

        // Membuka halaman Notifikasi
        btnOpenNotifications.setOnClickListener {
            startActivity(
                Intent(this, NotificationsActivity::class.java)
            )
        }
    }

    private fun addSampleProducts() {

        val sampleProducts = listOf(
            Triple("sample_Daging", "Daging", "Makanan") to
                    Triple("Daging sapi pilihan", 57000L, ""),

            Triple("sample_Sosis", "Sosis", "Makanan") to
                    Triple("Sosis berdaging", 15000L, ""),

            Triple("sample_bakso", "Bakso", "Makanan") to
                    Triple("Bakso sapi", 19000L, ""),

            Triple("sample_Mie_instan", "Mie instan", "Makanan") to
                    Triple("Mie siap saji", 4000L, ""),

            Triple("sample_Citato", "Citato", "Makanan") to
                    Triple("Ciki Ciki", 9000L, ""),

            Triple("sample_Mangga", "Mangga", "Makanan") to
                    Triple("Mangga yang segar dan manis", 17000L, ""),

            Triple("sample_Cimory", "Cimory", "Minuman") to
                    Triple("Cimory susu segar", 5000L, ""),

            Triple("sample_jus_jeruk", "Jus Jeruk", "Minuman") to
                    Triple("Jus jeruk segar", 10000L, ""),

            Triple("sample_kopi_susu", "Kopi Susu", "Minuman") to
                    Triple("Kopi susu dengan rasa creamy", 15000L, ""),

            Triple("sample_air_mineral", "Air Mineral", "Minuman") to
                    Triple("Air mineral kemasan", 4000L, ""),

            Triple("sample_susu_uht", "Susu UHT", "Minuman") to
                    Triple("Susu UHT siap minum", 12000L, ""),

            Triple("sample_thai_tea", "Thai Tea", "Minuman") to
                    Triple("Minuman teh susu khas Thailand", 12000L, "")
        )

        for ((productInfo, details) in sampleProducts) {

            val (id, name, category) = productInfo
            val (description, price, imageUrl) = details

            val productRef = db.collection("products").document(id)

            productRef.get()
                .addOnSuccessListener { document ->

                    if (!document.exists()) {

                        val productData = hashMapOf(
                            "name" to name,
                            "category" to category,
                            "description" to description,
                            "price" to price,
                            "imageUrl" to imageUrl
                        )

                        productRef.set(productData)
                            .addOnFailureListener { error ->
                                Toast.makeText(
                                    this,
                                    "Gagal menambahkan $name: ${error.message}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                    }
                }
                .addOnFailureListener { error ->
                    Toast.makeText(
                        this,
                        "Gagal memeriksa produk: ${error.message}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        }
    }

    private fun loadProducts() {
        progressLoading.visibility = View.VISIBLE
        tvEmptyProducts.visibility = View.GONE
        tvErrorProducts.visibility = View.GONE
        rvProducts.visibility = View.GONE

        productListener = db.collection("products")
            .addSnapshotListener { snapshots, error ->

                progressLoading.visibility = View.GONE

                if (error != null) {
                    allProducts.clear()
                    productList.clear()
                    productAdapter.notifyDataSetChanged()

                    rvProducts.visibility = View.GONE
                    tvEmptyProducts.visibility = View.GONE
                    tvErrorProducts.visibility = View.VISIBLE

                    Toast.makeText(
                        this,
                        "Gagal mengambil produk: ${error.message}",
                        Toast.LENGTH_LONG
                    ).show()

                    return@addSnapshotListener
                }

                if (snapshots != null) {
                    allProducts.clear()

                    for (document in snapshots.documents) {
                        val product =
                            document.toObject(Product::class.java)

                        if (product != null) {
                            product.id = document.id
                            allProducts.add(product)
                        }
                    }

                    searchProducts(
                        findViewById<EditText>(R.id.etSearch)
                            .text.toString()
                    )
                }
            }
    }

    // Mencari produk berdasarkan nama atau kategori
    private fun searchProducts(keyword: String) {
        val searchText = keyword.trim()

        val filteredProducts = allProducts.filter { product ->

            val matchesCategory =
                selectedCategory == null ||
                        product.category.contains(
                            selectedCategory!!,
                            ignoreCase = true
                        )

            val matchesSearch =
                searchText.isEmpty() ||
                        product.name.contains(
                            searchText,
                            ignoreCase = true
                        ) ||
                        product.category.contains(
                            searchText,
                            ignoreCase = true
                        )

            matchesCategory && matchesSearch
        }

        productList.clear()
        productList.addAll(filteredProducts)

        productAdapter.notifyDataSetChanged()

        if (productList.isEmpty()) {
            rvProducts.visibility = View.GONE

            if (allProducts.isEmpty()) {
                tvEmptyProducts.text =
                    "Belum ada produk. Silakan tambahkan produk baru."
            } else if (selectedCategory != null) {
                tvEmptyProducts.text =
                    "Belum ada produk dalam kategori $selectedCategory."
            } else {
                tvEmptyProducts.text =
                    "Produk tidak ditemukan. Coba kata kunci lain."
            }

            tvEmptyProducts.visibility = View.VISIBLE

        } else {
            rvProducts.visibility = View.VISIBLE
            tvEmptyProducts.visibility = View.GONE
        }

        tvErrorProducts.visibility = View.GONE
    }

    override fun onDestroy() {
        super.onDestroy()
        productListener?.remove()
    }
}
