package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

class MirrorRepository(
    private val context: Context,
    private val dao: MirrorDao
) {
    val allWardrobeItems: Flow<List<WardrobeItem>> = dao.getAllWardrobeItems()
    val allUserModels: Flow<List<UserModel>> = dao.getAllUserModels()
    val allTryOnRecords: Flow<List<TryOnRecord>> = dao.getAllTryOnRecords()

    fun getRecordsByCategory(category: String): Flow<List<WardrobeItem>> {
        return dao.getWardrobeItemsByCategory(category)
    }

    suspend fun insertWardrobeItem(item: WardrobeItem): Long = withContext(Dispatchers.IO) {
        dao.insertWardrobeItem(item)
    }

    suspend fun deleteWardrobeItem(item: WardrobeItem) = withContext(Dispatchers.IO) {
        dao.deleteWardrobeItem(item)
    }

    suspend fun insertUserModel(model: UserModel): Long = withContext(Dispatchers.IO) {
        dao.insertUserModel(model)
    }

    suspend fun deleteUserModel(model: UserModel) = withContext(Dispatchers.IO) {
        dao.deleteUserModel(model)
    }

    suspend fun findUserModelById(id: Int): UserModel? = withContext(Dispatchers.IO) {
        dao.getUserModelById(id)
    }

    suspend fun findWardrobeItemById(id: Int): WardrobeItem? = withContext(Dispatchers.IO) {
        dao.getWardrobeItemById(id)
    }

    suspend fun insertTryOnRecord(record: TryOnRecord): Long = withContext(Dispatchers.IO) {
        dao.insertTryOnRecord(record)
    }

    suspend fun updateTryOnRecord(record: TryOnRecord) = withContext(Dispatchers.IO) {
        dao.updateTryOnRecord(record)
    }

    suspend fun deleteTryOnRecord(record: TryOnRecord) = withContext(Dispatchers.IO) {
        dao.deleteTryOnRecord(record)
    }

    // --- Prepopulate beautiful models and closet items if database is blank ---
    suspend fun prepopulateIfNeeded() = withContext(Dispatchers.IO) {
        // 1. Check user models
        val existingModels = dao.getAllUserModels().first()
        if (existingModels.isEmpty()) {
            Log.d("MirrorRepository", "Prepopulating user models...")
            val models = listOf(
                UserModel(
                    name = "Olivia (Classic Fit)",
                    imagePath = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?q=80&w=600",
                    gender = "Female",
                    isDefault = true
                ),
                UserModel(
                    name = "David (Athletic Sport)",
                    imagePath = "https://images.unsplash.com/photo-1506794778202-cad84cf45f1d?q=80&w=600",
                    gender = "Male",
                    isDefault = false
                ),
                UserModel(
                    name = "Sophia (Minimalist)",
                    imagePath = "https://images.unsplash.com/photo-1534528741775-53994a69daeb?q=80&w=600",
                    gender = "Female",
                    isDefault = false
                )
            )
            for (m in models) {
                dao.insertUserModel(m)
            }
        }

        // 2. Check wardrobe items
        val existingWardrobe = dao.getAllWardrobeItems().first()
        if (existingWardrobe.isEmpty()) {
            Log.d("MirrorRepository", "Prepopulating wardrobe catalogs...")
            val sampleItems = listOf(
                // Clothes
                WardrobeItem(
                    name = "Classic Indigo Denim Jacket",
                    category = "clothes",
                    imagePath = "https://images.unsplash.com/photo-1576995853123-5a10305d93c0?q=80&w=600",
                    price = "$68.00",
                    storeName = "Levi Store"
                ),
                WardrobeItem(
                    name = "Retro Scarlet Floral Dress",
                    category = "clothes",
                    imagePath = "https://images.unsplash.com/photo-1596755094514-f87e34085b2c?q=80&w=600",
                    price = "$89.50",
                    storeName = "Zara Fashion"
                ),
                WardrobeItem(
                    name = "Classic Neutral Trenchcoat",
                    category = "clothes",
                    imagePath = "https://images.unsplash.com/photo-1591047139829-d91aecb6caea?q=80&w=600",
                    price = "$145.00",
                    storeName = "H&M Standard"
                ),
                // Jewelry
                WardrobeItem(
                    name = "Exquisite 18K Gold Curb Chain",
                    category = "jewelry",
                    imagePath = "https://images.unsplash.com/photo-1599643478518-a784e5dc4c8f?q=80&w=600",
                    price = "$249.00",
                    storeName = "Tiffany Co."
                ),
                WardrobeItem(
                    name = "Minimalist Silver Choker",
                    category = "jewelry",
                    imagePath = "https://images.unsplash.com/photo-1605100804763-247f67b3557e?q=80&w=600",
                    price = "$54.00",
                    storeName = "Pandora"
                ),
                // Accessories
                WardrobeItem(
                    name = "Black Polarized Aviators",
                    category = "accessories",
                    imagePath = "https://images.unsplash.com/photo-1511499767150-a48a237f0083?q=80&w=600",
                    price = "$120.00",
                    storeName = "Ray-Ban"
                ),
                WardrobeItem(
                    name = "Chronograph Slate Leather Watch",
                    category = "accessories",
                    imagePath = "https://images.unsplash.com/photo-1524592094714-0f0654e20314?q=80&w=600",
                    price = "$180.00",
                    storeName = "Fossil"
                ),
                // Shoes
                WardrobeItem(
                    name = "Vintage Tan Suede Chelsea Boots",
                    category = "shoes",
                    imagePath = "https://images.unsplash.com/photo-1520639888713-7851133b1ed0?q=80&w=600",
                    price = "$110.00",
                    storeName = "Timberland"
                ),
                WardrobeItem(
                    name = "Classic Retro Core White Sneakers",
                    category = "shoes",
                    imagePath = "https://images.unsplash.com/photo-1549298916-b41d501d3772?q=80&w=600",
                    price = "$75.00",
                    storeName = "Adidas Originals"
                )
            )
            for (item in sampleItems) {
                dao.insertWardrobeItem(item)
            }
        }
    }

    // ==========================================
    // 3. Gemini Multimodal Analysis Pipeline
    // ==========================================

    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * Sends both the user's base photo and the tried-on clothing item photo to Gemini
     * for style advice and virtual fit feedback.
     */
    suspend fun requestSmartStyleAnalysis(
        modelBitmap: Bitmap,
        clothingBitmap: Bitmap,
        clothingName: String,
        category: String
    ): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext "API Configuration Notice: Please configure your GEMINI_API_KEY in the Secrets panel in AI Studio to enable live AI fit feedback!"
        }

        try {
            // Compress and convert bitmaps to base64
            val modelB64 = modelBitmap.toBase64()
            val clothingB64 = clothingBitmap.toBase64()

            // Prepare prompt
            val prompt = """
                You are a professional AI Virtual Try-On Fitting Room Specialist and Fashion Stylist in the "My Mirror" app.
                Observe the attached two photos:
                - Photo 1: The user (model posture / facial shape).
                - Photo 2: The shopping product item ("$clothingName" in the category "$category").

                Provide a highly structured, stylish, friendly virtual try-on evaluation. Do not address yourself or write greeting intros. Go straight to providing the structured report. Include:
                1. **Style Harmony (Score out of 100)**: Calculate a realistic fashion matching affinity index based on colors, proportions, and aesthetic.
                2. **Fit Proportions Analysis**: How well this style, length, cut, and form factors drape or fit on this specific person's body structure.
                3. **Visual Color Chemistry**: Does the clothing color complement the user's skin tone, undertones, and hair? 
                4. **Accessorizing & Coordinate Recommendations**: Direct tips on how to style, what shoes, outerwear, or jewelry (from the same app) would make this complete.
                5. **Sizing & Event Suitability**: Best sizing fit guidelines (e.g., Slim, Oversized, Standard) and occasions this outfit shines (e.g., Casual dates, Office, Formal events).

                Keep the tone warm, modern, encouraging, and write in highly readable, beautifully formatted paragraphs with elegant bold list keywords.
            """.trimIndent()

            // Construct JSON request body manually using org.json to avoid versioning compatibility issues.
            val contentsArray = JSONArray().apply {
                put(JSONObject().apply {
                    put("parts", JSONArray().apply {
                        put(JSONObject().apply { put("text", prompt) })
                        put(JSONObject().apply {
                            put("inlineData", JSONObject().apply {
                                put("mimeType", "image/jpeg")
                                put("data", modelB64)
                            })
                        })
                        put(JSONObject().apply {
                            put("inlineData", JSONObject().apply {
                                put("mimeType", "image/jpeg")
                                put("data", clothingB64)
                            })
                        })
                    })
                })
            }

            val requestJson = JSONObject().apply {
                put("contents", contentsArray)
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.5f)
                })
            }

            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey"
            val requestBody = requestJson.toString().toRequestBody("application/json".toMediaType())

            val request = Request.Builder()
                .url(endpoint)
                .post(requestBody)
                .build()

            okHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext "AI Stylist is temporarily resting. Code: ${response.code}"
                }
                val bodyStr = response.body?.string() ?: return@withContext "Style feedback response was empty."
                val responseJson = JSONObject(bodyStr)
                val candidates = responseJson.optJSONArray("candidates")
                if (candidates != null && candidates.length() > 0) {
                    val candidate = candidates.getJSONObject(0)
                    val content = candidate.optJSONObject("content")
                    val parts = content?.optJSONArray("parts")
                    if (parts != null && parts.length() > 0) {
                        return@withContext parts.getJSONObject(0).optString("text", "Style review failed to parse.")
                    }
                }
                "We couldn't generate clothing analysis right now."
            }
        } catch (e: Exception) {
            Log.e("MirrorRepository", "Error requesting AI review", e)
            "AI Service Link Intercepted: Could not fetch styling guidelines. (${e.localizedMessage})"
        }
    }

    /**
     * Util helper to safely download a public URL to a Local Bitmap inside Dispatchers.IO
     * so it can be handled or layered.
     */
    suspend fun downloadBitmapFromUrl(imageUrl: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val url = URL(imageUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.doInput = true
            connection.connect()
            val input: InputStream = connection.inputStream
            BitmapFactory.decodeStream(input)
        } catch (e: Exception) {
            Log.e("MirrorRepository", "Failed to download image URL: $imageUrl", e)
            null
        }
    }

    private fun Bitmap.toBase64(): String {
        val outputStream = ByteArrayOutputStream()
        // Compress heavily to conserve text token load while preserving quality for vision model
        compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }
}
