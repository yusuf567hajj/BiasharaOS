import { getGenerativeModel, Schema, type Content } from 'firebase/ai';
import { getFirebaseAiInstance, isWebAppIdConfigured } from '../firebase/config';
import type {
  AiInsightReport,
  Business,
  Customer,
  Expense,
  FinancialSummary,
  Product,
  Sale
} from '../types/biashara';
import { formatMoney } from '../utils/formatters';

const SYSTEM_INSTRUCTION = `
You are Biashara AI, the embedded business intelligence assistant inside BiasharaOS for African businesses.
STRICT GROUNDING & ACCOUNTING RULES:
1. Use ONLY the verified business metrics and records provided in the prompt context.
2. Always state the exact period being analyzed (e.g., Today, 7 Days, 30 Days, All Time).
3. Explain your math clearly (Gross Profit = Net Sales - COGS; Net Operating Profit = Gross Profit - Operating Expenses; Credit sales are NOT cash received).
4. NEVER invent transactions, fabricate revenue/profit numbers, or guess data from outside this business.
5. If data is missing or zero, state that explicitly and suggest the concrete action inside BiasharaOS.
6. You are strictly read-only: NEVER claim to have issued a refund, changed prices, deleted records, or approved a loan.
7. Keep responses practical, concise, and tailored to East African / Kenyan SMEs when currency is KES.
`.trim();

const INSIGHT_SCHEMA = Schema.object({
  properties: {
    headline: Schema.string({ description: 'One-sentence summary of business health' }),
    healthStatus: Schema.enumString({
      enum: ['GROWING', 'STEADY', 'ATTENTION_NEEDED', 'NEW_WORKSPACE'],
      description: 'Overall status classification'
    }),
    recommendations: Schema.array({
      items: Schema.string(),
      description: 'Up to 3 practical action recommendations grounded in the numbers'
    }),
    restockPriority: Schema.array({
      items: Schema.string(),
      description: 'Products that need immediate restocking or price review'
    })
  }
});

export function buildBusinessContextSnapshot(params: {
  business: Business;
  periodLabel: string;
  summary: FinancialSummary;
  products: Product[];
  sales: Sale[];
  expenses: Expense[];
  customers: Customer[];
}): string {
  const { business, periodLabel, summary, products, sales, expenses, customers } = params;
  const cur = business.currency;

  const lowStockList =
    products
      .filter((p) => p.quantity <= p.minStock)
      .slice(0, 8)
      .map((p) => `${p.name} (${p.quantity} ${p.unit} left, min ${p.minStock})`)
      .join('; ') || 'None';

  const topDebtors =
    customers
      .filter((c) => c.outstandingBalance > 0)
      .sort((a, b) => b.outstandingBalance - a.outstandingBalance)
      .slice(0, 6)
      .map((c) => `${c.name}: ${formatMoney(c.outstandingBalance, cur)}`)
      .join('; ') || 'None';

  const expenseMap = new Map<string, number>();
  for (const e of expenses) {
    expenseMap.set(e.category, (expenseMap.get(e.category) ?? 0) + e.amount);
  }
  const expenseByCat =
    Array.from(expenseMap.entries())
      .sort((a, b) => b[1] - a[1])
      .slice(0, 5)
      .map(([cat, amt]) => `${cat}: ${formatMoney(amt, cur)}`)
      .join('; ') || 'None recorded';

  const recentSales =
    sales
      .slice(0, 8)
      .map((s) => `${s.receiptNumber} (${s.paymentMethod}, ${formatMoney(s.totalAmount, cur)}, ${s.itemsSummary.slice(0, 40)})`)
      .join('; ') || 'No sales in this period';

  return `
=== VERIFIED TENANT SNAPSHOT (Business ID: ${business.id}) ===
Business: ${business.name} | Category: ${business.category} | Country: ${business.country} | Currency: ${cur}
Analysis Period: ${periodLabel}
Subscription Plan: ${business.subscriptionPlan} (${business.subscriptionStatus})
Transactions in Period: ${summary.totalTransactions}
Gross Sales: ${formatMoney(summary.grossSales, cur)}
Cost of Goods Sold (COGS): ${formatMoney(summary.cogsTotal, cur)}
Estimated Gross Profit: ${formatMoney(summary.grossProfit, cur)}
Operating Expenses: ${formatMoney(summary.operatingExpenses, cur)}
Estimated Net Operating Profit: ${formatMoney(summary.netOperatingProfit, cur)}
Cash/M-PESA/Bank Collected: ${formatMoney(summary.cashAndMpesaReceived, cur)}
Credit Sales Issued: ${formatMoney(summary.creditSalesTotal, cur)}
Total Outstanding Customer Receivables: ${formatMoney(summary.outstandingReceivables, cur)}
Total Supplier Payables: ${formatMoney(summary.supplierPayables, cur)}
Stock Valuation (Cost): ${formatMoney(summary.stockValuationCost, cur)}
Stock Valuation (Retail): ${formatMoney(summary.stockValuationRetail, cur)}
Total Active SKUs: ${products.length} | Low-Stock Count: ${summary.lowStockCount}
Low-Stock Products: ${lowStockList}
Top Customer Debtors: ${topDebtors}
Expense Breakdown: ${expenseByCat}
Recent Sales Sample: ${recentSales}
`.trim();
}

function ensureWebAiReady(): void {
  if (!isWebAppIdConfigured()) {
    throw new Error(
      'Web App ID (VITE_FIREBASE_APP_ID) is not configured yet. Register a Web App in Firebase Console -> Project Settings and add its App ID to /web/.env to enable browser Biashara AI calls.'
    );
  }
}

export async function streamBiasharaAiReply(params: {
  history: Content[];
  contextSnapshot: string;
  userQuestion: string;
  onChunk: (partial: string) => void;
}): Promise<string> {
  ensureWebAiReady();
  const ai = getFirebaseAiInstance();
  const primary = getGenerativeModel(ai, {
    model: 'gemini-2.5-flash',
    systemInstruction: SYSTEM_INSTRUCTION
  });
  const fallback = getGenerativeModel(ai, {
    model: 'gemini-2.5-flash-lite',
    systemInstruction: SYSTEM_INSTRUCTION
  });

  const groundedPrompt = `${params.contextSnapshot}\n\nUSER QUESTION:\n${params.userQuestion}`;

  const runModel = async (model: typeof primary) => {
    const chat = model.startChat({ history: params.history });
    const result = await chat.sendMessageStream(groundedPrompt);
    let acc = '';
    for await (const chunk of result.stream) {
      const text = chunk.text();
      if (text) {
        acc += text;
        params.onChunk(acc);
      }
    }
    return acc;
  };

  try {
    return await runModel(primary);
  } catch (err) {
    console.warn('[BiasharaAI] Primary model failed, trying fallback:', err);
    return await runModel(fallback);
  }
}

export async function generateBiasharaExecutiveBrief(
  contextSnapshot: string
): Promise<AiInsightReport> {
  ensureWebAiReady();
  const ai = getFirebaseAiInstance();
  const model = getGenerativeModel(ai, {
    model: 'gemini-2.5-flash',
    systemInstruction: SYSTEM_INSTRUCTION,
    generationConfig: {
      responseMimeType: 'application/json',
      responseSchema: INSIGHT_SCHEMA
    }
  });

  const result = await model.generateContent(
    `Analyze this verified business snapshot and produce an executive summary JSON.\n\n${contextSnapshot}`
  );
  const rawText = result.response.text();
  if (!rawText) throw new Error('Biashara AI returned an empty response.');
  const parsed = JSON.parse(rawText) as Partial<AiInsightReport>;
  return {
    headline: parsed.headline || 'Business snapshot ready.',
    healthStatus: parsed.healthStatus || 'STEADY',
    recommendations: Array.isArray(parsed.recommendations) ? parsed.recommendations.filter(Boolean) : [],
    restockPriority: Array.isArray(parsed.restockPriority) ? parsed.restockPriority.filter(Boolean) : []
  };
}
