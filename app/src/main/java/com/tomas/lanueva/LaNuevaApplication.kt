package com.tomas.lanueva

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

// Punto de arranque de Hilt: genera el contenedor de dependencias de toda la app.
@HiltAndroidApp
class LaNuevaApplication : Application()
