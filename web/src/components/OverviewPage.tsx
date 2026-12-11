import {
  AlertTriangle,
  ArrowUpRight,
  BrainCircuit,
  CloudOff,
  Download,
  RefreshCw,
  ShoppingCart,
  TrendingUp,
  Users,
  Wallet,
  Workflow
} from 'lucide-react';
import {
  DATE_FILTERS,
  type Business,
  type BusinessCategoryInfo,
  type Customer,
  type DateRangeFilter,
  type FinancialSummary,
  type IndustryRecord,
  type OfflineQueuedSale,
  type Product,
  type Sale
} from '../types/biashara';
import {
  buildSalesCsv,
  downloadTextFile,
  formatCompactMoney,
  formatMoney,
  formatTimestamp
} from '../utils/formatters';
import type { WebTab } from '../hooks/useBiasharaWorkspace';

interface OverviewPageProps {
  business: Business;
  categoryInfo: BusinessCategoryInfo;
  dateFilter: DateRangeFilter;
  onDateFilterChange: (f: DateRangeFilter) => void;
  summary: FinancialSummary;
  products: Product[];
  sales: Sale[];
  customers: Customer[];
  industryRecords: IndustryRecord[];
  offlineOutbox: OfflineQueuedSale[];
  syncingOutbox: boolean;
  onSyncOutbox: () => void;
  onNavigate: (tab: WebTab) => void;
  onSelectReceipt: (sale: Sale) => void;
}

export function OverviewPage({
  business,
  categoryInfo,
  dateFilter,
  onDateFilterChange,
  summary,
  products,
  sales,
  customers,
  industryRecords,
  offlineOutbox,
  syncingOutbox,
  onSyncOutbox,
  onNavigate,
  onSelectReceipt
}: OverviewPageProps) {
  const cur = business.currency;
  const pendingOutbox = offlineOutbox.filter((o) => o.syncState !== 'SYNCED');
  const lowStock = products.filter((p) => p.quantity <= p.minStock);

  const chartSeries = [
    { label: 'Gross Sales', value: summary.grossSales, color: '#2463EB' },
    { label: 'COGS', value: summary.cogsTotal, color: '#F59E0B' },
    { label: 'OpEx', value: summary.operatingExpenses, color: '#DC2626' },
    {
      label: 'Net Profit',
      value: Math.max(0, summary.netOperatingProfit),
      color: summary.netOperatingProfit >= 0 ? '#16A36A' : '#DC2626'
    }
  ];
  const maxVal = Math.max(1, ...chartSeries.map((c) => c.value));

  const handleExportCsv = () => {
    const csv = buildSalesCsv(sales);
    downloadTextFile(`${business.name.replace(/\s+/g, '_')}_sales_${dateFilter.toLowerCase()}.csv`, csv);
  };

  return (
    <div className="space-y-6">
      {/* Top Toolbar */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">Executive Overview</h1>
          <p className="text-sm text-slate-600">
            {business.name} • {categoryInfo.displayName} • Plan: {business.subscriptionPlan}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="inline-flex bg-white border border-slate-200 rounded-xl p-1 shadow-sm">
            {DATE_FILTERS.map((f) => (
              <button
                key={f.id}
                type="button"
                onClick={() => onDateFilterChange(f.id)}
                className={`px-3 py-1.5 rounded-lg text-xs font-semibold transition ${
                  dateFilter === f.id
                    ? 'bg-navy text-white shadow-sm'
                    : 'text-slate-600 hover:bg-slate-100'
                }`}
              >
                {f.label}
              </button>
            ))}
          </div>

          <button
            type="button"
            onClick={handleExportCsv}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 shadow-sm"
          >
            <Download className="w-4 h-4 text-brand-blue" />
            Export CSV
          </button>
        </div>
      </div>

      {/* Offline Queue Banner */}
      {pendingOutbox.length > 0 && (
        <div className="rounded-2xl bg-amber-50 border border-amber-200 p-4 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
          <div className="flex items-start gap-3">
            <CloudOff className="w-5 h-5 text-amber-600 mt-0.5 shrink-0" />
            <div>
              <div className="text-sm font-bold text-amber-900">
                {pendingOutbox.length} offline POS sale(s) awaiting Firestore sync
              </div>
              <div className="text-xs text-amber-800">
                Saved safely in browser storage. Sync now to update cloud stock and financials.
              </div>
            </div>
          </div>
          <button
            type="button"
            disabled={syncingOutbox}
            onClick={onSyncOutbox}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-amber-600 hover:bg-amber-700 text-white text-xs font-semibold shrink-0 disabled:opacity-50"
          >
            <RefreshCw className={`w-4 h-4 ${syncingOutbox ? 'animate-spin' : ''}`} />
            {syncingOutbox ? 'Syncing...' : 'Sync Queue Now'}
          </button>
        </div>
      )}

      {/* KPI Grid */}
      <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-4">
        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500 uppercase tracking-wide">
            <span>Gross Sales</span>
            <TrendingUp className="w-4 h-4 text-brand-blue" />
          </div>
          <div className="mt-2 font-display text-2xl font-bold text-slate-900">
            {formatMoney(summary.grossSales, cur)}
          </div>
          <div className="mt-1 text-xs text-slate-500">{summary.totalTransactions} active transactions</div>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500 uppercase tracking-wide">
            <span>Net Operating Profit</span>
            <Wallet className="w-4 h-4 text-brand-emerald" />
          </div>
          <div
            className={`mt-2 font-display text-2xl font-bold ${
              summary.netOperatingProfit >= 0 ? 'text-brand-emerald' : 'text-brand-red'
            }`}
          >
            {formatMoney(summary.netOperatingProfit, cur)}
          </div>
          <div className="mt-1 text-xs text-slate-500">
            Gross Profit {formatCompactMoney(summary.grossProfit, cur)} − OpEx{' '}
            {formatCompactMoney(summary.operatingExpenses, cur)}
          </div>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500 uppercase tracking-wide">
            <span>Stock Valuation (Retail)</span>
            <ShoppingCart className="w-4 h-4 text-amber-500" />
          </div>
          <div className="mt-2 font-display text-2xl font-bold text-slate-900">
            {formatMoney(summary.stockValuationRetail, cur)}
          </div>
          <div className="mt-1 text-xs text-slate-500">
            Cost value: {formatCompactMoney(summary.stockValuationCost, cur)} • {lowStock.length} low-stock
          </div>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <div className="flex items-center justify-between text-xs font-semibold text-slate-500 uppercase tracking-wide">
            <span>Receivables & Credit</span>
            <Users className="w-4 h-4 text-purple-600" />
          </div>
          <div className="mt-2 font-display text-2xl font-bold text-slate-900">
            {formatMoney(summary.outstandingReceivables, cur)}
          </div>
          <div className="mt-1 text-xs text-slate-500">
            {customers.filter((c) => c.outstandingBalance > 0).length} debtor accounts • Cash collected{' '}
            {formatCompactMoney(summary.cashAndMpesaReceived, cur)}
          </div>
        </div>
      </div>

      {/* Main Split: Financial Pulse Chart + Quick Operations */}
      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        <div className="lg:col-span-2 bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
          <div className="flex items-center justify-between mb-5">
            <div>
              <h2 className="font-display font-bold text-lg text-slate-900">Financial Pulse</h2>
              <p className="text-xs text-slate-500">
                Real-time Sales vs COGS vs Operating Expenses vs Net Profit
              </p>
            </div>
            <button
              type="button"
              onClick={() => onNavigate('finance')}
              className="text-xs font-semibold text-brand-blue hover:underline inline-flex items-center gap-1"
            >
              Full P&L <ArrowUpRight className="w-3.5 h-3.5" />
            </button>
          </div>

          {/* Responsive SVG Bar Chart */}
          <div className="w-full">
            <svg viewBox="0 0 600 220" className="w-full h-52 overflow-visible" role="img" aria-label="Financial pulse chart">
              <line x1="20" y1="180" x2="580" y2="180" stroke="#E2E8F0" strokeWidth="1.5" />
              {[0.25, 0.5, 0.75, 1].map((t) => (
                <line
                  key={t}
                  x1="20"
                  y1={180 - 140 * t}
                  x2="580"
                  y2={180 - 140 * t}
                  stroke="#F1F5F9"
                  strokeDasharray="4 4"
                />
              ))}
              {chartSeries.map((bar, idx) => {
                const barWidth = 86;
                const gap = 46;
                const x = 45 + idx * (barWidth + gap);
                const height = Math.max(6, (bar.value / maxVal) * 140);
                const y = 180 - height;
                return (
                  <g key={bar.label}>
                    <rect x={x} y={y} width={barWidth} height={height} rx={10} fill={bar.color} opacity={0.92} />
                    <text
                      x={x + barWidth / 2}
                      y={y - 8}
                      textAnchor="middle"
                      className="fill-slate-800 text-[11px] font-bold"
                    >
                      {formatCompactMoney(bar.value, cur)}
                    </text>
                    <text
                      x={x + barWidth / 2}
                      y={202}
                      textAnchor="middle"
                      className="fill-slate-600 text-[12px] font-semibold"
                    >
                      {bar.label}
                    </text>
                  </g>
                );
              })}
            </svg>
          </div>
        </div>

        {/* Industry Workflow & AI Launchpad */}
        <div className="space-y-4">
          <div className="bg-navy text-white rounded-2xl p-5 shadow-sm">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold uppercase tracking-wider text-emerald-300">
                Industry Workflow
              </span>
              <Workflow className="w-5 h-5 text-brand-emerald" />
            </div>
            <h3 className="font-display font-bold text-lg mt-2">{categoryInfo.industryModuleTitle}</h3>
            <p className="text-xs text-slate-300 mt-1">
              {industryRecords.length} active record(s) tailored for {categoryInfo.displayName}.
            </p>
            <div className="mt-4 flex flex-wrap gap-2">
              <button
                type="button"
                onClick={() => onNavigate('industry')}
                className="px-4 py-2 rounded-xl bg-brand-emerald hover:bg-emerald-600 text-xs font-semibold text-white"
              >
                Open Workflow
              </button>
              <button
                type="button"
                onClick={() => onNavigate('pos')}
                className="px-4 py-2 rounded-xl bg-white/10 hover:bg-white/20 text-xs font-semibold text-white"
              >
                New POS Sale
              </button>
            </div>
          </div>

          <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
            <div className="flex items-center justify-between">
              <div className="font-display font-bold text-base text-slate-900">Biashara AI Advisor</div>
              <BrainCircuit className="w-5 h-5 text-brand-blue" />
            </div>
            <p className="text-xs text-slate-600 mt-1.5 leading-relaxed">
              Ask grounded accounting, restock, or cash-flow questions backed by your verified Firestore metrics.
            </p>
            <button
              type="button"
              onClick={() => onNavigate('ai')}
              className="mt-3 w-full py-2.5 rounded-xl bg-blue-50 hover:bg-blue-100 text-brand-blue text-xs font-semibold"
            >
              Ask Biashara AI
            </button>
          </div>
        </div>
      </div>

      {/* Bottom Split: Low Stock Alerts + Recent Sales */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
          <div className="flex items-center justify-between mb-4">
            <div className="flex items-center gap-2">
              <AlertTriangle className="w-5 h-5 text-amber-500" />
              <h3 className="font-display font-bold text-base text-slate-900">Low Stock Watchlist</h3>
            </div>
            <button
              type="button"
              onClick={() => onNavigate('inventory')}
              className="text-xs font-semibold text-brand-blue hover:underline"
            >
              Manage Stock
            </button>
          </div>
          {lowStock.length === 0 ? (
            <p className="text-sm text-slate-500 py-4">
              All catalog products are safely above minimum stock thresholds.
            </p>
          ) : (
            <div className="divide-y divide-slate-100">
              {lowStock.slice(0, 6).map((p) => (
                <div key={p.id} className="py-2.5 flex items-center justify-between text-sm">
                  <div>
                    <div className="font-semibold text-slate-800">{p.name}</div>
                    <div className="text-xs text-slate-500">
                      SKU: {p.sku} • Min threshold: {p.minStock} {p.unit}
                    </div>
                  </div>
                  <span className="px-2.5 py-1 rounded-full bg-red-50 text-brand-red text-xs font-bold">
                    {p.quantity} {p.unit}
                  </span>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm">
          <div className="flex items-center justify-between mb-4">
            <h3 className="font-display font-bold text-base text-slate-900">Recent Transactions</h3>
            <button
              type="button"
              onClick={() => onNavigate('pos')}
              className="text-xs font-semibold text-brand-blue hover:underline"
            >
              View POS History
            </button>
          </div>
          {sales.length === 0 ? (
            <p className="text-sm text-slate-500 py-4">
              No POS sales recorded yet. Open POS Register to record your first sale.
            </p>
          ) : (
            <div className="divide-y divide-slate-100">
              {sales.slice(0, 6).map((s) => (
                <button
                  key={s.id}
                  type="button"
                  onClick={() => onSelectReceipt(s)}
                  className="w-full text-left py-2.5 flex items-center justify-between hover:bg-slate-50 rounded-lg px-2 transition"
                >
                  <div>
                    <div className="text-sm font-semibold text-slate-800">
                      {s.receiptNumber} • {s.paymentMethod}
                    </div>
                    <div className="text-xs text-slate-500 truncate max-w-[260px]">
                      {s.itemsSummary} • {formatTimestamp(s.createdAt)}
                    </div>
                  </div>
                  <div className="text-right">
                    <div className="text-sm font-bold text-slate-900">{formatMoney(s.totalAmount, cur)}</div>
                    <div
                      className={`text-[11px] font-semibold ${
                        s.status === 'REFUNDED'
                          ? 'text-brand-red'
                          : s.balanceDue > 0
                            ? 'text-amber-600'
                            : 'text-brand-emerald'
                      }`}
                    >
                      {s.status}
                    </div>
                  </div>
                </button>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
