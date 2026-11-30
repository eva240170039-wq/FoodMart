package com.example.foodmart

import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.text.NumberFormat
import java.util.Locale

class ProductAdapter(
    private val productList: ArrayList<Product>,
    private val onProductClick: (Product) -> Unit
) : RecyclerView.Adapter<ProductAdapter.ProductViewHolder>() {

    class ProductViewHolder(itemView: View) :
        RecyclerView.ViewHolder(itemView) {

        val ivProduct: ImageView =
            itemView.findViewById(R.id.ivProduct)

        val tvProductName: TextView =
            itemView.findViewById(R.id.tvProductName)

        val tvProductCategory: TextView =
            itemView.findViewById(R.id.tvProductCategory)

        val tvProductPrice: TextView =
            itemView.findViewById(R.id.tvProductPrice)

        val tvProductStock: TextView =
            itemView.findViewById(R.id.tvProductStock)

        val tvProductSold: TextView =
            itemView.findViewById(R.id.tvProductSold)

        val tvProductStockStatus: TextView =
            itemView.findViewById(R.id.tvProductStockStatus)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ProductViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product, parent, false)

        return ProductViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: ProductViewHolder,
        position: Int
    ) {
        val product = productList[position]

        // Nama produk
        holder.tvProductName.text = product.name

        // Kategori
        holder.tvProductCategory.text = product.category

        // Harga
        val formatter = NumberFormat.getCurrencyInstance(
            Locale("id", "ID")
        )

        holder.tvProductPrice.text = formatter.format(product.price)

        // Stok tersedia
        holder.tvProductStock.text = "Stok: ${product.stock}"

        // Jumlah terjual
        holder.tvProductSold.text = "Terjual: ${product.sold}"

        // Status stok
        when {
            product.stock <= 0 -> {
                holder.tvProductStockStatus.text = "Stok Habis"
                holder.tvProductStockStatus.setTextColor(
                    android.graphics.Color.parseColor("#D32F2F")
                )
            }

            product.stock <= 5 -> {
                holder.tvProductStockStatus.text = "Stok Menipis"
                holder.tvProductStockStatus.setTextColor(
                    android.graphics.Color.parseColor("#EF6C00")
                )
            }

            else -> {
                holder.tvProductStockStatus.text = "Tersedia"
                holder.tvProductStockStatus.setTextColor(
                    android.graphics.Color.parseColor("#2E7D32")
                )
            }
        }

        // Gambar default
        holder.ivProduct.setImageResource(
            android.R.drawable.ic_menu_gallery
        )

        // Menampilkan gambar produk dari penyimpanan lokal
        if (product.imageUrl.isNotEmpty()) {

            val imageFile = File(product.imageUrl)

            if (imageFile.exists()) {

                val bitmap = BitmapFactory.decodeFile(
                    imageFile.absolutePath
                )

                if (bitmap != null) {
                    holder.ivProduct.setImageBitmap(bitmap)
                }
            }
        }

        // Klik produk untuk membuka detail
        holder.itemView.setOnClickListener {
            onProductClick(product)
        }
    }

    override fun getItemCount(): Int {
        return productList.size
    }
}