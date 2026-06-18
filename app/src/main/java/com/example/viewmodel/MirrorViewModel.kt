package com.example.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

sealed interface AiFeedbackState {
    object Idle : AiFeedbackState
    object Loading : AiFeedbackState
    data class Success(val feedback: String) : AiFeedbackState
    data class Error(val message: String) : AiFeedbackState
}

class MirrorViewModel(
    application: Application,
    private val repository: MirrorRepository
) : AndroidViewModel(application) {

    // --- Database Streams ---
    val wardrobeItems: StateFlow<List<WardrobeItem>> = repository.allWardrobeItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val userModels: StateFlow<List<UserModel>> = repository.allUserModels
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tryOnRecords: StateFlow<List<TryOnRecord>> = repository.allTryOnRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Active Workspace Selection ---
    val selectedUserModel = MutableStateFlow<UserModel?>(null)
    val selectedWardrobeItem = MutableStateFlow<WardrobeItem?>(null)

    // Cached models and closets loaded into active Bitmaps for the canvas
    val modelBitmapState = MutableStateFlow<Bitmap?>(null)
    val originalClothingBitmapState = MutableStateFlow<Bitmap?>(null)
    val processedClothingBitmapState = MutableStateFlow<Bitmap?>(null)

    // --- Interactive Canvas State ---
    val canvasOffsetX = MutableStateFlow(0f)
    val canvasOffsetY = MutableStateFlow(0f)
    val canvasScale = MutableStateFlow(1.0f)
    val canvasRotation = MutableStateFlow(0f)
    val clothingOpacity = MutableStateFlow(1.0f)

    // Background Removal Settings
    val bgRemovalEnabled = MutableStateFlow(true)
    val bgRemoveColorHex = MutableStateFlow("#FFFFFF") // default is white background
    val bgRemovalThreshold = MutableStateFlow(35f) // tolerance index

    // --- AI Fitting Room State ---
    val aiFeedback = MutableStateFlow<AiFeedbackState>(AiFeedbackState.Idle)

    // Is loading state for general network operations
    val isDownloading = MutableStateFlow(false)

    init {
        // Run prepopulation check on initialization
        viewModelScope.launch {
            try {
                repository.prepopulateIfNeeded()
                // Set default selections once prepopulated
                userModels.filter { it.isNotEmpty() }.first().let { list ->
                    if (selectedUserModel.value == null) {
                        selectUserModel(list.first())
                    }
                }
                wardrobeItems.filter { it.isNotEmpty() }.first().let { list ->
                    if (selectedWardrobeItem.value == null) {
                        selectWardrobeItem(list.first())
                    }
                }
            } catch (e: Exception) {
                Log.e("MirrorViewModel", "Setup prepopulation error", e)
            }
        }
    }

    // --- Database Ops (Wardrobe & Custom Portraits) ---
    fun addWardrobeItem(name: String, category: String, uriString: String, price: String, store: String) {
        viewModelScope.launch {
            val item = WardrobeItem(
                name = name,
                category = category,
                imagePath = uriString,
                price = price,
                storeName = store
            )
            repository.insertWardrobeItem(item)
        }
    }

    fun removeWardrobeItem(item: WardrobeItem) {
        viewModelScope.launch {
            repository.deleteWardrobeItem(item)
            if (selectedWardrobeItem.value?.id == item.id) {
                selectedWardrobeItem.value = null
                processedClothingBitmapState.value = null
                originalClothingBitmapState.value = null
            }
        }
    }

    fun addUserModel(name: String, uriString: String) {
        viewModelScope.launch {
            val model = UserModel(
                name = name,
                imagePath = uriString,
                gender = "Custom",
                isDefault = false
            )
            repository.insertUserModel(model)
        }
    }

    fun removeUserModel(model: UserModel) {
        viewModelScope.launch {
            repository.deleteUserModel(model)
            if (selectedUserModel.value?.id == model.id) {
                selectedUserModel.value = null
                modelBitmapState.value = null
            }
        }
    }

    // --- Session Selection handlers ---
    fun selectUserModel(model: UserModel) {
        selectedUserModel.value = model
        viewModelScope.launch {
            isDownloading.value = true
            val bitmap = repository.downloadBitmapFromUrl(model.imagePath)
            modelBitmapState.value = bitmap
            isDownloading.value = false
        }
    }

    fun selectWardrobeItem(item: WardrobeItem) {
        selectedWardrobeItem.value = item
        resetCanvasTransformations()
        viewModelScope.launch {
            isDownloading.value = true
            aiFeedback.value = AiFeedbackState.Idle
            val bitmap = repository.downloadBitmapFromUrl(item.imagePath)
            originalClothingBitmapState.value = bitmap
            if (bitmap != null) {
                triggerBackgroundRemoval()
            } else {
                processedClothingBitmapState.value = null
            }
            isDownloading.value = false
        }
    }

    // --- Interactive Canvas Reset ---
    fun resetCanvasTransformations() {
        canvasOffsetX.value = 0f
        canvasOffsetY.value = 0f
        canvasScale.value = 1.0f
        canvasRotation.value = 0f
        clothingOpacity.value = 1.0f
    }

    // --- Background Removal Shader Simulation ---
    fun updateBackgroundRemovalSettings(hexColor: String, threshold: Float, enabled: Boolean) {
        bgRemoveColorHex.value = hexColor
        bgRemovalThreshold.value = threshold
        bgRemovalEnabled.value = enabled
        triggerBackgroundRemoval()
    }

    private fun triggerBackgroundRemoval() {
        val original = originalClothingBitmapState.value ?: return
        if (!bgRemovalEnabled.value) {
            processedClothingBitmapState.value = original
            return
        }

        viewModelScope.launch {
            processedClothingBitmapState.value = applyChromaKeyBackgroundRemoval(
                original,
                bgRemoveColorHex.value,
                bgRemovalThreshold.value
            )
        }
    }

    /**
     * Loops through bitmap pixels on Dispatchers.Default, matching a specific hex color code
     * within a delta threshold tolerance. Pixels matching the criteria are rendered fully transparent,
     * isolating shirts, jewellery, coats, accessories, and pants instantly.
     */
    private suspend fun applyChromaKeyBackgroundRemoval(
        source: Bitmap,
        targetColorHex: String,
        tolerance: Float
    ): Bitmap = withContext(Dispatchers.Default) {
        try {
            // Parse target hex safely
            val cleanedHex = targetColorHex.trim().replace("#", "")
            val targetColorInt = Color.parseColor("#$cleanedHex")
            val tr = Color.red(targetColorInt)
            val tg = Color.green(targetColorInt)
            val tb = Color.blue(targetColorInt)

            val width = source.width
            val height = source.height
            val resultBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

            val pixels = IntArray(width * height)
            source.getPixels(pixels, 0, width, 0, 0, width, height)

            for (i in pixels.indices) {
                val pixel = pixels[i]
                if (pixel == Color.TRANSPARENT) continue

                val pr = Color.red(pixel)
                val pg = Color.green(pixel)
                val pb = Color.blue(pixel)

                // Calculate Euclidean color distance
                val distance = sqrt(
                    ((pr - tr) * (pr - tr) + (pg - tg) * (pg - tg) + (pb - tb) * (pb - tb)).toDouble()
                ).toFloat()

                if (distance <= tolerance) {
                    pixels[i] = Color.TRANSPARENT
                }
            }

            resultBitmap.setPixels(pixels, 0, width, 0, 0, width, height)
            resultBitmap
        } catch (e: Exception) {
            Log.e("MirrorViewModel", "Erasing background error", e)
            source // Return original on malfunction safely
        }
    }

    // ==========================================
    // Live AI Styled Virtual Trial Room Request
    // ==========================================
    fun generateAiStyleInsights() {
        val userImg = modelBitmapState.value
        val productImg = originalClothingBitmapState.value
        val prodItem = selectedWardrobeItem.value

        if (userImg == null || productImg == null || prodItem == null) {
            aiFeedback.value = AiFeedbackState.Error("Please ensure both a model portrait and a shopping item are loaded in the fitting workspace!")
            return
        }

        aiFeedback.value = AiFeedbackState.Loading

        viewModelScope.launch {
            try {
                val feedback = repository.requestSmartStyleAnalysis(
                    modelBitmap = userImg,
                    clothingBitmap = productImg,
                    clothingName = prodItem.name,
                    category = prodItem.category
                )
                aiFeedback.value = AiFeedbackState.Success(feedback)
            } catch (e: Exception) {
                aiFeedback.value = AiFeedbackState.Error("Stylist Connection Error: ${e.localizedMessage}")
            }
        }
    }

    // --- Save Current Session as Creation Record in local DB ---
    fun saveCurrentSessionToHistory(title: String) {
        val uModel = selectedUserModel.value ?: return
        val wItem = selectedWardrobeItem.value ?: return
        val feedbackText = (aiFeedback.value as? AiFeedbackState.Success)?.feedback

        viewModelScope.launch {
            val record = TryOnRecord(
                title = title.ifBlank { "My Mirror Style - ${wItem.name}" },
                userModelId = uModel.id,
                wardrobeItemId = wItem.id,
                scaleX = canvasScale.value,
                offsetX = canvasOffsetX.value,
                offsetY = canvasOffsetY.value,
                rotation = canvasRotation.value,
                opacity = clothingOpacity.value,
                backgroundRemovalThreshold = bgRemovalThreshold.value,
                bgRemoveColorHex = bgRemoveColorHex.value,
                aiStyledFeedback = feedbackText
            )
            repository.insertTryOnRecord(record)
        }
    }

    fun deleteSessionRecord(record: TryOnRecord) {
        viewModelScope.launch {
            repository.deleteTryOnRecord(record)
        }
    }

    // --- Loads saved history record parameters back into workspace ---
    fun loadSavedSessionIntoWorkspace(record: TryOnRecord) {
        viewModelScope.launch {
            isDownloading.value = true
            val m = repository.findUserModelById(record.userModelId)
            val w = repository.findWardrobeItemById(record.wardrobeItemId)

            if (m != null) {
                selectedUserModel.value = m
                modelBitmapState.value = repository.downloadBitmapFromUrl(m.imagePath)
            }
            if (w != null) {
                selectedWardrobeItem.value = w
                originalClothingBitmapState.value = repository.downloadBitmapFromUrl(w.imagePath)

                // Apply parameters
                canvasScale.value = record.scaleX
                canvasOffsetX.value = record.offsetX
                canvasOffsetY.value = record.offsetY
                canvasRotation.value = record.rotation
                clothingOpacity.value = record.opacity
                bgRemovalThreshold.value = record.backgroundRemovalThreshold
                bgRemoveColorHex.value = record.bgRemoveColorHex

                triggerBackgroundRemoval()

                if (record.aiStyledFeedback != null) {
                    aiFeedback.value = AiFeedbackState.Success(record.aiStyledFeedback)
                } else {
                    aiFeedback.value = AiFeedbackState.Idle
                }
            }
            isDownloading.value = false
        }
    }
}

class MirrorViewModelFactory(
    private val application: Application,
    private val repository: MirrorRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MirrorViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MirrorViewModel(application, repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
