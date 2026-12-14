package dev.utrpanic.dash.ui.currentboardingpoint

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.google.gson.JsonParser
import dev.utrpanic.dash.DashApplication
import dev.utrpanic.dash.domain.model.*
import dev.utrpanic.dash.domain.usecase.FetchUpcomingBuses
import java.io.File
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class Target(val stop: Long, val ars: String?, val name: String, val routes: List<BusRoute>) {
    fun busStop() = BusStop(ars?.let { BusStopId.Seoul(stop, it) } ?: BusStopId.Gyeonggi(stop), name,
        latitude = 0.0, longitude = 0.0)
}

internal data class GyeonggiRawPrediction(
    val predictTime: Int?,
    val predictTimeSec: Int?,
    val queryTime: String?,
)

internal data class RowEvidence(
    val stop: String,
    val route: String,
    val source: String,
    val slot: Int,
    val seconds: Long,
    val vehicle: Long?,
    val plate: String?,
    val state: Int?,
    val message: String?,
    val gyeonggiRaw: GyeonggiRawPrediction?,
)

internal fun rows(buses: List<UpcomingBus>) = buses.map { bus ->
    val prediction = bus.prediction
    RowEvidence(
        stop = bus.busStop.id.storageKey,
        route = bus.busRoute.number,
        source = bus.sourceArrivalId,
        slot = bus.predictionIndex + 1,
        seconds = bus.timeUntilArrival.inWholeSeconds,
        vehicle = prediction?.vehicleId,
        plate = prediction?.plateNumber,
        state = prediction?.stateCode,
        message = prediction?.arrivalMessage,
        gyeonggiRaw = if (bus.busStop.id is BusStopId.Gyeonggi) {
            GyeonggiRawPrediction(prediction?.minutes, prediction?.seconds, prediction?.gyeonggiQueryTime)
        } else null,
    )
}

private val json = com.google.gson.GsonBuilder().setPrettyPrinting().create()

internal fun localTime(time: Instant) = java.time.format.DateTimeFormatter.ofPattern("MM.dd HH:mm:ss")
    .withZone(java.time.ZoneId.systemDefault()).format(time)

internal fun comparison(file: File): String {
    if (!file.exists()) return "결과 없음"
    val record = JsonParser.parseString(file.readText()).asJsonObject
    return buildString {
        fun time(key: String) = record.get(key)?.asString?.let {
            Instant.parse(it).atZone(java.time.ZoneId.systemDefault()).toLocalTime().withNano(0)
        }
        time("updated")?.let { appendLine("목록 갱신 $it") }
        time("cameraOpened")?.let { appendLine("카메라 열기 $it") }
        time("requested")?.let { appendLine("조회 시작 $it") }
        time("completed")?.let { appendLine("조회 완료 $it") }
        record.get("error")?.let { appendLine("조회 실패 ${it.asString}") }
        record.getAsJsonArray("rows")?.forEach { element ->
            val row = json.fromJson(element, RowEvidence::class.java)
            appendLine("${row.route}번 · ${row.seconds}초 · 차량 ${row.plate?.ifBlank { null } ?: row.vehicle ?: "미상"}")
            appendLine(listOfNotNull("${row.slot}번째 예측", row.message?.takeIf { it.isNotBlank() }, row.source).joinToString(" · "))
            val raw = row.gyeonggiRaw
            if (raw != null) {
                val minutes = raw.predictTime?.let { "${it}분" } ?: "없음"
                val seconds = raw.predictTimeSec?.let { "${it}초" } ?: "없음"
                appendLine("predictTime${row.slot} $minutes · predictTimeSec${row.slot} $seconds")
                appendLine("queryTime ${raw.queryTime?.takeIf { it.isNotBlank() } ?: "없음"}")
            } else if (row.stop.startsWith("gyeonggi-")) {
                appendLine("경기 원본 값 미기록")
            }
        }
    }.trimEnd()
}

@Composable
internal fun BoardObservation(state: CurrentBoardingPointUiState, notices: androidx.compose.material3.SnackbarHostState) {
    val context = LocalContext.current
    val root = File(context.filesDir, "board-observations")
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    var review by rememberSaveable { mutableStateOf(false) }
    var collect by rememberSaveable { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val id = pending
        pending = null
        if (id != null) {
            val dir = File(root, id)
            if (ok && File(dir, "board.jpg").length() > 0) {
                selected = id
                collect = true
            } else {
                dir.deleteRecursively()
                notice = "촬영이 취소되었습니다."
            }
        }
    }
    LaunchedEffect(collect, selected) {
        val id = selected ?: return@LaunchedEffect
        if (!collect) return@LaunchedEffect
        val dir = File(root, id)
        val start = Instant.now()
        try {
            withContext(Dispatchers.IO) {
                val targets = json.fromJson(File(dir, "targets.json").readText(), Array<Target>::class.java)
                val point = BoardingPoint(id, "", targets.associate { it.busStop() to it.routes.toSet() })
                val repo = (context.applicationContext as DashApplication).container.busArrivalRepository
                val buses = FetchUpcomingBuses(repo)(point)
                File(dir, "after.json").writeText(json.toJson(mapOf("requested" to start.toString(),
                    "completed" to Instant.now().toString(), "rows" to rows(buses))))
            }
            notice = "사진과 재조회 결과를 저장했습니다."
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            File(dir, "after.json").writeText(json.toJson(mapOf("requested" to start.toString(),
                "completed" to Instant.now().toString(), "error" to e.javaClass.simpleName)))
            notice = "재조회 실패를 기록했습니다."
        }
        collect = false
    }
    var menu by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menu = true }) {
            Icon(Icons.Rounded.PhotoCamera, "전광판 기록", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("전광판 촬영") }, leadingIcon = { Icon(Icons.Rounded.PhotoCamera, null) },
                enabled = state.lastUpdatedAt != null && !state.isRefreshing && !collect && pending == null,
                onClick = {
                    menu = false
                    val point = state.currentBoardingPoint ?: return@DropdownMenuItem
                    val dir = File(root, UUID.randomUUID().toString())
                    try {
                        dir.mkdirs()
                        val targets = point.routes.map { (stop, routes) -> Target(stop.id.stopId,
                            (stop.id as? BusStopId.Seoul)?.arsId, stop.name, routes.toList()) }
                        File(dir, "targets.json").writeText(json.toJson(targets))
                        File(dir, "before.json").writeText(json.toJson(mapOf("point" to point.name,
                            "updated" to state.lastUpdatedAt.toString(), "cameraOpened" to Instant.now().toString(),
                            "rows" to rows(state.upcomingBuses))))
                        val uri = FileProvider.getUriForFile(context, context.packageName + ".boardphotos", File(dir,"board.jpg"))
                        pending = dir.name
                        camera.launch(uri)
                    } catch (e: Exception) {
                        pending = null
                        dir.deleteRecursively()
                        notice = "촬영을 시작하지 못했습니다."
                    }
                })
            DropdownMenuItem(text = { Text("저장한 기록") }, leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, null) },
                enabled = !collect, onClick = { menu = false; review = true })
        }
    }
    LaunchedEffect(notice) {
        if (notice.isNotEmpty()) {
            notices.showSnackbar(notice)
            notice = ""
        }
    }
    if (review) {
        val dirs = root.listFiles().orEmpty().filter { File(it,"board.jpg").length() > 0 }.sortedByDescending { File(it,"board.jpg").lastModified() }
        val dir = dirs.find { it.name == selected } ?: dirs.firstOrNull()
        var arrival by remember(dir) { mutableStateOf(dir?.let { File(it,"arrival.txt").takeIf(File::exists)?.readText() }) }
        AlertDialog(onDismissRequest = { review = false }, title = { Text("전광판 기록") },
            text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (dir == null) Text("저장된 기록이 없습니다.") else {
                    key(dir) { ObservationExportActions(dir) }
                    val photo = File(dir,"board.jpg")
                    Text("사진 저장 · " + localTime(Instant.ofEpochMilli(photo.lastModified())), style = MaterialTheme.typography.labelLarge)
                    val bitmap = remember(dir) { BitmapFactory.decodeFile(photo.path, BitmapFactory.Options().apply { inSampleSize = 4 }) }
                    bitmap?.let { Image(it.asImageBitmap(), "전광판", Modifier.fillMaxWidth().height(180.dp)) }
                    for ((label,file) in listOf("촬영 전" to "before.json","복귀 후" to "after.json")) {
                        OutlinedCard(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(label, style = MaterialTheme.typography.titleMedium)
                                Text(remember(dir, file, collect) { comparison(File(dir, file)) }, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    arrival?.let { Text("실제 도착 · ${localTime(Instant.parse(it))}") }
                    if (dirs.size > 1) TextButton(onClick = { selected = dirs[(dirs.indexOf(dir)+1)%dirs.size].name }) { Text("다른 기록") }
                }
            } }, confirmButton = { TextButton(onClick = { review = false }) { Text("닫기") } },
            dismissButton = { if (dir != null && arrival == null) TextButton(onClick = {
                val stamp = Instant.now().toString()
                File(dir,"arrival.txt").writeText(stamp)
                arrival = stamp
            }) { Text("실제 도착 기록") } })
    }
}


@Composable
private fun ObservationExportActions(dir: File) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("") }
    fun export(action: suspend (File) -> Unit) {
        if (busy) return
        busy = true
        feedback = ""
        scope.launch {
            try {
                val file = withContext(Dispatchers.IO) { exportObservation(dir) }
                action(file)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                feedback = "기록 이미지를 내보내지 못했습니다. 다시 시도해 주세요."
            } finally {
                busy = false
            }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/jpeg")) { uri ->
        if (uri != null) export { file ->
            withContext(Dispatchers.IO) {
                requireNotNull(context.contentResolver.openOutputStream(uri)).use { target ->
                    file.inputStream().use { it.copyTo(target) }
                }
            }
            feedback = "기록 이미지를 저장했습니다."
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(enabled = !busy, onClick = { export { shareObservation(context, it) } }) {
            Text("기록 공유")
        }
        TextButton(enabled = !busy, onClick = { save.launch("dash-${dir.name}.jpg") }) {
            Text("이미지 저장")
        }
    }
    if (feedback.isNotEmpty()) Text(feedback, style = MaterialTheme.typography.bodyMedium)
}
