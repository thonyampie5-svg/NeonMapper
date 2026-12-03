package com.darkmagic.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.darkmagic.app.AppViewModel
import com.darkmagic.app.Tool

@Composable
fun BaseScreen(model: AppViewModel) {
    LazyVerticalGrid(
        GridCells.Adaptive(104.dp),
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Text("SUPER BASE", fontSize = 26.sp, fontWeight = FontWeight.Black, color = Neon, letterSpacing = 3.sp)
        }
        items(Tool.entries) { tool ->
            Column(
                Modifier.clickable { model.tool = tool }.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(78.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        hexagon(center, size.minDimension / 2 - 4f, 30f, Neon, 4f)
                        hexagon(center, size.minDimension / 2 - 14f, 30f, Metal, 2f)
                    }
                    Text(tool.code, fontWeight = FontWeight.Black, fontSize = 16.sp)
                }
                Text(tool.title, fontSize = 11.sp, textAlign = TextAlign.Center, minLines = 2, color = Silver)
            }
        }
    }
}
