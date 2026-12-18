package com.tomas.lanueva

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.tomas.lanueva.data.photo.PhotoStore
import com.tomas.lanueva.ui.components.LocalPhotoStore
import com.tomas.lanueva.ui.navigation.AppNavHost
import com.tomas.lanueva.ui.theme.LaNuevaTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var photoStore: PhotoStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LaNuevaTheme {
                CompositionLocalProvider(LocalPhotoStore provides photoStore) {
                    AppNavHost()
                }
            }
        }
    }
}
