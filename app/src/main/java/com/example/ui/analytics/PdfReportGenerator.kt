package com.example.ui.analytics

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.AttendanceRecord
import com.example.data.User
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {

    /**
     * Generates a beautifully formatted professional multi-page PDF report
     * summarizing attendance data, saving it inside the application cache
     * and returning a content Uri for sharing/viewing.
     */
    fun generateAttendancePdfReport(
        context: Context,
        allRecords: List<AttendanceRecord>,
        allUsers: List<User>
    ): Uri? {
        val pdfDocument = PdfDocument()

        // Page Specs: A4 Size (595 x 842 points)
        val pageWidth = 595
        val pageHeight = 842
        
        // Sorted records so report progresses systematically by date/time
        val sortedRecords = allRecords.sortedWith(
            compareBy<AttendanceRecord> { it.date }.thenBy { it.clockInTime ?: "" }
        )

        // General fonts & paints
        val textPaint = Paint().apply {
            isAntiAlias = true
            color = Color.BLACK
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val titlePaint = Paint().apply {
            isAntiAlias = true
            color = Color.rgb(30, 41, 59) // Slate-800
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        val subtextPaint = Paint().apply {
            isAntiAlias = true
            color = Color.rgb(71, 85, 105) // Slate-600
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val boldPaint = Paint().apply {
            isAntiAlias = true
            color = Color.BLACK
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        // Layout constants
        val marginLeft = 36f
        val marginRight = 36f
        val printableWidth = pageWidth - marginLeft - marginRight // 523f
        
        // Define exact table columns: sum of widths equals printableWidth (523)
        // 1. No. (25pt)
        // 2. Tanggal (55pt)
        // 3. Nama (115pt)
        // 4. Jabatan (85pt)
        // 5. Masuk (40pt)
        // 6. Keluar (40pt)
        // 7. Status (65pt)
        // 8. Ket. (98pt)
        val colWidths = floatArrayOf(25f, 55f, 115f, 85f, 40f, 40f, 65f, 98f)
        val colHeaders = arrayOf("No", "Tanggal", "Nama Staf", "Jabatan", "Masuk", "Keluar", "Status", "Keterangan")

        val rowHeight = 22f
        val headerRowHeight = 24f

        var currentRecordIndex = 0
        var pageNumber = 1

        // Format dates
        val sdfMonth = SimpleDateFormat("MMMM yyyy", Locale("id", "ID"))
        val sdfFullDate = SimpleDateFormat("dd MMMM yyyy (HH:mm)", Locale("id", "ID"))
        val monthLabel = sdfMonth.format(Date())
        val generatedTimeLabel = sdfFullDate.format(Date())

        while (currentRecordIndex < sortedRecords.size || sortedRecords.isEmpty()) {
            // Initiate a new page
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            var currentY = 45f // Starts with margins top

            if (pageNumber == 1) {
                // --- KOP SURAT (OFFICIAL HEAD OF GOVERNMENT / INSTITUTION REPORT) ---
                val kopPaint = Paint().apply {
                    isAntiAlias = true
                    textAlign = Paint.Align.CENTER
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                }

                kopPaint.textSize = 11f
                canvas.drawText("PEMERINTAH KABUPATEN BANYUMAS", pageWidth / 2f, currentY, kopPaint)
                currentY += 14f

                kopPaint.textSize = 11f
                canvas.drawText("KECAMATAN BATURRADEN", pageWidth / 2f, currentY, kopPaint)
                currentY += 14f

                kopPaint.textSize = 13f
                canvas.drawText("KANTOR KEPALA DESA KEMUTUG LOR", pageWidth / 2f, currentY, kopPaint)
                currentY += 14f

                kopPaint.textSize = 7.5f
                kopPaint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
                kopPaint.color = Color.rgb(100, 116, 139)
                canvas.drawText("Alamat: Jln. Raya Baturraden No. 10 Baturraden Purwokerto 53151", pageWidth / 2f, currentY, kopPaint)
                currentY += 10f

                // Draw heavy double lines separator
                val linePaint = Paint().apply { color = Color.BLACK; strokeWidth = 2f }
                canvas.drawLine(marginLeft, currentY, pageWidth - marginRight, currentY, linePaint)
                currentY += 3f
                linePaint.strokeWidth = 0.5f
                canvas.drawLine(marginLeft, currentY, pageWidth - marginRight, currentY, linePaint)
                
                currentY += 24f

                // --- REPORT DOCUMENT TITLE ---
                canvas.drawText("LAPORAN BULANAN ABSENSI PERANGKAT DESA", marginLeft, currentY, titlePaint)
                currentY += 14f
                canvas.drawText("Periode Rekapitulasi: $monthLabel  |  Diekspor: $generatedTimeLabel", marginLeft, currentY, subtextPaint)
                currentY += 24f

                // --- ADMINISTRATIVE QUICK STATS BOX ---
                val presentCount = sortedRecords.count { it.status == "Hadir" || it.status == "Terlambat" }
                val lateCount = sortedRecords.count { it.status == "Terlambat" }
                val permissionCount = sortedRecords.count { it.status == "Izin" || it.status == "Sakit" }
                val alpaCount = sortedRecords.count { it.status == "Alpa" }

                val summaryPaint = Paint().apply {
                    color = Color.rgb(241, 245, 249) // Slate-100 background
                    style = Paint.Style.FILL
                }
                // Draw rounded stats panel
                canvas.drawRoundRect(
                    marginLeft,
                    currentY,
                    pageWidth - marginRight,
                    currentY + 42f,
                    8f,
                    8f,
                    summaryPaint
                )
                
                // Draw borders
                summaryPaint.apply {
                    color = Color.rgb(203, 213, 225) // Slate-300 border
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                }
                canvas.drawRoundRect(
                    marginLeft,
                    currentY,
                    pageWidth - marginRight,
                    currentY + 42f,
                    8f,
                    8f,
                    summaryPaint
                )

                // Stats text
                val textColY = currentY + 16f
                textPaint.textSize = 8f
                textPaint.color = Color.rgb(71, 85, 105)
                canvas.drawText("TOTAL ABSENSI TERCATAT:  ", marginLeft + 12f, textColY, boldPaint.apply { textSize = 8.5f; color = Color.BLACK })
                canvas.drawText("${sortedRecords.size} laporan", marginLeft + 140f, textColY, textPaint)

                canvas.drawText("HADIR & MASUK KANTOR:    ", marginLeft + 235f, textColY, boldPaint.apply { color = Color.rgb(21, 128, 61) })
                canvas.drawText("$presentCount hari ($lateCount terlambat)", marginLeft + 355f, textColY, textPaint.apply { color = Color.rgb(21, 128, 61) })

                // Stats row 2
                val textColY2 = currentY + 30f
                canvas.drawText("STAF AKTIF BULAN INI:     ", marginLeft + 12f, textColY2, boldPaint.apply { color = Color.BLACK })
                canvas.drawText("${allUsers.filter { it.role != "Manager" }.size} orang", marginLeft + 140f, textColY2, textPaint.apply { color = Color.BLACK })

                canvas.drawText("IZIN / SAKIT / ALPA:     ", marginLeft + 235f, textColY2, boldPaint.apply { color = Color.rgb(185, 28, 28) })
                canvas.drawText("$permissionCount izin, $alpaCount alpa", marginLeft + 355f, textColY2, textPaint.apply { color = Color.rgb(185, 28, 28) })

                currentY += 60f
            } else {
                // Header of screen page 2+
                canvas.drawText("LAPORAN BULANAN ABSENSI PERANGKAT DESA ($monthLabel) - Hal $pageNumber", marginLeft, currentY, boldPaint.apply { textSize = 8f; color = Color.rgb(100, 116, 139) })
                currentY += 15f
                val borderP = Paint().apply { color = Color.rgb(226, 232, 240); strokeWidth = 1f }
                canvas.drawLine(marginLeft, currentY, pageWidth - marginRight, currentY, borderP)
                currentY += 15f
            }

            // Draw Table Headers Row
            val tableHeaderPaint = Paint().apply {
                color = Color.rgb(30, 41, 59) // Slate-800
                style = Paint.Style.FILL
            }
            canvas.drawRect(
                marginLeft,
                currentY,
                pageWidth - marginRight,
                currentY + headerRowHeight,
                tableHeaderPaint
            )

            // Draw header borders & texts
            textPaint.apply {
                color = Color.WHITE
                textSize = 8.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            var colX = marginLeft
            for (i in colHeaders.indices) {
                // Center text in header cell vertically
                canvas.drawText(
                    colHeaders[i],
                    colX + 5f,
                    currentY + 16f,
                    textPaint
                )
                colX += colWidths[i]
            }
            currentY += headerRowHeight

            // Check if there are no records
            if (sortedRecords.isEmpty()) {
                val emptyPaint = Paint().apply {
                    color = Color.rgb(148, 163, 184)
                    textSize = 9.5f
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("Belum ada data kehadiran bulan ini.", pageWidth / 2f, currentY + 40f, emptyPaint)
                currentY += 80f
            } else {
                // List attendance record rows
                val rowBorderPaint = Paint().apply {
                    color = Color.rgb(226, 232, 240) // Slate-200 grid
                    style = Paint.Style.STROKE
                    strokeWidth = 0.5f
                }
                
                var alternateRow = false
                
                // Print rows until bottom page boundary is reached or records are depleted
                // Page height is 842. Margin bottom is 45. Last page signature takes about 90.
                val maxTableY = if (currentRecordIndex >= sortedRecords.size - 1) 710f else 785f

                while (currentRecordIndex < sortedRecords.size && currentY + rowHeight < maxTableY) {
                    val rec = sortedRecords[currentRecordIndex]
                    
                    // Alternating background stripes
                    if (alternateRow) {
                        val stripePaint = Paint().apply {
                            color = Color.rgb(248, 250, 252) // Slate-50 background stripe
                            style = Paint.Style.FILL
                        }
                        canvas.drawRect(
                            marginLeft,
                            currentY,
                            pageWidth - marginRight,
                            currentY + rowHeight,
                            stripePaint
                        )
                    }
                    alternateRow = !alternateRow

                    // Write row columns
                    textPaint.apply {
                        color = Color.BLACK
                        textSize = 8f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    }

                    var drawX = marginLeft

                    // 1. Column No
                    canvas.drawText("${currentRecordIndex + 1}", drawX + 4f, currentY + 14f, textPaint)
                    drawX += colWidths[0]

                    // 2. Column Tanggal (formatting date to e.g. "12 Jun")
                    val dateLabelShort = try {
                        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        val outFormat = SimpleDateFormat("dd/MM/yy", Locale.US)
                        val date = parser.parse(rec.date)
                        if (date != null) outFormat.format(date) else rec.date
                    } catch (e: Exception) {
                        rec.date
                    }
                    canvas.drawText(dateLabelShort, drawX + 4f, currentY + 14f, textPaint)
                    drawX += colWidths[1]

                    // 3. Column Nama Perangkat (truncated if too long to prevent intersection)
                    val originalName = rec.userName
                    val maxNameChars = 20
                    val truncatedName = if (originalName.length > maxNameChars) {
                        originalName.substring(0, maxNameChars - 3) + "..."
                    } else {
                        originalName
                    }
                    canvas.drawText(truncatedName, drawX + 4f, currentY + 14f, textPaint)
                    drawX += colWidths[2]

                    // 4. Column Jabatan (truncated)
                    val originalPos = rec.userPosition
                    val maxPosChars = 14
                    val truncatedPos = if (originalPos.length > maxPosChars) {
                        originalPos.substring(0, maxPosChars - 3) + "..."
                    } else {
                        originalPos
                    }
                    canvas.drawText(truncatedPos, drawX + 4f, currentY + 14f, textPaint)
                    drawX += colWidths[3]

                    // 5. Column Clock In
                    canvas.drawText(rec.clockInTime?.substring(0, 5) ?: "-", drawX + 4f, currentY + 14f, textPaint)
                    drawX += colWidths[4]

                    // 6. Column Clock Out
                    canvas.drawText(rec.clockOutTime?.substring(0, 5) ?: "-", drawX + 4f, currentY + 14f, textPaint)
                    drawX += colWidths[5]

                    // 7. Column Status (beautiful colored badges layout)
                    val statusText = rec.status
                    val badgeColor: Int
                    val badgeTextColor: Int
                    when (statusText) {
                        "Hadir" -> {
                            badgeColor = Color.rgb(220, 252, 231) // Emerald Light green
                            badgeTextColor = Color.rgb(21, 128, 61) // Emerald Dark Green
                        }
                        "Terlambat" -> {
                            badgeColor = Color.rgb(254, 243, 199) // Orange Amber light
                            badgeTextColor = Color.rgb(180, 83, 9) // Orange Amber Dark
                        }
                        "Izin" -> {
                            badgeColor = Color.rgb(239, 246, 255) // Sky blue light
                            badgeTextColor = Color.rgb(29, 78, 216) // Sky blue Dark
                        }
                        "Sakit" -> {
                            badgeColor = Color.rgb(245, 243, 255) // Purple light
                            badgeTextColor = Color.rgb(109, 40, 217) // Purple Dark
                        }
                        else -> {
                            badgeColor = Color.rgb(254, 226, 226) // Red rose light
                            badgeTextColor = Color.rgb(185, 28, 28) // Red rose Dark
                        }
                    }

                    // Draw status badge pill background
                    val badgeP = Paint().apply { color = badgeColor; style = Paint.Style.FILL }
                    canvas.drawRoundRect(
                        drawX + 4f,
                        currentY + 4f,
                        drawX + colWidths[6] - 4f,
                        currentY + rowHeight - 4f,
                        4f,
                        4f,
                        badgeP
                    )
                    
                    // Draw status badge label centered
                    val statusTextCenteredPaint = Paint().apply {
                        isAntiAlias = true
                        color = badgeTextColor
                        textSize = 7f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText(
                        statusText,
                        drawX + colWidths[6] / 2f,
                        currentY + 13.5f,
                        statusTextCenteredPaint
                    )
                    drawX += colWidths[6]

                    // 8. Column Keterangan
                    val notesText = if (rec.notes.isNullOrBlank()) {
                        if (rec.offlineRecorded) "Tercatat Offline" else "-"
                    } else {
                        rec.notes
                    }
                    val maxNoteChars = 18
                    val truncatedNotes = if (notesText.length > maxNoteChars) {
                        notesText.substring(0, maxNoteChars - 3) + "..."
                    } else {
                        notesText
                    }
                    canvas.drawText(truncatedNotes, drawX + 4f, currentY + 14f, textPaint)

                    // Draw row border division underneath
                    canvas.drawRect(
                        marginLeft,
                        currentY,
                        pageWidth - marginRight,
                        currentY + rowHeight,
                        rowBorderPaint
                    )

                    currentY += rowHeight
                    currentRecordIndex++
                }
            }

            // --- SIGNATURE AREA AT BOTTOM (ONLY ON FINAL/LAST PAGE) ---
            if (currentRecordIndex >= sortedRecords.size || sortedRecords.isEmpty()) {
                val signatureY = 730f
                val signPaint = Paint().apply {
                    isAntiAlias = true
                    textSize = 8.5f
                    color = Color.BLACK
                }

                canvas.drawText("Pemeriksa Laporan,", marginLeft + 30f, signatureY, signPaint)
                canvas.drawText("Mengetahui,", pageWidth - marginRight - 140f, signatureY, signPaint)
                canvas.drawText("Sekretaris Desa,", marginLeft + 30f, signatureY + 12f, signPaint.apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) })
                canvas.drawText("Kepala Desa (Kades) Kemutug Lor,", pageWidth - marginRight - 140f, signatureY + 12f, signPaint)

                // Space for signatures
                val lineUnderPaint = Paint().apply { color = Color.BLACK; strokeWidth = 0.5f }
                
                val nameY = signatureY + 54f
                canvas.drawText("________________________", marginLeft + 30f, nameY, signPaint.apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL) })
                canvas.drawText("NIP. 19780512 200501 1 002", marginLeft + 30f, nameY + 12f, signPaint.apply { textSize = 7.5f })

                canvas.drawText("________________________", pageWidth - marginRight - 140f, nameY, signPaint.apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textSize = 8.5f })
                canvas.drawText("NIP. 19721004 199803 1 001", pageWidth - marginRight - 140f, nameY + 12f, signPaint.apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL); textSize = 7.5f })
            }

            // Complete page binding
            pdfDocument.finishPage(page)
            pageNumber++
        }

        // Write the PDF binary stream into App Cache
        val monthFileLabel = SimpleDateFormat("MMMM_yyyy", Locale("id", "ID")).format(Date())
        val fileName = "Laporan_Absensi_Kades_$monthFileLabel.pdf"
        
        return try {
            val file = File(context.cacheDir, fileName)
            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            outputStream.flush()
            outputStream.close()
            pdfDocument.close()

            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
        } catch (e: Exception) {
            e.printStackTrace()
            pdfDocument.close()
            null
        }
    }
}
