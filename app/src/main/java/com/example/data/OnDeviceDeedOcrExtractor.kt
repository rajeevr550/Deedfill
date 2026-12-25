package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.min

private const val TAG = "OnDeviceDeedOcr"
private const val MAX_OCR_PDF_PAGES = 12
private const val MAX_PDF_RENDER_DIM = 2000

class OnDeviceDeedOcrExtractor {

    suspend fun extractDeed(
        context: Context,
        input: DeedExtractionInput,
        onProgress: (String) -> Unit = {}
    ): RegisteredDeed {
        onProgress("Running offline Hindi/English OCR...")
        val (sourceFileName, rawText) = recognizeAllText(context, input, onProgress)
        if (rawText.isBlank()) {
            throw IllegalStateException("No readable text detected in the selected scanned document.")
        }
        onProgress("Parsing Bihar Bhumi & deed fields...")
        return parseDeedText(rawText, sourceFileName)
    }

    /**
     * Reconstructs horizontal rows from ML Kit bounding boxes so 2-column / tabular
     * scanned Bihar deeds (e.g., Khata | Khesra | Acre | Chauhaddi) keep labels and values
     * on the same line instead of reading columns separately.
     */
    private fun reconstructRows(visionText: Text): String {
        val allLines = visionText.textBlocks.flatMap { it.lines }
            .filter { it.text.isNotBlank() }
        if (allLines.isEmpty()) return visionText.text

        val sorted = allLines.sortedWith(
            compareBy<Text.Line> { it.boundingBox?.centerY() ?: 0 }
                .thenBy { it.boundingBox?.left ?: 0 }
        )

        val avgHeight = sorted.mapNotNull { it.boundingBox?.height() }
            .takeIf { it.isNotEmpty() }
            ?.average()
            ?.toFloat() ?: 26f
        val rowThreshold = (avgHeight * 0.65f).coerceIn(14f, 42f)

        val rows = mutableListOf<MutableList<Text.Line>>()
        for (line in sorted) {
            val cy = line.boundingBox?.centerY()?.toFloat() ?: 0f
            val lastRow = rows.lastOrNull()
            val lastCy = lastRow?.firstOrNull()?.boundingBox?.centerY()?.toFloat()
            if (lastRow != null && lastCy != null && abs(cy - lastCy) <= rowThreshold) {
                lastRow.add(line)
            } else {
                rows.add(mutableListOf(line))
            }
        }

        val rowText = rows.joinToString("\n") { row ->
            row.sortedBy { it.boundingBox?.left ?: 0 }
                .joinToString(" | ") { it.text.trim() }
        }
        return if (rowText.isNotBlank()) {
            rowText + "\n" + visionText.text
        } else {
            visionText.text
        }
    }

    private suspend fun recognizeAllText(
        context: Context,
        input: DeedExtractionInput,
        onProgress: (String) -> Unit
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        val recognizer = TextRecognition.getClient(
            DevanagariTextRecognizerOptions.Builder().build()
        )
        var tempPdfFile: File? = null
        try {
            when (input) {
                is DeedExtractionInput.PdfFile -> {
                    val fileName = queryDisplayName(context, input.uri) ?: "scanned_deed.pdf"
                    // Copy URI stream into a local seekable file so Drive / WhatsApp / Downloads URIs work with PdfRenderer.
                    tempPdfFile = File.createTempFile("ocr_scan_", ".pdf", context.cacheDir)
                    context.contentResolver.openInputStream(input.uri)?.use { inStream ->
                        tempPdfFile.outputStream().use { outStream ->
                            inStream.copyTo(outStream)
                        }
                    } ?: throw IllegalArgumentException("Could not open the selected PDF file.")

                    if (tempPdfFile.length() == 0L) {
                        throw IllegalArgumentException("Selected PDF file is empty.")
                    }

                    val pagesText = StringBuilder()
                    ParcelFileDescriptor.open(tempPdfFile, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                        PdfRenderer(descriptor).use { renderer ->
                            val totalPages = renderer.pageCount.coerceAtMost(MAX_OCR_PDF_PAGES)
                            if (totalPages == 0) {
                                throw IllegalArgumentException("Selected PDF has 0 pages.")
                            }
                            for (pageIndex in 0 until totalPages) {
                                onProgress("Scanning PDF page ${pageIndex + 1} of $totalPages offline...")
                                val bitmap = renderer.openPage(pageIndex).use { page ->
                                    val maxSide = maxOf(page.width, page.height).coerceAtLeast(1)
                                    val scale = min(2.8f, MAX_PDF_RENDER_DIM.toFloat() / maxSide.toFloat())
                                    val width = (page.width * scale).toInt().coerceAtLeast(600)
                                    val height = (page.height * scale).toInt().coerceAtLeast(600)
                                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                    Canvas(bmp).drawColor(Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                    bmp
                                }
                                try {
                                    val image = InputImage.fromBitmap(bitmap, 0)
                                    val visionText = recognizer.process(image).await()
                                    val structured = reconstructRows(visionText)
                                    if (structured.isNotBlank()) {
                                        pagesText.append("\n").append(structured)
                                    }
                                } finally {
                                    bitmap.recycle()
                                }
                            }
                        }
                    }
                    fileName to pagesText.toString().trim()
                }
                is DeedExtractionInput.Images -> {
                    require(input.uris.isNotEmpty()) { "Please select at least one deed image." }
                    val fileName = if (input.uris.size == 1) {
                        queryDisplayName(context, input.uris.first()) ?: "deed_page.jpg"
                    } else {
                        "${input.uris.size} deed pages"
                    }
                    val pagesText = StringBuilder()
                    val selected = input.uris.take(8)
                    selected.forEachIndexed { idx, uri ->
                        onProgress("Scanning photo ${idx + 1} of ${selected.size} offline...")
                        val image = InputImage.fromFilePath(context, uri)
                        val visionText = recognizer.process(image).await()
                        val structured = reconstructRows(visionText)
                        if (structured.isNotBlank()) {
                            pagesText.append("\n").append(structured)
                        }
                    }
                    fileName to pagesText.toString().trim()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Offline OCR failed", e)
            throw e
        } finally {
            runCatching { tempPdfFile?.delete() }
            recognizer.close()
        }
    }

    private fun extractLabeledValue(text: String, labels: List<String>, maxLen: Int = 140): String {
        for (label in labels) {
            val pattern = Regex(
                """(?:^|[\n\r|])\s*(?:$label)\s*[:\-–=।|]*\s*([^\n\r|]{1,$maxLen})""",
                setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)
            )
            val match = pattern.find(text)
            val raw = match?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val cleaned = raw.trim(':', '-', ' ', '.', '|', ';', '।')
            if (cleaned.isNotBlank()) return cleaned
        }
        return ""
    }

    private fun parseDigitsAmount(raw: String): String {
        val ascii = TextFormatHelper.normalizeDigits(raw)
        val match = Regex("""(\d[\d,]{2,}(?:\.\d{1,2})?)""").find(ascii) ?: return ""
        return match.groupValues[1].replace(",", "").trim()
    }

    private fun parseRelationAndRelative(block: String): Pair<String, String> {
        val husbandMatch = Regex(
            """(?:W/O|Wife of|Husband(?:\s*Name)?|पति(?:\s*का\s*नाम)?|पत्नी)\s*[:\-–.|]*\s*([^\n\r,;]{2,80})""",
            RegexOption.IGNORE_CASE
        ).find(block)
        if (husbandMatch != null) {
            return "Husband" to husbandMatch.groupValues[1].trim()
        }
        val fatherMatch = Regex(
            """(?:S/O|D/O|C/O|Son of|Daughter of|Father(?:\s*'s)?(?:\s*Name)?|पिता(?:\s*का\s*नाम)?|पुत्र|पुत्री|वल्द)\s*[:\-–.|]*\s*([^\n\r,;]{2,80})""",
            RegexOption.IGNORE_CASE
        ).find(block)
        if (fatherMatch != null) {
            return "Father" to fatherMatch.groupValues[1].trim()
        }
        return "" to ""
    }

    private fun toEnglishIfHindi(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return if (TextFormatHelper.containsDevanagari(trimmed)) {
            TextFormatHelper.transliterateToEnglish(trimmed)
        } else {
            TextFormatHelper.normalizeDigits(trimmed)
        }
    }

    private fun parseDeedText(rawText: String, sourceFileName: String): RegisteredDeed {
        val text = TextFormatHelper.normalizeDigits(rawText)
        val lower = text.lowercase()

        val deedType = when {
            "gift" in lower || "दान" in text -> DeedType.GIFT_DEED
            "lease" in lower || "पट्टा" in text -> DeedType.LEASE_DEED
            "mortgage" in lower || "बंधक" in text || "रेहन" in text -> DeedType.MORTGAGE_DEED
            "partition" in lower || "बंटवारा" in text -> DeedType.PARTITION_DEED
            "power of attorney" in lower || "मुख्तारनामा" in text -> DeedType.POWER_OF_ATTORNEY
            else -> DeedType.SALE_DEED
        }

        val registrationNumber = extractLabeledValue(
            text,
            listOf(
                "Deed\\s*No\\.?",
                "Document\\s*No\\.?",
                "Registration\\s*No\\.?",
                "Reg(?:n|\\.)?\\s*No\\.?",
                "Token\\s*No\\.?",
                "Serial\\s*No\\.?",
                "दस्तावेज\\s*सं(?:ख्या|०)?",
                "निबंधन\\s*सं(?:ख्या|०)?",
                "केवाला\\s*सं(?:ख्या|०)?"
            ),
            60
        ).let { raw ->
            Regex("""[0-9A-Za-z/\-]{2,24}""").find(raw)?.value ?: raw
        }

        val dateRegex = Regex("""\b(\d{1,2}[/\-\.]\d{1,2}[/\-\.]\d{2,4}|\d{4}[/\-]\d{1,2}[/\-]\d{1,2})\b""")
        val regDateRaw = extractLabeledValue(
            text,
            listOf(
                "Registration\\s*Date",
                "Date\\s*of\\s*Registration",
                "Reg(?:\\.|istration)?\\s*Dt\\.?",
                "निबंधन\\s*तिथि",
                "पंजीकरण\\s*(?:तिथि|दिनांक)"
            ),
            50
        )
        val registrationDate = dateRegex.find(regDateRaw)?.groupValues?.getOrNull(1)
            ?: regDateRaw.ifBlank { dateRegex.find(text)?.groupValues?.getOrNull(1).orEmpty() }

        val executionDateRaw = extractLabeledValue(
            text,
            listOf("Execution\\s*Date", "Date\\s*of\\s*Execution", "निष्पादन\\s*तिथि"),
            50
        )
        val executionDate = dateRegex.find(executionDateRaw)?.groupValues?.getOrNull(1) ?: executionDateRaw

        val bookNumber = extractLabeledValue(text, listOf("Book\\s*No\\.?", "बही\\s*सं(?:ख्या|०)?"), 30)
        val volumeNumber = extractLabeledValue(text, listOf("Volume\\s*No\\.?", "जिल्द\\s*सं(?:ख्या|०)?"), 30)
        val pageNumber = extractLabeledValue(text, listOf("Page\\s*(?:No\\.?)?", "पृष्ठ\\s*सं(?:ख्या|०)?"), 40)
        val subRegistrarOffice = toEnglishIfHindi(
            extractLabeledValue(
                text,
                listOf("Sub[-\\s]*Registrar\\s*Office", "SRO", "Registry\\s*Office", "निबंधन\\s*कार्यालय"),
                100
            )
        )

        val sellerAnchor = Regex(
            """(?:Executant|Vendor|Seller|First\\s*Party|विक्रेता|विकेता|बिक्रेता|प्रथम\\s*पक्ष)""",
            RegexOption.IGNORE_CASE
        ).find(text)
        val buyerAnchor = Regex(
            """(?:Claimant|Vendee|Buyer|Purchaser|Second\\s*Party|क्रेता|केता|द्वितीय\\s*पक्ष)""",
            RegexOption.IGNORE_CASE
        ).find(text)

        val sellerSection = if (sellerAnchor != null) {
            val end = if (buyerAnchor != null && buyerAnchor.range.first > sellerAnchor.range.first) {
                buyerAnchor.range.first
            } else {
                (sellerAnchor.range.first + 800).coerceAtMost(text.length)
            }
            text.substring(sellerAnchor.range.first, end)
        } else {
            ""
        }

        val buyerSection = if (buyerAnchor != null) {
            val end = (buyerAnchor.range.first + 900).coerceAtMost(text.length)
            text.substring(buyerAnchor.range.first, end)
        } else {
            ""
        }

        val sellerName = toEnglishIfHindi(
            extractLabeledValue(
                sellerSection.ifBlank { text },
                listOf("Seller\\s*Name", "Executant\\s*Name", "Vendor\\s*Name", "(?:विक्रेता|विकेता|बिक्रेता)(?:\\s*का\\s*नाम)?", "प्रथम\\s*पक्ष", "Name", "नाम"),
                100
            )
        )
        val (sellerRel, sellerFatherRaw) = parseRelationAndRelative(sellerSection.ifBlank { text })
        val sellerFather = toEnglishIfHindi(sellerFatherRaw)
        val sellerAddr = TextFormatHelper.formatAddress(
            extractLabeledValue(sellerSection, listOf("Address", "Resident\\s*of", "R/O", "पता", "निवासी"), 220),
            uppercase = false
        )

        val buyerName = toEnglishIfHindi(
            extractLabeledValue(
                buyerSection.ifBlank { text },
                listOf("Buyer\\s*Name", "Claimant\\s*Name", "Vendee\\s*Name", "Purchaser\\s*Name", "(?:क्रेता|केता)(?:\\s*का\\s*नाम)?", "द्वितीय\\s*पक्ष", "Name", "नाम"),
                100
            )
        )
        val (buyerRel, buyerFatherRaw) = parseRelationAndRelative(buyerSection.ifBlank { text })
        val buyerFather = toEnglishIfHindi(buyerFatherRaw)
        val buyerAddr = TextFormatHelper.formatAddress(
            extractLabeledValue(buyerSection, listOf("Address", "Resident\\s*of", "R/O", "पता", "निवासी"), 220),
            uppercase = false
        )

        val panRegex = Regex("""\b([A-Z]{5}[0-9]{4}[A-Z])\b""")
        val sellerPan = panRegex.find(sellerSection)?.groupValues?.getOrNull(1).orEmpty()
        val buyerPan = panRegex.find(buyerSection)?.groupValues?.getOrNull(1)
            ?: panRegex.findAll(text).map { it.groupValues[1] }.firstOrNull { it != sellerPan }.orEmpty()

        val mobileRegex = Regex("""\b([6-9]\d{9})\b""")
        val buyerMobile = mobileRegex.find(buyerSection)?.groupValues?.getOrNull(1)
            ?: mobileRegex.find(text)?.groupValues?.getOrNull(1).orEmpty()
        val emailRegex = Regex("""[A-Za-z0-9._%+\-]+@[A-Za-z0-9.\-]+\.[A-Za-z]{2,}""")
        val buyerEmail = emailRegex.find(buyerSection)?.value ?: emailRegex.find(text)?.value.orEmpty()

        val district = toEnglishIfHindi(extractLabeledValue(text, listOf("District", "Dist\\.?", "जिला"), 60))
        val tehsilOrTaluka = toEnglishIfHindi(
            extractLabeledValue(text, listOf("Anchal", "Circle", "Block", "Tehsil", "Taluka", "अंचल", "प्रखंड", "तहसील"), 60)
        )
        val wardOrVillage = toEnglishIfHindi(
            extractLabeledValue(text, listOf("Mauza", "Village", "Ward", "Mohalla", "मौजा", "ग्राम", "वार्ड", "मोहल्ला"), 80)
        )

        val khataNumber = extractLabeledValue(
            text,
            listOf("Khata\\s*No\\.?", "Khatauni\\s*No\\.?", "खाता\\s*सं(?:ख्या|०)?", "खाता\\s*नं(?:०)?", "खाता"),
            60
        ).let { raw ->
            Regex("""[0-9]+(?:/[0-9A-Za-z]+)*""").find(raw)?.value ?: raw
        }

        val khesraNumber = extractLabeledValue(
            text,
            listOf("Khesra\\s*No\\.?", "Khasra\\s*No\\.?", "Plot\\s*No\\.?", "Survey\\s*No\\.?", "खेसरा\\s*सं(?:ख्या|०)?", "खेसरा\\s*नं(?:०)?", "खेसरा", "प्लॉट\\s*सं(?:ख्या|०)?"),
            80
        ).let { raw ->
            Regex("""[0-9]+(?:/[0-9A-Za-z]+)*""").find(raw)?.value ?: raw
        }

        val areaRaw = extractLabeledValue(
            text,
            listOf("Area", "Rakba", "रकवा", "रकबा", "क्षेत्रफल"),
            80
        )
        val acreMatch = Regex("""(\d+(?:\.\d+)?)\s*(?:Acre|एकड़)""", RegexOption.IGNORE_CASE).find(areaRaw.ifBlank { text })
        val decMatch = Regex("""(\d+(?:\.\d+)?)\s*(?:Decimal|Dismil|Dec\.?|डिसमील|डीसमिल)""", RegexOption.IGNORE_CASE).find(areaRaw.ifBlank { text })
        val acreStr = acreMatch?.groupValues?.getOrNull(1).orEmpty()
        val decStr = decMatch?.groupValues?.getOrNull(1).orEmpty()
        val areaSummary = toEnglishIfHindi(
            areaRaw.ifBlank {
                listOfNotNull(
                    acreStr.takeIf { it.isNotBlank() }?.let { "$it Acre" },
                    decStr.takeIf { it.isNotBlank() }?.let { "$it Decimal" }
                ).joinToString(", ")
            }
        )

        val bNorth = toEnglishIfHindi(extractLabeledValue(text, listOf("North", "उत्तर"), 80))
        val bSouth = toEnglishIfHindi(extractLabeledValue(text, listOf("South", "दक्षिण"), 80))
        val bEast = toEnglishIfHindi(extractLabeledValue(text, listOf("East", "पूर्व"), 80))
        val bWest = toEnglishIfHindi(extractLabeledValue(text, listOf("West", "पश्चिम"), 80))
        val boundaries = listOfNotNull(
            bNorth.takeIf { it.isNotBlank() }?.let { "North: $it" },
            bSouth.takeIf { it.isNotBlank() }?.let { "South: $it" },
            bEast.takeIf { it.isNotBlank() }?.let { "East: $it" },
            bWest.takeIf { it.isNotBlank() }?.let { "West: $it" }
        ).joinToString(" | ")

        val plotRow = DeedPlotRow(
            khataNumber = khataNumber,
            khesraNumber = khesraNumber,
            transactedAreaAcre = if (acreStr.isBlank() && decStr.isNotBlank()) "0" else acreStr,
            transactedAreaDecimal = decStr,
            boundaryNorth = bNorth,
            boundarySouth = bSouth,
            boundaryEast = bEast,
            boundaryWest = bWest
        )
        val plotDetailsJson = if (plotRow.hasAnyValue()) DeedPlotCodec.encode(listOf(plotRow)) else ""

        val buyerParty = DeedParty("BUYER", buyerName, buyerFather, buyerRel, buyerPan, buyerMobile, buyerEmail, buyerAddr)
        val sellerParty = DeedParty("SELLER", sellerName, sellerFather, sellerRel, sellerPan, "", "", sellerAddr)
        val partiesList = buildList {
            if (buyerParty.hasAnyValue()) add(buyerParty)
            if (sellerParty.hasAnyValue()) add(sellerParty)
        }
        val partiesJson = DeedPartyCodec.encode(partiesList)

        val considerationAmount = parseDigitsAmount(
            extractLabeledValue(text, listOf("Consideration(?:\\s*Amount)?", "Sale\\s*Value", "प्रतिफल", "बिक्री\\s*मूल्य"), 60)
        )
        val marketValue = parseDigitsAmount(
            extractLabeledValue(text, listOf("Market\\s*Value", "MVR", "Circle\\s*Rate", "बाजार\\s*मूल्य"), 60)
        )
        val stampDutyAmount = parseDigitsAmount(
            extractLabeledValue(text, listOf("Stamp\\s*Duty", "स्टाम्प\\s*शुल्क"), 60)
        )
        val registrationFeeAmount = parseDigitsAmount(
            extractLabeledValue(text, listOf("Registration\\s*Fee", "निबंधन\\s*शुल्क"), 60)
        )
        val pinCode = Regex("""\b(8[0-5]\d{4}|[1-9]\d{5})\b""").find(text)?.groupValues?.getOrNull(1).orEmpty()

        val title = listOfNotNull(
            deedType.label,
            khesraNumber.takeIf { it.isNotBlank() }?.let { "Plot $it" },
            buyerName.takeIf { it.isNotBlank() }
        ).joinToString(" • ").ifBlank { sourceFileName.substringBeforeLast('.') }.take(140)

        val ocrPreview = text.replace(Regex("""\s+"""), " ").take(320)
        val confidenceNotes = "Scanned PDF / Photo Offline OCR complete. Verify any blurry/handwritten fields before Auto-Fill.\nOCR Sample: $ocrPreview"

        return RegisteredDeed(
            title = title,
            deedType = deedType.name,
            registrationNumber = registrationNumber,
            registrationDate = registrationDate,
            executionDate = executionDate,
            bookNumber = bookNumber,
            volumeNumber = volumeNumber,
            pageNumber = pageNumber,
            sellerName = sellerName,
            sellerFatherOrSpouse = sellerFather,
            sellerRelation = sellerRel,
            sellerAddress = sellerAddr,
            sellerPan = sellerPan,
            buyerName = buyerName,
            buyerFatherOrSpouse = buyerFather,
            buyerRelation = buyerRel,
            buyerMobile = buyerMobile,
            buyerEmail = buyerEmail,
            buyerAddress = buyerAddr,
            buyerPan = buyerPan,
            propertyAddress = listOfNotNull(
                wardOrVillage.takeIf { it.isNotBlank() },
                tehsilOrTaluka.takeIf { it.isNotBlank() },
                district.takeIf { it.isNotBlank() }
            ).joinToString(", "),
            plotOrSurveyNumber = khesraNumber,
            khataOrGataNumber = khataNumber,
            areaSqFtOrSqM = areaSummary,
            wardOrVillage = wardOrVillage,
            tehsilOrTaluka = tehsilOrTaluka,
            district = district,
            state = if (district.isNotBlank()) "Bihar" else "",
            pinCode = pinCode,
            considerationAmount = considerationAmount,
            marketValue = marketValue,
            stampDutyAmount = stampDutyAmount,
            registrationFeeAmount = registrationFeeAmount,
            subRegistrarOffice = subRegistrarOffice,
            boundaries = boundaries,
            plotDetailsJson = plotDetailsJson,
            partiesJson = partiesJson,
            confidenceNotes = confidenceNotes.take(1000),
            sourceFileName = sourceFileName.take(240)
        )
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    } catch (_: Exception) {
        null
    }
}
