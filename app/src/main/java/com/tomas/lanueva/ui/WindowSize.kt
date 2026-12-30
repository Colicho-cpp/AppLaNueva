package com.tomas.lanueva.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Desde este ancho entran dos columnas y los botones con texto completo (tablet horizontal). */
val WIDE_WINDOW: Dp = 840.dp

/** Por debajo de este ancho es un teléfono en vertical. */
val NARROW_WINDOW: Dp = 560.dp

@Composable
fun windowWidth(): Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
