package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject

@Keep
data class DeedPlotRow(
    val khataNumber: String = "",
    val khesraNumber: String = "",
    val transactedAreaAcre: String = "",
    val transactedAreaDecimal: String = "",
    val boundaryNorth: String = "",
    val boundarySouth: String = "",
    val boundaryEast: String = "",
    val boundaryWest: String = ""
) {
    fun hasAnyValue(): Boolean = listOf(
        khataNumber, khesraNumber, transactedAreaAcre, transactedAreaDecimal,
        boundaryNorth, boundarySouth, boundaryEast, boundaryWest
    ).any { it.isNotBlank() }

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("khataNumber", khataNumber.trim().take(60))
        put("khesraNumber", khesraNumber.trim().take(80))
        put("transactedAreaAcre", transactedAreaAcre.trim().take(32))
        put("transactedAreaDecimal", transactedAreaDecimal.trim().take(32))
        put("boundaryNorth", boundaryNorth.trim().take(160))
        put("boundarySouth", boundarySouth.trim().take(160))
        put("boundaryEast", boundaryEast.trim().take(160))
        put("boundaryWest", boundaryWest.trim().take(160))
    }

    companion object {
        fun fromJsonObject(obj: JSONObject): DeedPlotRow = DeedPlotRow(
            khataNumber = obj.optString("khataNumber", "").trim(),
            khesraNumber = obj.optString("khesraNumber", "").trim(),
            transactedAreaAcre = obj.optString("transactedAreaAcre", "").trim(),
            transactedAreaDecimal = obj.optString("transactedAreaDecimal", "").trim(),
            boundaryNorth = obj.optString("boundaryNorth", "").trim(),
            boundarySouth = obj.optString("boundarySouth", "").trim(),
            boundaryEast = obj.optString("boundaryEast", "").trim(),
            boundaryWest = obj.optString("boundaryWest", "").trim()
        )
    }
}

object DeedPlotCodec {
    private const val MAX_JSON_LENGTH = 16000
    private const val MAX_ROWS = 40

    fun parse(json: String): List<DeedPlotRow> {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) return emptyList()
        return try {
            val arr = JSONArray(trimmed)
            buildList {
                for (i in 0 until arr.length().coerceAtMost(MAX_ROWS)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val row = DeedPlotRow.fromJsonObject(obj)
                    if (row.hasAnyValue()) add(row)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun toJsonArray(rows: List<DeedPlotRow>): JSONArray = JSONArray().apply {
        rows.filter { it.hasAnyValue() }.take(MAX_ROWS).forEach { put(it.toJsonObject()) }
    }

    fun encode(rows: List<DeedPlotRow>): String {
        val nonEmpty = rows.filter { it.hasAnyValue() }.take(MAX_ROWS)
        if (nonEmpty.isEmpty()) return ""
        val encoded = toJsonArray(nonEmpty).toString()
        if (encoded.length <= MAX_JSON_LENGTH) return encoded
        // Gracefully keep as many complete rows as fit inside Firestore's 16000-char limit
        val trimmedArr = JSONArray()
        for (row in nonEmpty) {
            val candidate = JSONArray(trimmedArr.toString()).apply { put(row.toJsonObject()) }.toString()
            if (candidate.length > MAX_JSON_LENGTH) break
            trimmedArr.put(row.toJsonObject())
        }
        return if (trimmedArr.length() == 0) "" else trimmedArr.toString()
    }
}

@Keep
data class DeedParty(
    val role: String = "BUYER",
    val name: String = "",
    val fatherOrSpouse: String = "",
    val relation: String = "",
    val pan: String = "",
    val mobile: String = "",
    val email: String = "",
    val address: String = ""
) {
    fun normalizedRole(): String =
        if (role.trim().uppercase() == "SELLER") "SELLER" else "BUYER"

    fun hasAnyValue(): Boolean = listOf(
        name, fatherOrSpouse, relation, pan, mobile, email, address
    ).any { it.isNotBlank() }

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("role", normalizedRole())
        put("name", name.trim().take(200))
        put("fatherOrSpouse", fatherOrSpouse.trim().take(200))
        put("relation", relation.trim().take(40))
        put("pan", pan.trim().take(40))
        put("mobile", mobile.trim().take(20))
        put("email", email.trim().take(120))
        put("address", address.trim().take(600))
    }

    companion object {
        fun fromJsonObject(obj: JSONObject, defaultRole: String = "BUYER"): DeedParty = DeedParty(
            role = obj.optString("role", defaultRole).trim().uppercase()
                .let { if (it == "SELLER") "SELLER" else "BUYER" },
            name = obj.optString("name", "").trim(),
            fatherOrSpouse = obj.optString("fatherOrSpouse", "").trim(),
            relation = obj.optString("relation", "").trim(),
            pan = obj.optString("pan", "").trim(),
            mobile = obj.optString("mobile", "").trim(),
            email = obj.optString("email", "").trim(),
            address = obj.optString("address", "").trim()
        )
    }
}

object DeedPartyCodec {
    private const val MAX_JSON_LENGTH = 16000
    private const val MAX_PARTIES = 20

    fun parse(json: String): List<DeedParty> {
        val trimmed = json.trim()
        if (trimmed.isEmpty()) return emptyList()
        return try {
            val arr = JSONArray(trimmed)
            buildList {
                for (i in 0 until arr.length().coerceAtMost(MAX_PARTIES)) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val party = DeedParty.fromJsonObject(obj)
                    if (party.hasAnyValue()) add(party)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun encode(parties: List<DeedParty>): String {
        val nonEmpty = parties.filter { it.hasAnyValue() }.take(MAX_PARTIES)
        if (nonEmpty.isEmpty()) return ""
        val encoded = JSONArray().apply { nonEmpty.forEach { put(it.toJsonObject()) } }.toString()
        if (encoded.length <= MAX_JSON_LENGTH) return encoded
        val trimmedArr = JSONArray()
        for (party in nonEmpty) {
            val candidate = JSONArray(trimmedArr.toString()).apply { put(party.toJsonObject()) }.toString()
            if (candidate.length > MAX_JSON_LENGTH) break
            trimmedArr.put(party.toJsonObject())
        }
        return if (trimmedArr.length() == 0) "" else trimmedArr.toString()
    }
}

enum class DeedType(val label: String, val shortLabel: String) {
    SALE_DEED("Sale Deed", "Sale"),
    GIFT_DEED("Gift Deed", "Gift"),
    LEASE_DEED("Lease Deed", "Lease"),
    MORTGAGE_DEED("Mortgage Deed", "Mortgage"),
    POWER_OF_ATTORNEY("Power of Attorney", "POA"),
    PARTITION_DEED("Partition Deed", "Partition"),
    WILL_DEED("Will Deed", "Will"),
    OTHER("Other Deed", "Other");

    companion object {
        fun fromRaw(raw: String?): DeedType {
            val normalized = raw?.trim()?.uppercase()?.replace(' ', '_') ?: return OTHER
            return entries.firstOrNull { it.name == normalized }
                ?: when {
                    "SALE" in normalized || "CONVEYANCE" in normalized || "बैनामा" in raw || "विक्रय" in raw -> SALE_DEED
                    "GIFT" in normalized || "दान" in raw -> GIFT_DEED
                    "LEASE" in normalized || "RENT" in normalized || "पट्टा" in raw -> LEASE_DEED
                    "MORTGAGE" in normalized || "बंधक" in raw -> MORTGAGE_DEED
                    "POWER" in normalized || "ATTORNEY" in normalized || "POA" in normalized || "मुख्तारनामा" in raw -> POWER_OF_ATTORNEY
                    "PARTITION" in normalized || "बंटवारा" in raw -> PARTITION_DEED
                    "WILL" in normalized || "वसीयत" in raw -> WILL_DEED
                    else -> OTHER
                }
        }
    }
}

enum class DeedFieldCategory(val label: String) {
    REGISTRATION("Registration Details"),
    PARTIES("Seller & Buyer Details"),
    PROPERTY("Property & Land Details"),
    FINANCIALS("Valuation & Stamp Duty"),
    WITNESSES("Witnesses & Boundaries")
}

data class DeedFieldMeta(
    val key: String,
    val label: String,
    val category: DeedFieldCategory,
    val maxLen: Int,
    val aliases: List<String>,
    val isMultiline: Boolean = false
)

object DeedFieldCatalog {
    val fields: List<DeedFieldMeta> = listOf(
        DeedFieldMeta(
            "registrationNumber", "Registration / Deed No.", DeedFieldCategory.REGISTRATION, 120,
            listOf("registration number", "reg no", "reg_no", "deed number", "deed no", "document number", "doc no", "doc_number", "instrument no", "registry number", "रजिस्ट्री संख्या", "दस्तावेज़ संख्या", "लेख संख्या")
        ),
        DeedFieldMeta(
            "registrationDate", "Registration Date", DeedFieldCategory.REGISTRATION, 60,
            listOf("registration date", "reg date", "reg_date", "date of registration", "registry date", "पंजीकरण तिथि", "रजिस्ट्री दिनांक")
        ),
        DeedFieldMeta(
            "executionDate", "Execution Date", DeedFieldCategory.REGISTRATION, 60,
            listOf("execution date", "exec date", "deed date", "date of execution", "निष्पादन तिथि")
        ),
        DeedFieldMeta(
            "subRegistrarOffice", "Sub-Registrar Office (SRO)", DeedFieldCategory.REGISTRATION, 200,
            listOf("sub registrar", "sro", "sub_registrar", "office", "registration office", "उप निबंधक", "निबंधक कार्यालय")
        ),
        DeedFieldMeta(
            "bookNumber", "Book No.", DeedFieldCategory.REGISTRATION, 60,
            listOf("book number", "book no", "book_no", "bahi", "बही संख्या")
        ),
        DeedFieldMeta(
            "volumeNumber", "Volume / Jild No.", DeedFieldCategory.REGISTRATION, 60,
            listOf("volume number", "volume no", "vol no", "jild", "जिल्द संख्या")
        ),
        DeedFieldMeta(
            "pageNumber", "Page / Serial No.", DeedFieldCategory.REGISTRATION, 60,
            listOf("page number", "page no", "page", "serial no", "पृष्ठ संख्या")
        ),
        DeedFieldMeta(
            "sellerName", "Seller / Vendor Name", DeedFieldCategory.PARTIES, 200,
            listOf("seller name", "seller", "vendor", "vendor name", "executant", "first party", "transferor", "donor", "विक्रेता", "प्रथम पक्ष", "बेचने वाला")
        ),
        DeedFieldMeta(
            "sellerFatherOrSpouse", "Seller Father / Spouse", DeedFieldCategory.PARTIES, 200,
            listOf("seller father", "vendor father", "executant father", "seller spouse", "seller guardian", "विक्रेता के पिता", "विक्रेता पति")
        ),
        DeedFieldMeta(
            "sellerPan", "Seller PAN", DeedFieldCategory.PARTIES, 40,
            listOf("seller pan", "vendor pan", "executant pan", "first party pan", "विक्रेता पैन")
        ),
        DeedFieldMeta(
            "sellerAddress", "Seller Address", DeedFieldCategory.PARTIES, 600,
            listOf("seller address", "vendor address", "executant address", "first party address", "विक्रेता पता"),
            isMultiline = true
        ),
        DeedFieldMeta(
            "buyerName", "Buyer / Vendee Name", DeedFieldCategory.PARTIES, 200,
            listOf("buyer name", "buyer", "purchaser", "vendee", "claimant", "second party", "transferee", "applicant name", "donee", "क्रेता", "खरीदार", "द्वितीय पक्ष")
        ),
        DeedFieldMeta(
            "buyerFatherOrSpouse", "Buyer Father / Husband Name", DeedFieldCategory.PARTIES, 200,
            listOf("buyer father", "purchaser father", "vendee father", "claimant father", "father name", "husband name", "represented name", "guardian name", "enter father", "आवेदक के पिता", "क्रेता के पिता", "पिता/पति का नाम", "पिता का नाम")
        ),
        DeedFieldMeta(
            "buyerRelation", "Buyer Relation (S/O, W/O, D/O)", DeedFieldCategory.PARTIES, 40,
            listOf("relation", "select relation", "relationship", "संबंध", "पिता/पति के बीच के संबंध")
        ),
        DeedFieldMeta(
            "buyerMobile", "Applicant / Buyer Mobile", DeedFieldCategory.PARTIES, 20,
            listOf("mobile", "mobile number", "phone", "contact no", "मोबाइल नंबर", "मोबाइल")
        ),
        DeedFieldMeta(
            "buyerEmail", "Applicant / Buyer Email", DeedFieldCategory.PARTIES, 120,
            listOf("email", "email id", "e-mail", "ईमेल")
        ),
        DeedFieldMeta(
            "buyerPan", "Buyer PAN", DeedFieldCategory.PARTIES, 40,
            listOf("buyer pan", "purchaser pan", "vendee pan", "claimant pan", "pan number", "pan_no", "pan", "पैन नंबर")
        ),
        DeedFieldMeta(
            "buyerAddress", "Buyer / Present Address", DeedFieldCategory.PARTIES, 600,
            listOf("buyer address", "purchaser address", "vendee address", "claimant address", "applicant address", "present address", "permanent address", "please enter your address", "mailing address", "क्रेता पता", "पता लिखें", "वर्तमान पता", "स्थायी पता"),
            isMultiline = true
        ),
        DeedFieldMeta(
            "propertyType", "Property Type", DeedFieldCategory.PROPERTY, 120,
            listOf("property type", "prop type", "land type", "category", "property category", "संपत्ति प्रकार", "भूमि प्रकार")
        ),
        DeedFieldMeta(
            "plotOrSurveyNumber", "Plot / Survey / Khasra No.", DeedFieldCategory.PROPERTY, 160,
            listOf("plot number", "plot no", "survey number", "survey no", "khasra", "khasra no", "cts no", "gat no", "dag no", "holding no", "खेसरा", "खसरा संख्या", "प्लॉट संख्या", "सर्वे नंबर")
        ),
        DeedFieldMeta(
            "khataOrGataNumber", "Khata / Gata / Khatauni No.", DeedFieldCategory.PROPERTY, 160,
            listOf("khata", "khata no", "khatauni", "gata", "gata no", "khewat", "jamabandi", "खाता संख्या", "खाता", "खतौनी", "गाटा संख्या")
        ),
        DeedFieldMeta(
            "areaSqFtOrSqM", "Property Area / Rakba", DeedFieldCategory.PROPERTY, 120,
            listOf("area", "total area", "built up area", "plot area", "land area", "rakba", "deed area", "sq ft", "sq m", "sqft", "sqm", "decimal", "acre", "रकबा", "क्षेत्रफल")
        ),
        DeedFieldMeta(
            "propertyAddress", "Property Address", DeedFieldCategory.PROPERTY, 700,
            listOf("property address", "site address", "location", "premises address", "address of property", "संपत्ति का पता"),
            isMultiline = true
        ),
        DeedFieldMeta(
            "wardOrVillage", "Village / Town / Mauza", DeedFieldCategory.PROPERTY, 160,
            listOf("village", "village/town", "town name", "mauza", "ward", "mohalla", "locality", "revenue village", "gram", "please enter your village", "गाँव/शहर का नाम", "गांव/शहर", "ग्राम", "मौजा", "वार्ड", "मोहल्ला")
        ),
        DeedFieldMeta(
            "tehsilOrTaluka", "Circle / Anchal / Tehsil", DeedFieldCategory.PROPERTY, 160,
            listOf("tehsil", "taluka", "taluk", "block", "circle", "anchal", "mandal", "sub division", "तहसील", "तालुका", "अंचल")
        ),
        DeedFieldMeta(
            "district", "District", DeedFieldCategory.PROPERTY, 120,
            listOf("district", "district name", "dist", "zilla", "jila", "please enter your district", "जिला का नाम लिखें", "जिला")
        ),
        DeedFieldMeta(
            "state", "State", DeedFieldCategory.PROPERTY, 120,
            listOf("state", "state name", "province", "please enter your state", "राज्य का नाम लिखें", "राज्य")
        ),
        DeedFieldMeta(
            "pinCode", "PIN Code", DeedFieldCategory.PROPERTY, 20,
            listOf("pin code", "area pin code", "pincode", "pin", "postal code", "zip", "please enter your area pin", "पिन कोड लिखें", "पिन कोड")
        ),
        DeedFieldMeta(
            "considerationAmount", "Consideration Amount (₹)", DeedFieldCategory.FINANCIALS, 80,
            listOf("consideration", "sale amount", "consideration amount", "transaction value", "total price", "amount", "price", "विक्रय मूल्य", "प्रतिफल राशि", "मूल्य", "राशि")
        ),
        DeedFieldMeta(
            "marketValue", "Circle / Market Value (₹)", DeedFieldCategory.FINANCIALS, 80,
            listOf("market value", "circle rate", "guideline value", "ready reckoner", "valuation", "बाजार मूल्य", "सर्किल रेट")
        ),
        DeedFieldMeta(
            "stampDutyAmount", "Stamp Duty Paid (₹)", DeedFieldCategory.FINANCIALS, 80,
            listOf("stamp duty", "stamp amount", "e-stamp", "duty paid", "स्टाम्प शुल्क", "मुद्रांक शुल्क")
        ),
        DeedFieldMeta(
            "registrationFeeAmount", "Registration Fee (₹)", DeedFieldCategory.FINANCIALS, 80,
            listOf("registration fee", "reg fee", "fee paid", "निबंधन शुल्क", "पंजीकरण शुल्क")
        ),
        DeedFieldMeta(
            "witness1Name", "Witness 1 Name", DeedFieldCategory.WITNESSES, 200,
            listOf("witness 1", "witness one", "first witness", "witness1", "गवाह 1")
        ),
        DeedFieldMeta(
            "witness2Name", "Witness 2 Name", DeedFieldCategory.WITNESSES, 200,
            listOf("witness 2", "witness two", "second witness", "witness2", "गवाह 2")
        ),
        DeedFieldMeta(
            "boundaries", "Boundaries (Chauhaddi)", DeedFieldCategory.WITNESSES, 600,
            listOf("boundaries", "boundary", "chauhaddi", "four boundaries", "east west north south", "चौहद्दी", "सीमाएं"),
            isMultiline = true
        )
    )

    val byKey: Map<String, DeedFieldMeta> = fields.associateBy { it.key }
}

@Keep
@IgnoreExtraProperties
data class RegisteredDeed(
    @DocumentId val id: String = "",
    val title: String = "",
    val deedType: String = DeedType.SALE_DEED.name,
    val registrationNumber: String = "",
    val registrationDate: String = "",
    val executionDate: String = "",
    val bookNumber: String = "",
    val volumeNumber: String = "",
    val pageNumber: String = "",
    val sellerName: String = "",
    val sellerFatherOrSpouse: String = "",
    val sellerRelation: String = "",
    val sellerAddress: String = "",
    val sellerPan: String = "",
    val buyerName: String = "",
    val buyerFatherOrSpouse: String = "",
    val buyerRelation: String = "",
    val buyerMobile: String = "",
    val buyerEmail: String = "",
    val buyerAddress: String = "",
    val buyerPan: String = "",
    val propertyType: String = "",
    val propertyAddress: String = "",
    val plotOrSurveyNumber: String = "",
    val khataOrGataNumber: String = "",
    val areaSqFtOrSqM: String = "",
    val wardOrVillage: String = "",
    val tehsilOrTaluka: String = "",
    val district: String = "",
    val state: String = "",
    val pinCode: String = "",
    val considerationAmount: String = "",
    val marketValue: String = "",
    val stampDutyAmount: String = "",
    val registrationFeeAmount: String = "",
    val subRegistrarOffice: String = "",
    val witness1Name: String = "",
    val witness2Name: String = "",
    val boundaries: String = "",
    val plotDetailsJson: String = "",
    val partiesJson: String = "",
    val confidenceNotes: String = "",
    val sourceFileName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedType: DeedType
        get() = DeedType.fromRaw(deedType)

    fun parsedPlotRows(): List<DeedPlotRow> = DeedPlotCodec.parse(plotDetailsJson)

    fun withPlotRows(rows: List<DeedPlotRow>): RegisteredDeed =
        copy(plotDetailsJson = DeedPlotCodec.encode(rows))

    fun parsedBuyers(): List<DeedParty> {
        val stored = DeedPartyCodec.parse(partiesJson).filter { it.normalizedRole() == "BUYER" }
        if (stored.isNotEmpty()) return stored
        val legacy = DeedParty(
            role = "BUYER",
            name = buyerName,
            fatherOrSpouse = buyerFatherOrSpouse,
            relation = buyerRelation,
            pan = buyerPan,
            mobile = buyerMobile,
            email = buyerEmail,
            address = buyerAddress
        )
        return if (legacy.hasAnyValue()) listOf(legacy) else emptyList()
    }

    fun parsedSellers(): List<DeedParty> {
        val stored = DeedPartyCodec.parse(partiesJson).filter { it.normalizedRole() == "SELLER" }
        if (stored.isNotEmpty()) return stored
        val legacy = DeedParty(
            role = "SELLER",
            name = sellerName,
            fatherOrSpouse = sellerFatherOrSpouse,
            relation = sellerRelation,
            pan = sellerPan,
            address = sellerAddress
        )
        return if (legacy.hasAnyValue()) listOf(legacy) else emptyList()
    }

    fun withParties(buyers: List<DeedParty>, sellers: List<DeedParty>): RegisteredDeed {
        val cleanBuyers = buyers.map { it.copy(role = "BUYER") }
        val cleanSellers = sellers.map { it.copy(role = "SELLER") }
        val firstBuyer = cleanBuyers.firstOrNull { it.hasAnyValue() }
        val firstSeller = cleanSellers.firstOrNull { it.hasAnyValue() }
        return copy(
            buyerName = firstBuyer?.name ?: "",
            buyerFatherOrSpouse = firstBuyer?.fatherOrSpouse ?: "",
            buyerRelation = firstBuyer?.relation ?: "",
            buyerPan = firstBuyer?.pan ?: "",
            buyerMobile = firstBuyer?.mobile ?: "",
            buyerEmail = firstBuyer?.email ?: "",
            buyerAddress = firstBuyer?.address ?: "",
            sellerName = firstSeller?.name ?: "",
            sellerFatherOrSpouse = firstSeller?.fatherOrSpouse ?: "",
            sellerRelation = firstSeller?.relation ?: "",
            sellerPan = firstSeller?.pan ?: "",
            sellerAddress = firstSeller?.address ?: "",
            partiesJson = DeedPartyCodec.encode(cleanBuyers + cleanSellers)
        )
    }

    fun fieldValue(key: String): String = when (key) {
        "deedType" -> parsedType.label
        "title" -> title
        "registrationNumber" -> registrationNumber
        "registrationDate" -> registrationDate
        "executionDate" -> executionDate
        "bookNumber" -> bookNumber
        "volumeNumber" -> volumeNumber
        "pageNumber" -> pageNumber
        "sellerName" -> sellerName
        "sellerFatherOrSpouse" -> sellerFatherOrSpouse
        "sellerRelation" -> sellerRelation
        "sellerAddress" -> sellerAddress
        "sellerPan" -> sellerPan
        "buyerName" -> buyerName
        "buyerFatherOrSpouse" -> buyerFatherOrSpouse
        "buyerRelation" -> buyerRelation
        "buyerMobile" -> buyerMobile
        "buyerEmail" -> buyerEmail
        "buyerAddress" -> buyerAddress
        "buyerPan" -> buyerPan
        "propertyType" -> propertyType
        "propertyAddress" -> propertyAddress
        "plotOrSurveyNumber" -> plotOrSurveyNumber
        "khataOrGataNumber" -> khataOrGataNumber
        "areaSqFtOrSqM" -> areaSqFtOrSqM
        "wardOrVillage" -> wardOrVillage
        "tehsilOrTaluka" -> tehsilOrTaluka
        "district" -> district
        "state" -> state
        "pinCode" -> pinCode
        "considerationAmount" -> considerationAmount
        "marketValue" -> marketValue
        "stampDutyAmount" -> stampDutyAmount
        "registrationFeeAmount" -> registrationFeeAmount
        "subRegistrarOffice" -> subRegistrarOffice
        "witness1Name" -> witness1Name
        "witness2Name" -> witness2Name
        "boundaries" -> boundaries
        else -> ""
    }

    fun withFieldValue(key: String, value: String): RegisteredDeed = when (key) {
        "title" -> copy(title = value)
        "deedType" -> copy(deedType = DeedType.fromRaw(value).name)
        "registrationNumber" -> copy(registrationNumber = value)
        "registrationDate" -> copy(registrationDate = value)
        "executionDate" -> copy(executionDate = value)
        "bookNumber" -> copy(bookNumber = value)
        "volumeNumber" -> copy(volumeNumber = value)
        "pageNumber" -> copy(pageNumber = value)
        "sellerName" -> copy(sellerName = value)
        "sellerFatherOrSpouse" -> copy(sellerFatherOrSpouse = value)
        "sellerRelation" -> copy(sellerRelation = value)
        "sellerAddress" -> copy(sellerAddress = value)
        "sellerPan" -> copy(sellerPan = value)
        "buyerName" -> copy(buyerName = value)
        "buyerFatherOrSpouse" -> copy(buyerFatherOrSpouse = value)
        "buyerRelation" -> copy(buyerRelation = value)
        "buyerMobile" -> copy(buyerMobile = value)
        "buyerEmail" -> copy(buyerEmail = value)
        "buyerAddress" -> copy(buyerAddress = value)
        "buyerPan" -> copy(buyerPan = value)
        "propertyType" -> copy(propertyType = value)
        "propertyAddress" -> copy(propertyAddress = value)
        "plotOrSurveyNumber" -> copy(plotOrSurveyNumber = value)
        "khataOrGataNumber" -> copy(khataOrGataNumber = value)
        "areaSqFtOrSqM" -> copy(areaSqFtOrSqM = value)
        "wardOrVillage" -> copy(wardOrVillage = value)
        "tehsilOrTaluka" -> copy(tehsilOrTaluka = value)
        "district" -> copy(district = value)
        "state" -> copy(state = value)
        "pinCode" -> copy(pinCode = value)
        "considerationAmount" -> copy(considerationAmount = value)
        "marketValue" -> copy(marketValue = value)
        "stampDutyAmount" -> copy(stampDutyAmount = value)
        "registrationFeeAmount" -> copy(registrationFeeAmount = value)
        "subRegistrarOffice" -> copy(subRegistrarOffice = value)
        "witness1Name" -> copy(witness1Name = value)
        "witness2Name" -> copy(witness2Name = value)
        "boundaries" -> copy(boundaries = value)
        else -> this
    }

    fun populatedFieldCount(): Int =
        DeedFieldCatalog.fields.count { fieldValue(it.key).isNotBlank() }

    fun toNonEmptyFieldMap(): Map<String, String> = buildMap {
        put("deedType", parsedType.label)
        for (meta in DeedFieldCatalog.fields) {
            val v = fieldValue(meta.key).trim()
            if (v.isNotEmpty()) put(meta.key, v)
        }
    }

    fun toCreateMap(): Map<String, Any> = buildBasePayload(includeCreatedAt = true)

    fun toUpdateMap(): Map<String, Any> = buildBasePayload(includeCreatedAt = false)

    private fun buildBasePayload(includeCreatedAt: Boolean): Map<String, Any> {
        val safeTitle = title.trim().ifBlank {
            listOfNotNull(
                parsedType.shortLabel.takeIf { it.isNotBlank() },
                plotOrSurveyNumber.trim().takeIf { it.isNotBlank() }?.let { "Plot $it" },
                buyerName.trim().takeIf { it.isNotBlank() }
            ).joinToString(" • ").ifBlank { parsedType.label }
        }.take(140)

        val map = mutableMapOf<String, Any>(
            "title" to safeTitle,
            "deedType" to parsedType.name,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }

        fun putBounded(key: String, raw: String, maxLen: Int) {
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                map[key] = trimmed.take(maxLen)
            }
        }

        for (meta in DeedFieldCatalog.fields) {
            putBounded(meta.key, fieldValue(meta.key), meta.maxLen)
        }
        putBounded("plotDetailsJson", plotDetailsJson, 16000)
        putBounded("partiesJson", partiesJson, 16000)
        putBounded("confidenceNotes", confidenceNotes, 800)
        putBounded("sourceFileName", sourceFileName, 240)
        return map
    }
}

@Keep
@IgnoreExtraProperties
data class PortalTemplate(
    @DocumentId val id: String = "",
    val name: String = "",
    val url: String = "",
    val domain: String = "",
    val notes: String = "",
    val mappings: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = buildPayload(includeCreatedAt = true)
    fun toUpdateMap(): Map<String, Any> = buildPayload(includeCreatedAt = false)

    private fun buildPayload(includeCreatedAt: Boolean): Map<String, Any> {
        val cleanUrl = url.trim().take(500)
        val cleanMappings = mappings.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .take(40)
            .associate { it.key.trim().take(80) to it.value.trim().take(200) }
        val map = mutableMapOf<String, Any>(
            "name" to name.trim().take(120),
            "url" to cleanUrl,
            "domain" to domain.trim().lowercase().take(253),
            "mappings" to cleanMappings,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        val cleanNotes = notes.trim()
        if (cleanNotes.isNotEmpty()) {
            map["notes"] = cleanNotes.take(500)
        }
        return map
    }
}

data class AutoFillResult(
    val filledCount: Int,
    val totalFields: Int,
    val matchedLabels: List<String>,
    val error: String? = null
)

data class PresetPortal(
    val name: String,
    val subtitle: String,
    val url: String,
    val isDemo: Boolean = false
)

object PortalPresets {
    const val DEMO_URL = "https://demo.deedfill.app/"
    const val BIHAR_BHUMI_URL = "https://biharbhumi.bihar.gov.in/Biharbhumi/"

    val items = listOf(
        PresetPortal(
            name = "Bihar Bhumi (Live)",
            subtitle = "biharbhumi.bihar.gov.in • Online Mutation",
            url = BIHAR_BHUMI_URL
        ),
        PresetPortal(
            name = "Bihar Bhumi Demo",
            subtitle = "Test all 5 Mutation tabs offline",
            url = DEMO_URL,
            isDemo = true
        ),
        PresetPortal(
            name = "IGR Maharashtra",
            subtitle = "igrmaharashtra.gov.in",
            url = "https://igrmaharashtra.gov.in/"
        ),
        PresetPortal(
            name = "IGRS UP",
            subtitle = "igrsup.gov.in",
            url = "https://igrsup.gov.in/"
        ),
        PresetPortal(
            name = "Kaveri 2.0",
            subtitle = "kaveri.karnataka.gov.in",
            url = "https://kaveri.karnataka.gov.in/"
        ),
        PresetPortal(
            name = "NGDRS Portal",
            subtitle = "ngdrs.gov.in",
            url = "https://ngdrs.gov.in/"
        )
    )
}
