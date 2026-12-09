package com.rzh.valo.ui.components

import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.kyant.capsule.ContinuousRoundedRectangle

/** 连续曲率圆角（Glasmio 规范要求所有圆角都用它，而不是四段圆弧的 RoundedCornerShape） */
fun squircleShape(cornerRadius: Dp): Shape = ContinuousRoundedRectangle(cornerRadius)
