package com.signguard.ai

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val Navy = Color(0xFF111827)
private val Ink = Color(0xFF172554)
private val Teal = Color(0xFF2563EB)
private val Paper = Color(0xFFF4F7FC)
private val Muted = Color(0xFF64748B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Teal, background = Paper, surface = Color.White, onSurface = Ink)) {
                SignGuardScreen()
            }
        }
    }
}

@Composable
fun SignGuardScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val images = remember { mutableStateListOf<Bitmap?>(null, null, null, null) }
    var selected by remember { mutableIntStateOf(0) }
    var picker by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<SignatureResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) try {
            val bitmap = if (android.os.Build.VERSION.SDK_INT >= 28) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
            images[selected] = bitmap
            result = null; error = null
        } catch (e: Exception) { error = e.message ?: "Could not read image" }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) { images[selected] = bitmap; result = null; error = null }
    }
    Scaffold(containerColor = Paper) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(Modifier.fillMaxWidth().background(Navy, RoundedCornerShape(24.dp)).padding(24.dp)) {
                Text("SIGNGUARD AI  /  01", color = Color(0xFF93C5FD), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Text("Verify a signature", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text("PRIVATE  •  ON-DEVICE VERIFICATION", color = Color(0xFFB9C9DE))
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("70% decision threshold", color = Color(0xFFDBEAFE), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Spacer(Modifier.height(10.dp))
                Text("${images.count { it != null }} of 4 images added", color = Color.White)
                LinearProgressIndicator(progress = { images.count { it != null } / 4f }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), color = Color(0xFF93C5FD), trackColor = Color(0xFF344760))
            }
            Section("01   Reference signatures", "Choose three genuine samples from the same person.")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0..2) PhotoSlot("Sample ${i+1}", images[i], Modifier.weight(1f), !busy) { selected = i; picker = true }
            }
            Section("02   Signature to verify", "Choose a separate signature for comparison.")
            PhotoSlot("Query signature", images[3], Modifier.fillMaxWidth(), !busy, 160) { selected = 3; picker = true }
            Button(onClick = {
                val snapshot = images.filterNotNull()
                busy = true; result = null; error = null
                scope.launch {
                    try {
                        result = withContext(Dispatchers.Default) {
                            val engine = SignatureEngine(context.applicationContext)
                            try { engine.verify(snapshot.take(3), snapshot[3]) } finally { engine.close() }
                        }
                    } catch (e: Exception) { error = e.message ?: "Verification failed" }
                    finally { busy = false }
                }
            }, enabled = !busy && images.all { it != null }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(16.dp)) {
                if (busy) { CircularProgressIndicator(Modifier.size(22.dp), color = Color.White); Spacer(Modifier.width(12.dp)) }
                Text(if (busy) "Analyzing signatures…" else "Verify signature", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(onClick = { for (i in images.indices) images[i] = null; result = null; error = null }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Clear all samples") }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            result?.let { Results(it) }
            Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(18.dp)) {
                    Section("Model benchmark", "EfficientNetB0 TFLite test at threshold 70%")
                    Metric("Accuracy", "__METRIC_0__")
                    Metric("Precision", "__METRIC_1__")
                    Metric("Recall", "__METRIC_2__")
                    Metric("F1", "__METRIC_3__")
                    Metric("FAR", "__METRIC_4__")
                    Metric("FRR", "__METRIC_5__")
                    Metric("EER", "__METRIC_6__")
                    Metric("ROC AUC", "__METRIC_7__")
                    Metric("Skilled forgery detection", "__METRIC_8__")
                    Text("Experimental model; not proof of authenticity.", color = Muted, fontSize = 12.sp)
                }
            }
        }
    }
    if (picker) AlertDialog(onDismissRequest = { picker = false }, title = { Text("Add signature") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { picker = false; gallery.launch("image/*") }, modifier = Modifier.fillMaxWidth()) { Text("Choose photo") }
            OutlinedButton(onClick = { picker = false; try { camera.launch(null) } catch (e: Exception) { error = e.message } }, modifier = Modifier.fillMaxWidth()) { Text("Use camera (preview)") }
        }
    }, confirmButton = { TextButton(onClick = { picker = false }) { Text("Cancel") } })
}

@Composable private fun Section(title: String, subtitle: String) {
    Column { Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink); Text(subtitle, fontSize = 12.sp, color = Muted) }
}

@Composable private fun PhotoSlot(title: String, bitmap: Bitmap?, modifier: Modifier, enabled: Boolean, height: Int = 116, onClick: () -> Unit) {
    Card(onClick = onClick, enabled = enabled, modifier = modifier.height(height.dp), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.fillMaxSize().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            if (bitmap != null) Image(bitmap.asImageBitmap(), title, Modifier.weight(1f).fillMaxWidth(), contentScale = ContentScale.Fit)
            else { Text("+", fontSize = 38.sp, color = Teal); Text("Tap to add", fontSize = 11.sp, color = Muted) }
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        }
    }
}

@Composable private fun Results(r: SignatureResult) {
    val status = if (r.accepted) Color(0xFF15803D) else Color(0xFFB42318)
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(18.dp)) {
            Text("03   Verification report", color = Muted, fontSize = 13.sp)
            Text(if (r.accepted) "Signature accepted" else "Signature rejected", color = status, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Text("${fmt(r.max*100, 2)}%", fontSize = 44.sp, fontWeight = FontWeight.Bold, color = Ink)
            Text("Maximum cosine similarity • not a probability", color = Muted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(progress = { r.max.toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(9.dp), color = status, trackColor = Color(0xFFE2E8F0))
            Spacer(Modifier.height(8.dp))
            Text("Decision threshold: ${fmt(r.threshold*100, 0)}%", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            Section("Reference scores", "Cosine similarity for each comparison")
            r.similarities.forEachIndexed { i, score ->
                Metric("Sample ${i+1}", "${fmt(score*100, 2)}%")
                LinearProgressIndicator(progress = { score.toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(5.dp), color = Teal, trackColor = Color(0xFFE2E8F0))
            }
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))
            Section("Statistical analysis", "Calculated from the three scores")
            listOf("Mean" to r.mean, "Median" to r.median, "Variance" to r.variance, "Standard deviation" to r.std, "Minimum" to r.min, "Maximum" to r.max, "Range" to r.range, "Threshold" to r.threshold).forEach { (name, value) -> Metric(name, fmt(value)) }
            Metric("Reference count", "3")
            Metric("Aggregation", "Maximum")
        }
    }
}

@Composable private fun Metric(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(label, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(value, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
}
private fun fmt(value: Double, digits: Int = 6) = String.format(Locale.US, "%.${digits}f", value)
