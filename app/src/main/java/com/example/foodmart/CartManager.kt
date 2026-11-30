package com.example.foodmart

data class CartItem(
    var product: Product,
    var quantity: Int
)

object CartManager {

    private val items = mutableListOf<CartItem>()

    // Semua produk dalam keranjang
    fun getItems(): List<CartItem> {
        return items.toList()
    }

    // Jumlah jenis produk dalam keranjang
    fun getItemCount(): Int {
        return items.size
    }

    // Total jumlah barang
    fun getTotalQuantity(): Int {
        return items.sumOf { it.quantity }
    }

    // Total harga keranjang
    fun getTotalPrice(): Long {
        return items.sumOf { it.product.price * it.quantity }
    }

    // Alias untuk kode baru
    fun getTotal(): Long {
        return getTotalPrice()
    }

    // Subtotal per item
    fun getSubtotal(item: CartItem): Long {
        return item.product.price * item.quantity
    }

    // Tambahkan produk (fungsi lama)
    fun addItem(product: Product, quantity: Int): Boolean {
        if (quantity <= 0) return false
        if (product.stock <= 0) return false

        val existingItem = items.find {
            it.product.id == product.id
        }

        if (existingItem != null) {
            val newQuantity = existingItem.quantity + quantity

            if (newQuantity > product.stock) {
                return false
            }

            existingItem.quantity = newQuantity
            existingItem.product = product
        } else {
            if (quantity > product.stock) return false

            items.add(
                CartItem(
                    product = product,
                    quantity = quantity
                )
            )
        }

        return true
    }

    // Alias untuk DetailProductActivity
    fun addProduct(product: Product, quantity: Int): Boolean {
        return addItem(product, quantity)
    }

    // Ubah jumlah produk
    fun updateQuantity(productId: String, quantity: Int): Boolean {
        val item = items.find {
            it.product.id == productId
        } ?: return false

        if (quantity <= 0) {
            items.remove(item)
            return true
        }

        if (quantity > item.product.stock) {
            return false
        }

        item.quantity = quantity
        return true
    }

    // Hapus produk (fungsi lama)
    fun removeItem(productId: String) {
        items.removeAll {
            it.product.id == productId
        }
    }

    // Alias untuk CartAdapter
    fun removeProduct(productId: String) {
        removeItem(productId)
    }

    // Kosongkan keranjang
    fun clearCart() {
        items.clear()
    }

    // Periksa keranjang kosong
    fun isEmpty(): Boolean {
        return items.isEmpty()
    }
}
