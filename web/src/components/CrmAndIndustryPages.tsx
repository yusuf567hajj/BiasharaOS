import { useMemo, useState } from 'react';
import {
  Banknote,
  MessageCircle,
  Plus,
  Search,
  UserPlus,
  Workflow,
  X
} from 'lucide-react';
import type {
  Business,
  BusinessCategoryInfo,
  Customer,
  IndustryRecord
} from '../types/biashara';
import { formatMoney, openWhatsAppShare } from '../utils/formatters';
import * as fs from '../services/firestoreService';

interface CustomersPageProps {
  business: Business;
  customers: Customer[];
  onNotify: (msg: string, tone?: 'info' | 'success' | 'error') => void;
}

export function CustomersPage({ business, customers, onNotify }: CustomersPageProps) {
  const cur = business.currency;
  const [search, setSearch] = useState('');
  const [debtorsOnly, setDebtorsOnly] = useState(false);

  const [showAdd, setShowAdd] = useState(false);
  const [cName, setCName] = useState('');
  const [cPhone, setCPhone] = useState('');
  const [cEmail, setCEmail] = useState('');
  const [cSegment, setCSegment] = useState<Customer['segment']>('REGULAR');
  const [cLimit, setCLimit] = useState('10000');
  const [cBalance, setCBalance] = useState('0');

  const [repayCustomer, setRepayCustomer] = useState<Customer | null>(null);
  const [repayAmt, setRepayAmt] = useState('');
  const [repayMethod, setRepayMethod] = useState('MPESA');

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return customers.filter((c) => {
      const debtOk = !debtorsOnly || c.outstandingBalance > 0;
      const textOk =
        !q || c.name.toLowerCase().includes(q) || c.phone.toLowerCase().includes(q);
      return debtOk && textOk;
    });
  }, [customers, search, debtorsOnly]);

  const totalDebt = customers.reduce((a, c) => a + c.outstandingBalance, 0);

  const handleAddCustomer = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await fs.addCustomer(business, {
        name: cName,
        phone: cPhone,
        email: cEmail || undefined,
        segment: cSegment,
        creditLimit: Number(cLimit) || 0,
        outstandingBalance: Number(cBalance) || 0
      });
      setShowAdd(false);
      setCName('');
      setCPhone('');
      setCEmail('');
      setCBalance('0');
      onNotify('Customer saved to CRM.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to add customer', 'error');
    }
  };

  const handleRepay = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!repayCustomer) return;
    try {
      await fs.recordCustomerDebtPayment(
        business,
        repayCustomer,
        Number(repayAmt) || 0,
        repayMethod
      );
      setRepayCustomer(null);
      setRepayAmt('');
      onNotify('Debt repayment recorded.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Repayment failed', 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">Customers & Credit CRM</h1>
          <p className="text-sm text-slate-600">
            Track buyer loyalty, credit limits, repayments & WhatsApp debt reminders
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowAdd(true)}
          className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-brand-blue hover:bg-blue-700 text-white text-xs font-semibold"
        >
          <UserPlus className="w-4 h-4" /> Add Customer
        </button>
      </div>

      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 bg-white rounded-2xl border border-slate-200 p-4 shadow-sm">
        <div className="relative flex-1 max-w-md">
          <Search className="w-4 h-4 text-slate-400 absolute left-3.5 top-3" />
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search customer name or phone..."
            className="w-full pl-10 pr-4 py-2 rounded-xl border border-slate-200 text-sm"
          />
        </div>
        <div className="flex items-center gap-3">
          <span className="text-xs font-semibold text-slate-600">
            Total Credit Owed: <strong className="text-amber-700">{formatMoney(totalDebt, cur)}</strong>
          </span>
          <button
            type="button"
            onClick={() => setDebtorsOnly((d) => !d)}
            className={`px-3.5 py-2 rounded-xl text-xs font-semibold border ${
              debtorsOnly
                ? 'bg-amber-600 text-white border-amber-600'
                : 'bg-slate-50 text-slate-700 border-slate-200'
            }`}
          >
            Debtors Only
          </button>
        </div>
      </div>

      {filtered.length === 0 ? (
        <div className="bg-white rounded-2xl border border-slate-200 p-10 text-center text-sm text-slate-500">
          No customers found matching your filter.
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {filtered.map((c) => (
            <div
              key={c.id}
              className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm flex flex-col justify-between space-y-4"
            >
              <div>
                <div className="flex items-start justify-between">
                  <div>
                    <h3 className="font-display font-bold text-base text-slate-900">{c.name}</h3>
                    <div className="text-xs text-slate-500">{c.phone}</div>
                  </div>
                  <span className="px-2.5 py-0.5 rounded-full bg-slate-100 text-slate-700 text-[11px] font-bold">
                    {c.segment}
                  </span>
                </div>

                <div className="mt-4 grid grid-cols-2 gap-2 text-xs">
                  <div className="rounded-xl bg-slate-50 p-2.5">
                    <div className="text-slate-500">Outstanding Debt</div>
                    <div
                      className={`font-bold text-sm ${
                        c.outstandingBalance > 0 ? 'text-brand-red' : 'text-brand-emerald'
                      }`}
                    >
                      {formatMoney(c.outstandingBalance, cur)}
                    </div>
                  </div>
                  <div className="rounded-xl bg-slate-50 p-2.5">
                    <div className="text-slate-500">Total Spent</div>
                    <div className="font-bold text-sm text-slate-900">
                      {formatMoney(c.totalSpent, cur)}
                    </div>
                  </div>
                </div>
                <div className="mt-2 text-[11px] text-slate-500">
                  Credit Limit: {formatMoney(c.creditLimit, cur)} • Loyalty Points: {c.loyaltyPoints}
                </div>
              </div>

              <div className="flex gap-2 pt-2 border-t border-slate-100">
                {c.outstandingBalance > 0 && (
                  <button
                    type="button"
                    onClick={() => {
                      setRepayCustomer(c);
                      setRepayAmt(String(c.outstandingBalance));
                    }}
                    className="flex-1 inline-flex items-center justify-center gap-1.5 py-2 rounded-xl bg-brand-emerald text-white text-xs font-semibold hover:bg-emerald-700"
                  >
                    <Banknote className="w-3.5 h-3.5" /> Record Payment
                  </button>
                )}
                <button
                  type="button"
                  onClick={() =>
                    openWhatsAppShare(
                      `Hello ${c.name}, courtesy statement from ${business.name}: your current balance is ${formatMoney(c.outstandingBalance, cur)}.${business.mpesaPaybillOrTill ? ` Pay via ${business.mpesaPaybillOrTill}.` : ''} Thank you!`
                    )
                  }
                  className="inline-flex items-center justify-center gap-1.5 px-3 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50"
                >
                  <MessageCircle className="w-3.5 h-3.5 text-brand-emerald" /> WhatsApp
                </button>
              </div>
            </div>
          ))}
        </div>
      )}

      {/* Add Customer Modal */}
      {showAdd && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <form
            onSubmit={handleAddCustomer}
            className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">Add Customer</h3>
              <button type="button" onClick={() => setShowAdd(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <input
              required
              value={cName}
              onChange={(e) => setCName(e.target.value)}
              placeholder="Customer Name *"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              required
              value={cPhone}
              onChange={(e) => setCPhone(e.target.value)}
              placeholder="Phone (e.g. 0712345678) *"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              value={cEmail}
              onChange={(e) => setCEmail(e.target.value)}
              placeholder="Email (opt.)"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <div className="grid grid-cols-2 gap-3">
              <select
                value={cSegment}
                onChange={(e) => setCSegment(e.target.value as Customer['segment'])}
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm bg-white"
              >
                <option value="REGULAR">Regular</option>
                <option value="VIP">VIP</option>
                <option value="WHOLESALE">Wholesale</option>
                <option value="CREDIT">Credit Account</option>
              </select>
              <input
                type="number"
                min="0"
                value={cLimit}
                onChange={(e) => setCLimit(e.target.value)}
                placeholder="Credit Limit"
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <input
              type="number"
              min="0"
              value={cBalance}
              onChange={(e) => setCBalance(e.target.value)}
              placeholder="Opening Debt Balance (0)"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowAdd(false)}
                className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="px-5 py-2 rounded-xl bg-brand-blue text-white text-xs font-semibold"
              >
                Save Customer
              </button>
            </div>
          </form>
        </div>
      )}

      {/* Repayment Modal */}
      {repayCustomer && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <form
            onSubmit={handleRepay}
            className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">Debt Payment: {repayCustomer.name}</h3>
              <button type="button" onClick={() => setRepayCustomer(null)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="text-xs text-slate-600">
              Current Outstanding: <strong>{formatMoney(repayCustomer.outstandingBalance, cur)}</strong>
            </div>
            <input
              required
              type="number"
              min="1"
              step="0.01"
              value={repayAmt}
              onChange={(e) => setRepayAmt(e.target.value)}
              placeholder="Repayment Amount"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <select
              value={repayMethod}
              onChange={(e) => setRepayMethod(e.target.value)}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              <option value="MPESA">M-PESA</option>
              <option value="CASH">Cash</option>
              <option value="BANK">Bank Transfer</option>
            </select>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setRepayCustomer(null)}
                className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="px-5 py-2 rounded-xl bg-brand-emerald text-white text-xs font-semibold"
              >
                Confirm Repayment
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}

function stagesForCategory(categoryId: string): string[] {
  switch (categoryId) {
    case 'RESTAURANT':
      return ['NEW_KOT', 'PREPARING', 'SERVED', 'PAID'];
    case 'HOTEL':
      return ['RESERVED', 'CHECKED_IN', 'CHECKED_OUT'];
    case 'SALON':
      return ['BOOKED', 'IN_CHAIR', 'COMPLETED'];
    case 'PHARMACY':
      return ['DISPENSED', 'EXPIRY_WATCH', 'CLEARED'];
    case 'HARDWARE':
      return ['QUOTED', 'DISPATCHED', 'SETTLED'];
    case 'AGRICULTURE':
      return ['HARVESTED', 'GRADED', 'SOLD'];
    default:
      return ['OPEN', 'IN_PROGRESS', 'COMPLETED'];
  }
}

interface IndustryWorkflowPageProps {
  business: Business;
  categoryInfo: BusinessCategoryInfo;
  records: IndustryRecord[];
  onNotify: (msg: string, tone?: 'info' | 'success' | 'error') => void;
}

export function IndustryWorkflowPage({
  business,
  categoryInfo,
  records,
  onNotify
}: IndustryWorkflowPageProps) {
  const cur = business.currency;
  const stages = stagesForCategory(categoryInfo.id);

  const [showAdd, setShowAdd] = useState(false);
  const [title, setTitle] = useState('');
  const [subtitle, setSubtitle] = useState('');
  const [amount, setAmount] = useState('');
  const [scheduledLabel, setScheduledLabel] = useState('');
  const [assignee, setAssignee] = useState('');

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await fs.addIndustryRecord(business, {
        moduleType: categoryInfo.id,
        title,
        subtitle,
        status: stages[0],
        amount: Number(amount) || 0,
        scheduledLabel: scheduledLabel || undefined,
        assigneeName: assignee || undefined
      });
      setShowAdd(false);
      setTitle('');
      setSubtitle('');
      setAmount('');
      onNotify('Workflow record added.', 'success');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Failed to create record', 'error');
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-slate-900">
            {categoryInfo.industryModuleTitle}
          </h1>
          <p className="text-sm text-slate-600">
            Adaptive operations board configured for {categoryInfo.displayName}
          </p>
        </div>
        <button
          type="button"
          onClick={() => setShowAdd(true)}
          className="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-brand-blue hover:bg-blue-700 text-white text-xs font-semibold"
        >
          <Plus className="w-4 h-4" /> New Workflow Item
        </button>
      </div>

      {records.length === 0 ? (
        <div className="bg-white rounded-2xl border border-slate-200 p-10 text-center space-y-2">
          <Workflow className="w-8 h-8 text-slate-400 mx-auto" />
          <div className="text-sm font-semibold text-slate-700">
            No {categoryInfo.industryModuleTitle} records yet
          </div>
          <p className="text-xs text-slate-500">
            Create kitchen tickets, room bookings, salon appointments, pharmacy batches, or project milestones.
          </p>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {records.map((rec) => {
            const idx = stages.indexOf(rec.status);
            const nextStage = idx >= 0 && idx < stages.length - 1 ? stages[idx + 1] : null;
            return (
              <div
                key={rec.id}
                className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm flex flex-col justify-between space-y-4"
              >
                <div>
                  <div className="flex items-start justify-between gap-2">
                    <h3 className="font-display font-bold text-base text-slate-900">{rec.title}</h3>
                    <span className="px-2.5 py-1 rounded-full bg-blue-50 text-brand-blue text-[11px] font-bold">
                      {rec.status}
                    </span>
                  </div>
                  {rec.subtitle && <p className="text-xs text-slate-600 mt-1">{rec.subtitle}</p>}
                  <div className="mt-3 flex flex-wrap gap-3 text-xs text-slate-500">
                    {rec.amount > 0 && (
                      <span className="font-semibold text-slate-900">{formatMoney(rec.amount, cur)}</span>
                    )}
                    {rec.scheduledLabel && <span>Schedule: {rec.scheduledLabel}</span>}
                    {rec.assigneeName && <span>Staff: {rec.assigneeName}</span>}
                  </div>
                </div>
                {nextStage && (
                  <button
                    type="button"
                    onClick={() => fs.updateIndustryRecordStatus(business, rec.id, nextStage)}
                    className="w-full py-2 rounded-xl bg-navy hover:bg-navy-elevated text-white text-xs font-semibold"
                  >
                    Advance to {nextStage}
                  </button>
                )}
              </div>
            );
          })}
        </div>
      )}

      {showAdd && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <form
            onSubmit={handleCreate}
            className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4"
          >
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">Add {categoryInfo.industryModuleTitle}</h3>
              <button type="button" onClick={() => setShowAdd(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <input
              required
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Title (e.g. Table 4 Order / Room 102 / Contractor Quote) *"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              value={subtitle}
              onChange={(e) => setSubtitle(e.target.value)}
              placeholder="Details / Items / Notes"
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <input
              type="number"
              min="0"
              value={amount}
              onChange={(e) => setAmount(e.target.value)}
              placeholder={`Estimated Value (${cur})`}
              className="w-full rounded-xl border border-slate-300 px-3 py-2 text-sm"
            />
            <div className="grid grid-cols-2 gap-3">
              <input
                value={scheduledLabel}
                onChange={(e) => setScheduledLabel(e.target.value)}
                placeholder="Time / Expiry"
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
              <input
                value={assignee}
                onChange={(e) => setAssignee(e.target.value)}
                placeholder="Assigned Staff"
                className="rounded-xl border border-slate-300 px-3 py-2 text-sm"
              />
            </div>
            <div className="flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowAdd(false)}
                className="px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="px-5 py-2 rounded-xl bg-brand-blue text-white text-xs font-semibold"
              >
                Create Record
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
