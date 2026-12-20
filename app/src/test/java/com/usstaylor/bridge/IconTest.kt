package com.usstaylor.bridge

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.Paparazzi
import org.junit.Rule
import org.junit.Test

class IconTest {
    @get:Rule val paparazzi = Paparazzi()
    @Test fun launcherIcon() = paparazzi.snapshot {
        Box(Modifier.size(216.dp).clip(CircleShape).background(Color.Black)) {
            Image(painterResource(R.drawable.ic_launcher_fg), null, Modifier.size(216.dp))
        }
    }
}
