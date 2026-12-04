package com.example.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.model.Difficulty
import com.example.game.model.GameHudState
import com.example.game.model.GamePhase
import com.example.game.model.MonsterState
import com.example.ui.theme.AshGray
import com.example.ui.theme.BloodCrimson
import com.example.ui.theme.BoneWhite
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.BunkerSurface
import com.example.ui.theme.BunkerSurfaceElevated
import com.example.ui.theme.DarkCrimson
import com.example.ui.theme.EmergencyGreen
import com.example.ui.theme.FlashlightAmber
import com.example.ui.theme.GlowingRed
import com.example.ui.theme.VoidBlack
import kotlin.math.hypot

@Composable
fun HorrorGameScreen(viewModel: GameViewModel) {
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val glView = remember {
        HorrorGLSurfaceView(context, viewModel.simulation)
    }

    DisposableEffect(glView) {
        glView.onResume()
        onDispose {
            glView.onPause()
        }
    }

    if (hud.phase == GamePhase.PLAYING) {
        BackHandler { viewModel.pauseGame() }
    } else if (hud.phase == GamePhase.PAUSED) {
        BackHandler { viewModel.resumeGame() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        // Real-time 3D OpenGL ES Viewport
        AndroidView(
            factory = { glView },
            modifier = Modifier.fillMaxSize()
        )

        // First-person look drag layer when actively playing
        if (hud.phase == GamePhase.PLAYING) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var prev = down.position
                            drag(down.id) { change ->
                                val dx = change.position.x - prev.x
                                val dy = change.position.y - prev.y
                                prev = change.position
                                // Rightward drag looks right (+yaw), upward drag looks up (+pitch)
                                viewModel.addLookDelta(dx * 0.22f, -dy * 0.18f)
                                change.consume()
                            }
                        }
                    }
            )
        }

        // Danger vignette + Brutal Jumpscare Claw/Blood Overlays
        HorrorPostProcessOverlay(hud = hud)

        when (hud.phase) {
            GamePhase.TITLE -> {
                TitleScreenOverlay(
                    hud = hud,
                    onSelectDifficulty = viewModel::selectDifficulty,
                    onStartGame = { viewModel.startNewRun() },
                    onToggleMute = viewModel::toggleMute
                )
            }
            GamePhase.PLAYING -> {
                InGameHudOverlay(
                    hud = hud,
                    onMoveInput = viewModel::setMoveInput,
                    onSprintChanged = viewModel::setSprinting,
                    onToggleFlashlight = viewModel::toggleFlashlight,
                    onJumpDash = viewModel::triggerJumpDash,
                    onInteract = viewModel::interact,
                    onPause = viewModel::pauseGame,
                    onToggleMute = viewModel::toggleMute
                )
            }
            GamePhase.PAUSED -> {
                PauseOverlay(
                    hud = hud,
                    onResume = viewModel::resumeGame,
                    onRestart = { viewModel.startNewRun() },
                    onMainMenu = viewModel::returnToTitle
                )
            }
            GamePhase.JUMPSCARE -> {
                // Keep HUD completely hidden during terrifying brutal jumpscare!
            }
            GamePhase.DEAD -> {
                DeathOverlay(
                    hud = hud,
                    onRetry = { viewModel.startNewRun() },
                    onMainMenu = viewModel::returnToTitle
                )
            }
            GamePhase.ESCAPED -> {
                EscapedOverlay(
                    hud = hud,
                    onPlayAgain = { viewModel.startNewRun() },
                    onMainMenu = viewModel::returnToTitle
                )
            }
        }
    }
}

@Composable
private fun HorrorPostProcessOverlay(hud: GameHudState) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Subtle permanent dark vignette + pulsating red terror vignette when creature is near
        val dangerAlpha = if (hud.phase == GamePhase.PLAYING) (hud.dangerLevel * 0.58f) else 0f
        val edgeColor = if (dangerAlpha > 0.05f) {
            Color(0xFF8E0713).copy(alpha = dangerAlpha)
        } else {
            Color.Black.copy(alpha = 0.52f)
        }

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.Transparent, edgeColor),
                center = Offset(w * 0.5f, h * 0.5f),
                radius = maxOf(w, h) * 0.72f
            )
        )

        // Brutal Jumpscare Claw Slashes + Blood Splatter + Cracked Visor
        if (hud.phase == GamePhase.JUMPSCARE) {
            val p = hud.jumpscareProgress
            // Crimson strobe flash
            drawRect(color = GlowingRed.copy(alpha = (hud.hitFlash * 0.42f).coerceIn(0f, 0.55f)))

            // 3 deep diagonal claw wounds ripping across the screen
            val slashEnd = (p * 1.8f).coerceIn(0.15f, 1f)
            for (s in -1..1) {
                val offset = s * w * 0.09f
                val start = Offset(w * 0.14f + offset, h * 0.18f + offset * 0.4f)
                val target = Offset(w * 0.86f + offset, h * 0.80f + offset * 0.4f)
                val curEnd = Offset(
                    start.x + (target.x - start.x) * slashEnd,
                    start.y + (target.y - start.y) * slashEnd
                )
                drawLine(
                    color = Color(0xFF420208),
                    start = start,
                    end = curEnd,
                    strokeWidth = 26f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = GlowingRed,
                    start = start,
                    end = curEnd,
                    strokeWidth = 10f,
                    cap = StrokeCap.Round
                )
            }

            // Viscous blood splatters around screen edges
            val splatCoords = listOf(
                Triple(0.18f, 0.25f, 44f),
                Triple(0.82f, 0.22f, 52f),
                Triple(0.24f, 0.74f, 58f),
                Triple(0.76f, 0.68f, 48f),
                Triple(0.52f, 0.45f, 36f),
                Triple(0.38f, 0.58f, 30f),
                Triple(0.64f, 0.34f, 28f)
            )
            for ((rx, ry, rad) in splatCoords) {
                val cx = w * rx
                val cy = h * ry
                val grow = (p * 1.4f).coerceIn(0.3f, 1f)
                drawCircle(
                    color = Color(0xCC7A040E),
                    radius = rad * grow,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color(0xAA4D0208),
                    radius = rad * 0.55f * grow,
                    center = Offset(cx + rad * 0.5f, cy + rad * 0.8f)
                )
            }
        }
    }
}

@Composable
private fun TitleScreenOverlay(
    hud: GameHudState,
    onSelectDifficulty: (Difficulty) -> Unit,
    onStartGame: () -> Unit,
    onToggleMute: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_title_bg_1796355656697),
            contentDescription = "Dark forest compound with lurking ape creature",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xB8060608),
                            Color(0x55060608),
                            Color(0xEB060608)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Bar: Sector classification + Audio Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = DarkCrimson.copy(alpha = 0.85f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.border(1.dp, BloodCrimson.copy(alpha = 0.6f), MaterialTheme.shapes.small)
                ) {
                    Text(
                        text = stringResource(R.string.game_subtitle),
                        style = MaterialTheme.typography.labelMedium,
                        color = BoneWhite,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(BunkerSurface.copy(alpha = 0.8f))
                        .border(1.dp, BorderSteel, CircleShape)
                        .testTag("title_mute_button")
                ) {
                    Icon(
                        imageVector = if (hud.audioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (hud.audioMuted) "Unmute audio" else "Mute audio",
                        tint = BoneWhite
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Hero Title Block
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 560.dp)
            ) {
                Text(
                    text = "HOLLOW APE",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 60.sp),
                    color = GlowingRed,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SUBJECT-09 IS LOOSE IN THE DARK",
                    style = MaterialTheme.typography.labelLarge,
                    color = FlashlightAmber,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Restore all 5 emergency fuses across the pitch-dark bunker forest and unlock the north blast gate. Listen for heavy knuckle-slams — kill your flashlight if it gets too close.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = BoneWhite.copy(alpha = 0.84f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Bottom Action Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(BunkerSurface.copy(alpha = 0.90f))
                    .border(1.dp, BorderSteel, MaterialTheme.shapes.large)
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Difficulty Picker
                Text(
                    text = "THREAT INTENSITY",
                    style = MaterialTheme.typography.labelMedium,
                    color = AshGray
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Difficulty.entries.forEach { diff ->
                        val selected = hud.difficulty == diff
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(if (selected) DarkCrimson else BunkerSurfaceElevated)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) GlowingRed else BorderSteel,
                                    shape = MaterialTheme.shapes.medium
                                )
                                .clickable { onSelectDifficulty(diff) }
                                .testTag("difficulty_${diff.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = diff.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) BoneWhite else AshGray
                            )
                        }
                    }
                }

                // Stats row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatMini(
                        label = "BEST ESCAPE",
                        value = hud.bestEscapeSeconds?.let { formatTimer(it) } ?: "--:--"
                    )
                    StatMini(label = "ESCAPES", value = "${hud.totalEscapes}")
                    StatMini(label = "MAULINGS", value = "${hud.totalDeaths}")
                }

                Button(
                    onClick = onStartGame,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BloodCrimson,
                        contentColor = BoneWhite
                    ),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("enter_sector_button")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.enter_sector),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun StatMini(label: String, value: String) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = AshGray)
        Text(text = value, style = MaterialTheme.typography.labelLarge, color = BoneWhite)
    }
}

@Composable
private fun InGameHudOverlay(
    hud: GameHudState,
    onMoveInput: (Float, Float) -> Unit,
    onSprintChanged: (Boolean) -> Unit,
    onToggleFlashlight: () -> Unit,
    onJumpDash: () -> Unit,
    onInteract: () -> Unit,
    onPause: () -> Unit,
    onToggleMute: () -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(14.dp)
    ) {
        val compact = maxWidth < 420.dp

        // Top HUD Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Left: Objective & Fuses
            Column(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .background(BunkerSurface.copy(alpha = 0.78f))
                    .border(1.dp, BorderSteel, MaterialTheme.shapes.medium)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.ElectricBolt,
                        contentDescription = "Fuses",
                        tint = if (hud.exitUnlocked) EmergencyGreen else FlashlightAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (hud.exitUnlocked) "GATE UNLOCKED" else "FUSES ${hud.fusesCollected}/${hud.totalFuses}",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (hud.exitUnlocked) EmergencyGreen else BoneWhite
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (i in 0 until hud.totalFuses) {
                        val lit = i < hud.fusesCollected
                        Box(
                            modifier = Modifier
                                .size(width = 18.dp, height = 5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (lit) EmergencyGreen else BorderSteel)
                        )
                    }
                }
            }

            // Center: Timer & Heartbeat Proximity Sensor
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .background(BunkerSurface.copy(alpha = 0.74f))
                    .border(
                        1.dp,
                        if (hud.dangerLevel > 0.45f) GlowingRed else BorderSteel,
                        MaterialTheme.shapes.medium
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = formatTimer(hud.survivalSeconds),
                    style = MaterialTheme.typography.labelLarge,
                    color = BoneWhite
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = "Heart rate",
                        tint = if (hud.dangerLevel > 0.4f) GlowingRed else AshGray,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${hud.bpm} BPM",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (hud.dangerLevel > 0.4f) GlowingRed else AshGray
                    )
                }
            }

            // Right: Mute + Pause
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(BunkerSurface.copy(alpha = 0.78f))
                        .border(1.dp, BorderSteel, CircleShape)
                        .testTag("hud_mute_button")
                ) {
                    Icon(
                        imageVector = if (hud.audioMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Toggle audio",
                        tint = BoneWhite
                    )
                }
                IconButton(
                    onClick = onPause,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(BunkerSurface.copy(alpha = 0.78f))
                        .border(1.dp, BorderSteel, CircleShape)
                        .testTag("hud_pause_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = "Pause game",
                        tint = BoneWhite
                    )
                }
            }
        }

        // Dynamic Monster Alert / Objective Banner
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (hud.monsterState == MonsterState.HUNT || hud.monsterState == MonsterState.LUNGE) {
                Surface(
                    color = DarkCrimson.copy(alpha = 0.90f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.border(1.dp, GlowingRed, MaterialTheme.shapes.small)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = "Creature hunting",
                            tint = GlowingRed,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (hud.monsterState == MonsterState.LUNGE) "IT IS RIGHT BEHIND YOU!" else "SUBJECT-09 SPOTTED YOU",
                            style = MaterialTheme.typography.labelLarge,
                            color = BoneWhite
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = hud.statusBanner.isNotEmpty(),
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    color = BunkerSurface.copy(alpha = 0.88f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.border(1.dp, FlashlightAmber.copy(alpha = 0.6f), MaterialTheme.shapes.small)
                ) {
                    Text(
                        text = hud.statusBanner,
                        style = MaterialTheme.typography.labelMedium,
                        color = FlashlightAmber,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Subtle Center Crosshair Dot
        Box(
            modifier = Modifier
                .size(5.dp)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(BoneWhite.copy(alpha = 0.45f))
        )

        // Bottom Controls Row (Left Virtual Thumbstick + Right Action Cluster)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            // Virtual Thumbstick
            VirtualThumbstick(
                sizeDp = if (compact) 124 else 140,
                onMove = onMoveInput
            )

            // Action Controls Cluster
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Context-sensitive Interact Prompt (Fuse / Exit Gate)
                if (hud.nearFuseId != null || hud.nearExit) {
                    val isExitPrompt = hud.nearExit && hud.exitUnlocked
                    Button(
                        onClick = onInteract,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isExitPrompt) EmergencyGreen else FlashlightAmber,
                            contentColor = VoidBlack
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("interact_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                hud.nearFuseId != null -> "ACTIVATE FUSE"
                                hud.exitUnlocked -> "OPEN EXIT GATE"
                                else -> "GATE LOCKED"
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Battery & Stamina Mini Bars
                Row(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .background(BunkerSurface.copy(alpha = 0.78f))
                        .border(1.dp, BorderSteel, MaterialTheme.shapes.small)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiniMeter(
                        label = "BAT",
                        pct = hud.battery / 100f,
                        color = if (hud.battery < 22f) GlowingRed else FlashlightAmber
                    )
                    MiniMeter(
                        label = "STM",
                        pct = hud.stamina / 100f,
                        color = EmergencyGreen
                    )
                }

                // Action Buttons Row: Flashlight, Lunge/Jump, Sprint Hold
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Flashlight toggle
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                if (hud.flashlightOn) FlashlightAmber.copy(alpha = 0.25f)
                                else BunkerSurface.copy(alpha = 0.85f)
                            )
                            .border(
                                1.5.dp,
                                if (hud.flashlightOn) FlashlightAmber else BorderSteel,
                                CircleShape
                            )
                            .clickable { onToggleFlashlight() }
                            .testTag("flashlight_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (hud.flashlightOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                            contentDescription = "Toggle flashlight",
                            tint = if (hud.flashlightOn) FlashlightAmber else AshGray
                        )
                    }

                    // Gorilla Lunge / Jump Dash
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(BunkerSurface.copy(alpha = 0.85f))
                            .border(1.5.dp, BorderSteel, CircleShape)
                            .clickable { onJumpDash() }
                            .testTag("lunge_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PanTool,
                            contentDescription = "Gorilla lunge dash",
                            tint = BoneWhite
                        )
                    }

                    // Hold-to-Sprint Pad
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(
                                if (hud.isSprinting) BloodCrimson.copy(alpha = 0.55f)
                                else BunkerSurface.copy(alpha = 0.88f)
                            )
                            .border(
                                2.dp,
                                if (hud.isSprinting) GlowingRed else BorderSteel,
                                CircleShape
                            )
                            .pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        when (event.type) {
                                            PointerEventType.Press -> onSprintChanged(true)
                                            PointerEventType.Release, PointerEventType.Exit -> onSprintChanged(false)
                                        }
                                    }
                                }
                            }
                            .testTag("sprint_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.DirectionsRun,
                            contentDescription = "Hold to sprint",
                            tint = if (hud.isSprinting) BoneWhite else AshGray,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniMeter(label: String, pct: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(text = "$label ${(pct * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = AshGray)
        Box(
            modifier = Modifier
                .width(56.dp)
                .height(5.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(BorderSteel)
        ) {
            Box(
                modifier = Modifier
                    .width((56f * pct.coerceIn(0f, 1f)).dp)
                    .height(5.dp)
                    .background(color)
            )
        }
    }
}

@Composable
private fun VirtualThumbstick(
    sizeDp: Int,
    onMove: (Float, Float) -> Unit
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .testTag("virtual_joystick")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxRadius = size.width * 0.36f

                    fun updateKnob(pos: Offset) {
                        val delta = pos - center
                        val dist = hypot(delta.x, delta.y)
                        val clamped = if (dist > maxRadius && dist > 0.001f) {
                            Offset(delta.x / dist * maxRadius, delta.y / dist * maxRadius)
                        } else {
                            delta
                        }
                        knobOffset = clamped
                        // +X right, +Y forward (screen -Y)
                        onMove(clamped.x / maxRadius, -clamped.y / maxRadius)
                    }

                    updateKnob(down.position)
                    down.consume()

                    drag(down.id) { change ->
                        updateKnob(change.position)
                        change.consume()
                    }
                    knobOffset = Offset.Zero
                    onMove(0f, 0f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension * 0.45f
            drawCircle(
                color = BunkerSurface.copy(alpha = 0.65f),
                radius = outerR,
                center = c
            )
            drawCircle(
                color = BorderSteel.copy(alpha = 0.9f),
                radius = outerR,
                center = c,
                style = Stroke(width = 3f)
            )
            drawCircle(
                color = BoneWhite.copy(alpha = 0.85f),
                radius = outerR * 0.38f,
                center = c + knobOffset
            )
        }
    }
}

@Composable
private fun PauseOverlay(
    hud: GameHudState,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onMainMenu: () -> Unit
) {
    ModalHorrorCard(
        title = stringResource(R.string.paused_title),
        titleColor = BoneWhite,
        subtitle = "FUSES: ${hud.fusesCollected}/${hud.totalFuses}  •  TIME: ${formatTimer(hud.survivalSeconds)}"
    ) {
        Button(
            onClick = onResume,
            colors = ButtonDefaults.buttonColors(containerColor = BloodCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("resume_button")
        ) {
            Text(stringResource(R.string.resume_game), style = MaterialTheme.typography.titleMedium)
        }
        OutlinedButton(
            onClick = onRestart,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("pause_restart_button")
        ) {
            Text(stringResource(R.string.restart_game), style = MaterialTheme.typography.titleMedium, color = BoneWhite)
        }
        OutlinedButton(
            onClick = onMainMenu,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("pause_menu_button")
        ) {
            Text(stringResource(R.string.main_menu), style = MaterialTheme.typography.titleMedium, color = AshGray)
        }
    }
}

@Composable
private fun DeathOverlay(
    hud: GameHudState,
    onRetry: () -> Unit,
    onMainMenu: () -> Unit
) {
    ModalHorrorCard(
        title = stringResource(R.string.you_died_title),
        titleColor = GlowingRed,
        subtitle = hud.deathCause,
        borderColor = BloodCrimson
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatMini("SURVIVED", formatTimer(hud.survivalSeconds))
            StatMini("FUSES", "${hud.fusesCollected}/${hud.totalFuses}")
            StatMini("MODE", hud.difficulty.label)
        }
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = BloodCrimson),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("retry_button")
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.try_again), style = MaterialTheme.typography.titleMedium)
        }
        OutlinedButton(
            onClick = onMainMenu,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("death_menu_button")
        ) {
            Text(stringResource(R.string.main_menu), style = MaterialTheme.typography.titleMedium, color = AshGray)
        }
    }
}

@Composable
private fun EscapedOverlay(
    hud: GameHudState,
    onPlayAgain: () -> Unit,
    onMainMenu: () -> Unit
) {
    ModalHorrorCard(
        title = stringResource(R.string.escaped_title),
        titleColor = EmergencyGreen,
        subtitle = if (hud.isNewRecord) "NEW RECORD ESCAPE TIME!" else "YOU OUTRAN SUBJECT-09 IN THE DARK",
        borderColor = EmergencyGreen
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            StatMini("ESCAPE TIME", formatTimer(hud.survivalSeconds))
            StatMini("BEST TIME", hud.bestEscapeSeconds?.let { formatTimer(it) } ?: "--:--")
            StatMini("MODE", hud.difficulty.label)
        }
        Button(
            onClick = onPlayAgain,
            colors = ButtonDefaults.buttonColors(containerColor = EmergencyGreen, contentColor = VoidBlack),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("play_again_button")
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("PLAY AGAIN", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = onMainMenu,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("escaped_menu_button")
        ) {
            Text(stringResource(R.string.main_menu), style = MaterialTheme.typography.titleMedium, color = AshGray)
        }
    }
}

@Composable
private fun ModalHorrorCard(
    title: String,
    titleColor: Color,
    subtitle: String,
    borderColor: Color = BorderSteel,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.84f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .clip(MaterialTheme.shapes.large)
                .background(BunkerSurface)
                .border(1.5.dp, borderColor, MaterialTheme.shapes.large)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.displayMedium,
                color = titleColor,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelLarge,
                color = BoneWhite.copy(alpha = 0.84f),
                textAlign = TextAlign.Center
            )
            content()
        }
    }
}

private fun formatTimer(seconds: Float): String {
    val totalSec = seconds.toInt().coerceAtLeast(0)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%02d:%02d".format(mins, secs)
}
