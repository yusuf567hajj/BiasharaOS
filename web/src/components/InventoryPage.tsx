import { useMemo, useState } from 'react';
import {
  Archive,
  ArrowLeftRight,
  Boxes,
  ClipboardList,
  Plus,
  Search,
  Truck,
  X
} from 'lucide-react';
import type {
  Business,
  Product,
  PurchaseOrder,
  StockMovement,
  Supplier
} from '../types/biashara';
import { formatMoney, formatTimestamp } from '../utils/formatters';
import * as fs from '../services/firestoreService';

interface InventoryPageProps {
  business: Business;
  products: Product[];
  stockMovements: StockMovement[];
  suppliers: Supplier[];
  purchaseOrders: PurchaseOrder[];
  activeBranch: string;
  onNotify: (msg: string, tone?: 'info' | 'success' | 'error') => void;
}

export function InventoryPage({
  business,
  products,
  stockMovements,
  suppliers,
  purchaseOrders,
  activeBranch,
  onNotify
}: InventoryPageProps) {
  const cur = business.currency;
  const [subTab, setSubTab] = useState<'products' | 'movements' | 'suppliers'>('products');
  const [search, setSearch] = useState('');

  // Add Product modal
  const [showAddProduct, setShowAddProduct] = useState(false);
  const [pName, setPName] = useState('');
  const [pSku, setPSku] = useState('');
  const [pBarcode, setPBarcode] = useState('');
  const [pCategory, setPCategory] = useState('General');
  const [pUnit, setPUnit] = useState('Pcs');
  const [pBuying, setPBuying] = useState('');
  const [pSelling, setPSelling] = useState('');
  const [pQty, setPQty] = useState('0');
  const [pMinStock, setPMinStock] = useState('5');
  const [pSupplier, setPSupplier] = useState('');
  const [pBatch, setPBatch] = useState('');
  const [pExpiry, setPExpiry] = useState('');

  // Adjust Stock modal
  const [adjustProduct, setAdjustProduct] = useState<Product | null>(null);
  const [adjustDelta, setAdjustDelta] = useState('');
  const [adjustType, setAdjustType] = useState<StockMovement['movementType']>('RESTOCK');
  const [adjustReason, setAdjustReason] = useState('');

  // Add Supplier modal
  const [showAddSupplier, setShowAddSupplier] = useState(false);
  const [sName, setSName] = useState('');
  const [sPhone, setSPhone] = useState('');
  const [sCategory, setSCategory] = useState('Wholesale');
  const [sItems, setSItems] = useState('');
  const [sOwed, setSOwed] = useState('0');

  // Add Purchase Order modal
  const [showAddPo, setShowAddPo] = useState(false);
  const [poSupplierId, setPoSupplierId] = useState('');
  const [poItems, setPoItems] = useState('');
  const [poCost, setPoCost] = useState('');
  const [poInvoice, setPoInvoice] = useState('');

  const filteredProducts = useMemo(() => {
    const q = search.trim().toLowerCase();
    if (!q) return products;
    return products.filter(
      (p) =>
        p.name.toLowerCase().includes(q) ||
        p.sku.toLowerCase().includes(q) ||
        (p.barcode || '').toLowerCase().includes(q)
    );
  }, [products, search]);

  const costVal = products.reduce((a, p) => a + p.buyingPrice * p.quantity, 0);
  const retailVal = products.reduce((a, p) => a + p.sellingPrice * p.quantity, 0);
  const lowCount = products.filter((p) => p.quantity <= p.minStock).length;

  const handleCreateProduct = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await fs.addProduct(business.id, business.ownerId, business.memberUids, {
        name: pName,
        sku: pSku,
        barcode: pBarcode || undefined,
        category: pCategory || 'General',
        unit: pUnit || 'Pcs',
        buyingPrice: Number(pBuying) || 0,
        sellingPrice: Number(pSelling) || 0,
        quantity: Number(pQty) || 0,
        minStock: Number(pMinStock) || 0,
        reorderQty: Math.max(5, Number(pMinStock) * 2 || 10),
        supplierName: pSupplier || undefined,
        batchNumber: pBatch || undefined,
        expiryDateLabel: pExpiry || undefined,
        archived: false
      });
      setShowAddProduct(false);
      setPName('');
      setPSku('');
      setPBarcode('');
      setPBuying('');
      setPSelling('');
      setPQty('0');
      onNotify('Product added with opening stock ledger entry.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to add product', 'error');
    }
  };

  const handleAdjustStock = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!adjustProduct) return;
    try {
      const branch =
        activeBranch === 'All Branches' ? business.branches[0] || 'Main Branch' : activeBranch;
      await fs.adjustStockTraceably(
        business.id,
        adjustProduct,
        Number(adjustDelta) || 0,
        adjustType,
        adjustReason,
        branch
      );
      setAdjustProduct(null);
      setAdjustDelta('');
      setAdjustReason('');
      onNotify('Traceable stock movement recorded.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Adjustment failed', 'error');
    }
  };

  const handleCreateSupplier = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await fs.addSupplier(business, {
        name: sName,
        phone: sPhone,
        category: sCategory,
        productsSummary: sItems,
        unitPriceHint: 0,
        balanceOwed: Number(sOwed) || 0,
        rating: 4.8
      });
      setShowAddSupplier(false);
      setSName('');
      setSPhone('');
      setSItems('');
      onNotify('Supplier saved.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to save supplier', 'error');
    }
  };

  const handleCreatePo = async (e: React.FormEvent) => {
    e.preventDefault();
    const sup = suppliers.find((s) => s.id === poSupplierId) ?? suppliers[0];
    if (!sup) {
      onNotify('Add a supplier first before creating a Purchase Order.', 'error');
      return;
    }
    try {
      await fs.createPurchaseOrder(business, {
        supplierId: sup.id,
        supplierName: sup.name,
        itemsSummary: poItems,
        totalCost: Number(poCost) || 0,
        branchName: activeBranch === 'All Branches' ? business.branches[0] : activeBranch,
        invoiceRef: poInvoice || undefined
      });
      setShowAddPo(false);
      setPoItems('');
      setPoCost('');
      setPoInvoice('');
      onNotify('Purchase Order created.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to create PO', 'error');
    }
  };

  return (
    <div className="space-y-6">
      {/* Header & Valuation Cards */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">Inventory & Supply Chain</h1>
          <p className="text-sm text-slate-600">
            Real-time SKU valuation, immutable stock movement audit logs & supplier POs
          </p>
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => setShowAddProduct(true)}
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-brand-blue hover:bg-blue-700 text-white text-xs font-semibold shadow-sm"
          >
            <Plus className="w-4 h-4" /> Add Product
          </button>
          <button
            type="button"
            onClick={() => setShowAddSupplier(true)}
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700"
          >
            <Truck className="w-4 h-4" /> Add Supplier
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm">
          <div className="text-xs font-semibold text-slate-500 uppercase">Cost Valuation</div>
          <div className="mt-1 font-display text-xl font-bold text-slate-900">
            {formatMoney(costVal, cur)}
          </div>
        </div>
        <div className="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm">
          <div className="text-xs font-semibold text-slate-500 uppercase">Retail Valuation</div>
          <div className="mt-1 font-display text-xl font-bold text-brand-emerald">
            {formatMoney(retailVal, cur)}
          </div>
        </div>
        <div className="bg-white rounded-2xl border border-slate-200 p-4 shadow-sm">
          <div className="text-xs font-semibold text-slate-500 uppercase">Active SKUs / Alerts</div>
          <div className="mt-1 font-display text-xl font-bold text-slate-900">
            {products.length} SKUs{' '}
            <span className="text-sm font-semibold text-amber-600">({lowCount} low stock)</span>
          </div>
        </div>
      </div>

      {/* Sub-tabs */}
      <div className="flex gap-2 border-b border-slate-200">
        {[
          { id: 'products', label: `Products (${products.length})`, icon: Boxes },
          { id: 'movements', label: `Stock Audit Log (${stockMovements.length})`, icon: ClipboardList },
          { id: 'suppliers', label: `Suppliers & POs (${suppliers.length})`, icon: Truck }
        ].map((t) => (
          <button
            key={t.id}
            type="button"
            onClick={() => setSubTab(t.id as typeof subTab)}
            className={`inline-flex items-center gap-2 px-4 py-3 text-xs sm:text-sm font-semibold border-b-2 transition ${
              subTab === t.id
                ? 'border-brand-blue text-brand-blue'
                : 'border-transparent text-slate-600 hover:text-slate-900'
            }`}
          >
            <t.icon className="w-4 h-4" />
            {t.label}
          </button>
        ))}
      </div>

      {/* Tab 1: Products */}
      {subTab === 'products' && (
        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-4">
          <div className="relative max-w-md">
            <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-3" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Filter products by name, SKU, or barcode..."
              className="w-full pl-10 pr-4 py-2.5 rounded-xl border border-slate-200 text-sm"
            />
          </div>

          {filteredProducts.length === 0 ? (
            <div className="py-10 text-center text-sm text-slate-500">
              No products match your filter. Click "Add Product" to start tracking stock.
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead>
                  <tr className="border-b border-slate-200 text-slate-500 uppercase">
                    <th className="py-2.5 pr-3">Product</th>
                    <th className="py-2.5 pr-3">SKU</th>
                    <th className="py-2.5 pr-3">Buy</th>
                    <th className="py-2.5 pr-3">Sell</th>
                    <th className="py-2.5 pr-3">Stock</th>
                    <th className="py-2.5 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {filteredProducts.map((p) => {
                    const low = p.quantity <= p.minStock;
                    return (
                      <tr key={p.id} className="hover:bg-slate-50">
                        <td className="py-3 pr-3">
                          <div className="font-semibold text-slate-900">{p.name}</div>
                          <div className="text-[11px] text-slate-500">
                            {p.category}
                            {p.batchNumber ? ` • Batch ${p.batchNumber}` : ''}
                            {p.expiryDateLabel ? ` • Exp ${p.expiryDateLabel}` : ''}
                          </div>
                        </td>
                        <td className="py-3 pr-3 font-mono text-slate-600">{p.sku}</td>
                        <td className="py-3 pr-3">{formatMoney(p.buyingPrice, cur)}</td>
                        <td className="py-3 pr-3 font-semibold text-slate-900">
                          {formatMoney(p.sellingPrice, cur)}
                        </td>
                        <td className="py-3 pr-3">
                          <span
                            className={`px-2.5 py-1 rounded-full text-[11px] font-bold ${
                              low ? 'bg-red-50 text-brand-red' : 'bg-emerald-50 text-brand-emerald'
                            }`}
                          >
                            {p.quantity} {p.unit}
                          </span>
                        </td>
                        <td className="py-3 text-right space-x-2 whitespace-nowrap">
                          <button
                            type="button"
                            onClick={() => {
                              setAdjustProduct(p);
                              setAdjustDelta('10');
                              setAdjustReason('Restock delivery');
                            }}
                            className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-blue-50 text-brand-blue font-semibold hover:bg-blue-100"
                          >
                            <ArrowLeftRight className="w-3.5 h-3.5" /> Adjust
                          </button>
                          <button
                            type="button"
                            onClick={async () => {
                              await fs.archiveProduct(business.id, p);
                              onNotify(`Archived ${p.name}`, 'info');
                            }}
                            className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-slate-100 text-slate-600 font-semibold hover:bg-slate-200"
                          >
                            <Archive className="w-3.5 h-3.5" /> Archive
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* Tab 2: Stock Movements */}
      {subTab === 'movements' && (
        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <h3 className="font-display font-bold text-base text-slate-900 mb-3">
            Immutable Stock Movement Ledger
          </h3>
          {stockMovements.length === 0 ? (
            <p className="text-sm text-slate-500 py-4">No stock movements recorded yet.</p>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs">
                <thead>
                  <tr className="border-b border-slate-200 text-slate-500 uppercase">
                    <th className="py-2 pr-3">Product</th>
                    <th className="py-2 pr-3">Type</th>
                    <th className="py-2 pr-3">Delta</th>
                    <th className="py-2 pr-3">Qty Change</th>
                    <th className="py-2 pr-3">Reason & Actor</th>
                    <th className="py-2 pr-3">Time</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100">
                  {stockMovements.slice(0, 40).map((m) => (
                    <tr key={m.id}>
                      <td className="py-2.5 pr-3 font-semibold text-slate-900">{m.productName}</td>
                      <td className="py-2.5 pr-3 font-mono text-[11px]">{m.movementType}</td>
                      <td
                        className={`py-2.5 pr-3 font-bold ${
                          m.quantityDelta >= 0 ? 'text-brand-emerald' : 'text-brand-red'
                        }`}
                      >
                        {m.quantityDelta >= 0 ? `+${m.quantityDelta}` : m.quantityDelta}
                      </td>
                      <td className="py-2.5 pr-3 text-slate-600">
                        {m.previousQty} → {m.newQty}
                      </td>
                      <td className="py-2.5 pr-3 text-slate-600">
                        {m.reason} ({m.actorName})
                      </td>
                      <td className="py-2.5 pr-3 text-slate-500">{formatTimestamp(m.createdAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
      )}

      {/* Tab 3: Suppliers & Purchase Orders */}
      {subTab === 'suppliers' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
            <div className="flex items-center justify-between mb-4">
              <h3 className="font-display font-bold text-base text-slate-900">Registered Suppliers</h3>
              <button
                type="button"
                onClick={() => setShowAddSupplier(true)}
                className="text-xs font-semibold text-brand-blue hover:underline"
              >
                + New Supplier
              </button>
            </div>
            {suppliers.length === 0 ? (
              <p className="text-sm text-slate-500">No suppliers added yet.</p>
            ) : (
              <div className="divide-y divide-slate-100">
                {suppliers.map((s) => (
                  <div key={s.id} className="py-3 flex items-center justify-between">
                    <div>
                      <div className="font-semibold text-sm text-slate-900">{s.name}</div>
                      <div className="text-xs text-slate-500">
                        {s.phone} • {s.category} • {s.productsSummary}
                      </div>
                    </div>
                    {s.balanceOwed > 0 && (
                      <span className="px-2.5 py-1 rounded-full bg-amber-50 text-amber-800 text-xs font-bold">
                        Owed {formatMoney(s.balanceOwed, cur)}
                      </span>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
            <div className="flex items-center justify-between mb-4">
              <h3 className="font-display font-bold text-base text-slate-900">Purchase Orders</h3>
              <button
                type="button"
                onClick={() => {
                  if (suppliers.length > 0 && !poSupplierId) setPoSupplierId(suppliers[0].id);
                  setShowAddPo(true);
                }}
                className="px-3 py-1.5 rounded-xl bg-navy text-white text-xs font-semibold"
              >
                + Create PO
              </button>
            </div>
            {purchaseOrders.length === 0 ? (
              <p className="text-sm text-slate-500">No purchase orders recorded yet.</p>
            ) : (
              <div className="divide-y divide-slate-100">
                {purchaseOrders.map((po) => (
                  <div key={po.id} className="py-3 flex items-center justify-between gap-3">
                    <div>
                      <div className="font-semibold text-sm text-slate-900">
                        {po.supplierName} • {formatMoney(po.totalCost, cur)}
                      </div>
                      <div className="text-xs text-slate-500">{po.itemsSummary}</div>
                    </div>
                    <div className="flex items-center gap-2">
                      <span className="px-2.5 py-1 rounded-full bg-slate-100 text-slate-700 text-[11px] font-bold">
                        {po.status}
                      </span>
                      {po.status === 'ORDERED' && (
                        <button
                          type="button"
                          onClick={() => fs.advancePurchaseOrderStatus(business, po, 'RECEIVED')}
                          className="text-xs font-semibold text-brand-blue hover:underline"
                        >
                          Mark Received
                        </button>
                      )}
                      {po.status === 'RECEIVED' && (
                        <button
                          type="button"
                          onClick={() => fs.advancePurchaseOrderStatus(business, po, 'PAID')}
                          className="text-xs font-semibold text-brand-emerald hover:underline"
                        >
                          Mark Paid
                        </button>
                      )}
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {/* Add Product Modal */}
      {showAddProduct && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <form
            onSubmit={handleCreateProduct}
            className="bg-white rounded-2xl max-w-lg w-full p-6 shadow-2xl space-y-4 max-h-[90vh] overflow-y-auto"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">Add Catalog Product</h3>
              <button type="button" onClick={() => setShowAddProduct(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
              <div className="sm:col-span-2">
                <label className="block text-xs font-semibold text-slate-700 mb-1">Name *</label>
                <input
                  required
                  value={pName}
                  onChange={(e) => setPName(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">SKU</label>
                <input
                  value={pSku}
                  onChange={(e) => setPSku(e.target.value)}
                  placeholder="Auto if empty"
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Barcode</label>
                <input
                  value={pBarcode}
                  onChange={(e) => setPBarcode(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Category</label>
                <input
                  value={pCategory}
                  onChange={(e) => setPCategory(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Unit</label>
                <input
                  value={pUnit}
                  onChange={(e) => setPUnit(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Buying Price</label>
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={pBuying}
                  onChange={(e) => setPBuying(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Selling Price *</label>
                <input
                  required
                  type="number"
                  min="0"
                  step="0.01"
                  value={pSelling}
                  onChange={(e) => setPSelling(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Opening Qty</label>
                <input
                  type="number"
                  min="0"
                  value={pQty}
                  onChange={(e) => setPQty(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Min Stock Alert</label>
                <input
                  type="number"
                  min="0"
                  value={pMinStock}
                  onChange={(e) => setPMinStock(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Batch (Pharmacy/Agri)</label>
                <input
                  value={pBatch}
                  onChange={(e) => setPBatch(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1">Expiry Date</label>
                <input
                  value={pExpiry}
                  onChange={(e) => setPExpiry(e.target.value)}
                  placeholder="2027-06"
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
              <div className="sm:col-span-2">
                <label className="block text-xs font-semibold text-slate-700 mb-1">Preferred Supplier</label>
                <input
                  value={pSupplier}
                  onChange={(e) => setPSupplier(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
                />
              </div>
            </div>
            <div className="flex justify-end gap-2 pt-2">
              <button
                type="button"
                onClick={() => setShowAddProduct(false)}
                className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="px-5 py-2 rounded-xl bg-brand-blue text-white text-xs font-semibold"
              >
                Save Product
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Adjust Stock Modal */}
      {adjustProduct && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <form
            onSubmit={handleAdjustStock}
            className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">Adjust Stock: {adjustProduct.name}</h3>
              <button type="button" onClick={() => setAdjustProduct(null)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="text-xs text-slate-500">
              Current Stock: <strong>{adjustProduct.quantity} {adjustProduct.unit}</strong>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Movement Type</label>
              <select
                value={adjustType}
                onChange={(e) => setAdjustType(e.target.value as StockMovement['movementType'])}
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm bg-white"
              >
                <option value="RESTOCK">RESTOCK (+)</option>
                <option value="ADJUSTMENT">ADJUSTMENT (+/-)</option>
                <option value="RETURN">RETURN (+)</option>
                <option value="TRANSFER">TRANSFER (+/-)</option>
              </select>
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">
                Quantity Delta (e.g. 20 or -3)
              </label>
              <input
                required
                type="number"
                value={adjustDelta}
                onChange={(e) => setAdjustDelta(e.target.value)}
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-slate-700 mb-1">Mandatory Audit Reason *</label>
              <input
                required
                value={adjustReason}
                onChange={(e) => setAdjustReason(e.target.value)}
                placeholder="e.g. Supplier delivery note #104 / Damaged pack"
                className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setAdjustProduct(null)}
                className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="px-5 py-2 rounded-xl bg-brand-emerald text-white text-xs font-semibold"
              >
                Commit Stock Ledger
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Add Supplier Modal */}
      {showAddSupplier && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <form
            onSubmit={handleCreateSupplier}
            className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">Add Supplier</h3>
              <button type="button" onClick={() => setShowAddSupplier(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <input
              required
              value={sName}
              onChange={(e) => setSName(e.target.value)}
              placeholder="Supplier Name *"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              required
              value={sPhone}
              onChange={(e) => setSPhone(e.target.value)}
              placeholder="Phone (e.g. +2547...)"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              value={sCategory}
              onChange={(e) => setSCategory(e.target.value)}
              placeholder="Category"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              value={sItems}
              onChange={(e) => setSItems(e.target.value)}
              placeholder="Supplied Products Summary"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              type="number"
              min="0"
              value={sOwed}
              onChange={(e) => setSOwed(e.target.value)}
              placeholder="Opening Balance Owed"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowAddSupplier(false)}
                className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="px-5 py-2 rounded-xl bg-brand-blue text-white text-xs font-semibold"
              >
                Save Supplier
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Create PO Modal */}
      {showAddPo && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <form
            onSubmit={handleCreatePo}
            className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">Create Purchase Order</h3>
              <button type="button" onClick={() => setShowAddPo(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <select
              value={poSupplierId}
              onChange={(e) => setPoSupplierId(e.target.value)}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              {suppliers.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name}
                </option>
              ))}
            </select>
            <input
              required
              value={poItems}
              onChange={(e) => setPoItems(e.target.value)}
              placeholder="Items summary (e.g. 50x Cooking Oil 2L)"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              required
              type="number"
              min="1"
              value={poCost}
              onChange={(e) => setPoCost(e.target.value)}
              placeholder={`Total Cost (${cur})`}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              value={poInvoice}
              onChange={(e) => setPoInvoice(e.target.value)}
              placeholder="Invoice / LPO Reference (opt.)"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowAddPo(false)}
                className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="px-5 py-2 rounded-xl bg-navy text-white text-xs font-semibold"
              >
                Create PO
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
