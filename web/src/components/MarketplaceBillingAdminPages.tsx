import { useState } from 'react';
import {
  BadgeCheck,
  Building2,
  CheckCircle2,
  Download,
  Lock,
  LogOut,
  Plus,
  ShieldAlert,
  Store,
  UserPlus,
  X
} from 'lucide-react';
import {
  STAFF_ROLES,
  SUBSCRIPTION_PLANS,
  type AuditLog,
  type Business,
  type MarketplaceListing,
  type Sale,
  type StaffMember,
  type SubscriptionOrder,
  type SubscriptionPlanInfo,
  type UserProfile
} from '../types/biashara';
import { buildSalesCsv, downloadTextFile, formatMoney, formatTimestamp } from '../utils/formatters';
import * as fs from '../services/firestoreService';

// 1. B2B Marketplace
export function MarketplacePage({
  business,
  listings,
  onNotify
}: {
  business: Business;
  listings: MarketplaceListing[];
  onNotify: (msg: string, tone?: 'info' | 'success' | 'error') => void;
}) {
  const [verifiedOnly, setVerifiedOnly] = useState(false);
  const [showPublish, setShowPublish] = useState(false);
  const [productName, setProductName] = useState('');
  const [category, setCategory] = useState('Wholesale');
  const [unit, setUnit] = useState('Bale');
  const [price, setPrice] = useState('');
  const [minQty, setMinQty] = useState('5');

  const visible = verifiedOnly ? listings.filter((l) => l.verified) : listings;

  const handlePublish = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await fs.publishMarketplaceListing({
        business,
        productName,
        category,
        unit,
        wholesalePrice: Number(price) || 0,
        minOrderQty: Number(minQty) || 1
      });
      setShowPublish(false);
      setProductName('');
      setPrice('');
      onNotify('Wholesale listing published to B2B Marketplace.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to publish', 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">B2B Wholesale Marketplace</h1>
          <p className="text-sm text-slate-600">
            Connect directly with verified wholesale distributors across East Africa
          </p>
        </div>
        <div className="flex gap-2">
          <button
            type="button"
            onClick={() => setVerifiedOnly((v) => !v)}
            className={`px-3.5 py-2.5 rounded-xl text-xs font-semibold border ${
              verifiedOnly
                ? 'bg-brand-emerald text-white border-brand-emerald'
                : 'bg-white text-slate-700 border-slate-200'
            }`}
          >
            Verified Suppliers Only
          </button>
          <button
            type="button"
            onClick={() => setShowPublish(true)}
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-brand-blue text-white text-xs font-semibold"
          >
            <Plus className="w-4 h-4" /> Publish Listing
          </button>
        </div>
      </div>

      {visible.length === 0 ? (
        <div className="bg-white rounded-2xl border border-slate-200 p-10 text-center text-sm text-slate-500">
          No wholesale listings match your filter yet. Publish your first B2B offer above.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {visible.map((item) => (
            <div key={item.id} className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-3">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <h3 className="font-display font-bold text-base text-slate-900">{item.productName}</h3>
                  <div className="text-xs text-slate-500">
                    {item.supplierName} • {item.county}
                  </div>
                </div>
                {item.verified && (
                  <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full bg-emerald-50 text-brand-emerald text-[11px] font-bold">
                    <BadgeCheck className="w-3.5 h-3.5" /> Verified
                  </span>
                )}
              </div>
              <div className="text-xl font-display font-bold text-brand-blue">
                {formatMoney(item.wholesalePrice, item.currency)} / {item.unit}
              </div>
              <div className="text-xs text-slate-500">
                Min Order Qty: {item.minOrderQty} {item.unit} • Category: {item.category}
              </div>
            </div>
          ))}
        </div>
      )}

      {showPublish && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <form onSubmit={handlePublish} className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">Publish Wholesale Offer</h3>
              <button type="button" onClick={() => setShowPublish(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <input
              required
              value={productName}
              onChange={(e) => setProductName(e.target.value)}
              placeholder="Wholesale Item Name *"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <div className="grid grid-cols-2 gap-3">
              <input
                value={category}
                onChange={(e) => setCategory(e.target.value)}
                placeholder="Category"
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
              <input
                value={unit}
                onChange={(e) => setUnit(e.target.value)}
                placeholder="Unit (Bale, Carton)"
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div className="grid grid-cols-2 gap-3">
              <input
                required
                type="number"
                min="1"
                value={price}
                onChange={(e) => setPrice(e.target.value)}
                placeholder={`Wholesale Price (${business.currency})`}
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
              <input
                type="number"
                min="1"
                value={minQty}
                onChange={(e) => setMinQty(e.target.value)}
                placeholder="MOQ"
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowPublish(false)}
                className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold"
              >
                Cancel
              </button>
              <button type="submit" className="px-5 py-2 rounded-xl bg-brand-blue text-white text-xs font-semibold">
                Publish
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}

// 2. Subscriptions & M-PESA Billing
export function BillingPage({
  business,
  orders,
  onSubscribe
}: {
  business: Business;
  orders: SubscriptionOrder[];
  onSubscribe: (params: {
    plan: SubscriptionPlanInfo;
    billingCycle: 'MONTHLY' | 'ANNUAL';
    mpesaPhone: string;
    manualReceiptCode?: string;
  }) => Promise<void>;
}) {
  const [cycle, setCycle] = useState<'MONTHLY' | 'ANNUAL'>('MONTHLY');
  const [selectedPlan, setSelectedPlan] = useState<SubscriptionPlanInfo | null>(null);
  const [phone, setPhone] = useState('2547');
  const [receiptCode, setReceiptCode] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedPlan) return;
    setSubmitting(true);
    try {
      await onSubscribe({
        plan: selectedPlan,
        billingCycle: cycle,
        mpesaPhone: phone,
        manualReceiptCode: receiptCode.trim() || undefined
      });
      setSelectedPlan(null);
      setReceiptCode('');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">M-PESA Plans & Billing</h1>
          <p className="text-sm text-slate-600">
            Active Plan: <strong>{business.subscriptionPlan}</strong> ({business.subscriptionStatus})
          </p>
        </div>

        <div className="inline-flex bg-white border border-slate-200 rounded-xl p-1">
          {(['MONTHLY', 'ANNUAL'] as const).map((c) => (
            <button
              key={c}
              type="button"
              onClick={() => setCycle(c)}
              className={`px-4 py-1.5 rounded-lg text-xs font-semibold ${
                cycle === c ? 'bg-navy text-white' : 'text-slate-600'
              }`}
            >
              {c === 'ANNUAL' ? 'Annual (Save 17%)' : 'Monthly'}
            </button>
          ))}
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-5 gap-4">
        {SUBSCRIPTION_PLANS.map((plan) => {
          const price = cycle === 'ANNUAL' ? plan.annualKes : plan.monthlyKes;
          const isCurrent = business.subscriptionPlan === plan.id;
          return (
            <div
              key={plan.id}
              className={`rounded-2xl border p-5 flex flex-col justify-between shadow-sm ${
                isCurrent ? 'bg-navy text-white border-navy' : 'bg-white border-slate-200 text-slate-900'
              }`}
            >
              <div>
                <div className="flex items-center justify-between">
                  <h3 className="font-display font-bold text-lg">{plan.title}</h3>
                  {isCurrent && (
                    <span className="px-2 py-0.5 rounded-full bg-brand-emerald text-white text-[10px] font-bold">
                      CURRENT
                    </span>
                  )}
                </div>
                <div className="mt-3 font-display text-2xl font-bold">
                  {price === 0 ? 'Free' : `KSh ${price.toLocaleString()}`}
                  {price > 0 && (
                    <span className={`text-xs font-normal ${isCurrent ? 'text-slate-300' : 'text-slate-500'}`}>
                      /{cycle === 'ANNUAL' ? 'yr' : 'mo'}
                    </span>
                  )}
                </div>
                <div className={`text-xs mt-1 ${isCurrent ? 'text-emerald-300' : 'text-brand-blue'} font-semibold`}>
                  {plan.aiMonthlyLimit.toLocaleString()} Biashara AI queries/mo
                </div>
                <ul className={`mt-4 space-y-1.5 text-xs ${isCurrent ? 'text-slate-300' : 'text-slate-600'}`}>
                  {plan.highlights.map((h) => (
                    <li key={h} className="flex items-center gap-1.5">
                      <CheckCircle2 className="w-3.5 h-3.5 text-brand-emerald shrink-0" />
                      {h}
                    </li>
                  ))}
                </ul>
              </div>

              {price > 0 && !isCurrent && (
                <button
                  type="button"
                  onClick={() => setSelectedPlan(plan)}
                  className="mt-5 w-full py-2.5 rounded-xl bg-brand-emerald hover:bg-emerald-700 text-white text-xs font-semibold"
                >
                  Upgrade via M-PESA
                </button>
              )}
            </div>
          );
        })}
      </div>

      {/* Subscription Orders History */}
      <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
        <h3 className="font-display font-bold text-base text-slate-900 mb-3">
          Subscription Verification History
        </h3>
        {orders.length === 0 ? (
          <p className="text-sm text-slate-500">No subscription payment requests submitted yet.</p>
        ) : (
          <div className="divide-y divide-slate-100 text-xs">
            {orders.map((ord) => (
              <div key={ord.id} className="py-3 flex flex-col sm:flex-row sm:items-center justify-between gap-2">
                <div>
                  <span className="font-bold text-slate-900">
                    {ord.planId} ({ord.billingCycle})
                  </span>{' '}
                  • KSh {ord.amount.toLocaleString()} • Phone: {ord.mpesaPhone}
                  {ord.mpesaReceipt && <span className="ml-2 font-mono">Ref: {ord.mpesaReceipt}</span>}
                </div>
                <span className="px-2.5 py-1 rounded-full bg-slate-100 font-bold text-slate-700 self-start">
                  {ord.status}
                </span>
              </div>
            ))}
          </div>
        )}
      </div>

      {selectedPlan && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <form onSubmit={handleSubmit} className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">
                M-PESA Checkout: {selectedPlan.title}
              </h3>
              <button type="button" onClick={() => setSelectedPlan(null)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <p className="text-xs text-slate-600 leading-relaxed">
              Pay{' '}
              <strong>
                KSh{' '}
                {(cycle === 'ANNUAL' ? selectedPlan.annualKes : selectedPlan.monthlyKes).toLocaleString()}
              </strong>
              . Leave the M-PESA Code blank to queue a Daraja STK callback (`PENDING_DARAJA_CALLBACK`), or enter
              your Paybill receipt code for admin reconciliation (`MANUAL_REVIEW`). Plans activate only after verification.
            </p>
            <input
              required
              value={phone}
              onChange={(e) => setPhone(e.target.value)}
              placeholder="M-PESA Phone (e.g. 254712345678)"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              value={receiptCode}
              onChange={(e) => setReceiptCode(e.target.value)}
              placeholder="Optional M-PESA Receipt Code (e.g. QK84T92L)"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setSelectedPlan(null)}
                className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                disabled={submitting}
                className="px-5 py-2 rounded-xl bg-brand-emerald text-white text-xs font-semibold"
              >
                {submitting ? 'Submitting...' : 'Submit Payment Request'}
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}

// 3. Staff RBAC & Audit Logs
export function StaffAuditPage({
  business,
  staffMembers,
  auditLogs,
  onNotify
}: {
  business: Business;
  staffMembers: StaffMember[];
  auditLogs: AuditLog[];
  onNotify: (msg: string, tone?: 'info' | 'success' | 'error') => void;
}) {
  const [showAdd, setShowAdd] = useState(false);
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [role, setRole] = useState('CASHIER');
  const [branch, setBranch] = useState(business.branches[0] || 'Main Branch');

  const handleAdd = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await fs.addStaffMember(business, { displayName: name, email, role, branchName: branch });
      setShowAdd(false);
      setName('');
      setEmail('');
      onNotify('Staff member added to directory.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to add staff', 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">Team Roles & Audit Logs</h1>
          <p className="text-sm text-slate-600">
            Role-based access control and immutable tenant activity tracking
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowAdd(true)}
          className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-brand-blue text-white text-xs font-semibold"
        >
          <UserPlus className="w-4 h-4" /> Add Staff Member
        </button>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <h3 className="font-display font-bold text-base text-slate-900 mb-3">
            Staff Directory ({staffMembers.length})
          </h3>
          <div className="divide-y divide-slate-100">
            {staffMembers.map((st) => (
              <div key={st.id} className="py-3 flex items-center justify-between">
                <div>
                  <div className="font-semibold text-sm text-slate-900">{st.displayName}</div>
                  <div className="text-xs text-slate-500">
                    {st.email} • {st.branchName}
                  </div>
                </div>
                <span className="px-2.5 py-1 rounded-full bg-blue-50 text-brand-blue text-[11px] font-bold">
                  {st.role}
                </span>
              </div>
            ))}
          </div>
        </div>

        <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm">
          <h3 className="font-display font-bold text-base text-slate-900 mb-3">
            Security & Activity Audit Log ({auditLogs.length})
          </h3>
          <div className="divide-y divide-slate-100 max-h-[420px] overflow-y-auto">
            {auditLogs.slice(0, 35).map((log) => (
              <div key={log.id} className="py-2.5 text-xs">
                <div className="flex items-center justify-between">
                  <span className="font-bold text-slate-800">
                    {log.module} • {log.action}
                  </span>
                  <span className="text-slate-400">{formatTimestamp(log.createdAt)}</span>
                </div>
                <div className="text-slate-600 mt-0.5">
                  {log.summary} — <em>{log.actorName}</em>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>

      {showAdd && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <form onSubmit={handleAdd} className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">Add Team Member</h3>
              <button type="button" onClick={() => setShowAdd(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <input
              required
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder="Full Name *"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              required
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="Google Email *"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <select
              value={role}
              onChange={(e) => setRole(e.target.value)}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              {STAFF_ROLES.map((r) => (
                <option key={r.id} value={r.id}>
                  {r.title}
                </option>
              ))}
            </select>
            <select
              value={branch}
              onChange={(e) => setBranch(e.target.value)}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              {business.branches.map((b) => (
                <option key={b} value={b}>
                  {b}
                </option>
              ))}
            </select>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowAdd(false)}
                className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold"
              >
                Cancel
              </button>
              <button type="submit" className="px-5 py-2 rounded-xl bg-brand-blue text-white text-xs font-semibold">
                Save Staff
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}

// 4. Settings & Kenya DPA Compliance
export function SettingsPage({
  business,
  userProfile,
  sales,
  onNewBusiness,
  onSignOut,
  onNotify
}: {
  business: Business;
  userProfile: UserProfile | null;
  sales: Sale[];
  onNewBusiness: () => void;
  onSignOut: () => void;
  onNotify: (msg: string, tone?: 'info' | 'success' | 'error') => void;
}) {
  const [name, setName] = useState(business.name);
  const [taxRate, setTaxRate] = useState(String(business.taxRatePercent));
  const [taxInc, setTaxInc] = useState(business.taxInclusive);
  const [paybill, setPaybill] = useState(business.mpesaPaybillOrTill || '');
  const [invEnabled, setInvEnabled] = useState(business.inventoryEnabled);
  const [newBranch, setNewBranch] = useState('');

  const handleSaveSettings = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await fs.updateBusinessSettings({
        business,
        name,
        taxRatePercent: Number(taxRate) || 0,
        taxInclusive: taxInc,
        mpesaPaybillOrTill: paybill,
        inventoryEnabled: invEnabled
      });
      onNotify('Business settings saved.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Save failed', 'error');
    }
  };

  const handleAddBranch = async () => {
    if (!newBranch.trim()) return;
    try {
      await fs.addBranchToBusiness(business, newBranch);
      setNewBranch('');
      onNotify('Branch added to workspace.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to add branch', 'error');
    }
  };

  const handleDeletionRequest = async () => {
    if (!userProfile) return;
    await fs.updateUserProfilePreferences({
      fullName: userProfile.fullName,
      phone: userProfile.phone,
      country: userProfile.country,
      language: userProfile.language,
      activeBusinessId: business.id,
      deletionRequested: true
    });
    onNotify('Kenya DPA deletion request logged for compliance review.', 'info');
  };

  return (
    <div className="space-y-6 max-w-4xl">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">Workspace Settings & DPA</h1>
          <p className="text-sm text-slate-600">
            Configure store identity, tax rules, branches, and Kenya Data Protection compliance
          </p>
        </div>
        <button
          type="button"
          onClick={onNewBusiness}
          className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-navy text-white text-xs font-semibold"
        >
          <Store className="w-4 h-4" /> Create Another Business
        </button>
      </div>

      <form
        onSubmit={handleSaveSettings}
        className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4"
      >
        <h2 className="font-display font-bold text-base text-slate-900">Store & Tax Configuration</h2>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">Business Name</label>
            <input
              value={name}
              onChange={(e) => setName(e.target.value)}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">M-PESA Paybill / Till</label>
            <input
              value={paybill}
              onChange={(e) => setPaybill(e.target.value)}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
          <div>
            <label className="block text-xs font-semibold text-slate-700 mb-1">VAT / Tax Rate (%)</label>
            <input
              type="number"
              min="0"
              max="50"
              step="0.5"
              value={taxRate}
              onChange={(e) => setTaxRate(e.target.value)}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
          </div>
        </div>
        <div className="flex flex-wrap gap-6 text-xs font-semibold text-slate-700">
          <label className="flex items-center gap-2">
            <input type="checkbox" checked={taxInc} onChange={(e) => setTaxInc(e.target.checked)} />
            Prices are VAT-Inclusive
          </label>
          <label className="flex items-center gap-2">
            <input type="checkbox" checked={invEnabled} onChange={(e) => setInvEnabled(e.target.checked)} />
            Track Inventory & COGS
          </label>
        </div>
        <button type="submit" className="px-5 py-2.5 rounded-xl bg-brand-blue text-white text-xs font-semibold">
          Save Settings
        </button>
      </form>

      {/* Branches */}
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm space-y-4">
        <div className="flex items-center gap-2">
          <Building2 className="w-5 h-5 text-brand-blue" />
          <h2 className="font-display font-bold text-base text-slate-900">Branches</h2>
        </div>
        <div className="flex flex-wrap gap-2">
          {business.branches.map((b) => (
            <span key={b} className="px-3 py-1.5 rounded-full bg-slate-100 text-xs font-semibold text-slate-800">
              {b}
            </span>
          ))}
        </div>
        <div className="flex gap-2 max-w-md">
          <input
            value={newBranch}
            onChange={(e) => setNewBranch(e.target.value)}
            placeholder="New branch name (e.g. Mombasa Road)"
            className="flex-1 rounded-xl border border-slate-300 px-3 py-2 text-sm"
          />
          <button
            type="button"
            onClick={handleAddBranch}
            className="px-4 py-2 rounded-xl bg-navy text-white text-xs font-semibold"
          >
            Add Branch
          </button>
        </div>
      </div>

      {/* Data Privacy & Account */}
      <div className="bg-white rounded-2xl border border-slate-200 p-6 shadow-sm flex flex-wrap items-center justify-between gap-4">
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => downloadTextFile(`${business.name}_dpa_export.csv`, buildSalesCsv(sales))}
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl border border-slate-300 text-xs font-semibold text-slate-700 hover:bg-slate-50"
          >
            <Download className="w-4 h-4" /> Export Data (Kenya DPA)
          </button>
          <button
            type="button"
            onClick={handleDeletionRequest}
            className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl border border-red-200 bg-red-50 text-xs font-semibold text-brand-red"
          >
            <Lock className="w-4 h-4" /> Request Account Deletion
          </button>
        </div>
        <button
          type="button"
          onClick={onSignOut}
          className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-slate-900 text-white text-xs font-semibold"
        >
          <LogOut className="w-4 h-4" /> Sign Out
        </button>
      </div>
    </div>
  );
}

// 5. Platform Admin Portal (yusufmasoud522@gmail.com)
export function AdminPortalPage({
  business,
  orders,
  listings,
  onNotify
}: {
  business: Business;
  orders: SubscriptionOrder[];
  listings: MarketplaceListing[];
  onNotify: (msg: string, tone?: 'info' | 'success' | 'error') => void;
}) {
  const [receiptInputs, setReceiptInputs] = useState<Record<string, string>>({});

  return (
    <div className="space-y-6">
      <div className="rounded-2xl bg-navy text-white p-5 flex items-center justify-between">
        <div>
          <div className="text-xs uppercase tracking-wider text-amber-300 font-semibold">
            Restricted Platform Admin Console
          </div>
          <h1 className="font-display text-2xl font-bold mt-1">
            M-PESA Reconciliation & Supplier Verification
          </h1>
        </div>
        <ShieldAlert className="w-8 h-8 text-amber-400" />
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-4">
        <h2 className="font-display font-bold text-base text-slate-900">
          Subscription Payment Queue ({orders.length})
        </h2>
        {orders.length === 0 ? (
          <p className="text-sm text-slate-500">No subscription requests in this workspace.</p>
        ) : (
          <div className="divide-y divide-slate-100">
            {orders.map((ord) => (
              <div key={ord.id} className="py-3 flex flex-col md:flex-row md:items-center justify-between gap-3">
                <div className="text-xs">
                  <div className="font-bold text-sm text-slate-900">
                    {ord.planId} ({ord.billingCycle}) — KSh {ord.amount.toLocaleString()}
                  </div>
                  <div className="text-slate-500">
                    Phone: {ord.mpesaPhone} • Status: <strong>{ord.status}</strong> • Ref:{' '}
                    {ord.mpesaReceipt || 'Pending'}
                  </div>
                </div>
                {ord.status !== 'VERIFIED' && (
                  <div className="flex gap-2">
                    <input
                      value={receiptInputs[ord.id] ?? ord.mpesaReceipt ?? ''}
                      onChange={(e) =>
                        setReceiptInputs((prev) => ({ ...prev, [ord.id]: e.target.value }))
                      }
                      placeholder="M-PESA Receipt Code"
                      className="rounded-xl border border-slate-300 px-3 py-1.5 text-xs"
                    />
                    <button
                      type="button"
                      onClick={async () => {
                        try {
                          await fs.adminVerifySubscriptionOrder(
                            business.id,
                            ord,
                            receiptInputs[ord.id] || ord.mpesaReceipt || ''
                          );
                          onNotify(`Verified ${ord.planId} and upgraded workspace.`, 'success');
                        } catch (err) {
                          onNotify(err instanceof Error ? err.message : 'Verify failed', 'error');
                        }
                      }}
                      className="px-4 py-1.5 rounded-xl bg-brand-emerald text-white text-xs font-semibold"
                    >
                      Verify & Activate
                    </button>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-3">
        <h2 className="font-display font-bold text-base text-slate-900">
          Marketplace Supplier Verification ({listings.length})
        </h2>
        <div className="divide-y divide-slate-100">
          {listings.map((l) => (
            <div key={l.id} className="py-2.5 flex items-center justify-between text-xs">
              <div>
                <span className="font-bold text-slate-900">{l.productName}</span> — {l.supplierName} (
                {l.county})
              </div>
              {l.verified ? (
                <span className="text-brand-emerald font-bold">Verified</span>
              ) : (
                <button
                  type="button"
                  onClick={async () => {
                    await fs.adminVerifyMarketplaceListing(l.id);
                    onNotify(`Verified ${l.supplierName}`, 'success');
                  }}
                  className="px-3 py-1 rounded-lg bg-brand-blue text-white font-semibold"
                >
                  Approve Badge
                </button>
              )}
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
