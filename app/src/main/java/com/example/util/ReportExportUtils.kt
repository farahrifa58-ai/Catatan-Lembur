package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.model.MemberOvertimeSummary
import com.example.model.OvertimeEntry
import com.example.model.OvertimeStatus
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object ReportExportUtils {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "catat_lembur" }
    }

    /**
     * Generates a standards-compliant Office Open XML (.xlsx) workbook with two sheets:
     * Sheet 1: Rekap Anggota (Weekly, Monthly, Period Approved & Pending totals + optional Rupiah estimates)
     * Sheet 2: Rincian Lembur (Detailed log of every entry with status, admin reviewer & optional Rupiah estimates)
     */
    fun exportToXlsx(
        context: Context,
        workspaceName: String,
        periodLabel: String,
        summaries: List<MemberOvertimeSummary>,
        entries: List<OvertimeEntry>,
        includePayEstimate: Boolean = false
    ): File {
        val fileName = "rekap_lembur_${sanitizeFileName(workspaceName)}_${System.currentTimeMillis()}.xlsx"
        val outFile = File(exportsDir(context), fileName)

        val showPay = includePayEstimate && summaries.any { it.effectiveHourlyRate > 0L }
        val ratesByMember = summaries.associate { it.memberId to it.effectiveHourlyRate }

        val summaryRows = buildList<List<String>> {
            add(listOf("LAPORAN REKAP JAM LEMBUR - $workspaceName"))
            add(listOf("Periode: $periodLabel", "Diekspor: ${OvertimeTimeUtils.currentTimestampReadable()}"))
            add(emptyList())
            val headers = mutableListOf(
                "Nama Anggota",
                "Divisi / Jabatan",
                "Peran",
                "Disetujui Minggu Ini",
                "Disetujui Bulan Ini",
                "Disetujui ($periodLabel)",
                "Jam Desimal ($periodLabel)",
                "Menunggu Persetujuan",
                "Jumlah Disetujui",
                "Jumlah Menunggu",
                "Jumlah Ditolak"
            )
            if (showPay) {
                headers.add("Tarif/Jam (Rp)")
                headers.add("Estimasi Bulan Ini (Rp)")
                headers.add("Total Jasa Lembur ($periodLabel)")
            }
            add(headers)

            summaries.forEach { s ->
                val row = mutableListOf(
                    s.memberName,
                    s.division,
                    s.role.label,
                    OvertimeTimeUtils.formatDuration(s.approvedWeekMinutes),
                    OvertimeTimeUtils.formatDuration(s.approvedMonthMinutes),
                    OvertimeTimeUtils.formatDuration(s.approvedPeriodMinutes),
                    OvertimeTimeUtils.formatDecimalHours(s.approvedPeriodMinutes),
                    OvertimeTimeUtils.formatDuration(s.pendingPeriodMinutes),
                    s.approvedCount.toString(),
                    s.pendingCount.toString(),
                    s.rejectedCount.toString()
                )
                if (showPay) {
                    row.add(if (s.effectiveHourlyRate > 0L) OvertimeTimeUtils.formatRupiah(s.effectiveHourlyRate) else "-")
                    row.add(if (s.effectiveHourlyRate > 0L) OvertimeTimeUtils.formatRupiah(s.approvedMonthPay) else "-")
                    row.add(if (s.effectiveHourlyRate > 0L) OvertimeTimeUtils.formatRupiah(s.approvedPeriodPay) else "-")
                }
                add(row)
            }

            val totalApproved = summaries.sumOf { it.approvedPeriodMinutes }
            val totalPending = summaries.sumOf { it.pendingPeriodMinutes }
            add(emptyList())
            val totalRow = mutableListOf(
                "TOTAL TIM",
                "",
                "",
                OvertimeTimeUtils.formatDuration(summaries.sumOf { it.approvedWeekMinutes }),
                OvertimeTimeUtils.formatDuration(summaries.sumOf { it.approvedMonthMinutes }),
                OvertimeTimeUtils.formatDuration(totalApproved),
                OvertimeTimeUtils.formatDecimalHours(totalApproved),
                OvertimeTimeUtils.formatDuration(totalPending),
                summaries.sumOf { it.approvedCount }.toString(),
                summaries.sumOf { it.pendingCount }.toString(),
                summaries.sumOf { it.rejectedCount }.toString()
            )
            if (showPay) {
                totalRow.add("-")
                totalRow.add(OvertimeTimeUtils.formatRupiah(summaries.sumOf { it.approvedMonthPay }))
                totalRow.add(OvertimeTimeUtils.formatRupiah(summaries.sumOf { it.approvedPeriodPay }))
            }
            add(totalRow)
        }

        val detailRows = buildList<List<String>> {
            add(listOf("RINCIAN LEMBUR - $workspaceName ($periodLabel)"))
            add(emptyList())
            val headers = mutableListOf(
                "Tanggal",
                "Nama Anggota",
                "Divisi",
                "Jam Mulai",
                "Jam Selesai",
                "Lintas Malam",
                "Durasi",
                "Jam Desimal",
                "Status",
                "Diproses Oleh",
                "Keterangan Tugas",
                "Catatan Penolakan"
            )
            if (showPay) {
                headers.add("Tarif/Jam (Rp)")
                headers.add("Total Jasa Lembur (Rp)")
            }
            add(headers)

            entries.forEach { e ->
                val row = mutableListOf(
                    e.dateIso,
                    e.memberName,
                    e.memberDivision,
                    e.startTime,
                    e.endTime,
                    if (e.overnight) "Ya (+1 hari)" else "Tidak",
                    OvertimeTimeUtils.formatDuration(e.durationMinutes.toInt()),
                    OvertimeTimeUtils.formatDecimalHours(e.durationMinutes.toInt()),
                    e.parsedStatus.label,
                    e.reviewedByName.orEmpty(),
                    e.notes,
                    e.rejectionReason.orEmpty()
                )
                if (showPay) {
                    val rate = ratesByMember[e.memberId] ?: 0L
                    row.add(if (rate > 0L) OvertimeTimeUtils.formatRupiah(rate) else "-")
                    val pay = if (rate > 0L && e.parsedStatus == OvertimeStatus.APPROVED) {
                        OvertimeTimeUtils.calculateOvertimePay(e.durationMinutes.toInt(), rate)
                    } else 0L
                    row.add(if (pay > 0L) OvertimeTimeUtils.formatRupiah(pay) else "-")
                }
                add(row)
            }
        }

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            writeZipText(zos, "[Content_Types].xml", contentTypesXml())
            writeZipText(zos, "_rels/.rels", rootRelsXml())
            writeZipText(zos, "xl/workbook.xml", workbookXml())
            writeZipText(zos, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeZipText(zos, "xl/styles.xml", stylesXml())
            writeZipText(zos, "xl/worksheets/sheet1.xml", buildWorksheetXml(summaryRows, headerRowIndex = 4))
            writeZipText(zos, "xl/worksheets/sheet2.xml", buildWorksheetXml(detailRows, headerRowIndex = 3))
        }

        return outFile
    }

    /**
     * Generates a clean, print-ready A4 PDF report using Android PdfDocument.
     */
    fun exportToPdf(
        context: Context,
        workspaceName: String,
        periodLabel: String,
        summaries: List<MemberOvertimeSummary>,
        entries: List<OvertimeEntry>,
        includePayEstimate: Boolean = false
    ): File {
        val fileName = "rekap_lembur_${sanitizeFileName(workspaceName)}_${System.currentTimeMillis()}.pdf"
        val outFile = File(exportsDir(context), fileName)

        val showPay = includePayEstimate && summaries.any { it.effectiveHourlyRate > 0L }
        val ratesByMember = summaries.associate { it.memberId to it.effectiveHourlyRate }

        val pageWidth = 595
        val pageHeight = 842
        val margin = 32f
        val doc = PdfDocument()

        val headerBgPaint = Paint().apply { color = Color.parseColor("#0F766E") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 17f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#CCFBF1")
            textSize = 9.5f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val tableHeaderBg = Paint().apply { color = Color.parseColor("#E2E8F0") }
        val tableHeaderText = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#334155")
            textSize = 8.5f
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 7.5f
            isAntiAlias = true
        }
        val accentPaint = Paint().apply {
            color = Color.parseColor("#047857")
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.8f
        }
        val zebraPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = page.canvas

        fun drawHeader(c: Canvas, isFirstPage: Boolean) {
            c.drawRect(0f, 0f, pageWidth.toFloat(), if (isFirstPage) 76f else 46f, headerBgPaint)
            c.drawText("CATAT LEMBUR — REKAP JAM LEMBUR", margin, if (isFirstPage) 32f else 26f, titlePaint)
            if (isFirstPage) {
                c.drawText(
                    "$workspaceName  •  Periode: $periodLabel  •  Dicetak: ${OvertimeTimeUtils.currentTimestampReadable()}",
                    margin,
                    54f,
                    subtitlePaint
                )
            } else {
                c.drawText("Halaman $pageNum — $workspaceName ($periodLabel)", margin, 40f, subtitlePaint)
            }
        }

        fun startNextPage(): Float {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            drawHeader(canvas, isFirstPage = false)
            return 66f
        }

        drawHeader(canvas, isFirstPage = true)
        var y = 98f

        // Summary KPI strip
        val totalApprovedMin = summaries.sumOf { it.approvedPeriodMinutes }
        val totalPendingMin = summaries.sumOf { it.pendingPeriodMinutes }
        val totalApprovedPay = summaries.sumOf { it.approvedPeriodPay }
        val approvedCount = entries.count { it.parsedStatus == OvertimeStatus.APPROVED }
        val pendingCount = entries.count { it.parsedStatus == OvertimeStatus.PENDING }

        canvas.drawText("1. Ringkasan Rekap Per Anggota", margin, y, sectionPaint)
        y += 14f
        val kpiText = buildString {
            append("Total Disetujui: ${OvertimeTimeUtils.formatDuration(totalApprovedMin)} ($approvedCount pengajuan)")
            append("  |  Menunggu: ${OvertimeTimeUtils.formatDuration(totalPendingMin)} ($pendingCount)")
            if (showPay) {
                append("  |  Estimasi Jasa: ${OvertimeTimeUtils.formatRupiah(totalApprovedPay)}")
            }
        }
        canvas.drawText(kpiText, margin, y, if (showPay) accentPaint else mutedPaint)
        y += 14f

        // Summary table header
        canvas.drawRect(margin, y, pageWidth - margin, y + 20f, tableHeaderBg)
        if (showPay) {
            canvas.drawText("Anggota", margin + 4f, y + 13f, tableHeaderText)
            canvas.drawText("Minggu", margin + 128f, y + 13f, tableHeaderText)
            canvas.drawText("Bulan", margin + 186f, y + 13f, tableHeaderText)
            canvas.drawText("Periode", margin + 244f, y + 13f, tableHeaderText)
            canvas.drawText("Tarif/Jam", margin + 308f, y + 13f, tableHeaderText)
            canvas.drawText("Total Jasa (Rp)", margin + 402f, y + 13f, tableHeaderText)
        } else {
            canvas.drawText("Nama Anggota", margin + 6f, y + 13f, tableHeaderText)
            canvas.drawText("Divisi", margin + 150f, y + 13f, tableHeaderText)
            canvas.drawText("Minggu Ini", margin + 270f, y + 13f, tableHeaderText)
            canvas.drawText("Bulan Ini", margin + 350f, y + 13f, tableHeaderText)
            canvas.drawText("Periode Dipilih", margin + 430f, y + 13f, tableHeaderText)
        }
        y += 20f

        summaries.forEachIndexed { idx, s ->
            if (y > pageHeight - 60f) {
                y = startNextPage()
            }
            val rowH = if (showPay) 22f else 18f
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, zebraPaint)
            }
            if (showPay) {
                canvas.drawText(s.memberName.take(20), margin + 4f, y + 10f, bodyPaint)
                canvas.drawText(s.division.take(20), margin + 4f, y + 19f, mutedPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedWeekMinutes), margin + 128f, y + 13f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedMonthMinutes), margin + 186f, y + 13f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedPeriodMinutes), margin + 244f, y + 13f, bodyPaint)
                canvas.drawText(
                    if (s.effectiveHourlyRate > 0L) OvertimeTimeUtils.formatRupiah(s.effectiveHourlyRate) else "-",
                    margin + 308f,
                    y + 13f,
                    bodyPaint
                )
                canvas.drawText(
                    if (s.effectiveHourlyRate > 0L) OvertimeTimeUtils.formatRupiah(s.approvedPeriodPay) else "-",
                    margin + 402f,
                    y + 13f,
                    accentPaint
                )
            } else {
                canvas.drawText(s.memberName.take(24), margin + 6f, y + 12f, bodyPaint)
                canvas.drawText(s.division.take(20), margin + 150f, y + 12f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedWeekMinutes), margin + 270f, y + 12f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedMonthMinutes), margin + 350f, y + 12f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedPeriodMinutes), margin + 430f, y + 12f, bodyPaint)
            }
            y += rowH
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        }

        y += 22f
        if (y > pageHeight - 100f) {
            y = startNextPage()
        }

        canvas.drawText("2. Rincian Catatan Lembur ($periodLabel)", margin, y, sectionPaint)
        y += 14f

        // Detail table header
        canvas.drawRect(margin, y, pageWidth - margin, y + 20f, tableHeaderBg)
        canvas.drawText("Tanggal", margin + 4f, y + 13f, tableHeaderText)
        canvas.drawText("Anggota", margin + 68f, y + 13f, tableHeaderText)
        canvas.drawText("Jam", margin + 164f, y + 13f, tableHeaderText)
        canvas.drawText("Durasi", margin + 234f, y + 13f, tableHeaderText)
        canvas.drawText("Status", margin + 292f, y + 13f, tableHeaderText)
        canvas.drawText(if (showPay) "Keterangan / Jasa" else "Keterangan / Admin", margin + 358f, y + 13f, tableHeaderText)
        y += 20f

        entries.forEachIndexed { idx, e ->
            if (y > pageHeight - 54f) {
                y = startNextPage()
            }
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + 25f, zebraPaint)
            }
            val timeRange = "${e.startTime}-${e.endTime}" + if (e.overnight) "*" else ""
            val statusShort = when (e.parsedStatus) {
                OvertimeStatus.APPROVED -> "Disetujui"
                OvertimeStatus.PENDING -> "Menunggu"
                OvertimeStatus.REJECTED -> "Ditolak"
            }
            val noteText = e.notes.replace("\n", " ").take(28)
            val rate = ratesByMember[e.memberId] ?: 0L
            val payLabel = if (showPay && rate > 0L && e.parsedStatus == OvertimeStatus.APPROVED) {
                OvertimeTimeUtils.formatRupiah(OvertimeTimeUtils.calculateOvertimePay(e.durationMinutes.toInt(), rate))
            } else ""
            val subLine = buildString {
                if (payLabel.isNotBlank()) append(payLabel)
                val rev = e.reviewedByName?.take(16)
                if (!rev.isNullOrBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append("Oleh: $rev")
                }
            }

            canvas.drawText(e.dateIso, margin + 4f, y + 11f, bodyPaint)
            canvas.drawText(e.memberName.take(16), margin + 68f, y + 11f, bodyPaint)
            canvas.drawText(timeRange, margin + 164f, y + 11f, bodyPaint)
            canvas.drawText(OvertimeTimeUtils.formatDurationCompact(e.durationMinutes.toInt()), margin + 234f, y + 11f, bodyPaint)
            canvas.drawText(statusShort, margin + 292f, y + 11f, bodyPaint)
            canvas.drawText(noteText, margin + 358f, y + 11f, bodyPaint)
            if (subLine.isNotBlank()) {
                canvas.drawText(subLine, margin + 358f, y + 21f, if (payLabel.isNotBlank()) accentPaint else mutedPaint)
            }
            y += 25f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        }

        doc.finishPage(page)
        FileOutputStream(outFile).use { fos ->
            doc.writeTo(fos)
        }
        doc.close()
        return outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, file.nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun buildWhatsAppInviteMessage(
        workspaceName: String,
        joinCode: String,
        webPortalUrl: String
    ): String {
        return buildString {
            appendLine("*Undangan Tim — Catat Lembur*")
            appendLine()
            appendLine("Halo Tim *$workspaceName*,")
            appendLine("Silakan bergabung ke ruang kerja pencatatan jam lembur kita:")
            appendLine()
            appendLine("Kode Bergabung Tim: *$joinCode*")
            appendLine("Link Portal Web (iOS / Desktop): $webPortalUrl")
            appendLine()
            appendLine("Cara bergabung:")
            appendLine("1. Buka aplikasi *Catat Lembur* di Android atau akses Link Portal Web di browser iPhone/Desktop.")
            appendLine("2. Pilih *Gabung ke Tim* lalu masukkan kode *$joinCode*.")
            appendLine("3. Lengkapi Nama Lengkap, Divisi/Jabatan, dan PIN 4–6 digit.")
        }.trim()
    }

    fun buildWhatsAppSummaryMessage(
        workspaceName: String,
        scopeLabel: String,
        periodLabel: String,
        entries: List<OvertimeEntry>,
        approvedMinutes: Int,
        pendingMinutes: Int,
        includePayEstimate: Boolean = false,
        memberRatesById: Map<String, Long> = emptyMap(),
        singleMemberHourlyRate: Long? = null,
        totalApprovedPay: Long = 0L
    ): String {
        val showPay = includePayEstimate && (totalApprovedPay > 0L || (singleMemberHourlyRate ?: 0L) > 0L || memberRatesById.values.any { it > 0L })
        return buildString {
            appendLine("*RINGKASAN JAM LEMBUR*")
            appendLine("Tim: *$workspaceName*")
            appendLine("Anggota: *$scopeLabel*")
            appendLine("Periode: *$periodLabel*")
            if (showPay && singleMemberHourlyRate != null && singleMemberHourlyRate > 0L) {
                appendLine("Tarif Lembur/Jam: *${OvertimeTimeUtils.formatRupiah(singleMemberHourlyRate)}*")
            }
            appendLine("--------------------------------")
            if (entries.isEmpty()) {
                appendLine("_Belum ada catatan lembur pada periode ini._")
            } else {
                entries.take(25).forEach { e ->
                    val statusTag = when (e.parsedStatus) {
                        OvertimeStatus.APPROVED -> "[Disetujui]"
                        OvertimeStatus.PENDING -> "[Menunggu]"
                        OvertimeStatus.REJECTED -> "[Ditolak]"
                    }
                    val overnightMark = if (e.overnight) " (+1 hari)" else ""
                    val entryRate = memberRatesById[e.memberId] ?: singleMemberHourlyRate ?: 0L
                    val paySuffix = if (showPay && entryRate > 0L && e.parsedStatus == OvertimeStatus.APPROVED) {
                        val pay = OvertimeTimeUtils.calculateOvertimePay(e.durationMinutes.toInt(), entryRate)
                        " • ${OvertimeTimeUtils.formatRupiah(pay)}"
                    } else ""
                    appendLine(
                        "• ${OvertimeTimeUtils.formatDateIndonesian(e.dateIso)} | ${e.startTime}–${e.endTime}$overnightMark (${OvertimeTimeUtils.formatDurationCompact(e.durationMinutes.toInt())}$paySuffix) $statusTag"
                    )
                    appendLine("  ${e.memberName} — ${e.notes}")
                }
                if (entries.size > 25) {
                    appendLine("... dan ${entries.size - 25} catatan lainnya.")
                }
            }
            appendLine("--------------------------------")
            appendLine("*Total Disetujui: ${OvertimeTimeUtils.formatDuration(approvedMinutes)}*")
            if (showPay && totalApprovedPay > 0L) {
                appendLine("*Total Jasa Lembur: ${OvertimeTimeUtils.formatRupiah(totalApprovedPay)}*")
            }
            if (pendingMinutes > 0) {
                appendLine("Menunggu Persetujuan: ${OvertimeTimeUtils.formatDuration(pendingMinutes)}")
            }
            appendLine("_Dikirim via Catat Lembur_")
        }.trim()
    }

    fun shareTextToWhatsApp(context: Context, message: String) {
        val whatsappIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            `package` = "com.whatsapp"
            putExtra(Intent.EXTRA_TEXT, message)
        }
        val canOpenWhatsApp = whatsappIntent.resolveActivity(context.packageManager) != null
        if (canOpenWhatsApp) {
            context.startActivity(whatsappIntent)
        } else {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(Intent.createChooser(fallback, "Kirim lewat WhatsApp / Aplikasi Lain"))
        }
    }

    // --- OOXML (.xlsx) XML BUILDERS ---
    private fun writeZipText(zos: ZipOutputStream, entryName: String, content: String) {
        zos.putNextEntry(ZipEntry(entryName))
        zos.write(content.toByteArray(Charsets.UTF_8))
        zos.closeEntry()
    }

    private fun xmlEscape(value: String): String {
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun columnName(colIndexZeroBased: Int): String {
        var n = colIndexZeroBased + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun buildWorksheetXml(rows: List<List<String>>, headerRowIndex: Int): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, cols ->
            val excelRow = rIdx + 1
            sb.append("""<row r="$excelRow">""")
            cols.forEachIndexed { cIdx, cellVal ->
                val ref = "${columnName(cIdx)}$excelRow"
                val styleAttr = when {
                    excelRow == 1 -> """ s="1""""
                    excelRow == headerRowIndex -> """ s="2""""
                    else -> ""
                }
                sb.append("""<c r="$ref" t="inlineStr"$styleAttr><is><t>${xmlEscape(cellVal)}</t></is></c>""")
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun contentTypesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private fun rootRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private fun workbookXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets>
    <sheet name="Rekap Anggota" sheetId="1" r:id="rId1"/>
    <sheet name="Rincian Lembur" sheetId="2" r:id="rId2"/>
  </sheets>
</workbook>"""

    private fun workbookRelsXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private fun stylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="3">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="13"/><color rgb="FF0F766E"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
  </fonts>
  <fills count="3">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF0F766E"/></patternFill></fill>
  </fills>
  <borders count="1"><border/></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="3">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="2" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
}
