package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*

@Composable
fun NicknameScreen(
    initialNickname: String,
    onBackClick: (() -> Unit)?,
    onNextClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var nickname by remember(initialNickname) { mutableStateOf(initialNickname) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(PureWhite)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 28.dp, vertical = 20.dp),
    ) {
        if (onBackClick != null) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(48.dp)
                    .testTag("nickname_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 36.dp, start = 24.dp, end = 24.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // Left Title Column
            Column(
                modifier = Modifier
                    .weight(0.45f)
                    .padding(top = 28.dp, end = 24.dp),
            ) {
                Text(
                    text = stringResource(R.string.nickname_brand),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    color = BlockoliGreen,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.nickname_title),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 32.sp,
                    color = TextPrimary,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.nickname_subtitle),
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = TextSecondary,
                )
            }

            // Right Input & Next Button Column
            Column(
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .padding(top = 24.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Outlined box
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .height(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, BorderLight, RoundedCornerShape(12.dp))
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicTextField(
                            value = nickname,
                            onValueChange = { nickname = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = InterFontFamily,
                                fontSize = 16.sp,
                                color = TextPrimary,
                            ),
                            cursorBrush = SolidColor(BlockoliGreen),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("nickname_input"),
                            decorationBox = { inner ->
                                if (nickname.isEmpty()) {
                                    Text(
                                        text = "Enter nickname",
                                        fontSize = 16.sp,
                                        color = TextMuted,
                                    )
                                }
                                inner()
                            },
                        )
                        if (nickname.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(ClearButtonGray)
                                    .clickable { nickname = "" }
                                    .testTag("nickname_clear_button"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear nickname",
                                    tint = PureWhite,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }

                    // Floating top border label matching screenshot
                    Text(
                        text = stringResource(R.string.nickname_label),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = TextPrimary,
                        modifier = Modifier
                            .padding(start = 16.dp)
                            .background(PureWhite)
                            .padding(horizontal = 6.dp),
                    )
                }

                Button(
                    onClick = { onNextClick(nickname.ifBlank { "Maker" }) },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BlockoliGreen,
                        contentColor = PureWhite,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("nickname_next_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_next),
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    )
                }
            }
        }
    }
}
