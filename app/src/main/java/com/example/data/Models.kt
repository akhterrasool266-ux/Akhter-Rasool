package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

// ==========================================
// 1. Room Database Entities
// ==========================================

@Entity(tableName = "wardrobe_items")
data class WardrobeItem(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val category: String, // "clothes", "jewelry", "shoes", "accessories"
    val imagePath: String, // Can be an asset path (e.g. "asset:clothing_1.png") or a local file URI
    val price: String = "",
    val storeName: String = "My Mirror Boutique",
    val productUrl: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "user_models")
data class UserModel(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val imagePath: String, // Asset path or Local file URI
    val gender: String = "General",
    val isDefault: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "try_on_records")
data class TryOnRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val userModelId: Int,
    val wardrobeItemId: Int,
    val scaleX: Float = 1.0f,
    val scaleY: Float = 1.0f,
    val offsetX: Float = 0.0f,
    val offsetY: Float = 0.0f,
    val rotation: Float = 0.0f,
    val opacity: Float = 1.0f,
    val backgroundRemovalThreshold: Float = 15f, // Tolerance index to key-out background colors
    val bgRemoveColorHex: String = "#FFFFFF", // Keying target color (usually white)
    val aiStyledFeedback: String? = null,
    val isFavorite: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)
