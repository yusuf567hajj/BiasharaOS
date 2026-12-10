package com.example.data.ai

import android.util.Log
import com.example.core.BiasharaFormatters
import com.example.data.model.Business
import com.example.data.model.Customer
import com.example.data.model.Expense
import com.example.data.model.FinancialSummary
import com.example.data.model.Product
import com.example.data.model.Sale
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "BiasharaAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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

data class AiInsightReport(
    val headline: String,
    val healthStatus: String,
    val recommendations: List<String>,
    val restockPriority: List<String>
)

class BiasharaAiService {

    private val systemPrompt = content {
        text(
            """
            You are Biashara AI, the embedded business intelligence assistant inside BiasharaOS for African businesses.
            STRICT GROUNDING & ACCOUNTING RULES:
            1. Use ONLY the verified business metrics and records provided in the prompt context.
            2. Always state the exact period being analyzed (e.g., Today, Last 7 Days, Last 30 Days, All Time).
            3. Explain your math clearly (Gross Profit = Net Sales - COGS; Net Operating Profit = Gross Profit - Operating Expenses; Credit sales are NOT cash received).
            4. NEVER invent transactions, fabricate revenue/profit numbers, or guess data from outside this business.
            5. If data is missing or zero, state that explicitly and suggest the concrete action inside BiasharaOS (e.g., record sales in POS, add opening stock).
            6. You are strictly read-only: NEVER claim to have issued a refund, changed prices, deleted records, or approved a loan. Tell the user human confirmation in the app is required.
            7. Keep responses practical, clear, and tailored to East African / Kenyan SMEs when currency is KES.
            """.trimIndent()
        )
    }

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val insightSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "One-sentence summary of business health"),
            "healthStatus" to Schema.enumeration(
                values = listOf("GROWING", "STEADY", "ATTENTION_NEEDED", "NEW_WORKSPACE"),
                description = "Overall status classification"
            ),
            "recommendations" to Schema.array(
                items = Schema.string(),
                description = "Up to 3 practical action recommendations grounded in the numbers"
            ),
            "restockPriority" to Schema.array(
                items = Schema.string(),
                description = "Products that need immediate restocking or price review"
            )
        )
    )

    private fun createInsightModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = insightSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryInsightModel by lazy {
        createInsightModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackInsightModel by lazy {
        createInsightModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun buildBusinessContextSnapshot(
        business: Business,
        periodLabel: String,
        summary: FinancialSummary,
        products: List<Product>,
        sales: List<Sale>,
        expenses: List<Expense>,
        customers: List<Customer>
    ): String {
        val cur = business.currency
        val lowStockList = products
            .filter { it.quantity <= it.minStock }
            .take(8)
            .joinToString("; ") { "${it.name} (${it.quantity} ${it.unit} left, min ${it.minStock})" }
            .ifBlank { "None" }

        val topDebtors = customers
            .filter { it.outstandingBalance > 0 }
            .sortedByDescending { it.outstandingBalance }
            .take(6)
            .joinToString("; ") { "${it.name}: ${BiasharaFormatters.formatMoney(it.outstandingBalance, cur)}" }
            .ifBlank { "None" }

        val expenseByCat = expenses
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .joinToString("; ") { "${it.key}: ${BiasharaFormatters.formatMoney(it.value, cur)}" }
            .ifBlank { "None recorded" }

        val recentSalesText = sales
            .take(8)
            .joinToString("; ") {
                "${it.receiptNumber} (${it.paymentMethod}, ${BiasharaFormatters.formatMoney(it.totalAmount, cur)}, ${it.itemsSummary.take(40)})"
            }
            .ifBlank { "No sales in this period" }

        return """
            === VERIFIED TENANT SNAPSHOT (Business ID: ${business.id}) ===
            Business: ${business.name} | Category: ${business.category} | Country: ${business.country} | Currency: $cur
            Analysis Period: $periodLabel
            Subscription Plan: ${business.subscriptionPlan} (${business.subscriptionStatus})
            Transactions in Period: ${summary.totalTransactions}
            Gross Sales: ${BiasharaFormatters.formatMoney(summary.grossSales, cur)}
            Cost of Goods Sold (COGS): ${BiasharaFormatters.formatMoney(summary.cogsTotal, cur)}
            Estimated Gross Profit: ${BiasharaFormatters.formatMoney(summary.grossProfit, cur)}
            Operating Expenses: ${BiasharaFormatters.formatMoney(summary.operatingExpenses, cur)}
            Estimated Net Operating Profit: ${BiasharaFormatters.formatMoney(summary.netOperatingProfit, cur)}
            Cash/M-PESA/Bank Collected: ${BiasharaFormatters.formatMoney(summary.cashAndMpesaReceived, cur)}
            Credit Sales Issued: ${BiasharaFormatters.formatMoney(summary.creditSalesTotal, cur)}
            Total Outstanding Customer Receivables: ${BiasharaFormatters.formatMoney(summary.outstandingReceivables, cur)}
            Total Supplier Payables: ${BiasharaFormatters.formatMoney(summary.supplierPayables, cur)}
            Stock Valuation (Cost): ${BiasharaFormatters.formatMoney(summary.stockValuationCost, cur)}
            Stock Valuation (Retail): ${BiasharaFormatters.formatMoney(summary.stockValuationRetail, cur)}
            Total Active SKUs: ${products.size} | Low-Stock Count: ${summary.lowStockCount}
            Low-Stock Products: $lowStockList
            Top Customer Debtors: $topDebtors
            Expense Breakdown: $expenseByCat
            Recent Sales Sample: $recentSalesText
        """.trimIndent()
    }

    suspend fun streamChatReply(
        history: List<Content>,
        contextSnapshot: String,
        userQuestion: String,
        onChunk: (String) -> Unit
    ): String {
        val groundedPrompt = """
            $contextSnapshot

            USER QUESTION:
            $userQuestion
        """.trimIndent()

        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(groundedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun generateStructuredInsights(contextSnapshot: String): AiInsightReport {
        val jsonText = runWithFallback(primaryInsightModel, fallbackInsightModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(
                "Analyze this verified business snapshot and produce an executive summary JSON.\n\n$contextSnapshot"
            ).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("Biashara AI returned an empty response.")
        }

        val json = JSONObject(jsonText)
        val recsArray = json.optJSONArray("recommendations")
        val recs = buildList {
            if (recsArray != null) {
                for (i in 0 until recsArray.length()) {
                    add(recsArray.optString(i))
                }
            }
        }.filter { it.isNotBlank() }

        val restockArray = json.optJSONArray("restockPriority")
        val restock = buildList {
            if (restockArray != null) {
                for (i in 0 until restockArray.length()) {
                    add(restockArray.optString(i))
                }
            }
        }.filter { it.isNotBlank() }

        return AiInsightReport(
            headline = json.optString("headline", "Business snapshot ready."),
            healthStatus = json.optString("healthStatus", "STEADY"),
            recommendations = recs,
            restockPriority = restock
        )
    }
}
