import { useMemo, useState } from 'react';
import {
  CheckCircle2,
  Minus,
  Plus,
  Printer,
  RotateCcw,
  Search,
  Share2,
  ShoppingBag,
  Trash2,
  WifiOff,
  X
} from 'lucide-react';
import type { Business, CartItem, Customer, Product, Sale } from '../types/biashara';
import {
  buildReceiptText,
  calculateTaxPortion,
  formatMoney,
  formatTimestamp,
  openWhatsAppShare,
  round2
} from '../utils/formatters';
import * as fs from '../services/firestoreService';

interface PosPageProps {
  business: Business;
  products: Product[];
  customers: Customer[];
  sales: Sale[];
  cart: CartItem[];
  isOnline: boolean;
  lastReceiptSale: Sale | null;
  onAddToCart: (p: Product) => void;
  onUpdateQty: (productId: string, qty: number) => void;
  onClearCart: () => void;
  onCheckout: (params: {
    subtotal: number;
    discountAmount: number;
    taxAmount: number;
    totalAmount: number;
    cogsTotal: number;
    amountPaid: number;
    paymentMethod: Sale['paymentMethod'];
    paymentReference?: string;
    customer?: Customer | null;
    forceOfflineQueue?: boolean;
  }) => Promise<Sale | null>;
  onSelectReceipt: (sale: Sale | null) => void;
  onNotify: (msg: string, tone?: 'info' | 'success' | 'error') => void;
}

export function PosPage({
  business,
  products,
  customers,
  sales,
  cart,
  isOnline,
  lastReceiptSale,
  onAddToCart,
  onUpdateQty,
  onClearCart,
  onCheckout,
  onSelectReceipt,
  onNotify
}: PosPageProps) {
  const cur = business.currency;
  const [mobilePane, setMobilePane] = useState<'catalog' | 'cart' | 'history'>('catalog');
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedCategory, setSelectedCategory] = useState('All');

  const [discountInput, setDiscountInput] = useState('0');
  const [paymentMethod, setPaymentMethod] = useState<Sale['paymentMethod']>('MPESA');
  const [paymentRef, setPaymentRef] = useState('');
  const [selectedCustomerId, setSelectedCustomerId] = useState('');
  const [amountPaidInput, setAmountPaidInput] = useState('');
  const [checkingOut, setCheckingOut] = useState(false);

  const categories = useMemo(() => {
    const cats = Array.from(new Set(products.map((p) => p.category || 'General')));
    return ['All', ...cats];
  }, [products]);

  const filteredProducts = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return products.filter((p) => {
      const catOk = selectedCategory === 'All' || p.category === selectedCategory;
      const textOk =
        !q ||
        p.name.toLowerCase().includes(q) ||
        p.sku.toLowerCase().includes(q) ||
        (p.barcode || '').toLowerCase().includes(q);
      return catOk && textOk;
    });
  }, [products, selectedCategory, searchQuery]);

  const subtotal = useMemo(
    () => round2(cart.reduce((acc, i) => acc + i.product.sellingPrice * i.qty, 0)),
    [cart]
  );
  const cogsTotal = useMemo(
    () => round2(cart.reduce((acc, i) => acc + i.product.buyingPrice * i.qty, 0)),
    [cart]
  );
  const discountAmount = Math.min(subtotal, Math.max(0, Number(discountInput) || 0));
  const netAfterDiscount = Math.max(0, subtotal - discountAmount);
  const taxCalc = calculateTaxPortion(netAfterDiscount, business.taxRatePercent, business.taxInclusive);
  const totalAmount = taxCalc.totalAmount;

  const selectedCustomer = customers.find((c) => c.id === selectedCustomerId) ?? null;

  const handleCompleteSale = async (forceOfflineQueue = false) => {
    if (cart.length === 0) {
      onNotify('Add at least one item to the cart.', 'error');
      return;
    }
    const defaultPaid = paymentMethod === 'CREDIT' ? 0 : totalAmount;
    const paid =
      amountPaidInput.trim() !== '' ? Math.max(0, Number(amountPaidInput) || 0) : defaultPaid;

    if (paid < totalAmount - 0.01 && !selectedCustomer) {
      onNotify('Select a Customer account to record credit/partial balance.', 'error');
      return;
    }

    setCheckingOut(true);
    try {
      await onCheckout({
        subtotal,
        discountAmount,
        taxAmount: taxCalc.taxAmount,
        totalAmount,
        cogsTotal,
        amountPaid: paid,
        paymentMethod,
        paymentReference: paymentRef.trim() || undefined,
        customer: selectedCustomer,
        forceOfflineQueue
      });
      setDiscountInput('0');
      setPaymentRef('');
      setAmountPaidInput('');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Checkout failed', 'error');
    } finally {
      setCheckingOut(false);
    }
  };

  const handleRefund = async (sale: Sale) => {
    try {
      await fs.refundSale(business, sale);
      onNotify(`Refunded ${sale.receiptNumber}`, 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Refund failed', 'error');
    }
  };

  return (
    <div className="space-y-4">
      {/* Mobile Pane Switcher */}
      <div className="flex lg:hidden bg-white rounded-xl border border-slate-200 p-1">
        {[
          { id: 'catalog', label: `Catalog (${products.length})` },
          { id: 'cart', label: `Cart (${cart.reduce((a, b) => a + b.qty, 0)})` },
          { id: 'history', label: `Sales (${sales.length})` }
        ].map((tab) => (
          <button
            key={tab.id}
            type="button"
            onClick={() => setMobilePane(tab.id as typeof mobilePane)}
            className={`flex-1 py-2 rounded-lg text-xs font-semibold ${
              mobilePane === tab.id ? 'bg-navy text-white' : 'text-slate-600'
            }`}
          >
            {tab.label}
          </button>
        ))}
      </div>

      {/* Desktop Split Layout */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5 items-start">
        {/* Left Catalog + History Column */}
        <div
          className={`lg:col-span-7 xl:col-span-8 space-y-5 ${
            mobilePane === 'cart' ? 'hidden lg:block' : ''
          }`}
        >
          {mobilePane !== 'history' && (
            <div className="bg-white rounded-2xl border border-slate-200 p-4 sm:p-5 shadow-sm space-y-4">
              <div className="flex flex-col sm:flex-row gap-3">
                <div className="relative flex-1">
                  <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-3" />
                  <input
                    type="text"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder="Search item name, SKU, or scan barcode..."
                    className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm focus:outline-none focus:ring-2 focus:ring-brand-blue"
                  />
                </div>
              </div>

              <div className="flex gap-2 overflow-x-auto pb-1">
                {categories.map((cat) => (
                  <button
                    key={cat}
                    type="button"
                    onClick={() => setSelectedCategory(cat)}
                    className={`px-3.5 py-1.5 rounded-full text-xs font-semibold whitespace-nowrap border ${
                      selectedCategory === cat
                        ? 'bg-navy text-white border-navy'
                        : 'bg-slate-50 text-slate-600 border-slate-200 hover:bg-slate-100'
                    }`}
                  >
                    {cat}
                  </button>
                ))}
              </div>

              {filteredProducts.length === 0 ? (
                <div className="py-12 text-center text-sm text-slate-500">
                  No matching products found. Add items in Inventory to sell from POS.
                </div>
              ) : (
                <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-3 gap-3">
                  {filteredProducts.map((prod) => {
                    const low = prod.quantity <= prod.minStock;
                    return (
                      <button
                        key={prod.id}
                        type="button"
                        onClick={() => onAddToCart(prod)}
                        className="text-left rounded-2xl border border-slate-200 hover:border-brand-blue hover:shadow-md p-3.5 bg-white transition flex flex-col justify-between min-h-[110px]"
                      >
                        <div>
                          <div className="flex items-start justify-between gap-2">
                            <div className="font-semibold text-sm text-slate-900 line-clamp-2">
                              {prod.name}
                            </div>
                            <span
                              className={`px-2 py-0.5 rounded-full text-[10px] font-bold shrink-0 ${
                                low ? 'bg-red-50 text-brand-red' : 'bg-emerald-50 text-brand-emerald'
                              }`}
                            >
                              {prod.quantity} {prod.unit}
                            </span>
                          </div>
                          <div className="text-[11px] text-slate-500 mt-1">
                            {prod.category} • {prod.sku}
                          </div>
                        </div>
                        <div className="mt-3 pt-2 border-t border-slate-100 flex items-center justify-between">
                          <span className="font-display font-bold text-sm text-brand-blue">
                            {formatMoney(prod.sellingPrice, cur)}
                          </span>
                          <span className="text-xs font-semibold text-slate-600">+ Add</span>
                        </div>
                      </button>
                    );
                  })}
                </div>
              )}
            </div>
          )}

          {/* Sales History Table */}
          <div
            className={`bg-white rounded-2xl border border-slate-200 p-4 sm:p-5 shadow-sm ${
              mobilePane === 'catalog' ? 'hidden lg:block' : ''
            }`}
          >
            <h3 className="font-display font-bold text-base text-slate-900 mb-3">
              Sales History & Receipts
            </h3>
            {sales.length === 0 ? (
              <p className="text-sm text-slate-500 py-4">No sales recorded yet.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-xs">
                  <thead>
                    <tr className="border-b border-slate-200 text-slate-500 uppercase">
                      <th className="py-2 pr-3">Receipt</th>
                      <th className="py-2 pr-3">Items</th>
                      <th className="py-2 pr-3">Method</th>
                      <th className="py-2 pr-3">Total</th>
                      <th className="py-2 pr-3">Status</th>
                      <th className="py-2 text-right">Actions</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-100">
                    {sales.slice(0, 20).map((s) => (
                      <tr key={s.id} className="hover:bg-slate-50">
                        <td className="py-2.5 pr-3 font-mono font-semibold text-slate-800">
                          {s.receiptNumber}
                        </td>
                        <td className="py-2.5 pr-3 text-slate-700 max-w-[200px] truncate">
                          {s.itemsSummary}
                        </td>
                        <td className="py-2.5 pr-3">{s.paymentMethod}</td>
                        <td className="py-2.5 pr-3 font-semibold text-slate-900">
                          {formatMoney(s.totalAmount, cur)}
                        </td>
                        <td className="py-2.5 pr-3">
                          <span
                            className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                              s.status === 'REFUNDED'
                                ? 'bg-red-50 text-brand-red'
                                : s.balanceDue > 0
                                  ? 'bg-amber-50 text-amber-700'
                                  : 'bg-emerald-50 text-brand-emerald'
                            }`}
                          >
                            {s.status}
                          </span>
                        </td>
                        <td className="py-2.5 text-right space-x-2 whitespace-nowrap">
                          <button
                            type="button"
                            onClick={() => onSelectReceipt(s)}
                            className="text-brand-blue font-semibold hover:underline"
                          >
                            Receipt
                          </button>
                          {s.status !== 'REFUNDED' && (
                            <button
                              type="button"
                              onClick={() => handleRefund(s)}
                              className="text-brand-red font-semibold hover:underline inline-flex items-center gap-0.5"
                            >
                              <RotateCcw className="w-3 h-3" /> Refund
                            </button>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>

        {/* Right Checkout Cart */}
        <div
          className={`lg:col-span-5 xl:col-span-4 bg-white rounded-2xl border border-slate-200 p-5 shadow-sm lg:sticky lg:top-20 ${
            mobilePane !== 'cart' ? 'hidden lg:block' : ''
          }`}
        >
          <div className="flex items-center justify-between pb-3 border-b border-slate-100">
            <div className="flex items-center gap-2">
              <ShoppingBag className="w-5 h-5 text-brand-blue" />
              <h2 className="font-display font-bold text-lg text-slate-900">Current Cart</h2>
            </div>
            {cart.length > 0 && (
              <button
                type="button"
                onClick={onClearCart}
                className="text-xs font-semibold text-brand-red hover:underline inline-flex items-center gap-1"
              >
                <Trash2 className="w-3.5 h-3.5" /> Clear
              </button>
            )}
          </div>

          {cart.length === 0 ? (
            <div className="py-10 text-center text-sm text-slate-500">
              Select products from the catalog to start a transaction.
            </div>
          ) : (
            <div className="divide-y divide-slate-100 max-h-64 overflow-y-auto my-2">
              {cart.map((item) => (
                <div key={item.product.id} className="py-2.5 flex items-center justify-between gap-2">
                  <div className="min-w-0">
                    <div className="text-sm font-semibold text-slate-900 truncate">
                      {item.product.name}
                    </div>
                    <div className="text-xs text-slate-500">
                      {formatMoney(item.product.sellingPrice, cur)} × {item.qty}
                    </div>
                  </div>
                  <div className="flex items-center gap-1.5 shrink-0">
                    <button
                      type="button"
                      onClick={() => onUpdateQty(item.product.id, item.qty - 1)}
                      className="w-8 h-8 rounded-lg border border-slate-200 flex items-center justify-center hover:bg-slate-100"
                      aria-label={`Decrease ${item.product.name}`}
                    >
                      <Minus className="w-3.5 h-3.5" />
                    </button>
                    <span className="w-7 text-center text-xs font-bold">{item.qty}</span>
                    <button
                      type="button"
                      onClick={() => onUpdateQty(item.product.id, item.qty + 1)}
                      className="w-8 h-8 rounded-lg border border-slate-200 flex items-center justify-center hover:bg-slate-100"
                      aria-label={`Increase ${item.product.name}`}
                    >
                      <Plus className="w-3.5 h-3.5" />
                    </button>
                  </div>
                </div>
              ))}
            </div>
          )}

          {/* Checkout Controls */}
          <div className="pt-3 border-t border-slate-100 space-y-3">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-[11px] font-semibold text-slate-600 mb-1">
                  Discount ({cur})
                </label>
                <input
                  type="number"
                  min="0"
                  value={discountInput}
                  onChange={(e) => setDiscountInput(e.target.value)}
                  className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs"
                />
              </div>
              <div>
                <label className="block text-[11px] font-semibold text-slate-600 mb-1">Customer</label>
                <select
                  value={selectedCustomerId}
                  onChange={(e) => setSelectedCustomerId(e.target.value)}
                  className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs bg-white"
                >
                  <option value="">Walk-in Customer</option>
                  {customers.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name} ({c.phone})
                    </option>
                  ))}
                </select>
              </div>
            </div>

            <div>
              <label className="block text-[11px] font-semibold text-slate-600 mb-1.5">
                Payment Method
              </label>
              <div className="grid grid-cols-5 gap-1.5">
                {(['MPESA', 'CASH', 'BANK', 'CREDIT', 'SPLIT'] as const).map((m) => (
                  <button
                    key={m}
                    type="button"
                    onClick={() => setPaymentMethod(m)}
                    className={`py-2 rounded-lg text-[11px] font-bold border ${
                      paymentMethod === m
                        ? 'bg-navy text-white border-navy'
                        : 'bg-slate-50 text-slate-700 border-slate-200'
                    }`}
                  >
                    {m}
                  </button>
                ))}
              </div>
            </div>

            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className="block text-[11px] font-semibold text-slate-600 mb-1">
                  Amount Paid (opt.)
                </label>
                <input
                  type="number"
                  min="0"
                  value={amountPaidInput}
                  onChange={(e) => setAmountPaidInput(e.target.value)}
                  placeholder={paymentMethod === 'CREDIT' ? '0' : String(totalAmount)}
                  className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs"
                />
              </div>
              <div>
                <label className="block text-[11px] font-semibold text-slate-600 mb-1">
                  M-PESA / Bank Ref
                </label>
                <input
                  type="text"
                  value={paymentRef}
                  onChange={(e) => setPaymentRef(e.target.value)}
                  placeholder="e.g. QK84T92L"
                  className="w-full rounded-xl border border-slate-200 px-3 py-2 text-xs"
                />
              </div>
            </div>

            <div className="rounded-xl bg-slate-50 p-3 space-y-1 text-xs">
              <div className="flex justify-between text-slate-600">
                <span>Subtotal</span>
                <span>{formatMoney(subtotal, cur)}</span>
              </div>
              {discountAmount > 0 && (
                <div className="flex justify-between text-brand-emerald">
                  <span>Discount</span>
                  <span>-{formatMoney(discountAmount, cur)}</span>
                </div>
              )}
              {taxCalc.taxAmount > 0 && (
                <div className="flex justify-between text-slate-600">
                  <span>
                    VAT ({business.taxRatePercent}% {business.taxInclusive ? 'incl.' : 'excl.'})
                  </span>
                  <span>{formatMoney(taxCalc.taxAmount, cur)}</span>
                </div>
              )}
              <div className="flex justify-between text-base font-display font-bold text-slate-900 pt-1 border-t border-slate-200">
                <span>Total Due</span>
                <span>{formatMoney(totalAmount, cur)}</span>
              </div>
            </div>

            <button
              type="button"
              disabled={checkingOut || cart.length === 0}
              onClick={() => handleCompleteSale(false)}
              className="w-full min-h-[48px] rounded-xl bg-brand-emerald hover:bg-emerald-700 text-white font-semibold text-sm flex items-center justify-center gap-2 shadow-sm disabled:opacity-50"
            >
              {isOnline ? <CheckCircle2 className="w-4 h-4" /> : <WifiOff className="w-4 h-4" />}
              {checkingOut
                ? 'Processing...'
                : isOnline
                  ? `Complete Sale (${formatMoney(totalAmount, cur)})`
                  : `Queue Offline Sale (${formatMoney(totalAmount, cur)})`}
            </button>

            {isOnline && cart.length > 0 && (
              <button
                type="button"
                disabled={checkingOut}
                onClick={() => handleCompleteSale(true)}
                className="w-full py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-600 hover:bg-slate-50"
              >
                Save to Offline Outbox Instead
              </button>
            )}
          </div>
        </div>
      </div>

      {/* Receipt Modal */}
      {lastReceiptSale && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl border border-slate-200">
            <div className="flex items-center justify-between pb-3 border-b border-slate-100">
              <div>
                <h3 className="font-display font-bold text-lg text-slate-900">Digital Receipt</h3>
                <p className="text-xs text-slate-500">
                  {lastReceiptSale.receiptNumber} • {formatTimestamp(lastReceiptSale.createdAt)}
                </p>
              </div>
              <button
                type="button"
                onClick={() => onSelectReceipt(null)}
                className="p-2 rounded-lg hover:bg-slate-100"
                aria-label="Close receipt"
              >
                <X className="w-5 h-5" />
              </button>
            </div>

            <pre className="mt-4 bg-slate-950 text-emerald-300 font-mono text-xs p-4 rounded-xl overflow-x-auto leading-relaxed">
              {buildReceiptText(business, lastReceiptSale)}
            </pre>

            <div className="mt-5 flex flex-wrap gap-2 justify-end">
              <button
                type="button"
                onClick={() => window.print()}
                className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl border border-slate-300 text-xs font-semibold text-slate-700 hover:bg-slate-50"
              >
                <Printer className="w-4 h-4" /> Print
              </button>
              <button
                type="button"
                onClick={() => openWhatsAppShare(buildReceiptText(business, lastReceiptSale))}
                className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-brand-emerald text-white text-xs font-semibold hover:bg-emerald-700"
              >
                <Share2 className="w-4 h-4" /> Share WhatsApp
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
