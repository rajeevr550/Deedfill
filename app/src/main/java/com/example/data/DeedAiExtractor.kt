package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "DeedAiExtractor"
private const val PRIMARY_TIMEOUT_MS = 32_000L
private const val FALLBACK_TIMEOUT_MS = 40_000L
private const val MAX_PDF_BYTES = 15 * 1024 * 1024 // 15 MB safe inline limit
private const val MAX_IMAGE_DIMENSION = 1600

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed class DeedExtractionInput {
    data class PdfFile(val uri: Uri) : DeedExtractionInput()
    data class Images(val uris: List<Uri>) : DeedExtractionInput()
}

class DeedAiExtractor {

    private val deedSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short descriptive title like 'Sale Deed - Plot 42, Sector 12'"),
            "deedType" to Schema.enumeration(
                values = DeedType.entries.map { it.name },
                description = "Exact classification of the registered deed"
            ),
            "registrationNumber" to Schema.string(description = "Official deed / registration / document number"),
            "registrationDate" to Schema.string(description = "Registration date in YYYY-MM-DD or original printed format"),
            "executionDate" to Schema.string(description = "Date deed was executed/signed"),
            "bookNumber" to Schema.string(description = "Book / Bahi number if printed"),
            "volumeNumber" to Schema.string(description = "Volume / Jild number if printed"),
            "pageNumber" to Schema.string(description = "Page or serial number range if printed"),
            "sellerName" to Schema.string(description = "Full name(s) of Seller / Vendor / Executant / Donor / First Party"),
            "sellerFatherOrSpouse" to Schema.string(description = "Father's or spouse's name of seller"),
            "sellerRelation" to Schema.string(description = "Relation for seller: Father, Husband, or Mother"),
            "sellerAddress" to Schema.string(description = "Complete address of seller"),
            "sellerPan" to Schema.string(description = "PAN number of seller if visible"),
            "buyerName" to Schema.string(description = "Full name(s) of Buyer / Vendee / Purchaser / Claimant / Donee / Second Party"),
            "buyerFatherOrSpouse" to Schema.string(description = "Father's or spouse's name of buyer"),
            "buyerRelation" to Schema.string(description = "Relation for buyer: Father, Husband, or Mother"),
            "buyerMobile" to Schema.string(description = "Buyer/Applicant mobile number if printed"),
            "buyerEmail" to Schema.string(description = "Buyer/Applicant email if printed"),
            "buyerAddress" to Schema.string(description = "Complete address of buyer"),
            "buyerPan" to Schema.string(description = "PAN number of buyer if visible"),
            "propertyType" to Schema.string(description = "e.g., Residential Plot, Apartment/Flat, Agricultural Land, Commercial Shop"),
            "propertyAddress" to Schema.string(description = "Full address/schedule description of the property"),
            "plotOrSurveyNumber" to Schema.string(description = "Plot No., Survey No., Khasra No., Khesra No., CTS No., Gat No., or Dag No."),
            "khataOrGataNumber" to Schema.string(description = "Khata, Khatauni, Gata, Khewat, or Jamabandi number"),
            "areaSqFtOrSqM" to Schema.string(description = "Total area with units (e.g., 1200 sq ft, 111.48 sq m, 2.5 decimal)"),
            "wardOrVillage" to Schema.string(description = "Village, Mauza, Ward, or Mohalla name"),
            "tehsilOrTaluka" to Schema.string(description = "Tehsil, Taluka, Circle, Block, or Anchal"),
            "district" to Schema.string(description = "District name"),
            "state" to Schema.string(description = "State name"),
            "pinCode" to Schema.string(description = "6-digit postal PIN code if present"),
            "considerationAmount" to Schema.string(description = "Total sale/consideration amount as numeric string (e.g. 4500000)"),
            "marketValue" to Schema.string(description = "Circle rate / guideline / market value as numeric string"),
            "stampDutyAmount" to Schema.string(description = "Total stamp duty paid as numeric string"),
            "registrationFeeAmount" to Schema.string(description = "Total registration fee paid as numeric string"),
            "subRegistrarOffice" to Schema.string(description = "Name of Sub-Registrar Office (SRO)"),
            "witness1Name" to Schema.string(description = "First witness full name"),
            "witness2Name" to Schema.string(description = "Second witness full name"),
            "boundaries" to Schema.string(description = "Four boundaries (East, West, North, South / Chauhaddi)"),
            "plots" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "khataNumber" to Schema.string(description = "Khata number (खाता सं०) for this plot row"),
                        "khesraNumber" to Schema.string(description = "Khesra / Khasra / Plot number (खेसरा सं०), preserving slashes like 185/471"),
                        "transactedAreaAcre" to Schema.string(description = "Transacted area Acre portion (एकड़) as numeric string e.g. 0 or 1"),
                        "transactedAreaDecimal" to Schema.string(description = "Transacted area Decimal portion (डिसमील) as numeric string e.g. 9.25 or 67"),
                        "boundaryNorth" to Schema.string(description = "North boundary (चौहद्दी उत्तर)"),
                        "boundarySouth" to Schema.string(description = "South boundary (चौहद्दी दक्षिण)"),
                        "boundaryEast" to Schema.string(description = "East boundary (चौहद्दी पूर्व)"),
                        "boundaryWest" to Schema.string(description = "West boundary (चौहद्दी पश्चिम)")
                    ),
                    optionalProperties = listOf(
                        "khataNumber", "khesraNumber", "transactedAreaAcre", "transactedAreaDecimal",
                        "boundaryNorth", "boundarySouth", "boundaryEast", "boundaryWest"
                    )
                ),
                description = "List of every individual plot/khesra row listed in the deed schedule for Bihar Bhumi Plot Details table"
            ),
            "buyers" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Full name of this buyer / vendee / claimant"),
                        "fatherOrSpouse" to Schema.string(description = "Father or husband/spouse name of this buyer"),
                        "relation" to Schema.string(description = "Father, Husband, or Mother"),
                        "pan" to Schema.string(description = "PAN number of this buyer if printed"),
                        "mobile" to Schema.string(description = "Mobile number of this buyer if printed"),
                        "email" to Schema.string(description = "Email of this buyer if printed"),
                        "address" to Schema.string(description = "Complete address of this buyer")
                    ),
                    optionalProperties = listOf("name", "fatherOrSpouse", "relation", "pan", "mobile", "email", "address")
                ),
                description = "All buyers / vendees / co-purchasers listed in the deed (including 1st buyer through all joint buyers)"
            ),
            "sellers" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "name" to Schema.string(description = "Full name of this seller / vendor / executant"),
                        "fatherOrSpouse" to Schema.string(description = "Father or husband/spouse name of this seller"),
                        "relation" to Schema.string(description = "Father, Husband, or Mother"),
                        "pan" to Schema.string(description = "PAN number of this seller if printed"),
                        "address" to Schema.string(description = "Complete address of this seller")
                    ),
                    optionalProperties = listOf("name", "fatherOrSpouse", "relation", "pan", "address")
                ),
                description = "All sellers / vendors / co-executants listed in the deed (including 1st seller through all joint sellers)"
            ),
            "confidenceNotes" to Schema.string(description = "Short note listing any blurry/missing fields the user should double-check")
        ),
        optionalProperties = listOf(
            "registrationNumber", "registrationDate", "executionDate",
            "bookNumber", "volumeNumber", "pageNumber",
            "sellerName", "sellerFatherOrSpouse", "sellerRelation", "sellerAddress", "sellerPan",
            "buyerName", "buyerFatherOrSpouse", "buyerRelation", "buyerMobile", "buyerEmail", "buyerAddress", "buyerPan",
            "propertyType", "propertyAddress", "plotOrSurveyNumber", "khataOrGataNumber",
            "areaSqFtOrSqM", "wardOrVillage", "tehsilOrTaluka", "district", "state", "pinCode",
            "considerationAmount", "marketValue", "stampDutyAmount", "registrationFeeAmount",
            "subRegistrarOffice", "witness1Name", "witness2Name", "boundaries", "plots", "buyers", "sellers", "confidenceNotes"
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = deedSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val extractionPrompt = """
        You are a careful legal document extraction engine for registered Indian property deeds (including Sale Deeds / बैनामा / केवाला, Gift Deeds / दानपत्र, Lease Deeds / पट्टा, Mortgage Deeds, Partition Deeds, Power of Attorney, etc.), optimized for portals like Bihar Bhumi Online Mutation (दाखिल खारिज).
        The attached document may be in English, Hindi (Devanagari), Hinglish, or a regional Indian language.
        Extract every clearly visible field accurately into the JSON schema.
        Rules:
        - If a field is printed in Hindi/Devanagari, transliterate person names and addresses accurately into clear English (Latin script) when safe, or preserve exact printed alphanumeric numbers/codes verbatim.
        - Format amounts as clean digits without currency symbols or commas (e.g. "4500000") so web forms accept them directly.
        - Format dates as YYYY-MM-DD when day, month, and year are unambiguous; otherwise keep the exact printed date.
        - Detect Relation (buyerRelation / sellerRelation) as "Father" (if S/O, D/O, पिता, पुत्र, पुत्री), "Husband" (if W/O, पति, पत्नी), or "" if unclear.
        - Multi-Plot Schedule (CRITICAL for Bihar Bhumi Plot Details popup): Inspect every property schedule table/list and extract EACH plot/khesra row into the "plots" array with:
          * khataNumber (खाता सं०) and khesraNumber (खेसरा सं०, keeping slashes like "185/471")
          * transactedAreaAcre (एकड़) and transactedAreaDecimal (डिसमील) as plain ASCII digits (convert Devanagari ०-९ to 0-9; use "0" for Acre if only Decimal is printed; if only one area is listed in decimal/acre split cleanly without guessing)
          * boundaryNorth (उत्तर), boundarySouth (दक्षिण), boundaryEast (पूर्व), boundaryWest (पश्चिम) — transliterate clearly into English/Latin script when safe.
          * If the deed covers a single plot with one Chauhaddi block, still add that 1 row into "plots".
        - Multi-Party / Joint Deed (CRITICAL): If the deed lists multiple buyers (क्रेता / द्वितीय पक्ष) or multiple sellers (विक्रेता / प्रथम पक्ष), extract EVERY single buyer into "buyers" and EVERY single seller into "sellers" with their individual name, fatherOrSpouse, relation, pan, mobile, email (buyers only), and address. Even for a single buyer or seller, still include that 1 entry in "buyers" / "sellers", and copy the 1st buyer/seller into the flat buyer*/seller* fields too.
        - Do NOT guess or hallucinate missing details—leave any unreadable or absent field as an empty string "".
        - In confidenceNotes, briefly flag any blurred pages, handwritten amounts, or fields the user should verify before submitting a portal form.
    """.trimIndent()

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun extractDeed(
        context: Context,
        input: DeedExtractionInput,
        onProgress: (String) -> Unit = {}
    ): RegisteredDeed {
        onProgress("Preparing document pages...")
        val (sourceFileName, mimeAndData) = withContext(Dispatchers.IO) {
            when (input) {
                is DeedExtractionInput.PdfFile -> {
                    val fileName = queryDisplayName(context, input.uri) ?: "registered_deed.pdf"
                    val bytes = readPdfBytes(context, input.uri)
                    fileName to PreparedPayload.Pdf(bytes)
                }
                is DeedExtractionInput.Images -> {
                    require(input.uris.isNotEmpty()) { "Please select at least one deed image." }
                    val fileName = if (input.uris.size == 1) {
                        queryDisplayName(context, input.uris.first()) ?: "deed_page.jpg"
                    } else {
                        "${input.uris.size} deed pages"
                    }
                    val bitmaps = input.uris.take(6).map { uri -> decodeDownsampledBitmap(context, uri) }
                    fileName to PreparedPayload.Pages(bitmaps)
                }
            }
        }

        val promptContent = content {
            text(extractionPrompt)
            when (mimeAndData) {
                is PreparedPayload.Pdf -> inlineData(mimeAndData.bytes, "application/pdf")
                is PreparedPayload.Pages -> mimeAndData.bitmaps.forEach { image(it) }
            }
        }

        onProgress("Reading deed with AI...")
        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            var reportedParsing = false
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    if (!reportedParsing && buffer.length > 40) {
                        reportedParsing = true
                        onProgress("Extracting buyer, seller & land details...")
                    }
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI returned an empty response. Please try a clearer scan or photo.")
        }

        val parsed = parseDeedJson(rawJson, sourceFileName)
        if (mimeAndData is PreparedPayload.Pages) {
            mimeAndData.bitmaps.forEach { it.recycle() }
        }
        return parsed
    }

    private fun parseDeedJson(rawJson: String, sourceFileName: String): RegisteredDeed {
        val json = JSONObject(rawJson)
        fun str(key: String): String = json.optString(key, "").trim()

        val deedType = DeedType.fromRaw(str("deedType"))
        val rawTitle = str("title")
        val parsedPlots = buildList {
            val plotsArr = json.optJSONArray("plots")
            if (plotsArr != null) {
                for (i in 0 until plotsArr.length().coerceAtMost(40)) {
                    val obj = plotsArr.optJSONObject(i) ?: continue
                    val row = DeedPlotRow.fromJsonObject(obj)
                    if (row.hasAnyValue()) add(row)
                }
            }
        }
        val plotDetailsJson = DeedPlotCodec.encode(parsedPlots)
        val parsedBuyers = buildList {
            val arr = json.optJSONArray("buyers")
            if (arr != null) {
                for (i in 0 until arr.length().coerceAtMost(10)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val p = DeedParty.fromJsonObject(obj, defaultRole = "BUYER").copy(role = "BUYER")
                    if (p.hasAnyValue()) add(p)
                }
            }
        }
        val parsedSellers = buildList {
            val arr = json.optJSONArray("sellers")
            if (arr != null) {
                for (i in 0 until arr.length().coerceAtMost(10)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val p = DeedParty.fromJsonObject(obj, defaultRole = "SELLER").copy(role = "SELLER")
                    if (p.hasAnyValue()) add(p)
                }
            }
        }
        val seedSellerName = str("sellerName").ifBlank { parsedSellers.firstOrNull()?.name.orEmpty() }
        val seedSellerFather = str("sellerFatherOrSpouse").ifBlank { parsedSellers.firstOrNull()?.fatherOrSpouse.orEmpty() }
        val seedSellerRel = str("sellerRelation").ifBlank { parsedSellers.firstOrNull()?.relation.orEmpty() }
        val seedSellerAddr = str("sellerAddress").ifBlank { parsedSellers.firstOrNull()?.address.orEmpty() }
        val seedSellerPan = str("sellerPan").ifBlank { parsedSellers.firstOrNull()?.pan.orEmpty() }

        val seedBuyerName = str("buyerName").ifBlank { parsedBuyers.firstOrNull()?.name.orEmpty() }
        val seedBuyerFather = str("buyerFatherOrSpouse").ifBlank { parsedBuyers.firstOrNull()?.fatherOrSpouse.orEmpty() }
        val seedBuyerRel = str("buyerRelation").ifBlank { parsedBuyers.firstOrNull()?.relation.orEmpty() }
        val seedBuyerMobile = str("buyerMobile").ifBlank { parsedBuyers.firstOrNull()?.mobile.orEmpty() }
        val seedBuyerEmail = str("buyerEmail").ifBlank { parsedBuyers.firstOrNull()?.email.orEmpty() }
        val seedBuyerAddr = str("buyerAddress").ifBlank { parsedBuyers.firstOrNull()?.address.orEmpty() }
        val seedBuyerPan = str("buyerPan").ifBlank { parsedBuyers.firstOrNull()?.pan.orEmpty() }

        val finalBuyers = parsedBuyers.ifEmpty {
            val legacy = DeedParty("BUYER", seedBuyerName, seedBuyerFather, seedBuyerRel, seedBuyerPan, seedBuyerMobile, seedBuyerEmail, seedBuyerAddr)
            if (legacy.hasAnyValue()) listOf(legacy) else emptyList()
        }
        val finalSellers = parsedSellers.ifEmpty {
            val legacy = DeedParty("SELLER", seedSellerName, seedSellerFather, seedSellerRel, seedSellerPan, "", "", seedSellerAddr)
            if (legacy.hasAnyValue()) listOf(legacy) else emptyList()
        }
        val partiesJson = DeedPartyCodec.encode(finalBuyers + finalSellers)

        val seedPlot = str("plotOrSurveyNumber").ifBlank {
            parsedPlots.mapNotNull { it.khesraNumber.takeIf(String::isNotBlank) }.distinct().joinToString(", ").take(160)
        }
        val seedKhata = str("khataOrGataNumber").ifBlank {
            parsedPlots.mapNotNull { it.khataNumber.takeIf(String::isNotBlank) }.distinct().joinToString(", ").take(160)
        }
        val fallbackTitle = listOfNotNull(
            deedType.label,
            seedPlot.takeIf { it.isNotBlank() }?.let { "Plot $it" },
            seedBuyerName.takeIf { it.isNotBlank() }
        ).joinToString(" • ").take(140)

        return RegisteredDeed(
            title = rawTitle.ifBlank { fallbackTitle }.take(140),
            deedType = deedType.name,
            registrationNumber = str("registrationNumber"),
            registrationDate = str("registrationDate"),
            executionDate = str("executionDate"),
            bookNumber = str("bookNumber"),
            volumeNumber = str("volumeNumber"),
            pageNumber = str("pageNumber"),
            sellerName = seedSellerName,
            sellerFatherOrSpouse = seedSellerFather,
            sellerRelation = seedSellerRel,
            sellerAddress = seedSellerAddr,
            sellerPan = seedSellerPan,
            buyerName = seedBuyerName,
            buyerFatherOrSpouse = seedBuyerFather,
            buyerRelation = seedBuyerRel,
            buyerMobile = seedBuyerMobile,
            buyerEmail = seedBuyerEmail,
            buyerAddress = seedBuyerAddr,
            buyerPan = seedBuyerPan,
            propertyType = str("propertyType"),
            propertyAddress = str("propertyAddress"),
            plotOrSurveyNumber = seedPlot,
            khataOrGataNumber = seedKhata,
            areaSqFtOrSqM = str("areaSqFtOrSqM"),
            wardOrVillage = str("wardOrVillage"),
            tehsilOrTaluka = str("tehsilOrTaluka"),
            district = str("district"),
            state = str("state"),
            pinCode = str("pinCode"),
            considerationAmount = str("considerationAmount"),
            marketValue = str("marketValue"),
            stampDutyAmount = str("stampDutyAmount"),
            registrationFeeAmount = str("registrationFeeAmount"),
            subRegistrarOffice = str("subRegistrarOffice"),
            witness1Name = str("witness1Name"),
            witness2Name = str("witness2Name"),
            boundaries = str("boundaries"),
            plotDetailsJson = plotDetailsJson,
            partiesJson = partiesJson,
            confidenceNotes = str("confidenceNotes"),
            sourceFileName = sourceFileName.take(240)
        )
    }

    private fun readPdfBytes(context: Context, uri: Uri): ByteArray {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val bytes = stream.readBytes()
            if (bytes.isEmpty()) {
                throw IllegalArgumentException("Selected file is empty.")
            }
            if (bytes.size > MAX_PDF_BYTES) {
                throw IllegalArgumentException("PDF is larger than 15 MB. Please upload a smaller scan or pick photos of key pages.")
            }
            return bytes
        } ?: throw IllegalArgumentException("Could not open the selected document.")
    }

    private fun decodeDownsampledBitmap(context: Context, uri: Uri): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: throw IllegalArgumentException("Could not read one of the selected images.")

        var sampleSize = 1
        val maxSide = max(bounds.outWidth, bounds.outHeight)
        if (maxSide > MAX_IMAGE_DIMENSION) {
            while (maxSide / sampleSize > MAX_IMAGE_DIMENSION) {
                sampleSize *= 2
            }
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: throw IllegalArgumentException("Failed to decode selected image.")
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    } catch (_: Exception) {
        null
    }

    private sealed class PreparedPayload {
        data class Pdf(val bytes: ByteArray) : PreparedPayload()
        data class Pages(val bitmaps: List<Bitmap>) : PreparedPayload()
    }
}
