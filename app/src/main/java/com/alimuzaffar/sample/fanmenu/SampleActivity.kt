package com.alimuzaffar.sample.fanmenu

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.alimuzaffar.lib.widgets.FanMenuButtons
import com.alimuzaffar.lib.widgets.compose.FanMenu
import com.alimuzaffar.lib.widgets.compose.FanMenuItem

class SampleActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Sample() }
    }
}

@Composable
private fun Sample() {
    var showView by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth()) {
            Tab(stringResource(R.string.tab_compose), !showView, Modifier.weight(1f)) { showView = false }
            Tab(stringResource(R.string.tab_view), showView, Modifier.weight(1f)) { showView = true }
        }
        BasicText(stringResource(R.string.instructions), Modifier.padding(16.dp))
        if (showView) ViewMenu() else ComposeMenu()
    }
}

@Composable
private fun Tab(name: String, isSelected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    BasicText(
        name,
        modifier.clickable(role = Role.Tab, onClick = onClick).padding(16.dp),
        style = TextStyle(
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            textAlign = TextAlign.Center,
        ),
    )
}

@Composable
private fun ComposeMenu() {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var selectedIndex by rememberSaveable { mutableIntStateOf(-1) }
    val context = LocalContext.current
    val colors = listOf(R.color.red_1, R.color.red_2, R.color.red_3, R.color.red_4)
    val icons = listOf(
        R.drawable.ic_addgoal, R.drawable.ic_cashout, R.drawable.ic_invest, R.drawable.ic_qrcode,
    )
    val items = stringArrayResource(R.array.fan_labels).mapIndexed { i, label ->
        FanMenuItem(
            label = label,
            color = colorResource(colors[i % colors.size]),
            icon = painterResource(icons[i % icons.size]),
            selectedIcon = painterResource(R.drawable.ic_requestmoney),
        )
    }

    Box(Modifier.fillMaxSize()) {
        FanMenu(
            items = items,
            expanded = expanded,
            onDismissRequest = { expanded = false },
            onItemClick = {
                selectedIndex = it
                showClick(context, it)
            },
            modifier = Modifier.fillMaxSize(),
            selectedIndex = selectedIndex,
            textStyle = TextStyle(
                color = Color.White,
                fontSize = 16.sp,
                fontFamily = FontFamily(Font(R.font.indieflower)),
            ),
            background = colorResource(R.color.scrim),
            contentPadding = PaddingValues(start = 16.dp, end = 28.dp, bottom = 28.dp),
            rememberMovedPosition = true,
            stayingAngles = -30f..50f,
        )
        Image(
            painterResource(android.R.drawable.btn_star_big_off),
            stringResource(R.string.menu),
            Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .size(56.dp)
                .clip(CircleShape)
                .background(colorResource(R.color.colorAccent))
                .clickable(role = Role.Button) { expanded = !expanded }
                .padding(12.dp),
        )
    }
}

/** The same menu from an XML layout, for apps that do not use Compose. */
@Composable
private fun ViewMenu() {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context ->
            val parent = LayoutInflater.from(context).inflate(R.layout.view_fan_menu, null)
            val menu = parent.findViewById<FanMenuButtons>(R.id.fan_menu)
            menu.setOnFanButtonClickListener { showClick(context, it) }
            parent.findViewById<View>(R.id.toggle).setOnClickListener { menu.toggleShow() }
            parent
        },
    )
}

private fun showClick(context: Context, index: Int) {
    Toast.makeText(context, "Button $index clicked", Toast.LENGTH_SHORT).show()
}
