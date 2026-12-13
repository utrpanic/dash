package dev.utrpanic.dash.ui.currentboardingpoint

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.google.gson.JsonParser
import java.io.File
import java.time.Instant
import kotlin.math.roundToInt

internal fun exportObservation(dir: File): File {
    val photo = File(dir, "board.jpg")
    val image = ImageDecoder.decodeBitmap(ImageDecoder.createSource(photo)) { decoder, info, _ ->
        val scale = minOf(1f, 1440f / info.size.width, 1800f / info.size.height)
        decoder.setTargetSize((info.size.width * scale).roundToInt().coerceAtLeast(1),
            (info.size.height * scale).roundToInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    val width = 1440
    val margin = 48
    fun block(value: String, size: Float, bold: Boolean = false): StaticLayout {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 45, 41)
            textSize = size
            isFakeBoldText = bold
        }
        return StaticLayout.Builder.obtain(value, 0, value.length, paint, width - margin * 2)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
    }
    val before = File(dir, "before.json")
    val point = JsonParser.parseString(before.readText()).asJsonObject.get("point")?.asString.orEmpty()
    val title = block("Dash · $point 전광판 기록", 44f, true)
    val timestamp = block("사진 저장 · " + localTime(Instant.ofEpochMilli(photo.lastModified())), 30f)
    val details = buildList {
        for ((label, file) in listOf("촬영 전" to before, "복귀 후" to File(dir, "after.json"))) {
            add(block(label, 36f, true))
            add(block(comparison(file), 30f))
        }
        File(dir, "arrival.txt").takeIf { it.exists() }?.let {
            add(block("실제 도착 · " + localTime(Instant.parse(it.readText())), 32f))
        }
    }
    val height = margin * 2 + title.height + timestamp.height + image.height + 60 +
        details.sumOf { it.height + 20 }
    val sheet = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.WHITE)
        var y = margin
        fun draw(layout: StaticLayout) {
            canvas.save()
            canvas.translate(margin.toFloat(), y.toFloat())
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + 20
        }
        draw(title)
        draw(timestamp)
        canvas.drawBitmap(image, null, android.graphics.Rect((width - image.width) / 2, y,
            (width + image.width) / 2, y + image.height), null)
        y += image.height + 20
        details.forEach(::draw)
        val output = File(dir, "dash-${dir.name}.jpg")
        output.outputStream().use { check(sheet.compress(Bitmap.CompressFormat.JPEG, 94, it)) }
        return output
    } finally {
        sheet.recycle()
        image.recycle()
    }
}

internal fun shareObservation(context: Context, image: File) {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".boardphotos", image)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newUri(context.contentResolver, "전광판 기록", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "기록 공유"))
}
