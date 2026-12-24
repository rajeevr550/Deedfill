package com.example.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.RegisteredDeed
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.EmeraldSuccessContainer
import org.json.JSONArray
import org.json.JSONObject

const val READ_PORTAL_SNAPSHOT_JS = """
(function() {
  try {
    var out = [];
    function scanWin(win) {
      try {
        var doc = win.document;
        if (!doc) return;
        var inputs = doc.querySelectorAll('input[type="text"], input:not([type]), input[type="email"], input[type="tel"], textarea, select');
        for (var i = 0; i < inputs.length; i++) {
          var el = inputs[i];
          if (el.offsetParent === null) continue;
          var val = '';
          if (el.tagName === 'SELECT') {
            var opt = el.options[el.selectedIndex];
            val = opt ? (opt.text || opt.value || '') : '';
            if (val.toLowerCase().indexOf('select') !== -1) val = '';
          } else {
            val = el.value || '';
          }
          val = val.trim();
          if (!val) continue;
          var lbl = '';
          if (el.id) {
            var l = doc.querySelector('label[for="' + el.id + '"]');
            if (l) lbl = l.textContent || '';
          }
          if (!lbl && el.closest && el.closest('tr, td, div')) {
            lbl = (el.placeholder || '') + ' ' + (el.name || '') + ' ' + (el.id || '');
          }
          var key = (lbl + ' ' + (el.id || '') + ' ' + (el.name || '') + ' ' + (el.placeholder || '')).toLowerCase().replace(/\s+/g, ' ').trim();
          out.push({ k: key.slice(0, 140), v: val.slice(0, 220) });
        }
        var frames = doc.querySelectorAll('iframe, frame');
        for (var f = 0; f < frames.length; f++) {
          try { if (frames[f].contentWindow) scanWin(frames[f].contentWindow); } catch (e) {}
        }
      } catch (e) {}
    }
    scanWin(window);
    return JSON.stringify(out.slice(0, 120));
  } catch (e) {
    return '[]';
  }
})();
"""

enum class VerifyStatus { MATCH, MISMATCH, MISSING_PORTAL }

data class VerifyRow(
    val label: String,
    val deedValue: String,
    val portalValue: String,
    val status: VerifyStatus
)

fun buildVerifyRows(deed: RegisteredDeed, rawSnapshotJson: String?): List<VerifyRow> {
    val entries = mutableListOf<Pair<String, String>>()
    try {
        val cleaned = rawSnapshotJson?.trim().orEmpty()
        val jsonStr = if (cleaned.startsWith("\"") && cleaned.endsWith("\"")) {
            JSONObject("{\"v\":$cleaned}").getString("v")
        } else {
            cleaned
        }
        val arr = JSONArray(jsonStr)
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            entries.add(obj.optString("k", "") to obj.optString("v", ""))
        }
    } catch (_: Exception) {
    }

    fun norm(s: String): String =
        s.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

    fun findBest(aliases: List<String>, deedVal: String): String {
        val normDeed = norm(deedVal)
        val candidates = entries.filter { (k, _) -> aliases.any { a -> k.contains(a) } }.map { it.second }
        if (candidates.isEmpty()) return ""
        return candidates.firstOrNull { norm(it) == normDeed || norm(it).contains(normDeed) || normDeed.contains(norm(it)) }
            ?: candidates.first()
    }

    val plots = deed.parsedPlotRows()
    val totalAcre = plots.mapNotNull { it.transactedAreaAcre.toDoubleOrNull() }.sum()
    val totalDec = plots.mapNotNull { it.transactedAreaDecimal.toDoubleOrNull() }.sum()
    val totalRakbaSummary = if (plots.isNotEmpty()) {
        "${"%.3f".format(totalAcre).trimEnd('0').trimEnd('.')} Acre, ${"%.3f".format(totalDec).trimEnd('0').trimEnd('.')} Decimal (${plots.size} plot)"
    } else deed.areaSqFtOrSqM

    val checks = listOf(
        Triple("Applicant / Buyer Name", deed.buyerName, listOf("applicant", "buyer", "आवेदक", "क्रेता")),
        Triple("Father / Husband Name", deed.buyerFatherOrSpouse, listOf("father", "husband", "guardian", "पिता")),
        Triple("Relation", deed.buyerRelation, listOf("relation", "संबंध")),
        Triple("Seller Name", deed.sellerName, listOf("seller", "vendor", "विक्रेता", "बिक्रेता")),
        Triple("Village / Mauza", deed.wardOrVillage, listOf("village", "mauza", "मौजा", "गाँव")),
        Triple("Circle / Anchal", deed.tehsilOrTaluka, listOf("circle", "anchal", "tehsil", "अंचल")),
        Triple("District", deed.district, listOf("district", "जिला")),
        Triple("PIN Code", deed.pinCode, listOf("pin", "पिन")),
        Triple("Buyer Address", deed.buyerAddress, listOf("address", "पता")),
        Triple("Khata No.", deed.khataOrGataNumber, listOf("khata", "खाता")),
        Triple("Khesra / Plot No.", deed.plotOrSurveyNumber, listOf("khesra", "khasra", "plot", "खेसरा", "प्लाट")),
        Triple("Total Transacted Area", totalRakbaSummary, listOf("area", "rakba", "transacted", "रकबा", "एकड़", "डिसमील")),
        Triple("Deed / Reg. No.", deed.registrationNumber, listOf("deed", "regno", "registration", "दस्तावेज़")),
        Triple("Registration Date", deed.registrationDate, listOf("date", "तिथि")),
        Triple("Sub-Registrar Office", deed.subRegistrarOffice, listOf("registrar", "sro", "office"))
    )

    return checks.mapNotNull { (label, deedVal, aliases) ->
        if (deedVal.isBlank()) return@mapNotNull null
        val portalVal = findBest(aliases, deedVal)
        val status = when {
            portalVal.isBlank() -> VerifyStatus.MISSING_PORTAL
            norm(portalVal) == norm(deedVal) || norm(portalVal).contains(norm(deedVal)) || norm(deedVal).contains(norm(portalVal)) -> VerifyStatus.MATCH
            else -> VerifyStatus.MISMATCH
        }
        VerifyRow(label, deedVal, portalVal, status)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VerifyChecklistSheet(
    deed: RegisteredDeed,
    rows: List<VerifyRow>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val manualChecks = remember {
        mutableStateMapOf(
            "pdf" to false,
            "chauhaddi" to false,
            "contact" to false,
            "declaration" to false
        )
    }
    val matchedCount = rows.count { it.status == VerifyStatus.MATCH }
    val mismatchCount = rows.count { it.status == VerifyStatus.MISMATCH }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Pre-Submit Verify Checklist",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Text(
                text = "Matched: $matchedCount • Mismatch: $mismatchCount • Total Checked: ${rows.size}. Tap any Deed value to copy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(rows, key = { it.label }) { row ->
                    val bg = when (row.status) {
                        VerifyStatus.MATCH -> EmeraldSuccessContainer
                        VerifyStatus.MISMATCH -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                        VerifyStatus.MISSING_PORTAL -> MaterialTheme.colorScheme.surfaceContainerLow
                    }
                    val fg = when (row.status) {
                        VerifyStatus.MATCH -> EmeraldSuccess
                        VerifyStatus.MISMATCH -> MaterialTheme.colorScheme.error
                        VerifyStatus.MISSING_PORTAL -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val icon = when (row.status) {
                        VerifyStatus.MATCH -> Icons.Filled.CheckCircle
                        VerifyStatus.MISMATCH -> Icons.Filled.WarningAmber
                        VerifyStatus.MISSING_PORTAL -> Icons.Filled.RadioButtonUnchecked
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = bg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { copyToClipboard(context, row.label, row.deedValue) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = fg
                                )
                                Text(
                                    text = "Deed: ${row.deedValue}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (row.status == VerifyStatus.MISMATCH) {
                                    Text(
                                        text = "Portal: ${row.portalValue}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else if (row.status == VerifyStatus.MISSING_PORTAL) {
                                    Text(
                                        text = "Not visible on current tab (switch tab or copy)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy ${row.label}",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Filled.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text("Final Manual Checks", style = MaterialTheme.typography.titleSmall)
                            }
                            listOf(
                                "pdf" to "Deed & ID PDF uploaded (under 1–2 MB)",
                                "chauhaddi" to "Chauhaddi (N/S/E/W) verified for every plot",
                                "contact" to "Logged-in Email & Mobile number correct",
                                "declaration" to "All details match original registered deed"
                            ).forEach { (key, label) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { manualChecks[key] = !(manualChecks[key] ?: false) }
                                ) {
                                    Checkbox(
                                        checked = manualChecks[key] ?: false,
                                        onCheckedChange = { manualChecks[key] = it }
                                    )
                                    Text(label, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
