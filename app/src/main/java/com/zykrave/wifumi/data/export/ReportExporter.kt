package com.zykrave.wifumi.data.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.zykrave.wifumi.domain.model.DiagnosticCheck
import com.zykrave.wifumi.domain.model.SecurityReportSummary
import com.zykrave.wifumi.domain.model.SpeedTestSummary
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ReportFormat(val label: String, val extension: String, val mimeType: String) {
    CSV("CSV", "csv", "text/csv"),
    JSON("JSON", "json", "application/json"),
    PDF("PDF", "pdf", "application/pdf")
}

data class RedactionOptions(
    val redactPublicIp: Boolean = true,
    val redactBssid: Boolean = true,
    val redactDeviceNames: Boolean = false
)

@Serializable
data class ExportedReportSchemaV1(
    val schemaVersion: Int = 1,
    val generator: String = "WIFUMI by Zykrave",
    val generatedAtIso: String,
    val redactedFields: List<String>,
    val speedTests: List<ExportedSpeedRecord>,
    val securityScore: Int?,
    val securityRisk: String?,
    val securityLimitationNotice: String?,
    val diagnosticChecks: List<ExportedDiagnosticRecord>
)

@Serializable
data class ExportedSpeedRecord(
    val timestampIso: String,
    val provider: String,
    val serverName: String,
    val connectionType: String,
    val networkLabel: String,
    val downloadMbps: Double,
    val uploadMbps: Double,
    val pingMs: Double,
    val jitterMs: Double,
    val loadedDownloadPingMs: Double?,
    val loadedUploadPingMs: Double?,
    val packetLossPercent: Double?,
    val qualityScore: Int,
    val ispName: String?,
    val publicIp: String?,
    val totalBytesTransferred: Long
)

@Serializable
data class ExportedDiagnosticRecord(
    val title: String,
    val status: String,
    val method: String,
    val summary: String
)

class ReportExporter(private val context: Context) {
    private val json = Json { prettyPrint = true }
    private val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)

    fun buildPreviewText(
        format: ReportFormat,
        speedTests: List<SpeedTestSummary>,
        securityReport: SecurityReportSummary?,
        diagnostics: List<DiagnosticCheck>,
        redaction: RedactionOptions
    ): String {
        return when (format) {
            ReportFormat.CSV -> buildCsv(speedTests, redaction)
            ReportFormat.JSON -> buildJson(speedTests, securityReport, diagnostics, redaction)
            ReportFormat.PDF -> buildPdfTextSummary(speedTests, securityReport, diagnostics, redaction)
        }
    }

    fun exportToShareableUri(
        format: ReportFormat,
        speedTests: List<SpeedTestSummary>,
        securityReport: SecurityReportSummary?,
        diagnostics: List<DiagnosticCheck>,
        redaction: RedactionOptions
    ): Uri {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "wifumi_report_$stamp.${format.extension}")

        when (format) {
            ReportFormat.CSV -> file.writeText(buildCsv(speedTests, redaction))
            ReportFormat.JSON -> file.writeText(buildJson(speedTests, securityReport, diagnostics, redaction))
            ReportFormat.PDF -> writePdfFile(file, speedTests, securityReport, diagnostics, redaction)
        }

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    fun buildCsv(speedTests: List<SpeedTestSummary>, redaction: RedactionOptions): String {
        val sb = StringBuilder()
        sb.appendLine("# schema_version=1, generator=WIFUMI")
        sb.appendLine("timestamp_iso,provider,server,connection_type,network,download_mbps,upload_mbps,ping_ms,jitter_ms,loaded_dl_ms,loaded_ul_ms,loss_pct,quality_score,isp,public_ip,bytes")
        speedTests.forEach { t ->
            val ip = if (redaction.redactPublicIp) "[REDACTED]" else (t.publicIp ?: "")
            val net = if (redaction.redactDeviceNames) "[REDACTED]" else t.networkLabel.replace(",", " ")
            val srv = t.serverName.replace(",", " ")
            val isp = (t.ispName ?: "").replace(",", " ")
            sb.appendLine(
                "${isoFormat.format(Date(t.timestampMs))},${t.provider.name},$srv,${t.connectionType},$net," +
                    "${String.format(Locale.US, "%.2f", t.downloadMbps)}," +
                    "${String.format(Locale.US, "%.2f", t.uploadMbps)}," +
                    "${String.format(Locale.US, "%.2f", t.pingMs)}," +
                    "${String.format(Locale.US, "%.2f", t.jitterMs)}," +
                    "${t.loadedDownloadPingMs?.let { String.format(Locale.US, "%.2f", it) } ?: ""}," +
                    "${t.loadedUploadPingMs?.let { String.format(Locale.US, "%.2f", it) } ?: ""}," +
                    "${t.packetLossPercent?.let { String.format(Locale.US, "%.1f", it) } ?: ""}," +
                    "${t.qualityScore},$isp,$ip,${t.totalBytesTransferred}"
            )
        }
        return sb.toString()
    }

    fun buildJson(
        speedTests: List<SpeedTestSummary>,
        securityReport: SecurityReportSummary?,
        diagnostics: List<DiagnosticCheck>,
        redaction: RedactionOptions
    ): String {
        val redactedList = buildList {
            if (redaction.redactPublicIp) add("publicIp")
            if (redaction.redactBssid) add("bssid")
            if (redaction.redactDeviceNames) add("networkAndDeviceNames")
        }
        val payload = ExportedReportSchemaV1(
            schemaVersion = 1,
            generatedAtIso = isoFormat.format(Date()),
            redactedFields = redactedList,
            speedTests = speedTests.map { t ->
                ExportedSpeedRecord(
                    timestampIso = isoFormat.format(Date(t.timestampMs)),
                    provider = t.provider.name,
                    serverName = t.serverName,
                    connectionType = t.connectionType,
                    networkLabel = if (redaction.redactDeviceNames) "[REDACTED]" else t.networkLabel,
                    downloadMbps = t.downloadMbps,
                    uploadMbps = t.uploadMbps,
                    pingMs = t.pingMs,
                    jitterMs = t.jitterMs,
                    loadedDownloadPingMs = t.loadedDownloadPingMs,
                    loadedUploadPingMs = t.loadedUploadPingMs,
                    packetLossPercent = t.packetLossPercent,
                    qualityScore = t.qualityScore,
                    ispName = t.ispName,
                    publicIp = if (redaction.redactPublicIp) "[REDACTED]" else t.publicIp,
                    totalBytesTransferred = t.totalBytesTransferred
                )
            },
            securityScore = securityReport?.overallScore,
            securityRisk = securityReport?.riskLevel?.label,
            securityLimitationNotice = securityReport?.limitationNotice,
            diagnosticChecks = diagnostics.map {
                ExportedDiagnosticRecord(
                    title = it.title,
                    status = it.status.label,
                    method = it.methodLabel,
                    summary = sanitizeText(it.summary, redaction)
                )
            }
        )
        return json.encodeToString(payload)
    }

    private fun buildPdfTextSummary(
        speedTests: List<SpeedTestSummary>,
        securityReport: SecurityReportSummary?,
        diagnostics: List<DiagnosticCheck>,
        redaction: RedactionOptions
    ): String {
        val sb = StringBuilder()
        sb.appendLine("WIFUMI DIAGNOSTIC & SECURITY REPORT (PDF Preview)")
        sb.appendLine("Generated: ${isoFormat.format(Date())}")
        sb.appendLine("Redactions: PublicIP=${redaction.redactPublicIp}, BSSID=${redaction.redactBssid}, Names=${redaction.redactDeviceNames}")
        sb.appendLine()
        sb.appendLine("SPEED TEST HISTORY (${speedTests.size} records)")
        speedTests.take(10).forEachIndexed { idx, t ->
            sb.appendLine(
                "${idx + 1}. DL ${String.format(Locale.US, "%.1f", t.downloadMbps)} Mbps | " +
                    "UL ${String.format(Locale.US, "%.1f", t.uploadMbps)} Mbps | " +
                    "Ping ${String.format(Locale.US, "%.1f", t.pingMs)} ms | Score ${t.qualityScore}/100 (${t.provider.displayName})"
            )
        }
        if (securityReport != null) {
            sb.appendLine()
            sb.appendLine("SECURITY AUDIT: ${securityReport.overallScore}/100 (${securityReport.riskLevel.label})")
            securityReport.findings.forEach { f ->
                sb.appendLine("- [${f.confidence.label}/${f.riskLevel.label}] ${f.title}: ${sanitizeText(f.plainExplanation, redaction)}")
            }
            sb.appendLine("Limitation: ${securityReport.limitationNotice}")
        }
        if (diagnostics.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("DIAGNOSTICS")
            diagnostics.forEach { d ->
                sb.appendLine("- [${d.status.label}] ${d.title}: ${sanitizeText(d.summary, redaction)}")
            }
        }
        return sb.toString()
    }

    private fun writePdfFile(
        file: File,
        speedTests: List<SpeedTestSummary>,
        securityReport: SecurityReportSummary?,
        diagnostics: List<DiagnosticCheck>,
        redaction: RedactionOptions
    ) {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        // Cream Ink light paper backdrop
        canvas.drawColor(Color.parseColor("#F2EBDD"))

        val titlePaint = Paint().apply {
            color = Color.parseColor("#1A1714")
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val accentPaint = Paint().apply {
            color = Color.parseColor("#0E9F8E")
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#1A1714")
            textSize = 10f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#6E665B")
            textSize = 9f
            isAntiAlias = true
        }

        var y = 44f
        canvas.drawText("WIFUMI — Network Diagnostic Report", 36f, y, titlePaint)
        y += 18f
        canvas.drawText("Zykrave Open Source • Schema v1 • ${isoFormat.format(Date())}", 36f, y, mutedPaint)
        y += 24f

        canvas.drawText("SPEED TEST SUMMARY (${speedTests.size} local records)", 36f, y, accentPaint)
        y += 16f
        if (speedTests.isEmpty()) {
            canvas.drawText("No speed tests recorded yet.", 36f, y, bodyPaint)
            y += 16f
        } else {
            speedTests.take(12).forEach { t ->
                if (y > 790f) return@forEach
                val line = "${isoFormat.format(Date(t.timestampMs)).take(16)}  DL ${String.format(Locale.US, "%.1f", t.downloadMbps)} Mbps  " +
                    "UL ${String.format(Locale.US, "%.1f", t.uploadMbps)} Mbps  Ping ${String.format(Locale.US, "%.0f", t.pingMs)} ms  Score ${t.qualityScore}"
                canvas.drawText(line, 36f, y, bodyPaint)
                y += 14f
            }
        }

        if (securityReport != null && y < 740f) {
            y += 14f
            canvas.drawText("SECURITY & PRIVACY (${securityReport.overallScore}/100 - ${securityReport.riskLevel.label})", 36f, y, accentPaint)
            y += 16f
            securityReport.findings.take(6).forEach { f ->
                if (y > 790f) return@forEach
                canvas.drawText("[${f.confidence.label}] ${f.title}", 36f, y, bodyPaint)
                y += 13f
            }
            y += 6f
            canvas.drawText("Note: Automated inspection has Android OS limits; encryption alone never proves total security.", 36f, y, mutedPaint)
            y += 16f
        }

        if (diagnostics.isNotEmpty() && y < 760f) {
            y += 10f
            canvas.drawText("DIAGNOSTICS", 36f, y, accentPaint)
            y += 16f
            diagnostics.forEach { d ->
                if (y > 805f) return@forEach
                canvas.drawText("[${d.status.label}] ${d.title}: ${sanitizeText(d.summary, redaction).take(84)}", 36f, y, bodyPaint)
                y += 14f
            }
        }

        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
    }

    private fun sanitizeText(input: String, redaction: RedactionOptions): String {
        var out = input
        if (redaction.redactBssid) {
            out = out.replace(Regex("([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}"), "[REDACTED_BSSID]")
        }
        return out
    }
}
