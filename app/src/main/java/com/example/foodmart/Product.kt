package com.example.foodmart

data class Product(
    var id: String = "",
    var name: String = "",
    var category: String = "",
    var description: String = "",
    var price: Long = 0,
    var imageUrl: String = "",
    var initialStock: Int = 0,
    var sold: Int = 0,
    var stock: Int = 0
)
