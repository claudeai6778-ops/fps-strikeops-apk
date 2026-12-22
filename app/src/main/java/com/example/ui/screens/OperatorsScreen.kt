package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameCatalog
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalTopBar
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.InterFamily
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SteelOutline
import com.example.ui.theme.TacticalCyan
import com.example.ui.theme.TacticalGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun OperatorsScreen(
    selectedOperatorId: String,
    onSelectOperator: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val ops = GameCatalog.operators

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0E131B), ObsidianBg)))
            .safeDrawingPadding()
    ) {
        TacticalTopBar(
            title = "OPERATORS",
            subtitle = "SELECT YOUR 3D HUMAN SOLDIER APPEARANCE",
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (op in ops) {
                val isSelected = op.id == selectedOperatorId
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(10.dp))
                        .border(if (isSelected) 2.dp else 1.dp, if (isSelected) TacticalGold else SteelOutline, RoundedCornerShape(10.dp))
                        .clickable { onSelectOperator(op.id) }
                ) {
                    Image(
                        painter = painterResource(id = op.portraitRes),
                        contentDescription = op.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    // Subtle tint strip differentiating armor palettes
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Color(
                                    op.primaryColor[0],
                                    op.primaryColor[1],
                                    op.primaryColor[2],
                                    0.22f
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0x55080B10), Color(0xF0080B10))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Text(
                            text = op.role,
                            color = TacticalCyan,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 9.sp,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            text = op.name,
                            color = if (isSelected) TacticalGold else TextPrimary,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = op.bio,
                            color = TextSecondary,
                            fontFamily = InterFamily,
                            fontSize = 10.sp,
                            lineHeight = 13.sp,
                            maxLines = 3
                        )
                        Spacer(Modifier.height(8.dp))
                        TacticalButton(
                            text = if (isSelected) "EQUIPPED" else "EQUIP",
                            icon = if (isSelected) Icons.Default.Check else null,
                            accent = isSelected,
                            modifier = Modifier.fillMaxWidth().height(40.dp),
                            onClick = { onSelectOperator(op.id) }
                        )
                    }
                }
            }
        }
    }
}
