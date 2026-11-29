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
import com.example.model.Workspace
import com.example.model.WorkspaceMember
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

    private fun resolveRoleLabel(entry: OvertimeEntry, membersById: Map<String, WorkspaceMember>): String {
        val member = membersById[entry.memberId]
        return when {
            !entry.submitterRole.isNullOrBlank() -> entry.parsedSubmitterRole.label
            member != null -> member.parsedRole.label
            else -> "Anggota"
        }
    }

    /**
     * Generates a standards-compliant Office Open XML (.xlsx) workbook with two sheets:
     * Sheet 1: Rekap Anggota (Weekly, Monthly, Period Approved & Pending totals + optional Rupiah + SUM & Signatures)
     * Sheet 2: Rincian Lembur (Detailed log with Role, Start-End, Duration, Status, Reviewer, Rate Breakdown & Pay + SUM & Signatures)
     */
    fun exportToXlsx(
        context: Context,
        workspace: Workspace,
        periodLabel: String,
        summaries: List<MemberOvertimeSummary>,
        entries: List<OvertimeEntry>,
        membersById: Map<String, WorkspaceMember> = emptyMap(),
        includePayEstimate: Boolean = false
    ): File {
        val fileName = "rekap_lembur_${sanitizeFileName(workspace.name)}_${System.currentTimeMillis()}.xlsx"
        val outFile = File(exportsDir(context), fileName)

        val showPay = includePayEstimate && workspace.rateEnabled
        val printedAt = OvertimeTimeUtils.currentTimestampReadable()

        val summaryRows = mutableListOf<List<String>>()
        val summaryTotalRowIndex: Int
        summaryRows.apply {
            add(listOf("LAPORAN REKAP JAM LEMBUR - ${workspace.name}"))
            add(listOf("Periode: $periodLabel", "Diekspor: $printedAt", if (showPay) OvertimeTimeUtils.describeRateSummary(workspace) else "Mode Jam Murni"))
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
                headers.add("Skema Tarif")
                headers.add("Estimasi Bulan Ini (Rp)")
                headers.add("Total Upah Lembur ($periodLabel)")
            }
            add(headers)

            summaries.forEach { s ->
                val member = membersById[s.memberId]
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
                    row.add(OvertimeTimeUtils.describeRateSummary(workspace, member))
                    row.add(OvertimeTimeUtils.formatRupiah(s.approvedMonthPay))
                    row.add(OvertimeTimeUtils.formatRupiah(s.approvedPeriodPay))
                }
                add(row)
            }

            val totalApproved = summaries.sumOf { it.approvedPeriodMinutes }
            val totalPending = summaries.sumOf { it.pendingPeriodMinutes }
            val totalRow = mutableListOf(
                "TOTAL / SUM",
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
            summaryTotalRowIndex = size

            add(emptyList())
            add(listOf("KOLOM TANDA TANGAN", "", "", "", "Mengetahui / Menyetujui,", "", "", "Disiapkan Oleh,"))
            add(emptyList())
            add(emptyList())
            add(listOf("", "", "", "", "( ____________________ )", "", "", "( ____________________ )"))
            add(listOf("", "", "", "", "Pimpinan / HRD", "", "", "Admin Tim ${workspace.name}"))
        }

        val detailRows = mutableListOf<List<String>>()
        val detailTotalRowIndex: Int
        detailRows.apply {
            add(listOf("RINCIAN CATATAN LEMBUR - ${workspace.name}"))
            add(listOf("Periode: $periodLabel", "Diekspor: $printedAt"))
            add(emptyList())
            val headers = mutableListOf(
                "Tanggal",
                "Nama Anggota",
                "Divisi",
                "Peran (Admin/Anggota)",
                "Jam Mulai–Selesai",
                "Durasi Jam",
                "Jam Desimal",
                "Status Persetujuan",
                "Admin Penyetuju"
            )
            if (showPay) {
                headers.add("Rincian Tarif")
                headers.add("Total Upah Lembur (Rp)")
            }
            headers.add("Keterangan Tugas")
            headers.add("Catatan Penolakan")
            add(headers)

            var approvedMinutesSum = 0
            var approvedPaySum = 0L

            entries.forEach { e ->
                val member = membersById[e.memberId]
                val mins = e.durationMinutes.toInt()
                val status = e.parsedStatus
                val isApproved = status == OvertimeStatus.APPROVED
                if (isApproved) approvedMinutesSum += mins
                val pay = if (showPay && isApproved) {
                    OvertimeTimeUtils.calculateEntryOvertimePay(mins, workspace, member)
                } else 0L
                if (isApproved) approvedPaySum += pay

                val reviewerName = e.effectiveReviewerName()
                val reviewedTime = OvertimeTimeUtils.formatTimestampIndonesian(e.effectiveReviewedAt())
                val reviewerCell = when {
                    reviewerName.isNullOrBlank() -> "-"
                    reviewedTime.isNotBlank() -> "$reviewerName ($reviewedTime)"
                    else -> reviewerName
                }

                val rangeText = "${e.startTime}–${e.endTime}" + if (e.overnight) " (+1 hr)" else ""
                val row = mutableListOf(
                    e.dateIso,
                    e.memberName,
                    e.memberDivision,
                    resolveRoleLabel(e, membersById),
                    rangeText,
                    OvertimeTimeUtils.formatDuration(mins),
                    OvertimeTimeUtils.formatDecimalHours(mins),
                    status.label,
                    reviewerCell
                )
                if (showPay) {
                    row.add(
                        if (isApproved) OvertimeTimeUtils.describeEntryRateBreakdown(mins, workspace, member)
                        else "-"
                    )
                    row.add(if (isApproved) OvertimeTimeUtils.formatRupiah(pay) else "-")
                }
                row.add(e.notes)
                row.add(e.rejectionReason.orEmpty())
                add(row)
            }

            val sumRow = mutableListOf(
                "TOTAL / SUM (Disetujui)",
                "${entries.count { it.parsedStatus == OvertimeStatus.APPROVED }} entri disetujui",
                "",
                "",
                "",
                OvertimeTimeUtils.formatDuration(approvedMinutesSum),
                OvertimeTimeUtils.formatDecimalHours(approvedMinutesSum),
                "",
                ""
            )
            if (showPay) {
                sumRow.add("-")
                sumRow.add(OvertimeTimeUtils.formatRupiah(approvedPaySum))
            }
            sumRow.add("")
            sumRow.add("")
            add(sumRow)
            detailTotalRowIndex = size

            add(emptyList())
            add(listOf("KOLOM TANDA TANGAN", "", "", "Mengetahui / Menyetujui,", "", "", "Disiapkan Oleh,"))
            add(emptyList())
            add(emptyList())
            add(listOf("", "", "", "( ____________________ )", "", "", "( ____________________ )"))
            add(listOf("", "", "", "Pimpinan / HRD", "", "", "Admin Tim ${workspace.name}"))
        }

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            writeZipText(zos, "[Content_Types].xml", contentTypesXml())
            writeZipText(zos, "_rels/.rels", rootRelsXml())
            writeZipText(zos, "xl/workbook.xml", workbookXml())
            writeZipText(zos, "xl/_rels/workbook.xml.rels", workbookRelsXml())
            writeZipText(zos, "xl/styles.xml", stylesXml())
            writeZipText(
                zos,
                "xl/worksheets/sheet1.xml",
                buildWorksheetXml(summaryRows, headerRowIndex = 4, totalRowIndex = summaryTotalRowIndex)
            )
            writeZipText(
                zos,
                "xl/worksheets/sheet2.xml",
                buildWorksheetXml(detailRows, headerRowIndex = 4, totalRowIndex = detailTotalRowIndex)
            )
        }

        return outFile
    }

    /**
     * Generates a print-ready A4 PDF report using Android PdfDocument with Royal Indigo letterhead,
     * member summary table, detailed overtime log, SUM row, optional tiered/flat pay breakdown, and signature boxes.
     */
    fun exportToPdf(
        context: Context,
        workspace: Workspace,
        periodLabel: String,
        summaries: List<MemberOvertimeSummary>,
        entries: List<OvertimeEntry>,
        membersById: Map<String, WorkspaceMember> = emptyMap(),
        includePayEstimate: Boolean = false
    ): File {
        val fileName = "rekap_lembur_${sanitizeFileName(workspace.name)}_${System.currentTimeMillis()}.pdf"
        val outFile = File(exportsDir(context), fileName)

        val showPay = includePayEstimate && workspace.rateEnabled

        val pageWidth = 595
        val pageHeight = 842
        val margin = 28f
        val doc = PdfDocument()

        val headerBgPaint = Paint().apply { color = Color.parseColor("#1E3A8A") }
        val accentStripePaint = Paint().apply { color = Color.parseColor("#2563EB") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#DBEAFE")
            textSize = 9f
            isAntiAlias = true
        }
        val sectionPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val tableHeaderBg = Paint().apply { color = Color.parseColor("#E2E8F0") }
        val totalRowBg = Paint().apply { color = Color.parseColor("#EFF6FF") }
        val tableHeaderText = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#334155")
            textSize = 7.8f
            isAntiAlias = true
        }
        val bodyBoldPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = Color.parseColor("#64748B")
            textSize = 7f
            isAntiAlias = true
        }
        val accentPaint = Paint().apply {
            color = Color.parseColor("#047857")
            textSize = 7.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 0.7f
        }
        val zebraPaint = Paint().apply { color = Color.parseColor("#F8FAFC") }

        val printedAt = OvertimeTimeUtils.currentTimestampReadable()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas: Canvas = page.canvas

        fun drawHeader(c: Canvas, isFirstPage: Boolean) {
            val h = if (isFirstPage) 82f else 48f
            c.drawRect(0f, 0f, pageWidth.toFloat(), h, headerBgPaint)
            c.drawRect(0f, h - 4f, pageWidth.toFloat(), h, accentStripePaint)
            c.drawText("LAPORAN REKAP LEMBUR — ${workspace.name.uppercase(Locale.ROOT)}", margin, if (isFirstPage) 30f else 24f, titlePaint)
            if (isFirstPage) {
                c.drawText("Periode: $periodLabel  •  Dicetak: $printedAt", margin, 48f, subtitlePaint)
                val sub2 = if (showPay) {
                    "Skema Tarif: ${OvertimeTimeUtils.describeRateSummary(workspace)}"
                } else {
                    "Mode Pencatatan Jam Murni (Tarif upah tidak diaktifkan)"
                }
                c.drawText(sub2, margin, 63f, subtitlePaint)
            } else {
                c.drawText("Halaman $pageNum — ${workspace.name} ($periodLabel)", margin, 38f, subtitlePaint)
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
        var y = 102f

        val totalApprovedMin = summaries.sumOf { it.approvedPeriodMinutes }
        val totalPendingMin = summaries.sumOf { it.pendingPeriodMinutes }
        val totalApprovedPay = summaries.sumOf { it.approvedPeriodPay }
        val approvedCount = entries.count { it.parsedStatus == OvertimeStatus.APPROVED }
        val pendingCount = entries.count { it.parsedStatus == OvertimeStatus.PENDING }

        canvas.drawText("1. Ringkasan Rekap Per Anggota", margin, y, sectionPaint)
        y += 13f
        val kpiText = buildString {
            append("Total Disetujui: ${OvertimeTimeUtils.formatDuration(totalApprovedMin)} ($approvedCount pengajuan)")
            append("  |  Menunggu: ${OvertimeTimeUtils.formatDuration(totalPendingMin)} ($pendingCount)")
            if (showPay) {
                append("  |  Total Upah: ${OvertimeTimeUtils.formatRupiah(totalApprovedPay)}")
            }
        }
        canvas.drawText(kpiText, margin, y, if (showPay) accentPaint else mutedPaint)
        y += 12f

        // Summary table header
        canvas.drawRect(margin, y, pageWidth - margin, y + 20f, tableHeaderBg)
        if (showPay) {
            canvas.drawText("Nama Anggota", margin + 4f, y + 13f, tableHeaderText)
            canvas.drawText("Peran", margin + 126f, y + 13f, tableHeaderText)
            canvas.drawText("Minggu", margin + 194f, y + 13f, tableHeaderText)
            canvas.drawText("Bulan", margin + 252f, y + 13f, tableHeaderText)
            canvas.drawText("Periode", margin + 310f, y + 13f, tableHeaderText)
            canvas.drawText("Total Upah (Rp)", margin + 402f, y + 13f, tableHeaderText)
        } else {
            canvas.drawText("Nama Anggota", margin + 4f, y + 13f, tableHeaderText)
            canvas.drawText("Divisi", margin + 148f, y + 13f, tableHeaderText)
            canvas.drawText("Peran", margin + 244f, y + 13f, tableHeaderText)
            canvas.drawText("Minggu Ini", margin + 316f, y + 13f, tableHeaderText)
            canvas.drawText("Bulan Ini", margin + 394f, y + 13f, tableHeaderText)
            canvas.drawText("Periode Dipilih", margin + 468f, y + 13f, tableHeaderText)
        }
        y += 20f

        summaries.forEachIndexed { idx, s ->
            if (y > pageHeight - 70f) {
                y = startNextPage()
            }
            val rowH = 22f
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, zebraPaint)
            }
            if (showPay) {
                canvas.drawText(s.memberName.take(20), margin + 4f, y + 10f, bodyPaint)
                canvas.drawText(s.division.take(20), margin + 4f, y + 19f, mutedPaint)
                canvas.drawText(s.role.label, margin + 126f, y + 13f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedWeekMinutes), margin + 194f, y + 13f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedMonthMinutes), margin + 252f, y + 13f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedPeriodMinutes), margin + 310f, y + 13f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatRupiah(s.approvedPeriodPay), margin + 402f, y + 13f, accentPaint)
            } else {
                canvas.drawText(s.memberName.take(22), margin + 4f, y + 13f, bodyPaint)
                canvas.drawText(s.division.take(18), margin + 148f, y + 13f, bodyPaint)
                canvas.drawText(s.role.label, margin + 244f, y + 13f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedWeekMinutes), margin + 316f, y + 13f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedMonthMinutes), margin + 394f, y + 13f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(s.approvedPeriodMinutes), margin + 468f, y + 13f, bodyPaint)
            }
            y += rowH
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        }

        // Summary SUM row
        if (summaries.isNotEmpty()) {
            canvas.drawRect(margin, y, pageWidth - margin, y + 20f, totalRowBg)
            canvas.drawText("TOTAL / SUM TIM", margin + 4f, y + 13f, bodyBoldPaint)
            if (showPay) {
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(summaries.sumOf { it.approvedWeekMinutes }), margin + 194f, y + 13f, bodyBoldPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(summaries.sumOf { it.approvedMonthMinutes }), margin + 252f, y + 13f, bodyBoldPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(totalApprovedMin), margin + 310f, y + 13f, bodyBoldPaint)
                canvas.drawText(OvertimeTimeUtils.formatRupiah(totalApprovedPay), margin + 402f, y + 13f, accentPaint)
            } else {
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(summaries.sumOf { it.approvedWeekMinutes }), margin + 316f, y + 13f, bodyBoldPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(summaries.sumOf { it.approvedMonthMinutes }), margin + 394f, y + 13f, bodyBoldPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(totalApprovedMin), margin + 468f, y + 13f, bodyBoldPaint)
            }
            y += 20f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        }

        y += 20f
        if (y > pageHeight - 110f) {
            y = startNextPage()
        }

        canvas.drawText("2. Rincian Catatan Lembur ($periodLabel)", margin, y, sectionPaint)
        y += 12f

        fun drawDetailTableHeader(curY: Float): Float {
            canvas.drawRect(margin, curY, pageWidth - margin, curY + 20f, tableHeaderBg)
            if (showPay) {
                canvas.drawText("Tanggal", margin + 3f, curY + 13f, tableHeaderText)
                canvas.drawText("Nama Anggota", margin + 56f, curY + 13f, tableHeaderText)
                canvas.drawText("Peran", margin + 134f, curY + 13f, tableHeaderText)
                canvas.drawText("Mulai–Selesai", margin + 180f, curY + 13f, tableHeaderText)
                canvas.drawText("Durasi", margin + 242f, curY + 13f, tableHeaderText)
                canvas.drawText("Status", margin + 286f, curY + 13f, tableHeaderText)
                canvas.drawText("Admin Penyetuju", margin + 340f, curY + 13f, tableHeaderText)
                canvas.drawText("Tarif & Upah (Rp)", margin + 414f, curY + 13f, tableHeaderText)
            } else {
                canvas.drawText("Tanggal", margin + 4f, curY + 13f, tableHeaderText)
                canvas.drawText("Nama Anggota", margin + 62f, curY + 13f, tableHeaderText)
                canvas.drawText("Peran", margin + 150f, curY + 13f, tableHeaderText)
                canvas.drawText("Mulai–Selesai", margin + 206f, curY + 13f, tableHeaderText)
                canvas.drawText("Durasi", margin + 276f, curY + 13f, tableHeaderText)
                canvas.drawText("Status", margin + 324f, curY + 13f, tableHeaderText)
                canvas.drawText("Admin Penyetuju", margin + 382f, curY + 13f, tableHeaderText)
                canvas.drawText("Catatan", margin + 462f, curY + 13f, tableHeaderText)
            }
            return curY + 20f
        }

        y = drawDetailTableHeader(y)

        var detailApprovedMins = 0
        var detailApprovedPay = 0L

        entries.forEachIndexed { idx, e ->
            if (y > pageHeight - 60f) {
                y = startNextPage()
                y = drawDetailTableHeader(y)
            }
            val rowH = 26f
            if (idx % 2 == 1) {
                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, zebraPaint)
            }

            val mins = e.durationMinutes.toInt()
            val member = membersById[e.memberId]
            val roleLabel = resolveRoleLabel(e, membersById).take(11)
            val timeRange = "${e.startTime}–${e.endTime}" + if (e.overnight) "*" else ""
            val statusShort = when (e.parsedStatus) {
                OvertimeStatus.APPROVED -> "Disetujui"
                OvertimeStatus.PENDING -> "Menunggu"
                OvertimeStatus.REJECTED -> "Ditolak"
            }
            val reviewerName = e.effectiveReviewerName()
            val reviewer = reviewerName?.take(14) ?: "-"
            val reviewedTimeShort = if (!reviewerName.isNullOrBlank()) {
                OvertimeTimeUtils.formatTimestampShortIndonesian(e.effectiveReviewedAt())
            } else ""
            val isApproved = e.parsedStatus == OvertimeStatus.APPROVED
            if (isApproved) detailApprovedMins += mins

            if (showPay) {
                val pay = if (isApproved) OvertimeTimeUtils.calculateEntryOvertimePay(mins, workspace, member) else 0L
                if (isApproved) detailApprovedPay += pay
                val breakdown = if (isApproved) {
                    OvertimeTimeUtils.describeEntryRateBreakdown(mins, workspace, member).take(28)
                } else {
                    e.notes.replace("\n", " ").take(26)
                }

                canvas.drawText(e.dateIso, margin + 3f, y + 11f, bodyPaint)
                canvas.drawText(e.memberName.take(15), margin + 56f, y + 11f, bodyPaint)
                canvas.drawText(roleLabel, margin + 134f, y + 11f, bodyPaint)
                canvas.drawText(timeRange, margin + 180f, y + 11f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(mins), margin + 242f, y + 11f, bodyPaint)
                canvas.drawText(statusShort, margin + 286f, y + 11f, bodyPaint)
                canvas.drawText(reviewer, margin + 340f, y + 11f, bodyPaint)
                if (reviewedTimeShort.isNotBlank()) {
                    canvas.drawText(reviewedTimeShort, margin + 340f, y + 21f, mutedPaint)
                }
                canvas.drawText(
                    if (isApproved && pay > 0L) OvertimeTimeUtils.formatRupiah(pay) else "-",
                    margin + 414f,
                    y + 11f,
                    if (isApproved && pay > 0L) accentPaint else mutedPaint
                )
                canvas.drawText(breakdown, margin + 414f, y + 21f, mutedPaint)
                canvas.drawText(e.notes.replace("\n", " ").take(45), margin + 56f, y + 21f, mutedPaint)
            } else {
                canvas.drawText(e.dateIso, margin + 4f, y + 11f, bodyPaint)
                canvas.drawText(e.memberName.take(16), margin + 62f, y + 11f, bodyPaint)
                canvas.drawText(roleLabel, margin + 150f, y + 11f, bodyPaint)
                canvas.drawText(timeRange, margin + 206f, y + 11f, bodyPaint)
                canvas.drawText(OvertimeTimeUtils.formatDurationCompact(mins), margin + 276f, y + 11f, bodyPaint)
                canvas.drawText(statusShort, margin + 324f, y + 11f, bodyPaint)
                canvas.drawText(reviewer, margin + 382f, y + 11f, bodyPaint)
                if (reviewedTimeShort.isNotBlank()) {
                    canvas.drawText(reviewedTimeShort, margin + 382f, y + 21f, mutedPaint)
                }
                canvas.drawText(e.notes.replace("\n", " ").take(18), margin + 462f, y + 11f, bodyPaint)
            }
            y += rowH
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        }

        // Detail SUM row
        if (y > pageHeight - 40f) {
            y = startNextPage()
        }
        canvas.drawRect(margin, y, pageWidth - margin, y + 22f, totalRowBg)
        canvas.drawText("TOTAL / SUM (DISETUJUI)", margin + 4f, y + 14f, bodyBoldPaint)
        if (showPay) {
            canvas.drawText(OvertimeTimeUtils.formatDuration(detailApprovedMins), margin + 242f, y + 14f, bodyBoldPaint)
            canvas.drawText(OvertimeTimeUtils.formatRupiah(detailApprovedPay), margin + 414f, y + 14f, accentPaint)
        } else {
            canvas.drawText(OvertimeTimeUtils.formatDuration(detailApprovedMins), margin + 276f, y + 14f, bodyBoldPaint)
            canvas.drawText("${OvertimeTimeUtils.formatDecimalHours(detailApprovedMins)} jam", margin + 382f, y + 14f, bodyBoldPaint)
        }
        y += 26f

        // Bottom Signature Section (Kolom Tanda Tangan)
        if (y > pageHeight - 125f) {
            y = startNextPage()
        } else {
            y += 18f
        }
        val rightColX = pageWidth - margin - 180f
        canvas.drawText("Mengetahui / Menyetujui,", margin + 12f, y, bodyBoldPaint)
        canvas.drawText("Disiapkan Oleh,", rightColX, y, bodyBoldPaint)
        y += 12f
        canvas.drawText("Pimpinan / HRD", margin + 12f, y, mutedPaint)
        canvas.drawText("Admin Tim ${workspace.name.take(24)}", rightColX, y, mutedPaint)
        y += 44f
        canvas.drawLine(margin + 12f, y, margin + 168f, y, linePaint)
        canvas.drawLine(rightColX, y, rightColX + 156f, y, linePaint)
        y += 12f
        canvas.drawText("Nama & Tanda Tangan", margin + 12f, y, mutedPaint)
        canvas.drawText("Tanggal: $printedAt", rightColX, y, mutedPaint)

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
            appendLine("1. Buka aplikasi *Catat Lembur* di Android atau akses Link Portal Web di Safari iPhone/Desktop.")
            appendLine("2. Login dengan *Akun Google*, lalu pilih daftar sebagai *Anggota* atau *Admin* (maks 10 Admin).")
            appendLine("3. Masukkan kode *$joinCode*, Nama Lengkap, Divisi, dan PIN 4–6 digit.")
        }.trim()
    }

    fun buildWhatsAppSummaryMessage(
        workspace: Workspace,
        scopeLabel: String,
        periodLabel: String,
        entries: List<OvertimeEntry>,
        membersById: Map<String, WorkspaceMember> = emptyMap(),
        approvedMinutes: Int,
        pendingMinutes: Int,
        includePayEstimate: Boolean = false,
        totalApprovedPay: Long = 0L
    ): String {
        val showPay = includePayEstimate && workspace.rateEnabled
        return buildString {
            appendLine("*RINGKASAN JAM LEMBUR*")
            appendLine("Tim: *${workspace.name}*")
            appendLine("Anggota: *$scopeLabel*")
            appendLine("Periode: *$periodLabel*")
            if (showPay) {
                appendLine("Skema Tarif: *${OvertimeTimeUtils.describeRateSummary(workspace)}*")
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
                    val mins = e.durationMinutes.toInt()
                    val member = membersById[e.memberId]
                    val paySuffix = if (showPay && e.parsedStatus == OvertimeStatus.APPROVED) {
                        val pay = OvertimeTimeUtils.calculateEntryOvertimePay(mins, workspace, member)
                        if (pay > 0L) " • ${OvertimeTimeUtils.formatRupiah(pay)}" else ""
                    } else ""
                    appendLine(
                        "• ${OvertimeTimeUtils.formatDateIndonesian(e.dateIso)} | ${e.startTime}–${e.endTime}$overnightMark (${OvertimeTimeUtils.formatDurationCompact(mins)}$paySuffix) $statusTag"
                    )
                    val roleTag = resolveRoleLabel(e, membersById)
                    appendLine("  ${e.memberName} ($roleTag) — ${e.notes}")
                    val reviewerName = e.effectiveReviewerName()
                    if (!reviewerName.isNullOrBlank()) {
                        val verb = if (e.parsedStatus == OvertimeStatus.REJECTED) "Ditolak oleh" else "Disetujui oleh"
                        val timeText = OvertimeTimeUtils.formatTimestampIndonesian(e.effectiveReviewedAt())
                        val timeSuffix = if (timeText.isNotBlank()) " • $timeText" else ""
                        appendLine("  $verb: $reviewerName$timeSuffix")
                    }
                }
                if (entries.size > 25) {
                    appendLine("... dan ${entries.size - 25} catatan lainnya.")
                }
            }
            appendLine("--------------------------------")
            appendLine("*Total Disetujui: ${OvertimeTimeUtils.formatDuration(approvedMinutes)}*")
            if (showPay && totalApprovedPay > 0L) {
                appendLine("*Total Upah Lembur: ${OvertimeTimeUtils.formatRupiah(totalApprovedPay)}*")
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

    private fun buildWorksheetXml(
        rows: List<List<String>>,
        headerRowIndex: Int,
        totalRowIndex: Int
    ): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData>""")
        rows.forEachIndexed { rIdx, cols ->
            val excelRow = rIdx + 1
            sb.append("""<row r="$excelRow">""")
            cols.forEachIndexed { cIdx, cellVal ->
                val ref = "${columnName(cIdx)}$excelRow"
                val styleAttr = when (excelRow) {
                    1 -> """ s="1""""
                    headerRowIndex -> """ s="2""""
                    totalRowIndex -> """ s="3""""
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
  <fonts count="4">
    <font><sz val="11"/><name val="Calibri"/></font>
    <font><b/><sz val="13"/><color rgb="FF1E3A8A"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
    <font><b/><sz val="11"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
  </fonts>
  <fills count="4">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF1E3A8A"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFDBEAFE"/></patternFill></fill>
  </fills>
  <borders count="1"><border/></borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="4">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
    <xf numFmtId="0" fontId="2" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
    <xf numFmtId="0" fontId="3" fillId="3" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
  </cellXfs>
</styleSheet>"""
}
