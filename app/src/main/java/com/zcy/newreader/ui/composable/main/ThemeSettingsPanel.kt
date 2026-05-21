package com.zcy.newreader.ui.composable.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.zcy.newreader.ui.theme.ReaderThemeType


@Composable
fun ThemeSettingsPanel(
    currentTheme: ReaderThemeType,
    onThemeSelected: (ReaderThemeType) -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.5f))
            .clickable { onDismiss() }
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .wrapContentHeight()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "选择主题", style = MaterialTheme.typography.titleLarge)

            Row(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceEvenly
            ) {
                val themes = listOf(
                    Triple(ReaderThemeType.LIGHT, "浅色", Color.White),
                    Triple(ReaderThemeType.DARK, "深色", Color.Black),
                    Triple(ReaderThemeType.GREEN, "护眼绿", Color(0xFFE8F5E9)),
                    Triple(ReaderThemeType.YELLOW, "护眼黄", Color(0xFFFFF8E1))
                )

                themes.forEach { (theme, name, color) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (currentTheme == theme) MaterialTheme.colorScheme.primary else color)
                                .size(60.dp)
                                .clickable {
                                    onThemeSelected(theme)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (currentTheme == theme) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(30.dp),
                                    tint = Color.White
                                )
                            }
                        }
                        Text(text = name, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        }
    }


}
