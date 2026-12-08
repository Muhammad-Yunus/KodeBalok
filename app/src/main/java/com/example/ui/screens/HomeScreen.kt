package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Esp32Board
import com.example.model.SketchProgram
import com.example.ui.components.BlockoliMascot
import com.example.ui.components.HomeLeftDoodles
import com.example.ui.components.HomeRightDoodles
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    nickname: String,
    sketches: List<SketchProgram>,
    selectedBoard: Esp32Board,
    onNewSketch: (String) -> Unit,
    onOpenSketch: (SketchProgram) -> Unit,
    onDeleteSketch: (String) -> Unit,
    onLoadFileClick: () -> Unit,
    onLoadBridgeSketch: () -> Unit,
    onOpenSettings: () -> Unit,
    onEditNickname: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showSavedGallery by remember { mutableStateOf(false) }
    var showMenuSheet by remember { mutableStateOf(false) }
    var showNewSketchDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(BlockoliMintLight, BlockoliSkyBlue),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 900f),
                )
            ),
    ) {
        HomeLeftDoodles()

        Row(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            // Left Hero Pane (~39% width)
            Box(
                modifier = Modifier
                    .weight(0.39f)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            if (dragAmount < -18f) showSavedGallery = true
                            if (dragAmount > 18f) showSavedGallery = false
                        }
                    },
            ) {
                // Floating Lime Card
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(top = 64.dp, end = 24.dp)
                        .fillMaxWidth()
                        .height(152.dp)
                        .shadow(12.dp, RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                        .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                        .background(BlockoliLimeCard)
                        .clickable { showSavedGallery = !showSavedGallery }
                        .padding(horizontal = 24.dp, vertical = 18.dp)
                        .testTag("swipe_view_sketch_card"),
                ) {
                    // Mini floating code & chip badges
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 10.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = Color(0xFFE07A5F),
                            modifier = Modifier.size(18.dp),
                        )
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            tint = BlockoliGreen,
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = stringResource(R.string.swipe_sideways),
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = BlockoliDarkGreen,
                            )
                            Text(
                                text = stringResource(R.string.view_sketch),
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = BlockoliDarkGreen,
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .shadow(4.dp, CircleShape)
                                .clip(CircleShape)
                                .background(PureWhite),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (showSavedGallery) Icons.Rounded.ArrowForward else Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Toggle sketch view",
                                tint = BlockoliOrange,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }

                // Mascot overlapping top of lime card
                BlockoliMascot(
                    size = 166.dp,
                    winking = true,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(x = (-6).dp, y = (-72).dp),
                )
            }

            // Right White Rounded Container (~61% width)
            Box(
                modifier = Modifier
                    .weight(0.61f)
                    .fillMaxHeight()
                    .shadow(16.dp, RoundedCornerShape(topStart = 32.dp, bottomStart = 32.dp))
                    .clip(RoundedCornerShape(topStart = 32.dp, bottomStart = 32.dp))
                    .background(PureWhite),
            ) {
                HomeRightDoodles()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 36.dp, end = 28.dp, top = 22.dp, bottom = 20.dp),
                ) {
                    // Top Bar with Hamburger Menu
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (showSavedGallery) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { showSavedGallery = false }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = BlockoliDarkGreen)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Actions", color = BlockoliDarkGreen, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else {
                            Spacer(modifier = Modifier.width(1.dp))
                        }

                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(BlockoliMenuCircleGreen)
                                .clickable { showMenuSheet = true }
                                .testTag("home_menu_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Menu,
                                contentDescription = "Open menu",
                                tint = PureWhite,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.sketch_list_title),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 30.sp,
                        color = BlockoliDarkGreen,
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    if (!showSavedGallery) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Dashed "+ New Sketch" Box
                            DashedActionCard(
                                borderColor = BlockoliGreen,
                                modifier = Modifier
                                    .width(184.dp)
                                    .height(82.dp)
                                    .testTag("new_sketch_button"),
                                onClick = { showNewSketchDialog = true },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = BlockoliGreen,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.new_sketch).removePrefix("+ "),
                                    fontFamily = InterFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp,
                                    color = BlockoliGreen,
                                )
                            }

                            Spacer(modifier = Modifier.width(18.dp))

                            // Floating Orange Speech Bubble Tooltip
                            OrangeSpeechBubble(text = stringResource(R.string.create_sketch_tooltip))
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Dashed "Load File" Box
                        DashedActionCard(
                            borderColor = Color(0xFFC8CCD2),
                            modifier = Modifier
                                .width(184.dp)
                                .height(62.dp)
                                .testTag("load_file_button"),
                            onClick = onLoadFileClick,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileUpload,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.load_file),
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = TextMuted,
                            )
                        }

                        if (sketches.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(18.dp))
                            Text(
                                text = "Recent Sketches (${sketches.size})",
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = TextSecondary,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(sketches.take(4), key = { it.id }) { sketch ->
                                    SketchRowItem(
                                        sketch = sketch,
                                        onOpen = { onOpenSketch(sketch) },
                                        onDelete = { onDeleteSketch(sketch.id) },
                                    )
                                }
                            }
                        }
                    } else {
                        // Full Saved Sketches Gallery when swiped sideways
                        if (sketches.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No saved sketches yet. Tap + New Sketch to start programming your ESP32!",
                                    color = TextSecondary,
                                    fontSize = 15.sp,
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(sketches, key = { it.id }) { sketch ->
                                    SketchRowItem(
                                        sketch = sketch,
                                        onOpen = { onOpenSketch(sketch) },
                                        onDelete = { onDeleteSketch(sketch.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewSketchDialog) {
        var sketchTitle by remember { mutableStateOf("ESP32_Project_${sketches.size + 1}") }
        AlertDialog(
            onDismissRequest = { showNewSketchDialog = false },
            containerColor = PureWhite,
            title = {
                Text("New ESP32 Sketch", fontWeight = FontWeight.Bold, color = TextPrimary)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = sketchTitle,
                        onValueChange = { sketchTitle = it },
                        label = { Text("Sketch Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "Target Board: ${selectedBoard.displayName}",
                        fontSize = 13.sp,
                        color = TextSecondary,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNewSketchDialog = false
                        onNewSketch(sketchTitle.ifBlank { "ESP32_Sketch" })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BlockoliGreen),
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewSketchDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            },
        )
    }

    if (showMenuSheet) {
        AlertDialog(
            onDismissRequest = { showMenuSheet = false },
            containerColor = PureWhite,
            title = {
                Text("KodeBalok Menu • $nickname", fontWeight = FontWeight.Bold, color = BlockoliDarkGreen)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ListItem(
                        headlineContent = { Text("ESP32 Board & Compiler Settings") },
                        supportingContent = { Text("${selectedBoard.displayName} • OTA / Compiler URL") },
                        leadingContent = { Icon(Icons.Rounded.Settings, contentDescription = null, tint = BlockoliGreen) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showMenuSheet = false
                                onOpenSettings()
                            },
                    )
                    ListItem(
                        headlineContent = { Text("Load ESP32 Wi-Fi OTA & GPIO Bridge") },
                        supportingContent = { Text("Starter blocks for live GPIO control & WebOTA") },
                        leadingContent = { Icon(Icons.Rounded.Wifi, contentDescription = null, tint = BlockoliTealHeader) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showMenuSheet = false
                                onLoadBridgeSketch()
                            },
                    )
                    ListItem(
                        headlineContent = { Text("Change Nickname") },
                        supportingContent = { Text("Current: $nickname") },
                        leadingContent = { Icon(Icons.Rounded.Person, contentDescription = null, tint = BlockoliOrange) },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                showMenuSheet = false
                                onEditNickname()
                            },
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showMenuSheet = false }) {
                    Text("Close", color = BlockoliGreen, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }
}

@Composable
private fun DashedActionCard(
    borderColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(PureWhite.copy(alpha = 0.92f))
            .drawBehind {
                val stroke = Stroke(
                    width = 3.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                )
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                    style = stroke,
                )
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun OrangeSpeechBubble(text: String) {
    Box(contentAlignment = Alignment.CenterStart) {
        Canvas(
            modifier = Modifier
                .size(16.dp, 12.dp)
                .align(Alignment.BottomStart)
                .offset(x = 12.dp, y = 5.dp),
        ) {
            val path = Path().apply {
                moveTo(0f, 0f)
                lineTo(size.width, 0f)
                lineTo(2f, size.height)
                close()
            }
            drawPath(path, BlockoliOrange)
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(BlockoliOrange)
                .padding(horizontal = 16.dp, vertical = 9.dp),
        ) {
            Text(
                text = text,
                fontFamily = InterFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = PureWhite,
            )
        }
    }
}

@Composable
private fun SketchRowItem(
    sketch: SketchProgram,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateStr = remember(sketch.updatedAt) {
        SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault()).format(Date(sketch.updatedAt))
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = SidebarIceBg,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sketch.name,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = TextPrimary,
                )
                Text(
                    text = "${sketch.board().displayName} • $dateStr",
                    fontSize = 12.sp,
                    color = TextSecondary,
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete sketch",
                    tint = TextSecondary,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}
