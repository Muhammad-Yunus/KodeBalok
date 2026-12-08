package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import com.example.ui.components.BlockoliSplashBadge
import com.example.ui.components.SplashBlueprintPattern
import com.example.ui.theme.BlockoliMintLight
import com.example.ui.theme.BlockoliSkyBlue

@Composable
fun SplashScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(BlockoliMintLight, BlockoliSkyBlue),
                    start = Offset(0f, 0f),
                    end = Offset(1600f, 900f),
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        SplashBlueprintPattern()
        BlockoliSplashBadge()
    }
}
