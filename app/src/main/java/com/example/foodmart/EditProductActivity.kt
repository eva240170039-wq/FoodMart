
package com.example.foodmart

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File
import java.util.UUID

class EditProductActivity : AppCompatActivity() {

    private lateinit var db: FirebaseFirestore
    private var productId: String = ""
    private var selectedImageUri: Uri? = null
    private var currentImagePath: String = ""
    private var isAdminVerified = false

    private lateinit var etName: EditText
    private lateinit var etCategory: EditText
    private lateinit var etDescription: EditText
    private lateinit var etPrice: EditText
    private lateinit var etStock: EditText
    private lateinit var ivPreview: ImageView

    private lateinit var btnChangeImage: Button
    private lateinit var btnUpdate: Button
    private lateinit var btnCancel: Button
    private lateinit var btnDelete: Button

    private val imagePicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (isAdminVerified && uri != null) {
            selectedImageUri = uri
            ivPreview.setImageURI(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit_product)

        window.statusBarColor = android.graphics.Color.rgb(255, 248, 240)

        if (android.os.Build.VERSION.SDK_INT >=
            android.os.Build.VERSION_CODES.M
        ) {
            window.decorView.systemUiVisibility =
                window.decorView.systemUiVisibility or
                        View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        db = FirebaseFirestore.getInstance()

        etName = findViewById(R.id.etEditProductName)
        etCategory = findViewById(R.id.etEditProductCategory)
        etDescription = findViewById(R.id.etEditProductDescription)
        etPrice = findViewById(R.id.etEditProductPrice)
        etStock = findViewById(R.id.etEditProductStock)

        ivPreview = findViewById(R.id.ivEditProductPreview)

        btnChangeImage = findViewById(R.id.btnChangeEditImage)
        btnUpdate = findViewById(R.id.btnUpdateProduct)
        btnCancel = findViewById(R.id.btnCancelEdit)
        btnDelete = findViewById(R.id.btnDeleteProduct)

        // Kunci seluruh fungsi edit sebelum Admin diverifikasi
        btnChangeImage.isEnabled = false
        btnUpdate.isEnabled = false
        btnDelete.isEnabled = false

        // Tombol batal tetap dapat digunakan
        btnCancel.setOnClickListener {
            finish()
        }

        productId = intent.getStringExtra("productId") ?: ""

        if (productId.isEmpty()) {
            Toast.makeText(
                this,
                "ID produk tidak ditemukan",
                Toast.LENGTH_SHORT
            ).show()
            finish()
            return
        }

        verifyAdminAccess()
    }

    // Memverifikasi akun dan role Admin dari Firestore
    private fun verifyAdminAccess() {
        val currentUser = FirebaseAuth.getInstance().currentUser

        if (currentUser == null) {
            rejectAccess("Silakan login terlebih dahulu")
            return
        }

        val uid = currentUser.uid

        db.collection("users")
            .document(uid)
            .get()
            .addOnSuccessListener { document ->

                if (
                    document.exists() &&
                    document.id == uid &&
                    document.getString("role")
                        ?.trim()
                        ?.lowercase() == "admin"
                ) {
                    isAdminVerified = true

                    btnChangeImage.isEnabled = true
                    btnUpdate.isEnabled = true
                    btnDelete.isEnabled = true

                    setupEditButtons()
                    loadProductData()

                } else {
                    rejectAccess("Akses ditolak! Hanya Admin yang dapat mengedit produk.")
                }
            }
            .addOnFailureListener {
                rejectAccess("Gagal memverifikasi akses Admin")
            }
    }

    // Menolak akses akun non-Admin
    private fun rejectAccess(message: String) {
        isAdminVerified = false

        btnChangeImage.isEnabled = false
        btnUpdate.isEnabled = false
        btnDelete.isEnabled = false

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_LONG
        ).show()

        finish()
    }

    // Mengambil data produk dari Firestore
    private fun loadProductData() {
        if (!isAdminVerified) return

        db.collection("products")
            .document(productId)
            .get()
            .addOnSuccessListener { document ->

                if (!isAdminVerified) return@addOnSuccessListener

                if (document.exists()) {

                    etName.setText(document.getString("name") ?: "")
                    etCategory.setText(document.getString("category") ?: "")
                    etDescription.setText(
                        document.getString("description") ?: ""
                    )

                    val price = document.getLong("price") ?: 0L
                    etPrice.setText(price.toString())

                    val stock = document.getLong("stock")
                        ?: document.getLong("initialStock")
                        ?: 0L

                    etStock.setText(stock.toString())

                    currentImagePath =
                        document.getString("imageUrl") ?: ""

                    ivPreview.setImageResource(
                        android.R.drawable.ic_menu_gallery
                    )

                    if (currentImagePath.isNotEmpty()) {
                        val imageFile = File(currentImagePath)

                        if (imageFile.exists()) {
                            val bitmap = BitmapFactory.decodeFile(
                                imageFile.absolutePath
                            )

                            if (bitmap != null) {
                                ivPreview.setImageBitmap(bitmap)
                            }
                        }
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
                    "Gagal mengambil data: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            }
    }

    // Mengatur tombol edit, gambar, update, dan hapus
    private fun setupEditButtons() {
        if (!isAdminVerified) return

        btnChangeImage.setOnClickListener {
            if (isAdminVerified) {
                imagePicker.launch("image/*")
            }
        }

        btnUpdate.setOnClickListener {
            updateProduct()
        }

        btnDelete.setOnClickListener {
            deleteProduct()
        }
    }

    // Memperbarui data produk
    private fun updateProduct() {
        if (!isAdminVerified) {
            rejectAccess("Akses ditolak")
            return
        }

        val name = etName.text.toString().trim()
        val category = etCategory.text.toString().trim()
        val description = etDescription.text.toString().trim()
        val priceText = etPrice.text.toString().trim()
        val stockText = etStock.text.toString().trim()

        if (name.isEmpty()) {
            etName.error = "Nama produk wajib diisi"
            etName.requestFocus()
            return
        }

        if (category.isEmpty()) {
            etCategory.error = "Kategori wajib diisi"
            etCategory.requestFocus()
            return
        }

        if (description.isEmpty()) {
            etDescription.error = "Deskripsi wajib diisi"
            etDescription.requestFocus()
            return
        }

        if (priceText.isEmpty()) {
            etPrice.error = "Harga wajib diisi"
            etPrice.requestFocus()
            return
        }

        val price = priceText.toLongOrNull()

        if (price == null) {
            etPrice.error = "Harga harus berupa angka yang valid"
            etPrice.requestFocus()
            return
        }

        if (price <= 0) {
            etPrice.error = "Harga harus lebih besar dari 0"
            etPrice.requestFocus()
            return
        }

        if (stockText.isEmpty()) {
            etStock.error = "Jumlah stok wajib diisi"
            etStock.requestFocus()
            return
        }

        val stock = stockText.toIntOrNull()

        if (stock == null) {
            etStock.error = "Stok harus berupa angka yang valid"
            etStock.requestFocus()
            return
        }

        if (stock < 0) {
            etStock.error = "Stok tidak boleh kurang dari 0"
            etStock.requestFocus()
            return
        }

        var imagePath = currentImagePath

        try {
            if (selectedImageUri != null) {
                imagePath = saveImageToInternalStorage(
                    selectedImageUri!!
                )
            }
        } catch (error: Exception) {
            Toast.makeText(
                this,
                "Gagal menyimpan foto: ${error.message}",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val updatedProduct = mapOf(
            "name" to name,
            "category" to category,
            "description" to description,
            "price" to price,
            "imageUrl" to imagePath,
            "stock" to stock
        )

        btnUpdate.isEnabled = false
        btnDelete.isEnabled = false
        btnChangeImage.isEnabled = false

        db.collection("products")
            .document(productId)
            .update(updatedProduct)
            .addOnSuccessListener {

                Toast.makeText(
                    this,
                    "Produk berhasil diperbarui!",
                    Toast.LENGTH_SHORT
                ).show()

                NotificationHelper.showNotification(
                    this,
                    "FoodMart",
                    "Produk $name berhasil diperbarui"
                )

                finish()
            }
            .addOnFailureListener { error ->

                btnUpdate.isEnabled = isAdminVerified
                btnDelete.isEnabled = isAdminVerified
                btnChangeImage.isEnabled = isAdminVerified

                Toast.makeText(
                    this,
                    "Gagal memperbarui produk: ${error.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // Menghapus produk
    private fun deleteProduct() {
        if (!isAdminVerified) {
            rejectAccess("Akses ditolak")
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Hapus Produk")
            .setMessage(
                "Apakah kamu yakin ingin menghapus produk ini?"
            )
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->

                if (!isAdminVerified) return@setPositiveButton

                btnDelete.isEnabled = false
                btnUpdate.isEnabled = false
                btnChangeImage.isEnabled = false

                db.collection("products")
                    .document(productId)
                    .delete()
                    .addOnSuccessListener {

                        Toast.makeText(
                            this,
                            "Produk berhasil dihapus!",
                            Toast.LENGTH_SHORT
                        ).show()

                        NotificationHelper.showNotification(
                            this,
                            "FoodMart",
                            "Produk berhasil dihapus"
                        )

                        finish()
                    }
                    .addOnFailureListener { error ->

                        btnDelete.isEnabled = isAdminVerified
                        btnUpdate.isEnabled = isAdminVerified
                        btnChangeImage.isEnabled = isAdminVerified

                        Toast.makeText(
                            this,
                            "Gagal menghapus: ${error.message}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
            }
            .show()
    }

    // Menyimpan foto ke penyimpanan internal aplikasi
    private fun saveImageToInternalStorage(uri: Uri): String {
        val imageDirectory = File(filesDir, "product_images")
        imageDirectory.mkdirs()

        val imageFile = File(
            imageDirectory,
            "${UUID.randomUUID()}.jpg"
        )

        val inputStream = contentResolver.openInputStream(uri)
            ?: throw Exception("Foto tidak dapat dibuka")

        inputStream.use { input ->
            imageFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        return imageFile.absolutePath
    }
}
