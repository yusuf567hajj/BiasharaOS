import type { Timestamp } from 'firebase/firestore';
import {
  DATE_FILTERS,
  type Business,
  type Customer,
  type DateRangeFilter,
  type Expense,
  type FinancialSummary,
  type Product,
  type Sale,
  type Supplier
} from '../types/biashara';

export function currencyPrefix(currency: string): string {
  switch (currency.toUpperCase()) {
    case 'KES':
      return 'KSh';
    case 'UGX':
      return 'UGX';
    case 'TZS':
      return 'TZS';
    case 'RWF':
      return 'RWF';
    default:
      return currency;
  }
}

export function round2(value: number): number {
  return Math.round(value * 100) / 100;
}

export function formatMoney(amount: number, currency = 'KES'): string {
  const isWhole = Math.abs(amount % 1) < 0.001;
  const formatted = new Intl.NumberFormat('en-US', {
    minimumFractionDigits: isWhole ? 0 : 2,
    maximumFractionDigits: 2
  }).format(amount);
  return `${currencyPrefix(currency)} ${formatted}`;
}

export function formatCompactMoney(amount: number, currency = 'KES'): string {
  const prefix = currencyPrefix(currency);
  const abs = Math.abs(amount);
  const sign = amount < 0 ? '-' : '';
  if (abs >= 1_000_000) return `${sign}${prefix} ${(abs / 1_000_000).toFixed(1)}M`;
  if (abs >= 10_000) return `${sign}${prefix} ${(abs / 1_000).toFixed(1)}K`;
  return formatMoney(amount, currency);
}

export function timestampToMillis(ts?: Timestamp | null): number {
  if (!ts) return 0;
  if (typeof ts.toMillis === 'function') return ts.toMillis();
  if (typeof ts.seconds === 'number') return ts.seconds * 1000;
  return 0;
}

export function formatTimestamp(ts?: Timestamp | null): string {
  const ms = timestampToMillis(ts);
  const date = ms > 0 ? new Date(ms) : new Date();
  return date.toLocaleString('en-KE', {
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  });
}

export function formatShortDate(ts?: Timestamp | null): string {
  const ms = timestampToMillis(ts);
  const date = ms > 0 ? new Date(ms) : new Date();
  return date.toLocaleDateString('en-KE', { day: '2-digit', month: 'short' });
}

export function calculateTaxPortion(
  netAfterDiscount: number,
  taxRatePercent: number,
  taxInclusive: boolean
): { taxAmount: number; totalAmount: number } {
  if (taxRatePercent <= 0 || netAfterDiscount <= 0) {
    return { taxAmount: 0, totalAmount: round2(Math.max(0, netAfterDiscount)) };
  }
  if (taxInclusive) {
    const tax = netAfterDiscount - netAfterDiscount / (1 + taxRatePercent / 100);
    return { taxAmount: round2(tax), totalAmount: round2(netAfterDiscount) };
  }
  const tax = netAfterDiscount * (taxRatePercent / 100);
  return { taxAmount: round2(tax), totalAmount: round2(netAfterDiscount + tax) };
}

export function filterByDateRange<T>(
  items: T[],
  filter: DateRangeFilter,
  getTs: (item: T) => Timestamp | null | undefined
): T[] {
  const def = DATE_FILTERS.find((d) => d.id === filter);
  if (!def || def.daysBack === null) return items;
  const cutoff = new Date();
  cutoff.setHours(0, 0, 0, 0);
  if (def.daysBack > 0) {
    cutoff.setDate(cutoff.getDate() - def.daysBack);
  }
  const cutoffMs = cutoff.getTime();
  return items.filter((item) => {
    const ts = getTs(item);
    if (!ts) return true;
    return timestampToMillis(ts) >= cutoffMs;
  });
}

export function computeFinancialSummary(
  business: Business | undefined,
  periodSales: Sale[],
  periodExpenses: Expense[],
  products: Product[],
  customers: Customer[],
  suppliers: Supplier[]
): FinancialSummary {
  const activeSales = periodSales.filter((s) => s.status !== 'REFUNDED');
  const grossSales = activeSales.reduce((acc, s) => acc + s.totalAmount, 0);
  const cogsTotal = activeSales.reduce((acc, s) => acc + s.cogsTotal, 0);
  const grossProfit = grossSales - cogsTotal;

  // Accounting rule: avoid double-counting "Stock Purchases" when inventory COGS is tracked
  const operatingExpenses = periodExpenses
    .filter((exp) =>
      business?.inventoryEnabled ? exp.category.toLowerCase() !== 'stock purchases' : true
    )
    .reduce((acc, e) => acc + e.amount, 0);

  const netOperatingProfit = grossProfit - operatingExpenses;
  const cashAndMpesaReceived = activeSales.reduce((acc, s) => acc + s.amountPaid, 0);
  const creditSalesTotal = activeSales.reduce((acc, s) => acc + s.balanceDue, 0);
  const outstandingReceivables = customers.reduce((acc, c) => acc + c.outstandingBalance, 0);
  const supplierPayables = suppliers.reduce((acc, s) => acc + s.balanceOwed, 0);
  const stockValuationCost = products.reduce((acc, p) => acc + p.buyingPrice * p.quantity, 0);
  const stockValuationRetail = products.reduce((acc, p) => acc + p.sellingPrice * p.quantity, 0);
  const lowStockCount = products.filter((p) => p.quantity <= p.minStock).length;

  return {
    grossSales,
    cogsTotal,
    grossProfit,
    operatingExpenses,
    netOperatingProfit,
    cashAndMpesaReceived,
    creditSalesTotal,
    outstandingReceivables,
    supplierPayables,
    stockValuationCost,
    stockValuationRetail,
    lowStockCount,
    totalTransactions: activeSales.length
  };
}

export function buildReceiptText(business: Business, sale: Sale): string {
  const cur = business.currency;
  const lines = [
    '================================',
    `       ${business.name.toUpperCase()}`
  ];
  if (business.town) {
    lines.push(`  ${business.town}${business.county ? `, ${business.county}` : ''}`);
  }
  if (business.phone) lines.push(`  Tel: ${business.phone}`);
  if (business.mpesaPaybillOrTill) lines.push(`  M-PESA: ${business.mpesaPaybillOrTill}`);
  lines.push('--------------------------------');
  lines.push(`Receipt:  ${sale.receiptNumber}`);
  lines.push(`Date:     ${formatTimestamp(sale.createdAt)}`);
  lines.push(`Branch:   ${sale.branchName || 'Main Branch'}`);
  lines.push(`Cashier:  ${sale.cashierName}`);
  if (sale.customerName) lines.push(`Customer: ${sale.customerName}`);
  lines.push('--------------------------------');
  lines.push(`Items:    ${sale.itemsSummary}`);
  lines.push(`Subtotal: ${formatMoney(sale.subtotal, cur)}`);
  if (sale.discountAmount > 0) lines.push(`Discount: -${formatMoney(sale.discountAmount, cur)}`);
  if (sale.taxAmount > 0) {
    const mode = business.taxInclusive ? 'incl.' : 'excl.';
    lines.push(`VAT (${business.taxRatePercent}% ${mode}): ${formatMoney(sale.taxAmount, cur)}`);
  }
  lines.push(`TOTAL:    ${formatMoney(sale.totalAmount, cur)}`);
  lines.push(`Paid:     ${formatMoney(sale.amountPaid, cur)} (${sale.paymentMethod})`);
  if (sale.paymentReference) lines.push(`Ref:      ${sale.paymentReference}`);
  if (sale.balanceDue > 0) lines.push(`BAL DUE:  ${formatMoney(sale.balanceDue, cur)}`);
  lines.push('--------------------------------');
  lines.push('Powered by BiasharaOS');
  lines.push('One Platform. Every Business.');
  lines.push('================================');
  return lines.join('\n');
}

export function buildSalesCsv(sales: Sale[]): string {
  const header =
    'ReceiptNumber,Date,Branch,PaymentMethod,Reference,Customer,Items,Subtotal,Discount,Tax,Total,COGS,AmountPaid,BalanceDue,Status,SyncStatus';
  const rows = sales.map((s) => {
    const safeItems = s.itemsSummary.replace(/"/g, "'");
    const safeCustomer = (s.customerName || 'Walk-in').replace(/"/g, "'");
    return `"${s.receiptNumber}","${formatTimestamp(s.createdAt)}","${s.branchName || 'Main'}","${s.paymentMethod}","${s.paymentReference || ''}","${safeCustomer}","${safeItems}",${s.subtotal},${s.discountAmount},${s.taxAmount},${s.totalAmount},${s.cogsTotal},${s.amountPaid},${s.balanceDue},"${s.status}","${s.syncStatus}"`;
  });
  return [header, ...rows].join('\n');
}

export function downloadTextFile(filename: string, content: string, mimeType = 'text/csv'): void {
  const blob = new Blob([content], { type: `${mimeType};charset=utf-8;` });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}

export function openWhatsAppShare(text: string): void {
  window.open(`https://wa.me/?text=${encodeURIComponent(text)}`, '_blank', 'noopener,noreferrer');
}
