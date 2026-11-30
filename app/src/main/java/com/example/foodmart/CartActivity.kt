package com.example.foodmart

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.NumberFormat
import java.util.Locale

class CartActivity : AppCompatActivity() {

    private lateinit var cartAdapter: CartAdapter

    private lateinit var cartItemsContainer: LinearLayout
    private lateinit var tvCartItemCount: TextView
    private lateinit var layoutEmptyCart: View

    private lateinit var tvCartSubtotal: TextView
    private lateinit var tvCartShipping: TextView
    private lateinit var tvCartTotal: TextView

    private lateinit var btnCheckout: Button
    private lateinit var btnBackCart: Button

    private val rupiahFormat =
        NumberFormat.getCurrencyInstance(Locale("id", "ID"))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cart)

        initViews()
        setupCart()
        setupButtons()
        refreshCart()
    }

    private fun initViews() {
        cartItemsContainer =
            findViewById(R.id.cartItemsContainer)

        tvCartItemCount =
            findViewById(R.id.tvCartItemCount)

        layoutEmptyCart =
            findViewById(R.id.layoutEmptyCart)

        tvCartSubtotal =
            findViewById(R.id.tvCartSubtotal)

        tvCartShipping =
            findViewById(R.id.tvCartShipping)

        tvCartTotal =
            findViewById(R.id.tvCartTotal)

        btnCheckout =
            findViewById(R.id.btnCheckout)

        btnBackCart =
            findViewById(R.id.btnBackCart)
    }

    private fun setupCart() {
        cartAdapter = CartAdapter(
            context = this,
            container = cartItemsContainer,
            onCartChanged = {
                refreshCart()
            }
        )
    }

    private fun setupButtons() {
        btnBackCart.setOnClickListener {
            finish()
        }

        btnCheckout.setOnClickListener {
            if (CartManager.isEmpty()) {
                Toast.makeText(
                    this,
                    "Keranjang masih kosong",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                val intent = Intent(
                    this,
                    CheckoutActivity::class.java
                )
                startActivity(intent)
            }
        }
    }

    private fun refreshCart() {
        val items = CartManager.getItems()
        val isEmpty = items.isEmpty()

        // Tampilan keranjang kosong
        layoutEmptyCart.visibility =
            if (isEmpty) View.VISIBLE else View.GONE

        cartItemsContainer.visibility =
            if (isEmpty) View.GONE else View.VISIBLE

        btnCheckout.isEnabled = !isEmpty

        // Jumlah jenis produk
        tvCartItemCount.text = if (isEmpty) {
            "0 Produk"
        } else {
            "${items.size} Produk"
        }

        // Refresh daftar produk
        cartAdapter.refresh()

        // Perhitungan harga
        val subtotal = CartManager.getTotalPrice()
        val shipping = 0L
        val total = subtotal + shipping

        tvCartSubtotal.text = rupiahFormat.format(subtotal)
        tvCartShipping.text = rupiahFormat.format(shipping)
        tvCartTotal.text = rupiahFormat.format(total)
    }

    override fun onResume() {
        super.onResume()

        if (::cartAdapter.isInitialized) {
            refreshCart()
        }
    }
}
