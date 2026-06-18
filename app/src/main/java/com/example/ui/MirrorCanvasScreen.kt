package com.example.ui

import android.graphics.Bitmap
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.viewmodel.AiFeedbackState
import com.example.viewmodel.MirrorViewModel
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MirrorCanvasScreen(
    viewModel: MirrorViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToStyling: () -> Unit
) {
    val selectedModel by viewModel.selectedUserModel.collectAsStateWithLifecycle()
    val selectedItem by viewModel.selectedWardrobeItem.collectAsStateWithLifecycle()

    val modelBitmap by viewModel.modelBitmapState.collectAsStateWithLifecycle()
    val processedClothingBitmap by viewModel.processedClothingBitmapState.collectAsStateWithLifecycle()
    val isDownloading by viewModel.isDownloading.collectAsStateWithLifecycle()

    // Grab canvas states
    val offsetX by viewModel.canvasOffsetX.collectAsStateWithLifecycle()
    val offsetY by viewModel.canvasOffsetY.collectAsStateWithLifecycle()
    val scale by viewModel.canvasScale.collectAsStateWithLifecycle()
    val rotation by viewModel.canvasRotation.collectAsStateWithLifecycle()
    val opacity by viewModel.clothingOpacity.collectAsStateWithLifecycle()

    // Grab bg removal states
    val bgRemovalEnabled by viewModel.bgRemovalEnabled.collectAsStateWithLifecycle()
    val bgRemoveColorHex by viewModel.bgRemoveColorHex.collectAsStateWithLifecycle()
    val bgRemovalThreshold by viewModel.bgRemovalThreshold.collectAsStateWithLifecycle()

    var showSaveRecordDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Virtual Mirror Workspace", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to list"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.resetCanvasTransformations() },
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Reset fitting adjustments"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // 1. Mirror Canvas Panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1.3f)
                    .background(Color.Black)
                    .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                    .testTag("fitting_canvas"),
                contentAlignment = Alignment.Center
            ) {
                if (isDownloading) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Loading garments into mirror...",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    }
                } else if (modelBitmap == null) {
                    Text(
                        text = "Take/Upload a Portrait in 'Models' tab to fit garment on your image",
                        color = Color.LightGray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                } else {
                    // Touch alignment canvas box
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, rot ->
                                    viewModel.canvasScale.value = (viewModel.canvasScale.value * zoom).coerceIn(0.2f, 5.0f)
                                    viewModel.canvasRotation.value += rot
                                    viewModel.canvasOffsetX.value += pan.x
                                    viewModel.canvasOffsetY.value += pan.y
                                }
                            }
                    ) {
                        // Background Layer: User Model Portrait
                        modelBitmap?.let { bmp ->
                            androidx.compose.foundation.Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Active Model Background",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }

                        // Layer Cover Ambient Vignette
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.05f))
                        )

                        // Foregound Layer: The Transparent garment
                        processedClothingBitmap?.let { bmp ->
                            androidx.compose.foundation.Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Active garment Overlay",
                                modifier = Modifier
                                    .size(200.dp) // Standard loading box sizing, fully custom adjusted
                                    .align(Alignment.Center)
                                    .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        rotationZ = rotation,
                                        alpha = opacity
                                    ),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }

                    // Floating Interactive Pointer Guidance Icon
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(12.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.5f))
                            .padding(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ZoomOutMap,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                "Drag & Pinch Workspace",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // 2. Control adjustment deck
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header of adjustment menu
                Text(
                    text = "Fitting Adjustments Deck",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )

                // Slider Control Sets
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Scale slider
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.PhotoSizeSelectLarge, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Scale", fontSize = 12.sp, modifier = Modifier.width(60.dp))
                            Slider(
                                value = scale,
                                onValueChange = { viewModel.canvasScale.value = it },
                                valueRange = 0.2f..4.0f,
                                modifier = Modifier.weight(1f).testTag("scale_slider")
                            )
                            Text("${String.format("%.1f", scale)}x", fontSize = 12.sp, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
                        }

                        // Rotation Slider
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.RotateRight, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Rotate", fontSize = 12.sp, modifier = Modifier.width(60.dp))
                            Slider(
                                value = rotation,
                                onValueChange = { viewModel.canvasRotation.value = it },
                                valueRange = -180f..180f,
                                modifier = Modifier.weight(1f).testTag("rotation_slider")
                            )
                            Text("${rotation.roundToInt()}°", fontSize = 12.sp, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
                        }

                        // Opacity Blending Slider
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Opacity, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Opacity", fontSize = 12.sp, modifier = Modifier.width(60.dp))
                            Slider(
                                value = opacity,
                                onValueChange = { viewModel.clothingOpacity.value = it },
                                valueRange = 0.1f..1.0f,
                                modifier = Modifier.weight(1f).testTag("opacity_slider")
                            )
                            Text("${(opacity * 100).roundToInt()}%", fontSize = 12.sp, modifier = Modifier.width(36.dp), textAlign = TextAlign.End)
                        }
                    }
                }

                // Background removal filter control
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Checkroom, null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    "Erase Solid Background",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Switch(
                                checked = bgRemovalEnabled,
                                onCheckedChange = { viewModel.updateBackgroundRemovalSettings(bgRemoveColorHex, bgRemovalThreshold, it) },
                                modifier = Modifier.testTag("bg_remove_switch")
                            )
                        }

                        if (bgRemovalEnabled) {
                            Text(
                                "Matches solid backing pixels and renders them transparent to capture isolated garments instantly.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )

                            // Chroma key target selection row
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Key Target:", fontSize = 11.sp)
                                val keyColors = listOf(
                                    "White (#FFFFFF)" to "#FFFFFF",
                                    "Black (#000000)" to "#000000",
                                    "Grey (#808080)" to "#808080",
                                    "Green (#00FF00)" to "#00FF00"
                                )
                                keyColors.forEach { (lbl, code) ->
                                    val active = bgRemoveColorHex == code
                                    ElevatedFilterChip(
                                        selected = active,
                                        onClick = { viewModel.updateBackgroundRemovalSettings(code, bgRemovalThreshold, true) },
                                        label = { Text(lbl.substringBefore(" "), fontSize = 10.sp) }
                                    )
                                }
                            }

                            // Tolerance Slider
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                            ) {
                                Text("Eraser Tolerance", fontSize = 11.sp, modifier = Modifier.width(100.dp))
                                Slider(
                                    value = bgRemovalThreshold,
                                    onValueChange = { viewModel.updateBackgroundRemovalSettings(bgRemoveColorHex, it, true) },
                                    valueRange = 10f..150f,
                                    modifier = Modifier.weight(1f).testTag("tolerance_slider")
                                )
                                Text("${bgRemovalThreshold.roundToInt()}", fontSize = 11.sp, modifier = Modifier.width(24.dp), textAlign = TextAlign.End)
                            }
                        }
                    }
                }

                // Final action triggers: Save & AI Fitting Room Call
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = { showSaveRecordDialog = true },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Default.Save, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Outfit", style = MaterialTheme.typography.labelLarge)
                    }

                    Button(
                        onClick = {
                            viewModel.generateAiStyleInsights()
                            onNavigateToStyling()
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .height(52.dp)
                            .testTag("ai_fitting_fab"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            "AI Fitting Room",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }

    // Modal Saving Dialog
    if (showSaveRecordDialog) {
        var creationName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveRecordDialog = false },
            title = { Text("Save Active Dressing Style", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Persist alignment settings, scaling matrixes, and styling filters to your local library.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = creationName,
                        onValueChange = { creationName = it },
                        label = { Text("Outfit Styling Title") },
                        placeholder = { Text("e.g. Trendy Casual Vibe") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("save_dialog_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.saveCurrentSessionToHistory(creationName)
                        showSaveRecordDialog = false
                    }
                ) {
                    Text("Save Creation")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSaveRecordDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
