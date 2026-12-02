package com.ar1325.sonicrypt

import android.content.ClipData
import android.graphics.Bitmap
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material.icons.outlined.Waves
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ar1325.sonicrypt.audio.AudioDecoder
import com.ar1325.sonicrypt.audio.HighFrequencyAnalyzer
import com.ar1325.sonicrypt.audio.HighFrequencyReport
import com.ar1325.sonicrypt.audio.PcmAudio
import com.ar1325.sonicrypt.audio.SpectrogramData
import com.ar1325.sonicrypt.audio.SpectrogramEngine
import com.ar1325.sonicrypt.audio.StegCodec
import com.ar1325.sonicrypt.audio.WavWriter
import com.ar1325.sonicrypt.audio.UltrasonicStegCodec
import com.ar1325.sonicrypt.crypto.CipherCandidate
import com.ar1325.sonicrypt.crypto.CryptoEngine
import com.ar1325.sonicrypt.crypto.Cryptanalysis
import com.ar1325.sonicrypt.ui.SoniCryptTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class Destination(val label: String) {
    HOME("Inicio"), AUDIO("Audio"), CRYPTO("Texto"), FORENSICS("Forense")
}

private object IncomingShare {
    var sharedText by mutableStateOf<String?>(null)
    var sharedAudio by mutableStateOf<Uri?>(null)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeShareIntent(intent)
        setContent { SoniCryptTheme { SoniCryptApp() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeShareIntent(intent)
    }

    private fun consumeShareIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        if (action !in setOf(Intent.ACTION_SEND, Intent.ACTION_SEND_MULTIPLE, Intent.ACTION_VIEW)) return

        val sharedUris = mutableListOf<Uri>()
        if (action == Intent.ACTION_VIEW) intent.data?.let(sharedUris::add)
        if (action == Intent.ACTION_SEND) {
            val stream = if (android.os.Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            stream?.let(sharedUris::add)
        }
        if (action == Intent.ACTION_SEND_MULTIPLE) {
            val streams = if (android.os.Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
            }
            streams?.let(sharedUris::addAll)
        }
        for (index in 0 until (intent.clipData?.itemCount ?: 0)) {
            intent.clipData?.getItemAt(index)?.uri?.let { uri ->
                if (uri !in sharedUris) sharedUris += uri
            }
        }
        val audioUri = sharedUris.firstOrNull { uri ->
            listOfNotNull(intent.type, contentResolver.getType(uri))
                .any { it.startsWith("audio/", ignoreCase = true) }
        }
        if (audioUri != null) {
            IncomingShare.sharedAudio = audioUri
            return
        }
        if (intent.type == "text/plain" || action == Intent.ACTION_SEND) {
            val shared = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
                ?: (0 until (intent.clipData?.itemCount ?: 0)).firstNotNullOfOrNull { index ->
                    intent.clipData?.getItemAt(index)?.text?.toString()
                }
            if (!shared.isNullOrBlank()) IncomingShare.sharedText = shared
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SoniCryptApp() {
    var current by remember { mutableStateOf(when { IncomingShare.sharedAudio != null -> Destination.FORENSICS; IncomingShare.sharedText != null -> Destination.CRYPTO; else -> Destination.HOME }) }
    var infoOpen by remember { mutableStateOf(false) }
    LaunchedEffect(IncomingShare.sharedAudio, IncomingShare.sharedText) {
        when {
            IncomingShare.sharedAudio != null -> current = Destination.FORENSICS
            IncomingShare.sharedText != null -> current = Destination.CRYPTO
        }
    }
    BackHandler(current != Destination.HOME) { current = Destination.HOME }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Text("SONICRYPT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                        Text("LABORATORIO DIGITAL", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 1.4.sp)
                    }
                },
                actions = {
                    IconButton(onClick = { infoOpen = true }) { Icon(Icons.Outlined.Security, contentDescription = "Acerca de SoniCrypt") }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        bottomBar = {
            NavigationBar {
                Destination.entries.forEach { destination ->
                    val icon = when (destination) {
                        Destination.HOME -> Icons.Outlined.Home
                        Destination.AUDIO -> Icons.Outlined.GraphicEq
                        Destination.CRYPTO -> Icons.Outlined.Key
                        Destination.FORENSICS -> Icons.Outlined.Search
                    }
                    NavigationBarItem(
                        selected = current == destination,
                        onClick = { current = destination },
                        icon = { Icon(icon, contentDescription = destination.label) },
                        label = { Text(destination.label) }
                    )
                }
            }
        }
    ) { padding ->
        AnimatedContent(
            targetState = current,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "main-navigation",
            modifier = Modifier.padding(padding)
        ) { target ->
            when (target) {
                Destination.HOME -> HomeScreen(
                    onAudio = { current = Destination.AUDIO },
                    onCrypto = { current = Destination.CRYPTO },
                    onForensics = { current = Destination.FORENSICS }
                )
                Destination.AUDIO -> AudioLabScreen(forensicsOnly = false)
                Destination.CRYPTO -> CryptoLabScreen()
                Destination.FORENSICS -> AudioLabScreen(forensicsOnly = true)
            }
        }
    }

    if (infoOpen) {
        AlertDialog(
            onDismissRequest = { infoOpen = false },
            confirmButton = { TextButton(onClick = { infoOpen = false }) { Text("Entendido") } },
            title = { Text("SoniCrypt Lab · Alpha") },
            text = { Text("Laboratorio local de análisis de audio, esteganografía LSB y criptografía educativa. Los resultados son experimentales; una anomalía no demuestra que exista un mensaje oculto.") }
        )
    }
}

@Composable
private fun HomeScreen(onAudio: () -> Unit, onCrypto: () -> Unit, onForensics: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.padding(22.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("EXPLORA LO INVISIBLE", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    }
                    Text("Escucha. Analiza. Descifra.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Un pequeño laboratorio de señales y criptografía que trabaja directamente en tu dispositivo.", style = MaterialTheme.typography.bodyMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AssistChip(onClick = onAudio, label = { Text("Audio Lab") }, leadingIcon = { Icon(Icons.Outlined.Waves, null) })
                        AssistChip(onClick = onCrypto, label = { Text("Crypto Lab") }, leadingIcon = { Icon(Icons.Outlined.Key, null) })
                    }
                }
            }
        }
        SectionHeader("Laboratorios", "Dos áreas independientes, una sola herramienta")
        FeatureCard(
            icon = { Icon(Icons.Outlined.GraphicEq, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)) },
            title = "Audio Lab",
            description = "Importa audio, reproduce la pista y observa su forma de onda y espectrograma.",
            chip = "Señal y frecuencia",
            onClick = onAudio
        )
        FeatureCard(
            icon = { Icon(Icons.Outlined.Key, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp)) },
            title = "Crypto Lab",
            description = "Cifra y descifra textos con métodos clásicos y AES-GCM protegido por contraseña.",
            chip = "Texto y cifrado",
            onClick = onCrypto
        )
        FeatureCard(
            icon = { Icon(Icons.Outlined.Search, null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(28.dp)) },
            title = "Análisis forense de audio",
            description = "Inspecciona señales, revisa bandas altas y busca cargas ocultas con métodos experimentales.",
            chip = "Inspección experimental",
            onClick = onForensics
        )
        Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), shape = RoundedCornerShape(18.dp)) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.Security, null, tint = MaterialTheme.colorScheme.secondary)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Privacidad local", fontWeight = FontWeight.SemiBold)
                    Text("Los archivos se procesan en el teléfono. No se cargan a servidores ni se envían a terceros.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text("SONICRYPT LAB · ALPHA 04", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FeatureCard(icon: @Composable () -> Unit, title: String, description: String, chip: String, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(modifier = Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.size(52.dp)) {
                Box(contentAlignment = Alignment.Center) { icon() }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(chip.uppercase(Locale.ROOT), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, letterSpacing = 0.8.sp)
            }
        }
    }
}


@Composable
private fun AudioLabScreen(forensicsOnly: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var audio by remember { mutableStateOf<PcmAudio?>(null) }
    var spectrogram by remember { mutableStateOf<SpectrogramData?>(null) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }
    var extraction by remember { mutableStateOf<StegCodec.Extraction?>(null) }
    var ultrasonicExtraction by remember { mutableStateOf<UltrasonicStegCodec.Extraction?>(null) }
    var ultrasonicLoading by remember { mutableStateOf(false) }
    var lsbCandidates by remember { mutableStateOf<List<StegCodec.LsbCandidate>>(emptyList()) }
    var probingLsb by remember { mutableStateOf(false) }
    var selectedChannel by remember { mutableStateOf(0) }
    var spectrogramLoading by remember { mutableStateOf(false) }
    var highFrequencyReport by remember { mutableStateOf<HighFrequencyReport?>(null) }
    var highFrequencyLoading by remember { mutableStateOf(false) }
    var highFrequencyJob by remember { mutableStateOf<Job?>(null) }
    var highFrequencyGeneration by remember { mutableStateOf(0) }
    var importJob by remember { mutableStateOf<Job?>(null) }
    var spectrogramJob by remember { mutableStateOf<Job?>(null) }
    var pendingWav by remember { mutableStateOf<ByteArray?>(null) }
    var activeMode by remember { mutableStateOf(if (forensicsOnly) "Inspección" else "Espectro") }
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }

    val onImportAudio: (Uri) -> Unit = { uri ->
        importJob?.cancel()
        spectrogramJob?.cancel()
        highFrequencyJob?.cancel()
        highFrequencyGeneration++
        highFrequencyJob = null
        highFrequencyLoading = false
        highFrequencyReport = null
        spectrogramJob = null
        spectrogramLoading = false
        selectedUri = uri
        fileName = queryDisplayName(context, uri)
        audio = null
        spectrogram = null
        extraction = null
        ultrasonicExtraction = null
        ultrasonicLoading = false
        lsbCandidates = emptyList()
        selectedChannel = 0
        errorMessage = null
        runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        player = null; isPlaying = false
        loading = true
        importJob = scope.launch {
            try {
                val result = withContext(Dispatchers.IO) { AudioDecoder.decode(context, uri) }
                if (selectedUri != uri) return@launch
                audio = result
                if (forensicsOnly) extraction = StegCodec.extract(result.samples)
                spectrogram = if (result.frames >= 2048) {
                    withContext(Dispatchers.Default) { SpectrogramEngine.compute(result, channelIndex = 0) }
                } else null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Throwable) {
                if (selectedUri == uri) errorMessage = t.message ?: "No se pudo analizar el audio."
            } finally {
                if (selectedUri == uri) loading = false
            }
        }
    }
    fun selectAudioChannel(channel: Int) {
        val currentAudio = audio ?: return
        if (channel !in 0 until currentAudio.channels || channel == selectedChannel) return
        selectedChannel = channel
        highFrequencyJob?.cancel()
        highFrequencyGeneration++
        highFrequencyJob = null
        highFrequencyLoading = false
        highFrequencyReport = null
        spectrogramJob?.cancel()
        spectrogram = null
        spectrogramLoading = true
        spectrogramJob = scope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    SpectrogramEngine.compute(currentAudio, channelIndex = channel)
                }
                if (audio === currentAudio && selectedChannel == channel) spectrogram = result
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Throwable) {
                if (audio === currentAudio && selectedChannel == channel) {
                    errorMessage = t.message ?: "No se pudo calcular el espectro del canal seleccionado."
                }
            } finally {
                if (audio === currentAudio && selectedChannel == channel) spectrogramLoading = false
            }
        }
    }

    LaunchedEffect(IncomingShare.sharedAudio) {
        val shared = IncomingShare.sharedAudio
        if (shared != null) { onImportAudio(shared); IncomingShare.sharedAudio = null }
    }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportAudio(uri)
    }
    val savePicker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri ->
        val bytes = pendingWav
        if (uri != null && bytes != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
                            ?: error("No se pudo crear el archivo de salida.")
                    }
                    Toast.makeText(context, "WAV guardado correctamente", Toast.LENGTH_LONG).show()
                } catch (t: Throwable) {
                    errorMessage = t.message ?: "No se pudo guardar el WAV."
                }
            }
        }
        pendingWav = null
    }

    DisposableEffect(player) {
        onDispose { player?.release() }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionHeader(if (forensicsOnly) "Audio Steganalysis" else "Audio Lab", if (forensicsOnly) "Inspección de canales, espectro y búsqueda de datos incrustados" else "Visualiza, escucha y experimenta con tus pistas")
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val modes = if (forensicsOnly) listOf("Inspección", "Extraer", "Ultrasónico") else listOf("Espectro", "Ocultar", "Ultrasónico", "Extraer")
            modes.forEach { mode ->
                FilterChip(selected = activeMode == mode, onClick = { activeMode = mode }, label = { Text(mode) })
            }
        }

        ElevatedCard(shape = RoundedCornerShape(22.dp), colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(42.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Outlined.MusicNote, null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (fileName.isBlank()) "Ningún audio seleccionado" else fileName, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(audio?.let { "${it.sampleRate} Hz · ${it.channels} canal(es) · ${formatDuration(it.durationSeconds)}" } ?: "Importa desde el almacenamiento del teléfono", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Button(onClick = { picker.launch(arrayOf("audio/*")) }, enabled = !loading && !ultrasonicLoading, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.UploadFile, null); Spacer(Modifier.width(8.dp)); Text("Importar audio")
                }
                if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                errorMessage?.let { InlineNotice(it, isError = true) }
            }
        }

        when (activeMode) {
            "Espectro" -> {
                val data = spectrogram
                if (audio != null && data != null) {
                    ElevatedCard(shape = RoundedCornerShape(22.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Espectrograma STFT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Ventana: ${minOf(audio!!.durationSeconds, 75.0).format1()} s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (audio!!.channels > 1) {
                                ChannelSelector(audio!!.channels, selectedChannel, ::selectAudioChannel)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.height(220.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                    Text("${(audio!!.sampleRate / 2 / 1000)} kHz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("1 kHz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("25 Hz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                SpectrogramView(data, Modifier.weight(1f).height(220.dp))
                            }
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("0.0 s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${minOf(audio!!.durationSeconds, 75.0).format1()} s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            HorizontalDivider()
                            Text("La vista usa una FFT de 2048 puntos con ventana Hann y escala de frecuencia logarítmica. Cada canal se puede inspeccionar por separado. Es una visualización de análisis, no una prueba de esteganografía.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    ElevatedCard(shape = RoundedCornerShape(22.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Forma de onda", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            WaveformView(audio!!, Modifier.fillMaxWidth().height(76.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("Reproducción", style = MaterialTheme.typography.bodyMedium)
                                OutlinedButton(onClick = {
                                    val uri = selectedUri ?: return@OutlinedButton
                                    try {
                                        val current = player
                                        if (current != null) {
                                            if (current.isPlaying) { current.pause(); isPlaying = false }
                                            else { current.start(); isPlaying = true }
                                        } else {
                                            val newPlayer = MediaPlayer()
                                            player = newPlayer
                                            newPlayer.setOnPreparedListener { it.start(); isPlaying = true }
                                            newPlayer.setOnCompletionListener { isPlaying = false; player = null }
                                            newPlayer.setOnErrorListener { _, _, _ -> isPlaying = false; player = null; true }
                                            newPlayer.setDataSource(context, uri)
                                            newPlayer.prepareAsync()
                                        }
                                    } catch (t: Throwable) { player = null; isPlaying = false; errorMessage = t.message ?: "No se pudo reproducir el audio." }
                                }) {
                                    Icon(if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null)
                                    Spacer(Modifier.width(6.dp)); Text(if (isPlaying) "Pausar" else "Reproducir")
                                }
                            }
                        }
                    }
                } else if (!loading) EmptyState("El espectrograma te espera", "Importa un archivo de audio para decodificar la señal y calcular su espectro.", Icons.Outlined.GraphicEq)
            }
            "Ocultar" -> {
                ElevatedCard(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Ocultar texto en audio", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("El método LSB modifica el bit menos significativo de muestras PCM. El resultado se guarda como WAV sin pérdida para no destruir los datos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Mensaje que quieres ocultar") }, modifier = Modifier.fillMaxWidth(), minLines = 3, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                        val capacity = audio?.let { StegCodec.capacityBytes(it.samples.size) }
                        Text(capacity?.let { "Capacidad aproximada: $it bytes (incluye cabecera de integridad)" } ?: "Primero importa un audio.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(enabled = audio != null && message.isNotBlank() && !loading, onClick = {
                            val current = audio ?: return@Button
                            try {
                                val encoded = StegCodec.embed(current.samples, message)
                                pendingWav = WavWriter.toWav(encoded, current.sampleRate, current.channels)
                                savePicker.launch("sonicrypt_hidden_message.wav")
                            } catch (t: Throwable) { errorMessage = t.message ?: "No se pudo ocultar el mensaje." }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.Lock, null); Spacer(Modifier.width(8.dp)); Text("Ocultar y exportar WAV")
                        }
                    }
                }
            }
            "Ultrasónico" -> {
                if (forensicsOnly) {
                    val current = audio
                    if (current != null) {
                        ElevatedCard(shape = RoundedCornerShape(22.dp)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Recuperación ultrasónica", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("Busca el contenedor experimental SCU1, que codifica bits mediante dos tonos de 20.5 y 22.5 kHz. La extracción necesita el mismo formato, PCM sin pérdida, el inicio original sin recortes y suficiente frecuencia de muestreo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                OutlinedButton(
                                    onClick = {
                                        ultrasonicLoading = true
                                        ultrasonicExtraction = null
                                        val selectedAudio = current
                                        scope.launch {
                                            try {
                                                val result = withContext(Dispatchers.Default) {
                                                    UltrasonicStegCodec.extract(selectedAudio.samples, selectedAudio.sampleRate, selectedAudio.channels)
                                                }
                                                if (audio === selectedAudio) ultrasonicExtraction = result
                                            } catch (t: Throwable) {
                                                errorMessage = t.message ?: "No se pudo revisar el contenedor ultrasónico."
                                            } finally { ultrasonicLoading = false }
                                        }
                                    },
                                    enabled = !ultrasonicLoading && !loading,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Outlined.Search, null); Spacer(Modifier.width(8.dp))
                                    Text(if (ultrasonicLoading) "Analizando portadora…" else "Buscar mensaje SCU1")
                                }
                                if (ultrasonicLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                                ultrasonicExtraction?.let { result ->
                                    InlineNotice(result.detail, isError = result.message == null)
                                    result.message?.let { recovered ->
                                        RecoveredText(recovered)
                                        TextButton(onClick = {
                                            copyText(context, recovered)
                                            Toast.makeText(context, "Mensaje ultrasónico copiado", Toast.LENGTH_SHORT).show()
                                        }, modifier = Modifier.align(Alignment.End)) {
                                            Icon(Icons.Outlined.ContentCopy, null); Spacer(Modifier.width(5.dp)); Text("Copiar mensaje")
                                        }
                                    }
                                }
                                Text("Si el audio fue convertido a MP3/AAC, normalizado o filtrado, el mensaje puede ser irrecuperable.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else if (!loading) EmptyState("Recuperación ultrasónica", "Importa un WAV o una pista PCM compatible para buscar el formato SCU1.", Icons.Outlined.GraphicEq)
                } else {
                    val current = audio
                    val supported = current?.let { UltrasonicStegCodec.isSupported(it.sampleRate, it.channels) } == true
                    val capacity = current?.let { UltrasonicStegCodec.capacityBytes(it.samples.size, it.sampleRate, it.channels) } ?: 0
                    ElevatedCard(shape = RoundedCornerShape(22.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Ocultamiento por tonos ultrasónicos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Codifica cada bit con uno de dos tonos por encima de 20 kHz: 20.5 kHz o 22.5 kHz. Requiere PCM mono/estéreo a 48 kHz o más y exporta WAV sin pérdida. Es una banda normalmente fuera del rango audible, pero la sensibilidad auditiva varía y no se garantiza inaudibilidad ni resistencia a filtros.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(capacity.let { "Capacidad estimada: $it bytes de mensaje" }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            if (current != null && !supported) {
                                InlineNotice("Este audio no cumple los requisitos. Se necesita una pista mono o estéreo de al menos 48 kHz.", isError = true)
                            }
                            OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Mensaje que quieres ocultar") }, modifier = Modifier.fillMaxWidth(), minLines = 3, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences))
                            Button(
                                onClick = {
                                    val selectedAudio = current ?: return@Button
                                    ultrasonicLoading = true
                                    errorMessage = null
                                    scope.launch {
                                        try {
                                            val wav = withContext(Dispatchers.Default) {
                                                val encoded = UltrasonicStegCodec.embed(selectedAudio.samples, selectedAudio.sampleRate, selectedAudio.channels, message)
                                                WavWriter.toWav(encoded, selectedAudio.sampleRate, selectedAudio.channels)
                                            }
                                            if (audio === selectedAudio) {
                                                pendingWav = wav
                                                savePicker.launch("sonicrypt_ultrasonic_message.wav")
                                            }
                                        } catch (t: Throwable) {
                                            errorMessage = t.message ?: "No se pudo generar el mensaje ultrasónico."
                                        } finally { ultrasonicLoading = false }
                                    }
                                },
                                enabled = current != null && supported && capacity > 0 && message.isNotBlank() && !ultrasonicLoading && !loading,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Lock, null); Spacer(Modifier.width(8.dp))
                                Text(if (ultrasonicLoading) "Generando portadora…" else "Ocultar y exportar WAV")
                            }
                            if (ultrasonicLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                            Text("El soporte real depende de la respuesta de frecuencia de altavoces, micrófonos y grabadores. SCU1 se escribe desde la primera muestra y no busca resincronización: recortar o desplazar el inicio puede desalinear sus símbolos y hacer que falle la extracción. Aunque el tono esté por encima de 20 kHz en el archivo, el dispositivo puede filtrarlo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            "Extraer" -> {
                ElevatedCard(shape = RoundedCornerShape(22.dp)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Buscar mensaje SoniCrypt", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Busca la firma propia SCL1 en los bits menos significativos. No detecta automáticamente todas las técnicas de esteganografía existentes.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(enabled = audio != null && !loading, onClick = { extraction = StegCodec.extract(audio!!.samples) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Outlined.Search, null); Spacer(Modifier.width(8.dp)); Text("Examinar muestras")
                        }
                        extraction?.let { result ->
                            InlineNotice(result.detail, isError = result.message == null)
                            result.message?.let { RecoveredText(it) }
                        }
                    }
                }
            }
            "Inspección" -> {
                val current = audio
                if (current != null) {
                    val diagnostics = current.statistics
                    ElevatedCard(shape = RoundedCornerShape(22.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Informe de señal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            MetricRow("Frecuencia de muestreo", "${current.sampleRate} Hz")
                            MetricRow("Canales", current.channels.toString())
                            MetricRow("Muestras PCM", String.format(Locale.US, "%,d", current.samples.size))
                            MetricRow("Duración decodificada", formatDuration(current.durationSeconds))
                            MetricRow("Muestras con LSB = 1", "${(diagnostics.lsbOneRatio * 100).format1()} %")
                            MetricRow("Muestras saturadas", "${(diagnostics.clippingRatio * 100).format1()} %")
                            MetricRow("Componente DC aprox.", diagnostics.dcOffset.toString())
                            HorizontalDivider()
                            Text("Estos indicadores describen la señal. El porcentaje de bits bajos en 1 no confirma ni descarta un mensaje oculto.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            extraction?.let { result ->
                                InlineNotice(result.detail, isError = result.message == null)
                                result.message?.let { RecoveredText(it) }
                            }
                            OutlinedButton(onClick = { extraction = StegCodec.extract(current.samples); activeMode = "Extraer" }, modifier = Modifier.fillMaxWidth()) { Text("Ver extracción LSB SCL1") }
                            OutlinedButton(onClick = { ultrasonicExtraction = null; activeMode = "Ultrasónico" }, modifier = Modifier.fillMaxWidth()) { Text("Buscar mensaje por tonos ultrasónicos") }
                        }
                    }
                    ElevatedCard(shape = RoundedCornerShape(22.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Barrido de altas frecuencias", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Estima la fracción de energía espectral situada entre 16–20 kHz y por encima de 20 kHz, usando ventanas distribuidas por la pista. Se ejecuta solo cuando lo solicitas para evitar trabajo innecesario.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedButton(
                                onClick = {
                                    highFrequencyJob?.cancel()
                                    highFrequencyGeneration++
                                    val generation = highFrequencyGeneration
                                    highFrequencyLoading = true
                                    highFrequencyReport = null
                                    val selectedAudio = current
                                    val channel = selectedChannel
                                    highFrequencyJob = scope.launch {
                                        try {
                                            val report = withContext(Dispatchers.Default) {
                                                HighFrequencyAnalyzer.analyze(selectedAudio, channel)
                                            }
                                            if (audio === selectedAudio && selectedChannel == channel) highFrequencyReport = report
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (t: Throwable) {
                                            if (highFrequencyGeneration == generation) {
                                                errorMessage = t.message ?: "No se pudo analizar la banda alta."
                                            }
                                        } finally {
                                            if (highFrequencyGeneration == generation) highFrequencyLoading = false
                                        }
                                    }
                                },
                                enabled = !highFrequencyLoading && !loading,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.GraphicEq, null); Spacer(Modifier.width(8.dp))
                                Text(if (highFrequencyLoading) "Analizando bandas…" else "Analizar altas frecuencias")
                            }
                            if (highFrequencyLoading) LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (highFrequencyReport != null) {
                                val report = requireNotNull(highFrequencyReport)
                                MetricRow("Canal analizado", (report.channelIndex + 1).toString())
                                MetricRow("Frecuencia de Nyquist", "${report.nyquistHz.toInt()} Hz")
                                MetricRow("Ventanas analizadas", report.windowsAnalyzed.toString())
                                MetricRow("Energía 16–20 kHz", report.energy16To20kPercent?.let { "${it.format1()} %" } ?: "No medible")
                                MetricRow("Energía >20 kHz", report.energyAbove20kPercent?.let { "${it.format1()} %" } ?: "No medible")
                                Text("La banda superior a 20 kHz solo es medible cuando la frecuencia de muestreo supera 40 kHz. Encontrar energía allí no demuestra que exista un mensaje oculto: puede ser ruido, armónicos o artefactos de procesamiento.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else if (!highFrequencyLoading) {
                                Text("Todavía no se ha ejecutado el análisis. Si la frecuencia de muestreo no permite representar una banda, aparecerá como no medible.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    spectrogram?.let { data ->
                        Text("Vista espectral · canal ${selectedChannel + 1}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        if (current.channels > 1) ChannelSelector(current.channels, selectedChannel, ::selectAudioChannel)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.height(190.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                Text("${(current.sampleRate / 2 / 1000)} kHz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("1 kHz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("25 Hz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            SpectrogramView(data, Modifier.weight(1f).height(190.dp))
                        }
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("0.0 s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${minOf(current.durationSeconds, 75.0).format1()} s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (spectrogramLoading) LinearProgressIndicator(Modifier.fillMaxWidth())

                    ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Text("Sondeo LSB genérico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("Busca texto UTF-8 directamente en bits menos significativos, sin exigir la firma propia SCL1. Revisa el flujo intercalado y cada canal, y sondea las primeras 256 muestras de cada flujo como posibles posiciones de inicio. Es una heurística acotada: puede no detectar cargas más desplazadas, cifradas, comprimidas o codificadas con otro método.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(
                                onClick = {
                                    probingLsb = true
                                    lsbCandidates = emptyList()
                                    scope.launch {
                                        try {
                                            lsbCandidates = withContext(Dispatchers.Default) {
                                                StegCodec.probeText(current.samples, current.channels)
                                            }
                                        } catch (t: Throwable) {
                                            errorMessage = t.message ?: "No se pudo completar el sondeo LSB."
                                        } finally { probingLsb = false }
                                    }
                                },
                                enabled = !probingLsb && !loading,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Outlined.Search, null); Spacer(Modifier.width(8.dp))
                                Text(if (probingLsb) "Inspeccionando bits…" else "Buscar texto en los LSB")
                            }
                            if (probingLsb) LinearProgressIndicator(Modifier.fillMaxWidth())
                            if (lsbCandidates.isNotEmpty()) {
                                lsbCandidates.forEachIndexed { index, candidate ->
                                    HorizontalDivider()
                                    Text("Candidato ${index + 1} · ${candidate.source}", fontWeight = FontWeight.SemiBold)
                                    Text("${candidate.bitOrder} · inicio ${candidate.sampleOffset} muestras · indicador ${candidate.score}/100", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    Text(candidate.text, style = MaterialTheme.typography.bodySmall)
                                    TextButton(onClick = {
                                        copyText(context, candidate.text)
                                        Toast.makeText(context, "Candidato copiado", Toast.LENGTH_SHORT).show()
                                    }, modifier = Modifier.align(Alignment.End)) { Icon(Icons.Outlined.ContentCopy, null); Spacer(Modifier.width(5.dp)); Text("Copiar") }
                                }
                            } else if (!probingLsb) {
                                Text("Todavía no hay candidatos. Ejecuta el sondeo para revisar cargas de texto plano.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (spectrogram == null) Text("La inspección muestra métricas básicas. Vuelve a Audio Lab para generar el espectrograma.", style = MaterialTheme.typography.bodySmall)
                } else if (!loading) EmptyState("Inspección de audio", "Importa una pista para calcular métricas locales y revisar sus muestras.", Icons.Outlined.Analytics)
            }
        }
        if (audio != null) {
            Text("Procesado localmente. El audio original no se modifica.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun SpectrogramView(data: SpectrogramData, modifier: Modifier = Modifier) {
    val bitmap = remember(data) {
        val pixels = IntArray(data.values.size) { index -> spectralColor(data.values[index]).toArgb() }
        Bitmap.createBitmap(pixels, data.width, data.height, Bitmap.Config.ARGB_8888).asImageBitmap()
    }
    Image(
        bitmap = bitmap,
        contentDescription = "Espectrograma de audio",
        modifier = modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xFF070C16)),
        contentScale = ContentScale.FillBounds
    )
}

private val spectralStops = listOf(
    Color(0xFF090F24), Color(0xFF183B72), Color(0xFF13A8B3),
    Color(0xFF7BE0B2), Color(0xFFFFD36D)
)

private fun spectralColor(value: Float): Color {
    val scaled = value.coerceIn(0f, 1f) * (spectralStops.size - 1)
    val index = scaled.toInt().coerceIn(0, spectralStops.lastIndex - 1)
    return androidx.compose.ui.graphics.lerp(spectralStops[index], spectralStops[index + 1], scaled - index)
}

@Composable
private fun ChannelSelector(channelCount: Int, selectedChannel: Int, onSelect: (Int) -> Unit) {
    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        repeat(channelCount) { channel ->
            FilterChip(
                selected = selectedChannel == channel,
                onClick = { onSelect(channel) },
                label = { Text(if (channelCount == 2) if (channel == 0) "Izquierdo" else "Derecho" else "Canal ${channel + 1}") }
            )
        }
    }
}

@Composable
private fun WaveformView(audio: PcmAudio, modifier: Modifier = Modifier) {
    val waveColor = MaterialTheme.colorScheme.primary
    val centerColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
    val backgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    val peaks = audio.statistics.waveformEnvelope
    Canvas(modifier.clip(RoundedCornerShape(12.dp)).background(backgroundColor)) {
        val center = size.height / 2f
        val columns = size.width.toInt().coerceAtLeast(1)
        if (peaks.isNotEmpty()) {
            for (x in 0 until columns) {
                val peakIndex = (x.toLong() * peaks.size / columns).toInt().coerceIn(0, peaks.lastIndex)
                val half = peaks[peakIndex] * (size.height * 0.44f)
                drawLine(waveColor, Offset(x.toFloat(), center - half), Offset(x.toFloat(), center + half), strokeWidth = 1.2f, cap = StrokeCap.Round)
            }
        }
        drawLine(centerColor, Offset(0f, center), Offset(size.width, center), strokeWidth = 1f)
    }
}

@Composable
private fun CryptoLabScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var operation by remember { mutableStateOf("Cifrar") }
    var algorithm by remember { mutableStateOf("César") }
    var input by remember { mutableStateOf("") }
    var key by remember { mutableStateOf("3") }
    var output by remember { mutableStateOf("") }
    var candidates by remember { mutableStateOf<List<CipherCandidate>>(emptyList()) }
    var cryptoError by remember { mutableStateOf<String?>(null) }
    var processing by remember { mutableStateOf(false) }
    var analysisHasRun by remember { mutableStateOf(false) }
    var guideExpanded by remember { mutableStateOf(false) }
    val isDecrypt = operation == "Descifrar"
    LaunchedEffect(IncomingShare.sharedText) {
        val shared = IncomingShare.sharedText ?: return@LaunchedEffect
        input = shared
        operation = "Criptoanálisis"
        candidates = emptyList()
        analysisHasRun = false
        cryptoError = null
        processing = true
        try {
            candidates = withContext(Dispatchers.Default) { Cryptanalysis.analyze(shared) }
        } catch (t: Throwable) {
            cryptoError = t.message ?: "No se pudo analizar el texto compartido."
        } finally {
            processing = false
            analysisHasRun = true
            if (IncomingShare.sharedText == shared) IncomingShare.sharedText = null
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionHeader("Crypto Lab", "Cifra, descifra y analiza mensajes de texto")
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Cifrar", "Descifrar", "Criptoanálisis").forEachIndexed { index, item ->
                SegmentedButton(
                    selected = operation == item,
                    onClick = { operation = item; output = ""; candidates = emptyList(); cryptoError = null; analysisHasRun = false },
                    shape = SegmentedButtonDefaults.itemShape(index, 3)
                ) { Text(item, maxLines = 1) }
            }
        }

        if (operation != "Criptoanálisis") {
            OutlinedButton(onClick = { guideExpanded = !guideExpanded }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.AutoAwesome, null)
                Spacer(Modifier.width(8.dp))
                Text(if (guideExpanded) "Ocultar guía de aprendizaje" else "Aprender cómo funciona cada cifrado")
            }
            if (guideExpanded) AlgorithmGuideCard(algorithm, key)
        }

        if (operation == "Criptoanálisis") {
            ElevatedCard(shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Analizador de texto desconocido", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Prueba Base64, hexadecimal, binario, URL encoding, ROT47, texto invertido, César, Atbash, 312 claves afines, Rail Fence y estimaciones Vigenère en español e inglés. El puntaje es heurístico, no una probabilidad de acierto.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = input, onValueChange = { input = it; candidates = emptyList(); analysisHasRun = false }, label = { Text("Pega aquí el texto recibido") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
                    Button(onClick = {
                        cryptoError = null
                        analysisHasRun = false
                        val source = input
                        processing = true
                        scope.launch {
                            try {
                                candidates = withContext(Dispatchers.Default) { Cryptanalysis.analyze(source) }
                                analysisHasRun = true
                            } catch (t: Throwable) {
                                cryptoError = t.message ?: "No se pudo analizar el texto."
                            } finally { processing = false }
                        }
                    }, enabled = input.isNotBlank() && !processing, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Outlined.Search, null); Spacer(Modifier.width(8.dp)); Text(if (processing) "Analizando…" else "Probar métodos automáticamente")
                    }
                    if (processing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    cryptoError?.let { InlineNotice(it, isError = true) }
                    if (!analysisHasRun && !processing && candidates.isEmpty() && input.isNotBlank()) Text("Todavía no hay candidatos. Ejecuta el análisis para probar formatos conocidos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            candidates.forEachIndexed { index, candidate ->
                CandidateCard(candidate, index + 1) {
                    copyText(context, candidate.plaintext)
                    Toast.makeText(context, "Candidato copiado", Toast.LENGTH_SHORT).show()
                }
            }
            val frequencies = remember(input) { Cryptanalysis.frequencyTable(input).take(8) }
            if (frequencies.isNotEmpty()) {
                ElevatedCard(shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Frecuencia de letras", fontWeight = FontWeight.Bold)
                        Text("Distribución observada en el texto original; puede orientar el análisis de sustitución.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            frequencies.forEach { (letter, count) ->
                                AssistChip(onClick = {}, label = { Text("$letter · $count") })
                            }
                        }
                    }
                }
            }
            if (analysisHasRun && input.isNotBlank() && candidates.isEmpty()) {
                InlineNotice("No se identificó una transformación conocida. Puede ser un cifrado con clave, texto aleatorio o un formato no soportado.")
            }
            ElevatedCard(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Límite criptográfico", fontWeight = FontWeight.Bold)
                    Text("No se intenta romper AES u otros cifrados modernos. Si un texto tiene formato SCL-AES2, SCL-AES1 heredado o SCL-XOR1, la aplicación reconoce que necesita la contraseña o clave correspondiente.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            ElevatedCard(shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (isDecrypt) "Descifrar un mensaje" else "Crear un mensaje cifrado", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Selecciona un método. Los cifrados clásicos son educativos; AES-GCM es la opción para proteger contenido real.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        listOf("César", "ROT47", "Atbash", "Afín", "Vigenère", "Rail Fence", "XOR", "Base64", "AES-GCM").forEach { item ->
                            FilterChip(selected = algorithm == item, onClick = {
                                algorithm = item
                                output = ""
                                cryptoError = null
                                key = when (item) { "César" -> "3"; "Afín" -> "5,8"; "Rail Fence" -> "3"; else -> "" }
                            }, label = { Text(item) })
                        }
                    }
                    OutlinedTextField(value = input, onValueChange = { input = it; output = ""; cryptoError = null }, label = { Text(if (isDecrypt) "Texto cifrado" else "Mensaje original") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
                    if (algorithm !in setOf("Atbash", "Base64", "ROT47")) {
                        OutlinedTextField(
                            value = key,
                            onValueChange = { key = it },
                            label = { Text(when (algorithm) { "César" -> "Desplazamiento (0–25)"; "Afín" -> "Parámetros a,b (ej. 5,8)"; "Vigenère" -> "Clave alfabética"; "Rail Fence" -> "Número de rieles (2–12)"; "XOR" -> "Clave de texto"; else -> "Contraseña" }) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            visualTransformation = if (algorithm == "AES-GCM") PasswordVisualTransformation() else VisualTransformation.None,
                            keyboardOptions = KeyboardOptions(keyboardType = if (algorithm in setOf("César", "Rail Fence")) KeyboardType.Number else KeyboardType.Text)
                        )
                    }
                    Button(onClick = {
                        cryptoError = null
                        output = ""
                        val source = input
                        val passwordOrKey = key
                        val selectedAlgorithm = algorithm
                        val decrypting = isDecrypt
                        processing = true
                        scope.launch {
                            try {
                                output = withContext(Dispatchers.Default) {
                                    require(source.isNotEmpty()) { "Escribe o pega un mensaje." }
                                    when (selectedAlgorithm) {
                                        "César" -> {
                                            val shift = passwordOrKey.toIntOrNull() ?: error("El desplazamiento debe ser un número.")
                                            require(shift in 0..25) { "El desplazamiento debe estar entre 0 y 25." }
                                            CryptoEngine.caesar(source, shift, decrypt = decrypting)
                                        }
                                        "ROT47" -> CryptoEngine.rot47(source)
                                        "Atbash" -> CryptoEngine.atbash(source)
                                        "Afín" -> {
                                            val parameters = passwordOrKey.split(",").map { it.trim().toIntOrNull() }
                                            require(parameters.size == 2 && parameters.all { it != null }) { "Introduce dos números separados por coma, por ejemplo 5,8." }
                                            CryptoEngine.affine(source, parameters[0]!!, parameters[1]!!, decrypt = decrypting)
                                        }
                                        "Vigenère" -> CryptoEngine.vigenere(source, passwordOrKey, decrypt = decrypting)
                                        "Rail Fence" -> {
                                            val rails = passwordOrKey.toIntOrNull() ?: error("Introduce un número de rieles.")
                                            CryptoEngine.railFence(source, rails, decrypt = decrypting)
                                        }
                                        "XOR" -> if (decrypting) CryptoEngine.xorDecrypt(source, passwordOrKey) else CryptoEngine.xorEncrypt(source, passwordOrKey)
                                        "Base64" -> if (decrypting) CryptoEngine.base64Decode(source) else CryptoEngine.base64Encode(source)
                                        "AES-GCM" -> if (decrypting) CryptoEngine.aesDecrypt(source, passwordOrKey) else CryptoEngine.aesEncrypt(source, passwordOrKey)
                                        else -> error("Método desconocido.")
                                    }
                                }
                            } catch (t: Throwable) {
                                cryptoError = t.message ?: "No se pudo procesar el texto."
                            } finally { processing = false }
                        }
                    }, enabled = input.isNotBlank() && !processing, modifier = Modifier.fillMaxWidth()) {
                        Icon(if (isDecrypt) Icons.Outlined.LockOpen else Icons.Outlined.Lock, null)
                        Spacer(Modifier.width(8.dp)); Text(if (processing) "Procesando…" else if (isDecrypt) "Descifrar mensaje" else "Cifrar mensaje")
                    }
                    if (processing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    cryptoError?.let { InlineNotice(it, isError = true) }
                    if (output.isNotEmpty()) {
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Resultado", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { copyText(context, output); Toast.makeText(context, "Copiado", Toast.LENGTH_SHORT).show() }) { Icon(Icons.Outlined.ContentCopy, "Copiar resultado") }
                        }
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f), modifier = Modifier.fillMaxWidth()) {
                            Text(output, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            if (algorithm == "XOR") {
                Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(18.dp)) {
                    Text("XOR repetitivo es útil para estudiar operaciones binarias, pero no es un cifrado seguro: claves cortas o reutilizadas pueden revelar patrones.", modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
            if (algorithm == "AES-GCM") {
                Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(18.dp)) {
                    Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Security, null, tint = MaterialTheme.colorScheme.tertiary)
                        Text("AES-GCM usa una sal aleatoria, PBKDF2-HMAC-SHA256 (600 000 iteraciones) y un IV aleatorio. Guarda la contraseña: sin ella no podrás recuperar el texto.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun AlgorithmGuideCard(algorithm: String, key: String) {
    val guide = when (algorithm) {
        "César" -> {
            val shift = Math.floorMod(key.toIntOrNull() ?: 3, 26)
            AlgorithmGuide(
                "Cada letra se desplaza una cantidad fija de posiciones dentro del alfabeto.",
                "E(x) = (x + k) mod 26",
                listOf("Convierte cada letra en una posición de 0 a 25.", "Suma el desplazamiento k.", "Si supera Z, vuelve al inicio del alfabeto."),
                "HOLA → ${CryptoEngine.caesar("HOLA", shift)}  ·  desplazamiento $shift",
                "Es fácil probar las 25 claves posibles; no debe usarse para proteger secretos."
            )
        }
        "ROT47" -> AlgorithmGuide(
            "ROT47 desplaza los caracteres ASCII visibles 47 posiciones dentro de una rueda de 94 símbolos. No necesita una clave y aplicar el método dos veces recupera el texto.",
            "E(c) = 33 + ((c - 33 + 47) mod 94)",
            listOf("Toma cada carácter visible ASCII, desde ! hasta ~.", "Avanza 47 posiciones dentro de ese conjunto de 94 símbolos.", "Para descifrar, aplica ROT47 otra vez: es su propia inversa."),
            "Hola 123! → ${CryptoEngine.rot47("Hola 123! ")}",
            "Es una ofuscación clásica, no ofrece confidencialidad real y no transforma espacios ni caracteres fuera del ASCII visible."
        )
        "Atbash" -> AlgorithmGuide(
            "Invierte el alfabeto: la primera letra se intercambia con la última, la segunda con la penúltima y así sucesivamente.",
            "A ↔ Z · B ↔ Y · C ↔ X",
            listOf("Busca la posición de la letra en el alfabeto.", "Cámbiala por la posición simétrica desde el final.", "Aplica la misma operación para recuperar el texto."),
            "HOLA → ${CryptoEngine.atbash("HOLA")}",
            "No necesita clave y es reversible, pero no ofrece confidencialidad."
        )
        "Afín" -> {
            val parts = key.split(",").map { it.trim().toIntOrNull() }
            val a = parts.getOrNull(0) ?: 5
            val b = parts.getOrNull(1) ?: 8
            val example = runCatching { CryptoEngine.affine("HOLA", a, b) }.getOrElse { "Clave a,b no válida" }
            AlgorithmGuide(
                "Transforma cada letra con una operación lineal modular. El valor a debe tener inverso módulo 26.",
                "E(x) = (a · x + b) mod 26",
                listOf("Convierte la letra en un número de 0 a 25.", "Multiplica por a y suma b.", "Reduce módulo 26. Para descifrar se usa el inverso modular de a."),
                "HOLA → $example  ·  a=$a, b=$b",
                "Solo 312 pares (a,b) son válidos en el alfabeto latino de 26 letras; se pueden probar automáticamente."
            )
        }
        "Vigenère" -> {
            val activeKey = key.filter { it in 'A'..'Z' || it in 'a'..'z' }.ifBlank { "LUNA" }
            val example = runCatching { CryptoEngine.vigenere("ATAQUE", activeKey) }.getOrElse { "Clave no válida" }
            AlgorithmGuide(
                "Usa una palabra clave para cambiar el desplazamiento de cada letra. La clave se repite a lo largo del mensaje.",
                "Cᵢ = (Pᵢ + Kᵢ) mod 26",
                listOf("Alinea la primera letra de la clave con la primera letra del mensaje.", "Convierte cada letra de la clave en un desplazamiento.", "Suma cada desplazamiento al texto; para descifrar, réstalo."),
                "ATAQUE → $example  ·  clave ${activeKey.uppercase(Locale.ROOT)}",
                "Es más complejo que César, pero textos largos pueden revelar patrones y permitir estimar la clave."
            )
        }
        "Rail Fence" -> {
            val rails = key.toIntOrNull()?.coerceIn(2, 12) ?: 3
            val example = CryptoEngine.railFence("ATAQUE AL AMANECER", rails)
            AlgorithmGuide(
                "Rail Fence es una transposición: escribe el mensaje en zigzag sobre varios rieles y después lee cada riel de izquierda a derecha.",
                "C = leer filas del patrón zigzag",
                listOf("Elige el número de rieles.", "Escribe cada carácter en diagonal, bajando y subiendo entre los rieles.", "Concatena las filas para cifrar. Para descifrar, reconstruye el patrón y vuelve a leer el zigzag."),
                "ATAQUE AL AMANECER → $example · $rails rieles",
                "El método cambia el orden, no los caracteres. Se puede probar por fuerza bruta con pocos rieles."
            )
        }
        "XOR" -> AlgorithmGuide(
            "XOR combina cada byte del mensaje con un byte de la clave mediante una operación lógica exclusiva.",
            "C = P ⊕ K  ·  P = C ⊕ K",
            listOf("Convierte mensaje y clave en bytes.", "Combina cada byte del mensaje con el byte correspondiente de la clave.", "La misma operación XOR recupera el byte original si se conoce la clave."),
            "Ejemplo: 0x41 ⊕ 0x4C = 0x0D",
            "El XOR repetitivo de esta app es didáctico. Reutilizar claves cortas puede filtrar información."
        )
        "Base64" -> AlgorithmGuide(
            "Base64 no cifra: convierte bytes en caracteres imprimibles para transportar datos en texto.",
            "3 bytes → 4 caracteres Base64",
            listOf("Convierte el texto a bytes UTF-8.", "Agrupa los bits en bloques de 6.", "Cada bloque se representa con un carácter del alfabeto Base64."),
            "Hola → ${CryptoEngine.base64Encode("Hola")}",
            "Cualquiera puede decodificar Base64 sin contraseña; no es un método de seguridad."
        )
        else -> AlgorithmGuide(
            "AES-GCM cifra bloques de datos y añade una etiqueta de autenticación para detectar cambios o contraseñas incorrectas.",
            "AES-256-GCM + PBKDF2-HMAC-SHA256",
            listOf("La contraseña y una sal aleatoria derivan una clave de 256 bits.", "Un IV aleatorio se usa para cifrar el mensaje con AES-GCM.", "La etiqueta GCM valida que el contenido no haya sido alterado al descifrar."),
            "Formato SoniCrypt: SCL-AES2 · sal + IV + datos autenticados",
            "Conserva la contraseña. AES-GCM no se rompe probando los cifrados clásicos; este modo de la app no sustituye una auditoría de seguridad."
        )
    }

    ElevatedCard(shape = RoundedCornerShape(22.dp), colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f))) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                Text("Aprende: $algorithm", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(guide.description, style = MaterialTheme.typography.bodyMedium)
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f), modifier = Modifier.fillMaxWidth()) {
                Text(guide.formula, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            Text("Paso a paso", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            guide.steps.forEachIndexed { index, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.Top) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(24.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text((index + 1).toString(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold) }
                    }
                    Text(step, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                }
            }
            HorizontalDivider()
            Text("Ejemplo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(guide.example, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            Text(guide.caveat, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private data class AlgorithmGuide(
    val description: String,
    val formula: String,
    val steps: List<String>,
    val example: String,
    val caveat: String
)

@Composable
private fun CandidateCard(candidate: CipherCandidate, number: Int, onCopy: () -> Unit) {
    ElevatedCard(shape = RoundedCornerShape(18.dp), colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("$number. ${candidate.method}", fontWeight = FontWeight.Bold)
                Text("${candidate.score} pts", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Text(candidate.explanation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (candidate.plaintext.isNotBlank()) {
                Text(candidate.plaintext, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                TextButton(onClick = onCopy, modifier = Modifier.align(Alignment.End)) { Icon(Icons.Outlined.ContentCopy, null); Spacer(Modifier.width(5.dp)); Text("Copiar") }
            }
        }
    }
}

@Composable
private fun EmptyState(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f), shape = RoundedCornerShape(22.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun InlineNotice(text: String, isError: Boolean = false) {
    val color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
    val content = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSecondaryContainer
    Surface(color = color.copy(alpha = 0.72f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (isError) Icons.Outlined.Analytics else Icons.Outlined.CheckCircle, null, tint = content)
            Text(text, style = MaterialTheme.typography.bodySmall, color = content)
        }
    }
}

@Composable
private fun RecoveredText(text: String) {
    Surface(color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Contenido recuperado", fontWeight = FontWeight.Bold)
            Text(text)
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    return runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment ?: "audio_importado"
}

private fun copyText(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("SoniCrypt", text))
}

private fun formatDuration(seconds: Double): String {
    val total = seconds.toInt().coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

private fun Double.format1(): String = String.format(Locale.US, "%.1f", this)
