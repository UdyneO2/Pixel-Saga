package com.udyneos.pixelsaga.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameNanos
import com.udyneos.pixelsaga.R
import com.udyneos.pixelsaga.audio.Audio
import com.udyneos.pixelsaga.cloud.CloudClient
import com.udyneos.pixelsaga.cloud.CloudConfig
import com.udyneos.pixelsaga.cloud.CloudSession
import com.udyneos.pixelsaga.cloud.ScoreRow
import com.udyneos.pixelsaga.game.Appearance
import com.udyneos.pixelsaga.game.FpsRenderer
import com.udyneos.pixelsaga.game.GameEngine
import com.udyneos.pixelsaga.game.Renderer
import com.udyneos.pixelsaga.game.SaveStore
import com.udyneos.pixelsaga.game.SpriteStore
import com.udyneos.pixelsaga.game.Texts
import com.udyneos.pixelsaga.game.World
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

private enum class Screen { TITLE, CREATOR, GAME, LEADERBOARD }

@Composable
fun PixelSagaApp() {
    val context = LocalContext.current
    val save = remember { SaveStore(context) }
    var screen by remember { mutableStateOf(Screen.TITLE) }
    var appearance by remember { mutableStateOf(save.loadAppearance()) }

    // Save lokal bisa diganti dari cloud setelah login, jadi baca ulang penampilan.
    val revision = CloudSession.revision
    LaunchedEffect(revision) { appearance = save.loadAppearance() }

    Box(Modifier.fillMaxSize().background(Color(0xFF111620))) {
        when (screen) {
            Screen.TITLE -> TitleScreen(
                save = save,
                revision = revision,
                onContinue = { screen = Screen.GAME },
                onNew = { screen = Screen.CREATOR },
                onLeaderboard = { screen = Screen.LEADERBOARD },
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
            Screen.LEADERBOARD -> LeaderboardScreen(onBack = { screen = Screen.TITLE })
        }
    }
}

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

@Composable
private fun TitleScreen(
    save: SaveStore,
    revision: Int,
    onContinue: () -> Unit,
    onNew: () -> Unit,
    onLeaderboard: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canContinue = remember(revision) { save.hasCharacter() }
    val account = CloudSession.account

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
            if (CloudConfig.enabled) {
                Button(onClick = onLeaderboard, modifier = Modifier.width(220.dp).padding(top = 8.dp)) {
                    Text(stringResource(R.string.title_leaderboard))
                }
                if (account == null) {
                    Button(
                        onClick = {
                            val activity = context.findActivity() ?: return@Button
                            scope.launch { CloudSession.signInAndSync(activity, save) }
                        },
                        modifier = Modifier.width(220.dp).padding(top = 8.dp),
                    ) { Text(stringResource(R.string.title_signin)) }
                } else {
                    Text(
                        stringResource(R.string.title_signed_in, account.displayName),
                        color = Color(0xFF7CE08B),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    TextButton(onClick = { CloudSession.signOut() }) {
                        Text(stringResource(R.string.title_signout), color = Color(0xFFBFC7D5))
                    }
                }
                if (CloudSession.status.isNotEmpty()) {
                    Text(CloudSession.status, color = Color(0xFFBFC7D5), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            } else {
                Text(
                    stringResource(R.string.title_guest_note),
                    color = Color(0xFF8893A5),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun LeaderboardScreen(onBack: () -> Unit) {
    var rows by remember { mutableStateOf<List<ScoreRow>?>(null) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        try {
            rows = CloudClient.top()
        } catch (e: Exception) {
            failed = true
        }
    }
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(stringResource(R.string.lb_title), color = Color.White, fontSize = 28.sp)
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = 12.dp).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val list = rows
            when {
                failed -> Text(stringResource(R.string.lb_failed), color = Color(0xFFFF8A8A))
                list == null -> Text(stringResource(R.string.lb_loading), color = Color(0xFFBFC7D5))
                list.isEmpty() -> Text(stringResource(R.string.lb_empty), color = Color(0xFFBFC7D5))
                else -> list.forEachIndexed { i, r ->
                    Text(
                        stringResource(R.string.lb_row, i + 1, r.name, r.level, r.bosses, r.score),
                        color = if (i == 0) Color(0xFFFFD34D) else Color.White,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(vertical = 3.dp),
                    )
                }
            }
        }
        Button(onClick = onBack) { Text(stringResource(R.string.creator_back)) }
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
    val texts = remember { Texts(context.resources) }
    val engine = remember {
        GameEngine(World(save.seed()), texts, save.loadState()).also {
            it.onSave = { st -> save.saveState(st) }
            it.setFirstPerson(save.fpsMode)
        }
    }
    val sprites = remember { SpriteStore(context) }
    val renderer = remember { Renderer(engine, sprites, appearance) }
    val fpsRenderer = remember { FpsRenderer(engine, sprites) }
    val audio = remember {
        Audio(context).also {
            it.sfxOn = save.sfxOn
            it.musicOn = save.musicOn
            engine.onSfx = { sfx -> it.play(sfx) }
        }
    }
    var frame by remember { mutableLongStateOf(0L) }

    // Unggah ke cloud tiap dua menit selama token login masih segar.
    LaunchedEffect(Unit) {
        while (true) {
            delay(120_000L)
            if (CloudSession.tokenFresh()) {
                engine.save()
                CloudSession.upload(save)
            }
        }
    }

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

    // Simpan progres saat layar ditutup atau aplikasi dijeda.
    DisposableEffect(Unit) {
        audio.startMusic()
        onDispose {
            engine.save()
            audio.release()
        }
    }
    LifecycleSaver(engine, audio)

    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val tick = frame
            drawIntoCanvas {
                if (engine.fpsMode) fpsRenderer.draw(it.nativeCanvas, size.width.toInt(), size.height.toInt())
                else renderer.draw(it.nativeCanvas, size.width.toInt(), size.height.toInt())
            }
        }

        // Area geser untuk menoleh. Diletakkan di bawah HUD dan tombol supaya tidak menghalangi.
        if (engine.fpsMode) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.6f)
                    .pointerInput(Unit) {
                        detectDragGestures { change, drag ->
                            change.consume()
                            engine.input.turn += drag.x * 0.006f
                        }
                    },
            )
        }

        Hud(
            engine = engine,
            frame = frame,
            onMenu = { engine.menuOpen = true },
            onCamera = {
                val on = !engine.fpsMode
                engine.setFirstPerson(on)
                save.fpsMode = on
            },
        )

        Joystick(
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 36.dp, bottom = 28.dp),
        ) { x, y ->
            engine.input.moveX = x
            engine.input.moveY = y
        }

        Box(Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = 24.dp).size(240.dp, 200.dp)) {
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
                label = texts.skill(engine.state.selected),
                size = 68.dp,
                ready = engine.skillFraction(),
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 40.dp),
            ) { engine.input.skill = true }
            ActionButton(
                label = stringResource(R.string.btn_swap),
                size = 44.dp,
                modifier = Modifier.align(Alignment.TopStart).padding(start = 36.dp),
            ) { engine.input.swap = true }
            if (engine.nearNpc != null) {
                ActionButton(
                    label = stringResource(R.string.btn_talk),
                    size = 76.dp,
                    modifier = Modifier.align(Alignment.CenterStart),
                ) { engine.input.talk = true }
            }
        }

        if (engine.dialog != null) DialogBox(engine, frame)
        if (engine.shopOpen) ShopPanel(engine, frame)
        if (engine.menuOpen) {
            MenuPanel(
                engine = engine,
                frame = frame,
                sfxOn = audio.sfxOn,
                musicOn = audio.musicOn,
                onSfx = { audio.sfxOn = it; save.sfxOn = it },
                onMusic = { audio.musicOn = it; save.musicOn = it },
                onExit = {
                    engine.save()
                    CloudSession.uploadAsync(save)
                    onExit()
                },
            )
        }
    }
}

/** Simpan progres saat aplikasi masuk latar belakang. */
@Composable
private fun LifecycleSaver(engine: GameEngine, audio: Audio) {
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> { engine.save(); audio.pauseMusic() }
                androidx.lifecycle.Lifecycle.Event.ON_START -> audio.startMusic()
                else -> {}
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

@Composable
private fun Hud(engine: GameEngine, frame: Long, onMenu: () -> Unit, onCamera: () -> Unit) {
    @Suppress("UNUSED_VARIABLE") val tick = frame
    val st = engine.state
    Box(Modifier.fillMaxSize().padding(16.dp)) {
        Column(Modifier.align(Alignment.TopStart)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.hud_level, st.level), color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(end = 8.dp))
                Box(Modifier.size(160.dp, 14.dp).background(Color(0xAA000000), RoundedCornerShape(4.dp))) {
                    Box(Modifier.size(160.dp * engine.hpFraction(), 14.dp).background(Color(0xFFE05252), RoundedCornerShape(4.dp)))
                }
            }
            Box(Modifier.padding(top = 4.dp).size(160.dp, 6.dp).background(Color(0xAA000000), RoundedCornerShape(3.dp))) {
                Box(Modifier.size(160.dp * engine.xpFraction(), 6.dp).background(Color(0xFF5AB0FF), RoundedCornerShape(3.dp)))
            }
            Text(
                stringResource(R.string.hud_gold, st.gold),
                color = Color(0xFFFFD34D),
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
            val obj = engine.objective()
            if (obj != null) {
                val dx = obj.second - engine.px
                val dy = obj.third - engine.py
                val steps = hypot(dx, dy).toInt()
                // Delapan arah mata angin, y positif ke bawah.
                val angle = atan2(dy, dx) * 180f / PI.toFloat()
                // Mode atas: arah mata angin. Mode first-person: relatif terhadap arah pandang, atas berarti di depan.
                val arrows = if (engine.fpsMode) arrayOf("↑", "↗", "→", "↘", "↓", "↙", "←", "↖")
                else arrayOf("→", "↘", "↓", "↙", "←", "↖", "↑", "↗")
                val rel = if (engine.fpsMode) angle - engine.yaw * 180f / PI.toFloat() else angle
                val idx = (((rel % 360f) + 360f + 22.5f) % 360f / 45f).toInt().coerceIn(0, 7)
                Text(
                    arrows[idx] + " " + stringResource(R.string.hud_objective, obj.first, steps),
                    color = Color.White,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 6.dp).background(Color(0x88000000), RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
        Row(Modifier.align(Alignment.TopEnd)) {
            TextButton(onClick = onCamera) {
                Text(stringResource(R.string.hud_camera), color = Color.White)
            }
            TextButton(onClick = onMenu) {
                Text(stringResource(R.string.hud_menu), color = Color.White)
            }
        }
        if (engine.noticeTimer > 0f) {
            Text(
                engine.noticeText,
                color = Color.White,
                fontSize = 16.sp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 8.dp)
                    .background(Color(0xCC000000), RoundedCornerShape(8.dp))
                    .padding(12.dp),
            )
        }
    }
}
