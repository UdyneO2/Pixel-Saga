package com.udyneos.pixelsaga.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
import com.udyneos.pixelsaga.R
import com.udyneos.pixelsaga.game.Appearance
import com.udyneos.pixelsaga.game.GameEngine
import com.udyneos.pixelsaga.game.Renderer
import com.udyneos.pixelsaga.game.SaveStore
import com.udyneos.pixelsaga.game.SpriteStore
import com.udyneos.pixelsaga.game.World
import kotlin.math.min

private enum class Screen { TITLE, CREATOR, GAME }

@Composable
fun PixelSagaApp() {
    val context = LocalContext.current
    val save = remember { SaveStore(context) }
    var screen by remember { mutableStateOf(Screen.TITLE) }
    var appearance by remember { mutableStateOf(save.loadAppearance()) }

    Box(Modifier.fillMaxSize().background(Color(0xFF111620))) {
        when (screen) {
            Screen.TITLE -> TitleScreen(
                canContinue = save.hasCharacter(),
                onContinue = { screen = Screen.GAME },
                onNew = { screen = Screen.CREATOR },
            )
            Screen.CREATOR -> CreatorScreen(
                initial = if (save.hasCharacter()) appearance else Appearance(name = stringResource(R.string.creator_default_name)),
                onBack = { screen = Screen.TITLE },
                onDone = {
                    save.saveAppearance(it)
                    save.newWorld()
                    appearance = it
                    screen = Screen.GAME
                },
            )
            Screen.GAME -> GameScreen(
                appearance = appearance,
                save = save,
                onExit = { screen = Screen.TITLE },
            )
        }
    }
}

@Composable
private fun TitleScreen(canContinue: Boolean, onContinue: () -> Unit, onNew: () -> Unit) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.app_name), color = Color.White, fontSize = 44.sp)
        Column(Modifier.padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (canContinue) {
                Button(onClick = onContinue, modifier = Modifier.width(220.dp)) {
                    Text(stringResource(R.string.title_continue))
                }
            }
            Button(onClick = onNew, modifier = Modifier.width(220.dp).padding(top = 8.dp)) {
                Text(stringResource(R.string.title_new_character))
            }
        }
    }
}

@Composable
private fun CreatorScreen(initial: Appearance, onBack: () -> Unit, onDone: (Appearance) -> Unit) {
    val context = LocalContext.current
    val sprites = remember { SpriteStore(context) }
    var a by remember { mutableStateOf(initial) }

    Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(
            Modifier.weight(0.4f).fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Canvas(Modifier.size(180.dp)) {
                drawIntoCanvas {
                    val p = android.graphics.Paint().apply { isFilterBitmap = false }
                    val dst = android.graphics.RectF(0f, 0f, size.width, size.height)
                    it.nativeCanvas.drawBitmap(sprites.player(a, 0), null, dst, p)
                }
            }
        }
        Column(
            Modifier.weight(0.6f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.creator_title), color = Color.White, fontSize = 24.sp)
            OutlinedTextField(
                value = a.name,
                onValueChange = { a = a.copy(name = it.take(16)) },
                label = { Text(stringResource(R.string.creator_name_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Swatches(stringResource(R.string.creator_skin), Appearance.SKIN, a.skin) { a = a.copy(skin = it) }
            Choices(stringResource(R.string.creator_hair_style), Appearance.HAIR_STYLES, a.hairStyle) { a = a.copy(hairStyle = it) }
            Swatches(stringResource(R.string.creator_hair_color), Appearance.HAIR, a.hairColor) { a = a.copy(hairColor = it) }
            Choices(stringResource(R.string.creator_outfit_style), Appearance.OUTFIT_STYLES, a.outfitStyle) { a = a.copy(outfitStyle = it) }
            Swatches(stringResource(R.string.creator_outfit_color), Appearance.OUTFIT, a.outfitColor) { a = a.copy(outfitColor = it) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.creator_back)) }
                Button(
                    onClick = { onDone(a.copy(name = a.name.trim().ifEmpty { "?" })) },
                ) { Text(stringResource(R.string.creator_start)) }
            }
        }
    }
}

@Composable
private fun Swatches(label: String, colors: IntArray, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Text(label, color = Color(0xFFBFC7D5), fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            colors.forEachIndexed { i, c ->
                Box(
                    Modifier
                        .size(32.dp)
                        .background(Color(c), RoundedCornerShape(6.dp))
                        .border(if (i == selected) 3.dp else 1.dp, if (i == selected) Color.White else Color(0x66FFFFFF), RoundedCornerShape(6.dp))
                        .clickable { onSelect(i) },
                )
            }
        }
    }
}

@Composable
private fun Choices(label: String, count: Int, selected: Int, onSelect: (Int) -> Unit) {
    Column {
        Text(label, color = Color(0xFFBFC7D5), fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            for (i in 0 until count) {
                Box(
                    Modifier
                        .size(32.dp)
                        .background(if (i == selected) Color(0xFF3E7DD6) else Color(0xFF2A3345), RoundedCornerShape(6.dp))
                        .clickable { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) { Text("${i + 1}", color = Color.White, fontSize = 14.sp) }
            }
        }
    }
}

@Composable
private fun GameScreen(appearance: Appearance, save: SaveStore, onExit: () -> Unit) {
    val context = LocalContext.current
    val engine = remember { GameEngine(World(save.seed()), save.gold) }
    val sprites = remember { SpriteStore(context) }
    val renderer = remember { Renderer(engine, sprites, appearance) }
    var frame by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) engine.update(min((now - last) / 1_000_000_000f, 0.05f))
                last = now
                frame = now
            }
        }
    }

    // Simpan emas saat layar ditutup.
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { save.gold = engine.gold }
    }

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val tick = frame
            drawIntoCanvas { renderer.draw(it.nativeCanvas, size.width.toInt(), size.height.toInt()) }
        }

        Hud(engine, frame, onExit)

        Joystick(
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 36.dp, bottom = 28.dp),
        ) { x, y ->
            engine.input.moveX = x
            engine.input.moveY = y
        }

        Box(Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 24.dp).size(220.dp, 180.dp)) {
            ActionButton(
                label = stringResource(R.string.btn_attack),
                size = 92.dp,
                modifier = Modifier.align(Alignment.BottomEnd),
            ) { engine.input.attack = true }
            ActionButton(
                label = stringResource(R.string.btn_dash),
                size = 64.dp,
                ready = engine.dashFraction(),
                modifier = Modifier.align(Alignment.BottomStart),
            ) { engine.input.dash = true }
            ActionButton(
                label = stringResource(R.string.btn_skill),
                size = 64.dp,
                ready = engine.skillFraction(),
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 36.dp),
            ) { engine.input.skill = true }
        }
    }
}

@Composable
private fun Hud(engine: GameEngine, frame: Long, onExit: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val tick = frame
    Box(Modifier.fillMaxSize().padding(16.dp)) {
        Column(Modifier.align(Alignment.TopStart)) {
            Box(Modifier.size(160.dp, 14.dp).background(Color(0xAA000000), RoundedCornerShape(4.dp))) {
                Box(
                    Modifier
                        .size(160.dp * engine.hpFraction(), 14.dp)
                        .background(Color(0xFFE05252), RoundedCornerShape(4.dp)),
                )
            }
            Text(
                stringResource(R.string.hud_gold, engine.gold),
                color = Color(0xFFFFD34D),
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        TextButton(onClick = onExit, modifier = Modifier.align(Alignment.TopEnd)) {
            Text(stringResource(R.string.hud_menu), color = Color.White)
        }
        if (engine.deathNotice > 0f) {
            Text(
                stringResource(R.string.notice_defeated),
                color = Color.White,
                fontSize = 16.sp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .background(Color(0xCC000000), RoundedCornerShape(8.dp))
                    .padding(12.dp),
            )
        }
    }
}
