package org.umn.jalankita.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import org.umn.jalankita.model.Report

private fun Report.mapsUrl(): String =
    "https://www.google.com/maps/search/?api=1&query=${latitude.asCoordinate()},${longitude.asCoordinate()}"

/** Plain text, so it works in any chat app. The reporter's name is left out on purpose. */
fun Report.shareText(): String = listOfNotNull(
    "Laporan kerusakan jalan: ${category.label}",
    streetName?.takeIf { it.isNotBlank() }?.let { "Lokasi: $it" },
    description?.takeIf { it.isNotBlank() }?.let { "Keterangan: $it" },
    "Status: ${reportStatus.label}",
    "Dibuat: ${createdAt.asReportDateTime()}",
    "Peta: ${mapsUrl()}",
).joinToString("\n")

fun Context.share(report: Report) {
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, report.shareText())
    startActivity(Intent.createChooser(send, "Bagikan laporan"))
}

/** Any installed map app or, failing that, the browser. */
fun Context.openInMaps(report: Report) {
    val point = "${report.latitude.asCoordinate()},${report.longitude.asCoordinate()}"
    val label = Uri.encode(report.category.label)
    for (uri in listOf("geo:$point?q=$point($label)", report.mapsUrl())) {
        try {
            return startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
        } catch (_: ActivityNotFoundException) {
            // Try the next one.
        }
    }
    Toast.makeText(this, "Tidak ada aplikasi peta di perangkat ini.", Toast.LENGTH_LONG).show()
}
