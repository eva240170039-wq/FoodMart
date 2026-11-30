package com.example.foodmart

import android.content.Context
import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File
import java.text.NumberFormat
import java.util.Locale

class CartAdapter(
    private val context: Context,
    private val container: LinearLayout,
    private val onCartChanged: () -> Unit
) {

    private val rupiahFormat = NumberFormat.getCurrencyInstance(
        Locale("id", "ID")
    )

    fun refresh() {
        container.removeAllViews()

        val items = CartManager.getItems()

        for (item in items) {
            val view = LayoutInflater.from(context)
                .inflate(R.layout.item_cart, container, false)

            val ivProduct = view.findViewById<ImageView>(R.id.ivCartProduct)
            val tvName = view.findViewById<TextView>(R.id.tvCartProductName)
            val tvPrice = view.findViewById<TextView>(R.id.tvCartProductPrice)
            val tvSubtotal = view.findViewById<TextView>(R.id.tvCartProductSubtotal)
            val tvQuantity = view.findViewById<TextView>(R.id.tvCartQuantity)

            val btnMinus = view.findViewById<Button>(R.id.btnCartMinus)
            val btnPlus = view.findViewById<Button>(R.id.btnCartPlus)
            val btnRemove = view.findViewById<TextView>(R.id.btnRemoveCartItem)

            val product = item.product

            tvName.text = product.name
            tvPrice.text = rupiahFormat.format(product.price)
            tvQuantity.text = item.quantity.toString()
            tvSubtotal.text = rupiahFormat.format(
                product.price * item.quantity
            )

            // Menampilkan foto produk dari penyimpanan lokal
            if (product.imageUrl.isNotEmpty()) {
                try {
                    val file = File(product.imageUrl)

                    if (file.exists()) {
                        val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                        ivProduct.setImageBitmap(bitmap)
                    } else {
                        ivProduct.setImageResource(
                            android.R.drawable.ic_menu_gallery
                        )
                    }
                } catch (e: Exception) {
                    ivProduct.setImageResource(
                        android.R.drawable.ic_menu_gallery
                    )
                }
            } else {
                ivProduct.setImageResource(
                    android.R.drawable.ic_menu_gallery
                )
            }

            // Tombol mengurangi jumlah produk
            btnMinus.setOnClickListener {
                if (item.quantity > 1) {
                    CartManager.updateQuantity(
                        product.id,
                        item.quantity - 1
                    )
                    onCartChanged()
                }
            }

            // Tombol menambah jumlah produk
            btnPlus.setOnClickListener {
                if (item.quantity < product.stock) {
                    CartManager.updateQuantity(
                        product.id,
                        item.quantity + 1
                    )
                    onCartChanged()
                }
            }

            // Menghapus produk dari keranjang
            btnRemove.setOnClickListener {
                CartManager.removeProduct(product.id)
                onCartChanged()
            }

            container.addView(view)
        }
    }
}
