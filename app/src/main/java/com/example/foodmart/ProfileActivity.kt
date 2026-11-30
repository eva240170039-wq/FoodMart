
package com.example.foodmart

import android.content.Intent
import android.os.Bundle
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.io.File
import java.io.FileOutputStream

class ProfileActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var ivProfilePhoto: ImageView
    private lateinit var etProfileName: EditText
    private lateinit var navAdd: LinearLayout

    private var selectedPhotoPath: String? = null
    private var isAdmin = false

    // Nama foto dibuat berbeda untuk setiap akun Firebase
    private fun getProfilePhotoFile(): File {
        val uid = auth.currentUser?.uid ?: "unknown"
        return File(filesDir, "profile_photo_$uid.jpg")
    }

    private val imagePicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->

            if (uri != null) {
                try {
                    val inputStream = contentResolver.openInputStream(uri)

                    val bitmap = inputStream?.use {
                        BitmapFactory.decodeStream(it)
                    }

                    if (bitmap != null) {
                        val photoFile = getProfilePhotoFile()

                        FileOutputStream(photoFile).use { output ->
                            bitmap.compress(
                                Bitmap.CompressFormat.JPEG,
                                90,
                                output
                            )
                        }

                        selectedPhotoPath = photoFile.absolutePath
                        ivProfilePhoto.setImageBitmap(bitmap)

                        Toast.makeText(
                            this,
                            "Foto profil berhasil dipilih",
                            Toast.LENGTH_SHORT
                        ).show()

                    } else {
                        Toast.makeText(
                            this,
                            "Foto tidak dapat dibaca",
                            Toast.LENGTH_SHORT
                        ).show()
                    }

                } catch (e: Exception) {
                    Toast.makeText(
                        this,
                        "Gagal memilih foto: ${e.message}",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_profile)

        window.statusBarColor = Color.rgb(255, 248, 240)

        if (android.os.Build.VERSION.SDK_INT >=
            android.os.Build.VERSION_CODES.M
        ) {
            window.decorView.systemUiVisibility =
                window.decorView.systemUiVisibility or
                        View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        ivProfilePhoto = findViewById(R.id.ivProfilePhoto)
        etProfileName = findViewById(R.id.etProfileName)

        val tvEmail =
            findViewById<TextView>(R.id.tvProfileEmail)

        val btnChoosePhoto =
            findViewById<Button>(R.id.btnChooseProfilePhoto)

        val btnSave =
            findViewById<Button>(R.id.btnSaveProfile)

        val btnBack =
            findViewById<Button>(R.id.btnBackProfile)

        val btnLogout =
            findViewById<Button>(R.id.btnLogoutProfile)

        val currentUser = auth.currentUser
        tvEmail.text = currentUser?.email ?: "Email tidak tersedia"

        // Navigasi bawah
        val navHome =
            findViewById<LinearLayout>(R.id.navHome)

        navAdd =
            findViewById<LinearLayout>(R.id.navAdd)

        val navOrders =
            findViewById<LinearLayout>(R.id.navOrders)

        val navProfile =
            findViewById<LinearLayout>(R.id.navProfile)

        // Sembunyikan menu Tambah sebelum role diperiksa
        navAdd.visibility = View.GONE

        // Periksa hak akses Admin/User
        checkAdminRole()

        // Memuat foto khusus akun yang sedang login
        loadSavedPhoto()

        // Memuat data profil
        loadProfile()

        // Pilih foto profil
        btnChoosePhoto.setOnClickListener {
            imagePicker.launch("image/*")
        }

        // Simpan profil
        btnSave.setOnClickListener {
            saveProfile()
        }

        // Tombol kembali
        btnBack.setOnClickListener {
            finish()
        }

        // Logout
        btnLogout.setOnClickListener {
            auth.signOut()

            Toast.makeText(
                this,
                "Berhasil logout",
                Toast.LENGTH_SHORT
            ).show()

            val intent = Intent(this, MainActivity::class.java)
            intent.flags =
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK

            startActivity(intent)
            finish()
        }

        // =========================
        // NAVIGASI BAWAH FOODMART
        // =========================

        val orange = Color.parseColor("#F57C00")
        val gray = Color.parseColor("#777777")

        // Home - abu-abu
        findViewById<ImageView>(R.id.iconNavHome)
            .setColorFilter(gray)

        findViewById<TextView>(R.id.textNavHome)
            .setTextColor(gray)

        // Tambah - abu-abu
        findViewById<ImageView>(R.id.iconNavAdd)
            .setColorFilter(gray)

        findViewById<TextView>(R.id.textNavAdd)
            .setTextColor(gray)

        // Pesanan - abu-abu
        findViewById<ImageView>(R.id.iconNavOrders)
            .setColorFilter(gray)

        findViewById<TextView>(R.id.textNavOrders)
            .setTextColor(gray)

        // Profil - oranye (halaman aktif)
        findViewById<ImageView>(R.id.iconNavProfile)
            .setColorFilter(orange)

        findViewById<TextView>(R.id.textNavProfile)
            .setTextColor(orange)

        // Navigasi Home
        navHome.setOnClickListener {
            val intent = Intent(this, HomeActivity::class.java)
            intent.flags =
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP

            startActivity(intent)
        }

        // Navigasi Tambah Produk - Admin saja
        navAdd.setOnClickListener {
            if (isAdmin) {
                startActivity(
                    Intent(this, AddProductActivity::class.java)
                )
            } else {
                Toast.makeText(
                    this,
                    "Menu hanya tersedia untuk Admin",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        // Navigasi Pesanan
        navOrders.setOnClickListener {
            startActivity(
                Intent(this, OrderHistoryActivity::class.java)
            )
        }

        // Profil - tetap di halaman ini
        navProfile.setOnClickListener {
            // Tidak perlu membuka Activity baru
        }
    }

    // =========================
    // CEK ROLE ADMIN / USER
    // =========================

    private fun checkAdminRole() {
        val user = auth.currentUser ?: return

        db.collection("users")
            .document(user.uid)
            .get()
            .addOnSuccessListener { document ->

                val role = (document.getString("role") ?: "user")
                    .lowercase()

                isAdmin = role == "admin"

                // Admin boleh melihat menu Tambah
                // User tidak boleh melihat menu Tambah
                navAdd.visibility = if (isAdmin) {
                    View.VISIBLE
                } else {
                    View.GONE
                }
            }
            .addOnFailureListener {
                isAdmin = false
                navAdd.visibility = View.GONE
            }
    }

    // =========================
    // MEMUAT FOTO PROFIL
    // =========================

    private fun loadSavedPhoto() {
        val savedPhoto = getProfilePhotoFile()

        if (savedPhoto.exists()) {
            val bitmap = BitmapFactory.decodeFile(
                savedPhoto.absolutePath
            )

            if (bitmap != null) {
                ivProfilePhoto.setImageBitmap(bitmap)
            }
        }
    }

    // =========================
    // MEMUAT DATA PROFIL
    // =========================

    private fun loadProfile() {
        val user = auth.currentUser ?: return

        db.collection("users")
            .document(user.uid)
            .get()
            .addOnSuccessListener { document ->

                if (document.exists()) {
                    val savedName = document.getString("name")

                    if (!savedName.isNullOrEmpty()) {
                        etProfileName.setText(savedName)
                    }
                }
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    this,
                    "Gagal memuat profil: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    // =========================
    // SIMPAN PROFIL
    // =========================

    private fun saveProfile() {
        val user = auth.currentUser

        if (user == null) {
            Toast.makeText(
                this,
                "Silakan login kembali",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val name = etProfileName.text.toString().trim()

        if (name.isEmpty()) {
            etProfileName.error = "Nama lengkap harus diisi"
            etProfileName.requestFocus()
            return
        }

        val photoFile = getProfilePhotoFile()

        val profileData = hashMapOf<String, Any>(
            "name" to name,
            "email" to (user.email ?: ""),
            "photoPath" to (
                    selectedPhotoPath
                        ?: if (photoFile.exists()) {
                            photoFile.absolutePath
                        } else {
                            ""
                        }
                    )
        )

        db.collection("users")
            .document(user.uid)
            .set(profileData, SetOptions.merge())
            .addOnSuccessListener {

                Toast.makeText(
                    this,
                    "Profil berhasil disimpan",
                    Toast.LENGTH_SHORT
                ).show()

                selectedPhotoPath = null
            }
            .addOnFailureListener { e ->
                Toast.makeText(
                    this,
                    "Gagal menyimpan profil: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }
}
