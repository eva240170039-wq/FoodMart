package com.example.foodmart

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File
import java.util.UUID

class AddProductActivity : AppCompatActivity() {

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    private var imageUri: Uri? = null
    private var savedImagePath = ""
    private var isAdminVerified = false

    private lateinit var btnChooseImage: Button
    private lateinit var btnSaveProduct: Button
    private lateinit var btnCancel: Button

    private val imagePicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (isAdminVerified && uri != null) {
                imageUri = uri
                findViewById<ImageView>(R.id.ivProductPreview)
                    .setImageURI(uri)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_product)

        window.statusBarColor = Color.parseColor("#FFF8F1")
        window.decorView.systemUiVisibility =
            window.decorView.systemUiVisibility or
                    View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR

        btnChooseImage = findViewById(R.id.btnChooseImage)
        btnSaveProduct = findViewById(R.id.btnSaveProduct)
        btnCancel = findViewById(R.id.btnCancel)

        // Kunci fitur pengelolaan produk sebelum verifikasi
        btnChooseImage.isEnabled = false
        btnSaveProduct.isEnabled = false

        // Tombol batal tetap boleh digunakan
        btnCancel.setOnClickListener {
            finish()
        }

        setupBottomNavigation()
        verifyAdminAccess()
    }

    // Verifikasi role akun aktif melalui Firestore
    private fun verifyAdminAccess() {
        isAdminVerified = false

        val currentUser = auth.currentUser

        if (currentUser == null) {
            rejectAccess("Silakan login terlebih dahulu")
            return
        }

        val uid = currentUser.uid

        db.collection("users")
            .document(uid)
            .get()
            .addOnSuccessListener { document ->

                if (isFinishing || isDestroyed) return@addOnSuccessListener

                val role = document.getString("role")
                    ?.trim()
                    ?.lowercase()

                if (document.exists() && document.id == uid && role == "admin") {
                    isAdminVerified = true

                    btnChooseImage.isEnabled = true
                    btnSaveProduct.isEnabled = true

                    setupButtons()
                } else {
                    rejectAccess("Akses ditolak. Hanya Admin yang dapat menambah produk.")
                }
            }
            .addOnFailureListener {
                if (!isFinishing && !isDestroyed) {
                    rejectAccess("Gagal memverifikasi akun. Akses ditolak.")
                }
            }
    }

    private fun rejectAccess(message: String) {
        isAdminVerified = false

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_LONG
        ).show()

        finish()
    }

    private fun setupBottomNavigation() {
        val orange = Color.parseColor("#F57C00")
        val gray = Color.parseColor("#777777")

        findViewById<ImageView>(R.id.iconNavHome)
            .setColorFilter(gray)
        findViewById<TextView>(R.id.textNavHome)
            .setTextColor(gray)

        findViewById<ImageView>(R.id.iconNavAdd)
            .setColorFilter(orange)
        findViewById<TextView>(R.id.textNavAdd)
            .setTextColor(orange)

        findViewById<ImageView>(R.id.iconNavOrders)
            .setColorFilter(gray)
        findViewById<TextView>(R.id.textNavOrders)
            .setTextColor(gray)

        findViewById<ImageView>(R.id.iconNavProfile)
            .setColorFilter(gray)
        findViewById<TextView>(R.id.textNavProfile)
            .setTextColor(gray)

        findViewById<View>(R.id.navHome).setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
        }

        findViewById<View>(R.id.navAdd).setOnClickListener {
            // Halaman Tambah Produk sedang aktif
        }

        findViewById<View>(R.id.navOrders).setOnClickListener {
            val intent = Intent(this, OrderHistoryActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
        }

        findViewById<View>(R.id.navProfile).setOnClickListener {
            val intent = Intent(this, ProfileActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
        }
    }

    private fun setupButtons() {
        val etProductName = findViewById<EditText>(R.id.etProductName)
        val etProductCategory = findViewById<EditText>(R.id.etProductCategory)
        val etProductDescription =
            findViewById<EditText>(R.id.etProductDescription)
        val etProductPrice = findViewById<EditText>(R.id.etProductPrice)
        val etProductStock = findViewById<EditText>(R.id.etProductStock)

        btnChooseImage.setOnClickListener {
            if (!isAdminVerified) return@setOnClickListener
            imagePicker.launch("image/*")
        }

        btnCancel.setOnClickListener {
            finish()
        }

        btnSaveProduct.setOnClickListener {

            if (!isAdminVerified) {
                Toast.makeText(
                    this,
                    "Akses ditolak",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            val name = etProductName.text.toString().trim()
            val category = etProductCategory.text.toString().trim()
            val description = etProductDescription.text.toString().trim()
            val priceText = etProductPrice.text.toString().trim()
            val stockText = etProductStock.text.toString().trim()

            if (name.isEmpty() || category.isEmpty() || description.isEmpty()) {
                Toast.makeText(
                    this,
                    "Lengkapi informasi produk terlebih dahulu",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            val price = priceText.toLongOrNull()
            if (price == null || price <= 0) {
                Toast.makeText(
                    this,
                    "Harga produk tidak valid",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            val stock = stockText.toIntOrNull()
            if (stock == null || stock < 0) {
                Toast.makeText(
                    this,
                    "Stok produk tidak valid",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            btnSaveProduct.isEnabled = false

            // Simpan gambar ke penyimpanan internal
            if (imageUri != null) {
                try {
                    val imageFolder = File(filesDir, "product_images")

                    if (!imageFolder.exists()) {
                        imageFolder.mkdirs()
                    }

                    val imageFile = File(
                        imageFolder,
                        "${UUID.randomUUID()}.jpg"
                    )

                    contentResolver.openInputStream(imageUri!!).use { input ->
                        if (input == null) {
                            throw Exception("Gambar tidak dapat dibuka")
                        }

                        imageFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }

                    savedImagePath = imageFile.absolutePath

                } catch (e: Exception) {
                    btnSaveProduct.isEnabled = true

                    Toast.makeText(
                        this,
                        "Gagal menyimpan gambar",
                        Toast.LENGTH_SHORT
                    ).show()

                    return@setOnClickListener
                }
            }

            val product = hashMapOf(
                "name" to name,
                "category" to category,
                "description" to description,
                "price" to price,
                "imageUrl" to savedImagePath,
                "initialStock" to stock,
                "sold" to 0,
                "stock" to stock
            )

            db.collection("products")
                .add(product)
                .addOnSuccessListener {

                    Toast.makeText(
                        this,
                        "Produk berhasil ditambahkan",
                        Toast.LENGTH_SHORT
                    ).show()

                    NotificationHelper.showNotification(
                        this,
                        "FoodMart",
                        "Produk $name berhasil ditambahkan"
                    )

                    finish()
                }
                .addOnFailureListener {

                    btnSaveProduct.isEnabled = true

                    Toast.makeText(
                        this,
                        "Gagal menyimpan produk ke Firebase",
                        Toast.LENGTH_SHORT
                    ).show()
                }
        }
    }
}
