package com.rzh.valo.ui.components

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/** 回到前台时触发回调（Android / iOS 均由 lifecycle-runtime-compose 提供 ON_RESUME） */
@Composable
fun OnResumeEffect(onResume: () -> Unit) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { onResume() }
}
