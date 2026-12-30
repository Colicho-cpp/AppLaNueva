package com.tomas.lanueva.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tomas.lanueva.R
import com.tomas.lanueva.data.photo.PhotoStore

/** El PhotoStore llega desde MainActivity, así cualquier pantalla puede mostrar fotos. */
val LocalPhotoStore = staticCompositionLocalOf<PhotoStore> { error("Falta PhotoStore") }

/**
 * Foto de un producto o tipo. Sin foto, muestra las iniciales sobre un color que sale del
 * nombre (siempre el mismo para el mismo producto, así igual se reconoce rápido).
 */
@Composable
fun ProductPhoto(
    photo: String?,
    name: String,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    initialsSize: Dp = 28.dp,
) {
    val store = LocalPhotoStore.current
    val bitmap: Bitmap? by produceState<Bitmap?>(null, photo) {
        value = photo?.let { store.load(it) }
    }
    Box(modifier.clip(shape), contentAlignment = Alignment.Center) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            val tones = placeholderTones()
            val tone = tones[(name.hashCode() and Int.MAX_VALUE) % tones.size]
            Box(Modifier.fillMaxSize().background(tone), contentAlignment = Alignment.Center) {
                Text(
                    text = initials(name),
                    fontWeight = FontWeight.Bold,
                    fontSize = (initialsSize.value).sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun placeholderTones() = with(MaterialTheme.colorScheme) {
    remember(this) { listOf(primaryContainer, secondaryContainer, surfaceContainerHighest, tertiary.copy(alpha = 0.35f)) }
}

internal fun initials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
        .joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

/** Botones para sacar una foto con la cámara o elegirla de la galería. */
@Composable
fun PhotoButtons(
    onPicked: (Uri) -> Unit,
    hasPhoto: Boolean,
    onRemove: () -> Unit,
) {
    val store = LocalPhotoStore.current
    val cameraUri = remember { store.newCameraUri() }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) onPicked(cameraUri)
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPicked(uri)
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = { camera.launch(cameraUri) }) {
            Icon(painterResource(R.drawable.ic_photo_camera), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.take_photo))
        }
        OutlinedButton(onClick = {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) {
            Icon(painterResource(R.drawable.ic_image), contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.pick_photo))
        }
        if (hasPhoto) {
            OutlinedButton(onClick = onRemove) { Text(stringResource(R.string.remove_photo)) }
        }
    }
}
