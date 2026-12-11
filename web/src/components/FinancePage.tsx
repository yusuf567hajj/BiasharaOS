import { useState } from 'react';
import { Download, FileCheck2, Plus, Receipt, ShieldCheck, X } from 'lucide-react';
import {
  EXPENSE_CATEGORIES,
  type Business,
  type Expense,
  type FinancialSummary,
  type Sale
} from '../types/biashara';
import { buildSalesCsv, downloadTextFile, formatMoney, formatTimestamp } from '../utils/formatters';
import * as fs from '../services/firestoreService';

interface FinancePageProps {
  business: Business;
  summary: FinancialSummary;
  sales: Sale[];
  expenses: Expense[];
  activeBranch: string;
  onNotify: (msg: string, tone?: 'info' | 'success' | 'error') => void;
}

export function FinancePage({
  business,
  summary,
  sales,
  expenses,
  activeBranch,
  onNotify
}: FinancePageProps) {
  const cur = business.currency;
  const [showAddExpense, setShowAddExpense] = useState(false);
  const [title, setTitle] = useState('');
  const [category, setCategory] = useState(EXPENSE_CATEGORIES[0]);
  const [amount, setAmount] = useState('');
  const [method, setMethod] = useState('MPESA');
  const [reference, setReference] = useState('');
  const [recurring, setRecurring] = useState(false);
  const [notes, setNotes] = useState('');

  const vatCollected = sales
    .filter((s) => s.status !== 'REFUNDED')
    .reduce((acc, s) => acc + s.taxAmount, 0);

  const handleSaveExpense = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await fs.addExpense(business, {
        title,
        category,
        amount: Number(amount) || 0,
        paymentMethod: method,
        reference: reference || undefined,
        branchName: activeBranch === 'All Branches' ? business.branches[0] : activeBranch,
        recurring,
        notes: notes || undefined
      });
      setShowAddExpense(false);
      setTitle('');
      setAmount('');
      setReference('');
      setNotes('');
      onNotify('Expense recorded in Finance ledger.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to record expense', 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">Finance, P&L & Tax Readiness</h1>
          <p className="text-sm text-slate-600">
            True operating profit calculation, cash-flow tracking & KRA eTIMS / VAT export
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => downloadTextFile(`${business.name}_ledger.csv`, buildSalesCsv(sales))}
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700"
          >
            <Download className="w-4 h-4 text-brand-blue" /> Export Tax CSV
          </button>
          <button
            type="button"
            onClick={() => setShowAddExpense(true)}
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-brand-blue hover:bg-blue-700 text-white text-xs font-semibold shadow-sm"
          >
            <Plus className="w-4 h-4" /> Record Expense
          </button>
        </div>
      </div>

      {/* P&L + Cashflow + KRA Readiness */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="font-display font-bold text-base text-slate-900">Profit & Loss Statement</h2>
            <Receipt className="w-4 h-4 text-brand-blue" />
          </div>
          <div className="space-y-2 text-sm">
            <div className="flex justify-between">
              <span className="text-slate-600">Gross Sales Revenue</span>
              <span className="font-semibold">{formatMoney(summary.grossSales, cur)}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-600">Cost of Goods Sold (COGS)</span>
              <span className="font-semibold text-amber-700">− {formatMoney(summary.cogsTotal, cur)}</span>
            </div>
            <div className="flex justify-between pt-2 border-t border-slate-100">
              <span className="font-semibold text-slate-800">Gross Profit</span>
              <span className="font-bold text-slate-900">{formatMoney(summary.grossProfit, cur)}</span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-600">Operating Expenses</span>
              <span className="font-semibold text-brand-red">
                − {formatMoney(summary.operatingExpenses, cur)}
              </span>
            </div>
            <div className="flex justify-between pt-2 border-t border-slate-200 text-base">
              <span className="font-display font-bold text-slate-900">Net Operating Profit</span>
              <span
                className={`font-display font-bold ${
                  summary.netOperatingProfit >= 0 ? 'text-brand-emerald' : 'text-brand-red'
                }`}
              >
                {formatMoney(summary.netOperatingProfit, cur)}
              </span>
            </div>
          </div>
          {business.inventoryEnabled && (
            <p className="text-[11px] text-slate-500 pt-1">
              Note: "Stock Purchases" expenses are excluded from OpEx because COGS is automatically tracked per sale.
            </p>
          )}
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-3">
          <h2 className="font-display font-bold text-base text-slate-900">Cash Flow & Working Capital</h2>
          <div className="space-y-2.5 text-sm">
            <div className="flex justify-between">
              <span className="text-slate-600">Cash / M-PESA / Bank Collected</span>
              <span className="font-bold text-brand-emerald">
                {formatMoney(summary.cashAndMpesaReceived, cur)}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-600">Credit Sales Issued (Period)</span>
              <span className="font-semibold text-amber-700">
                {formatMoney(summary.creditSalesTotal, cur)}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-600">Total Customer Receivables</span>
              <span className="font-semibold text-slate-900">
                {formatMoney(summary.outstandingReceivables, cur)}
              </span>
            </div>
            <div className="flex justify-between">
              <span className="text-slate-600">Supplier Payables</span>
              <span className="font-semibold text-brand-red">
                {formatMoney(summary.supplierPayables, cur)}
              </span>
            </div>
          </div>
        </div>

        <div className="bg-navy text-white rounded-2xl p-5 shadow-sm flex flex-col justify-between">
          <div>
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold uppercase tracking-wider text-emerald-300">
                Tax Compliance
              </span>
              <FileCheck2 className="w-5 h-5 text-brand-emerald" />
            </div>
            <h2 className="font-display font-bold text-lg mt-2">VAT & eTIMS Readiness</h2>
            <div className="mt-3 text-sm text-slate-300 space-y-1">
              <div>
                Configured Rate: <strong className="text-white">{business.taxRatePercent}%</strong> (
                {business.taxInclusive ? 'Tax-Inclusive' : 'Tax-Exclusive'})
              </div>
              <div>
                Estimated VAT in Period:{' '}
                <strong className="text-emerald-300">{formatMoney(vatCollected, cur)}</strong>
              </div>
            </div>
          </div>
          <div className="mt-4 pt-3 border-t border-white/10 flex items-center gap-2 text-xs text-slate-300">
            <ShieldCheck className="w-4 h-4 text-brand-emerald shrink-0" />
            All receipts store subtotal, VAT, and receipt ID for KRA filing export.
          </div>
        </div>
      </div>

      {/* Expense Ledger */}
      <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
        <h3 className="font-display font-bold text-base text-slate-900 mb-3">
          Expense Ledger ({expenses.length})
        </h3>
        {expenses.length === 0 ? (
          <p className="text-sm text-slate-500 py-4">No expenses recorded in this period.</p>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-slate-200 text-slate-500 uppercase">
                  <th className="py-2 pr-3">Title</th>
                  <th className="py-2 pr-3">Category</th>
                  <th className="py-2 pr-3">Method</th>
                  <th className="py-2 pr-3">Amount</th>
                  <th className="py-2 pr-3">Recorded By</th>
                  <th className="py-2">Date</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {expenses.map((exp) => (
                  <tr key={exp.id}>
                    <td className="py-2.5 pr-3 font-semibold text-slate-900">
                      {exp.title}
                      {exp.recurring && (
                        <span className="ml-2 px-2 py-0.5 rounded-full bg-blue-50 text-brand-blue text-[10px]">
                          Recurring
                        </span>
                      )}
                    </td>
                    <td className="py-2.5 pr-3 text-slate-600">{exp.category}</td>
                    <td className="py-2.5 pr-3">{exp.paymentMethod}</td>
                    <td className="py-2.5 pr-3 font-bold text-brand-red">
                      {formatMoney(exp.amount, cur)}
                    </td>
                    <td className="py-2.5 pr-3 text-slate-600">{exp.recordedByName}</td>
                    <td className="py-2.5 text-slate-500">{formatTimestamp(exp.createdAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* Add Expense Modal */}
      {showAddExpense && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <form
            onSubmit={handleSaveExpense}
            className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">Record Operating Expense</h3>
              <button type="button" onClick={() => setShowAddExpense(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <input
              required
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Expense title (e.g. KPLC Token / Shop Rent)"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <div className="grid grid-cols-2 gap-3">
              <select
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm bg-white"
              >
                {EXPENSE_CATEGORIES.map((c) => (
                  <option key={c} value={c}>
                    {c}
                  </option>
                ))}
              </select>
              <select
                value={method}
                onChange={(e) => setMethod(e.target.value)}
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm bg-white"
              >
                <option value="MPESA">M-PESA</option>
                <option value="CASH">Cash</option>
                <option value="BANK">Bank</option>
              </select>
            </div>
            <input
              required
              type="number"
              min="1"
              step="0.01"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              placeholder={`Amount (${cur})`}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              value={reference}
              onChange={(e) => setReference(e.target.value)}
              placeholder="Receipt / M-PESA Code (opt.)"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <label className="flex items-center gap-2 text-xs font-semibold text-slate-700">
              <input
                type="checkbox"
                checked={recurring}
                onChange={(e) => setRecurring(e.target.checked)}
              />
              Monthly recurring expense
            </label>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowAddExpense(false)}
                className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="px-5 py-2 rounded-xl bg-brand-blue text-white text-xs font-semibold"
              >
                Save Expense
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
