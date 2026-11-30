package com.example.foodmart

import android.os.Bundle
import android.content.Intent
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private var isRegisterMode = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        // Mengatur warna Status Bar FoodMart
        window.statusBarColor = android.graphics.Color.rgb(255, 248, 240)

        // Menggunakan ikon Status Bar berwarna gelap
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            window.decorView.systemUiVisibility =
                window.decorView.systemUiVisibility or
                        android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        }

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Periksa sesi login yang masih aktif
        val currentUser = auth.currentUser
        if (currentUser != null) {
            checkUserRole(currentUser.uid, currentUser.email)
            return
        }

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val tvRegister = findViewById<TextView>(R.id.tvRegister)
        val tvForgotPassword = findViewById<TextView>(R.id.tvForgotPassword)

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(
                    this,
                    "Email dan password harus diisi",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            if (isRegisterMode) {
                auth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            val newUser = auth.currentUser

                            if (newUser != null) {
                                val userData = hashMapOf(
                                    "email" to email,
                                    "role" to "user"
                                )

                                db.collection("users")
                                    .document(newUser.uid)
                                    .set(userData)
                                    .addOnSuccessListener {
                                        Toast.makeText(
                                            this,
                                            "Pendaftaran berhasil!",
                                            Toast.LENGTH_SHORT
                                        ).show()

                                        openHome("user")
                                    }
                                    .addOnFailureListener {
                                        Toast.makeText(
                                            this,
                                            "Akun berhasil dibuat, tetapi data role gagal disimpan.",
                                            Toast.LENGTH_LONG
                                        ).show()

                                        openHome("user")
                                    }
                            }
                        } else {
                            Toast.makeText(
                                this,
                                task.exception?.localizedMessage
                                    ?: "Pendaftaran gagal",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
            } else {
                auth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            val loggedUser = auth.currentUser

                            if (loggedUser != null) {
                                Toast.makeText(
                                    this,
                                    "Login berhasil!",
                                    Toast.LENGTH_SHORT
                                ).show()

                                checkUserRole(
                                    loggedUser.uid,
                                    loggedUser.email
                                )
                            }
                        } else {
                            Toast.makeText(
                                this,
                                task.exception?.localizedMessage
                                    ?: "Login gagal",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
            }
        }

        tvRegister.setOnClickListener {
            isRegisterMode = !isRegisterMode

            if (isRegisterMode) {
                btnLogin.text = "DAFTAR"
                tvRegister.text = "Sudah punya akun? Login"
            } else {
                btnLogin.text = "LOGIN"
                tvRegister.text = "Belum punya akun? Daftar"
            }
        }

        tvForgotPassword.setOnClickListener {
            val email = etEmail.text.toString().trim()

            if (email.isEmpty()) {
                etEmail.error = "Masukkan email terlebih dahulu"
                return@setOnClickListener
            }

            auth.sendPasswordResetEmail(email)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Toast.makeText(
                            this,
                            "Link reset password telah dikirim ke email",
                            Toast.LENGTH_LONG
                        ).show()
                    } else {
                        Toast.makeText(
                            this,
                            task.exception?.localizedMessage
                                ?: "Gagal mengirim email reset",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
        }
    }

    // Memeriksa role akun dari Firestore
    private fun checkUserRole(uid: String, email: String?) {
        db.collection("users")
            .document(uid)
            .get()
            .addOnSuccessListener { document ->

                if (document.exists()) {
                    val role = document.getString("role") ?: "user"

                    // Jika dokumen sudah ada tetapi role belum ada
                    if (!document.contains("role")) {
                        db.collection("users")
                            .document(uid)
                            .update("role", "user")
                            .addOnCompleteListener {
                                openHome("user")
                            }
                    } else {
                        openHome(role)
                    }

                } else {
                    // Akun lama yang belum mempunyai dokumen users
                    val userData = hashMapOf(
                        "email" to (email ?: ""),
                        "role" to "user"
                    )

                    db.collection("users")
                        .document(uid)
                        .set(userData)
                        .addOnSuccessListener {
                            openHome("user")
                        }
                        .addOnFailureListener {
                            openHome("user")
                        }
                }
            }
            .addOnFailureListener {
                Toast.makeText(
                    this,
                    "Gagal memeriksa role akun",
                    Toast.LENGTH_LONG
                ).show()

                openHome("user")
            }
    }

    private fun openHome(role: String) {
        val intent = Intent(this, HomeActivity::class.java)
        intent.putExtra("USER_ROLE", role)
        startActivity(intent)
        finish()
    }
}
