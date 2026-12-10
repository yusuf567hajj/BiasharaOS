package com.example.core

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.model.Business
import com.example.data.model.Sale
import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object BiasharaFormatters {

    fun currencyPrefix(currency: String): String = when (currency.uppercase(Locale.US)) {
        "KES" -> "KSh"
        "UGX" -> "UGX"
        "TZS" -> "TZS"
        "RWF" -> "RWF"
        else -> currency
    }

    fun formatMoney(amount: Double, currency: String = "KES"): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
            maximumFractionDigits = 2
        }
        return "${currencyPrefix(currency)} ${nf.format(amount)}"
    }

    fun formatCompactMoney(amount: Double, currency: String = "KES"): String {
        val prefix = currencyPrefix(currency)
        return when {
            amount >= 1_000_000 -> "$prefix ${String.format(Locale.US, "%.1fM", amount / 1_000_000.0)}"
            amount >= 10_000 -> "$prefix ${String.format(Locale.US, "%.1fK", amount / 1_000.0)}"
            else -> formatMoney(amount, currency)
        }
    }

    fun formatTimestamp(ts: Timestamp?): String {
        val date = ts?.toDate() ?: Date()
        return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(date)
    }

    fun formatShortDate(ts: Timestamp?): String {
        val date = ts?.toDate() ?: Date()
        return SimpleDateFormat("dd MMM", Locale.getDefault()).format(date)
    }

    fun calculateTaxPortion(
        netAfterDiscount: Double,
        taxRatePercent: Double,
        taxInclusive: Boolean
    ): Pair<Double, Double> {
        if (taxRatePercent <= 0.0 || netAfterDiscount <= 0.0) {
            return 0.0 to round2(netAfterDiscount.coerceAtLeast(0.0))
        }
        return if (taxInclusive) {
            val tax = netAfterDiscount - (netAfterDiscount / (1.0 + taxRatePercent / 100.0))
            round2(tax) to round2(netAfterDiscount)
        } else {
            val tax = netAfterDiscount * (taxRatePercent / 100.0)
            round2(tax) to round2(netAfterDiscount + tax)
        }
    }

    fun round2(value: Double): Double = (value * 100.0).roundToLong() / 100.0

    fun isOnline(context: Context): Boolean {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (_: Exception) {
            true
        }
    }

    fun buildReceiptText(business: Business, sale: Sale): String {
        val cur = business.currency
        return buildString {
            appendLine("================================")
            appendLine("       ${business.name.uppercase(Locale.getDefault())}")
            if (!business.town.isNullOrBlank()) {
                appendLine("  ${business.town}${if (!business.county.isNullOrBlank()) ", ${business.county}" else ""}")
            }
            if (!business.phone.isNullOrBlank()) appendLine("  Tel: ${business.phone}")
            if (!business.mpesaPaybillOrTill.isNullOrBlank()) appendLine("  M-PESA: ${business.mpesaPaybillOrTill}")
            appendLine("--------------------------------")
            appendLine("Receipt: ${sale.receiptNumber}")
            appendLine("Date:    ${formatTimestamp(sale.createdAt)}")
            appendLine("Branch:  ${sale.branchName ?: "Main Branch"}")
            appendLine("Cashier: ${sale.cashierName}")
            if (!sale.customerName.isNullOrBlank()) appendLine("Customer:${sale.customerName}")
            appendLine("--------------------------------")
            appendLine("Items:   ${sale.itemsSummary}")
            appendLine("Subtotal: ${formatMoney(sale.subtotal, cur)}")
            if (sale.discountAmount > 0) appendLine("Discount: -${formatMoney(sale.discountAmount, cur)}")
            if (sale.taxAmount > 0) {
                val taxMode = if (business.taxInclusive) "incl." else "excl."
                appendLine("VAT (${business.taxRatePercent}% $taxMode): ${formatMoney(sale.taxAmount, cur)}")
            }
            appendLine("TOTAL:    ${formatMoney(sale.totalAmount, cur)}")
            appendLine("Paid:     ${formatMoney(sale.amountPaid, cur)} (${sale.paymentMethod})")
            if (!sale.paymentReference.isNullOrBlank()) appendLine("Ref:      ${sale.paymentReference}")
            if (sale.balanceDue > 0) appendLine("BAL DUE:  ${formatMoney(sale.balanceDue, cur)}")
            appendLine("Sync:     ${sale.syncStatus}")
            appendLine("--------------------------------")
            appendLine("Powered by BiasharaOS")
            appendLine("One Platform. Every Business.")
            appendLine("================================")
        }
    }

    fun shareText(context: Context, subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }

    fun buildSalesAndFinanceCsv(
        business: Business,
        sales: List<Sale>
    ): String {
        return buildString {
            appendLine("ReceiptNumber,Date,Branch,PaymentMethod,Reference,Customer,Items,Subtotal,Discount,Tax,Total,COGS,AmountPaid,BalanceDue,Status,SyncStatus")
            sales.forEach { s ->
                val safeItems = s.itemsSummary.replace("\"", "'")
                val safeCustomer = (s.customerName ?: "Walk-in").replace("\"", "'")
                appendLine(
                    "\"${s.receiptNumber}\",\"${formatTimestamp(s.createdAt)}\",\"${s.branchName ?: "Main"}\",\"${s.paymentMethod}\",\"${s.paymentReference.orEmpty()}\",\"$safeCustomer\",\"$safeItems\",${s.subtotal},${s.discountAmount},${s.taxAmount},${s.totalAmount},${s.cogsTotal},${s.amountPaid},${s.balanceDue},\"${s.status}\",\"${s.syncStatus}\""
                )
            }
        }
    }
}
