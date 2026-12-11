import { useState } from 'react';
import { ArrowLeft, ArrowRight, Building2, Check, PackagePlus, Settings2, Store, X } from 'lucide-react';
import { BUSINESS_CATEGORIES, COUNTRIES } from '../types/biashara';
import * as fs from '../services/firestoreService';

interface OnboardingWizardProps {
  allowCancel: boolean;
  onCancel?: () => void;
  onCreated: (businessId: string) => void;
  onError: (msg: string) => void;
}

export function OnboardingWizard({ allowCancel, onCancel, onCreated, onError }: OnboardingWizardProps) {
  const [step, setStep] = useState(1);
  const [saving, setSaving] = useState(false);

  // Step 1
  const [name, setName] = useState('');
  const [category, setCategory] = useState(BUSINESS_CATEGORIES[0].displayName);
  const [countryCode, setCountryCode] = useState<'KE' | 'UG' | 'TZ' | 'RW'>('KE');
  const [county, setCounty] = useState('Nairobi');
  const [town, setTown] = useState('');
  const [phone, setPhone] = useState('');

  // Step 2
  const [taxRate, setTaxRate] = useState('16');
  const [taxInclusive, setTaxInclusive] = useState(true);
  const [inventoryEnabled, setInventoryEnabled] = useState(true);
  const [paybillOrTill, setPaybillOrTill] = useState('');

  // Step 3
  const [branchText, setBranchText] = useState('Main Branch');
  const [paymentMethods, setPaymentMethods] = useState<string[]>(['CASH', 'MPESA', 'BANK', 'CREDIT']);

  // Step 4 (optional opening item)
  const [addOpeningItem, setAddOpeningItem] = useState(true);
  const [itemName, setItemName] = useState('');
  const [itemUnit, setItemUnit] = useState('Pcs');
  const [buyingPrice, setBuyingPrice] = useState('');
  const [sellingPrice, setSellingPrice] = useState('');
  const [openingQty, setOpeningQty] = useState('10');

  const selectedCountry = COUNTRIES.find((c) => c.code === countryCode) ?? COUNTRIES[0];

  const handleCountryChange = (code: 'KE' | 'UG' | 'TZ' | 'RW') => {
    setCountryCode(code);
    const c = COUNTRIES.find((x) => x.code === code);
    if (c) setTaxRate(String(c.defaultTaxPercent));
  };

  const toggleMethod = (method: string) => {
    setPaymentMethods((prev) =>
      prev.includes(method) ? (prev.length > 1 ? prev.filter((m) => m !== method) : prev) : [...prev, method]
    );
  };

  const handleFinish = async () => {
    if (!name.trim()) {
      onError('Please enter your business name.');
      setStep(1);
      return;
    }
    setSaving(true);
    try {
      const branches = branchText
        .split(',')
        .map((b) => b.trim())
        .filter(Boolean);
      const bizId = await fs.createBusinessWithOnboarding(
        {
          name: name.trim(),
          category,
          country: selectedCountry.code,
          county: county.trim() || undefined,
          town: town.trim() || undefined,
          phone: phone.trim() || undefined,
          currency: selectedCountry.currency,
          taxRatePercent: Number(taxRate) || 0,
          taxInclusive,
          inventoryEnabled,
          mpesaPaybillOrTill: paybillOrTill.trim() || undefined,
          paymentMethods,
          branches: branches.length ? branches : ['Main Branch'],
          onboardingCompleted: true
        },
        addOpeningItem && itemName.trim()
          ? {
              name: itemName.trim(),
              sku: `SKU-${Date.now() % 10000}`,
              category,
              unit: itemUnit.trim() || 'Pcs',
              buyingPrice: Number(buyingPrice) || 0,
              sellingPrice: Number(sellingPrice) || 0,
              quantity: Number(openingQty) || 0,
              minStock: 5,
              reorderQty: 15
            }
          : null
      );
      onCreated(bizId);
    } catch (err) {
      onError(err instanceof Error ? err.message : 'Failed to create business workspace');
    } finally {
      setSaving(false);
    }
  };

  const stepsMeta = [
    { num: 1, title: 'Identity', icon: Store },
    { num: 2, title: 'Tax & M-PESA', icon: Settings2 },
    { num: 3, title: 'Branches', icon: Building2 },
    { num: 4, title: 'Opening Item', icon: PackagePlus }
  ];

  return (
    <div className="min-h-screen bg-slate-100 flex items-center justify-center p-4 sm:p-8">
      <div className="w-full max-w-2xl bg-white rounded-3xl shadow-xl border border-slate-200 overflow-hidden">
        {/* Header */}
        <div className="bg-navy text-white px-6 py-5 flex items-center justify-between">
          <div>
            <div className="text-xs uppercase tracking-wider text-emerald-300 font-semibold">
              Workspace Setup • Step {step} of 4
            </div>
            <h2 className="font-display text-xl font-bold mt-0.5">Configure Your BiasharaOS Store</h2>
          </div>
          {allowCancel && onCancel && (
            <button
              type="button"
              onClick={onCancel}
              className="p-2 rounded-xl bg-white/10 hover:bg-white/20 text-white"
              aria-label="Cancel new workspace"
            >
              <X className="w-5 h-5" />
            </button>
          )}
        </div>

        {/* Stepper */}
        <div className="px-6 py-4 bg-slate-50 border-b border-slate-200 grid grid-cols-4 gap-2">
          {stepsMeta.map((s) => {
            const active = s.num === step;
            const done = s.num < step;
            return (
              <button
                key={s.num}
                type="button"
                onClick={() => (s.num < step || name.trim() ? setStep(s.num) : null)}
                className={`flex items-center gap-2 px-2.5 py-2 rounded-xl text-xs font-semibold transition ${
                  active
                    ? 'bg-brand-blue text-white shadow-sm'
                    : done
                      ? 'bg-emerald-50 text-brand-emerald border border-emerald-200'
                      : 'bg-white text-slate-500 border border-slate-200'
                }`}
              >
                <s.icon className="w-4 h-4 shrink-0" />
                <span className="truncate hidden sm:inline">{s.title}</span>
                <span className="sm:hidden">{s.num}</span>
              </button>
            );
          })}
        </div>

        {/* Form Body */}
        <div className="p-6 sm:p-8 space-y-5">
          {step === 1 && (
            <>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1.5">
                  Business Name *
                </label>
                <input
                  type="text"
                  value={name}
                  onChange={(e) => setName(e.target.value)}
                  placeholder="e.g. Savannah Fresh Mart"
                  className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-brand-blue"
                />
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1.5">
                  Industry Category
                </label>
                <select
                  value={category}
                  onChange={(e) => setCategory(e.target.value)}
                  className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm bg-white focus:outline-none focus:ring-2 focus:ring-brand-blue"
                >
                  {BUSINESS_CATEGORIES.map((c) => (
                    <option key={c.id} value={c.displayName}>
                      {c.displayName} — {c.industryModuleTitle}
                    </option>
                  ))}
                </select>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1.5">
                    Country & Currency
                  </label>
                  <select
                    value={countryCode}
                    onChange={(e) => handleCountryChange(e.target.value as 'KE' | 'UG' | 'TZ' | 'RW')}
                    className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm bg-white"
                  >
                    {COUNTRIES.map((c) => (
                      <option key={c.code} value={c.code}>
                        {c.displayName} ({c.currency})
                      </option>
                    ))}
                  </select>
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1.5">
                    Business Phone
                  </label>
                  <input
                    type="tel"
                    value={phone}
                    onChange={(e) => setPhone(e.target.value)}
                    placeholder="+254 712 345 678"
                    className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1.5">
                    County / Region
                  </label>
                  <input
                    type="text"
                    value={county}
                    onChange={(e) => setCounty(e.target.value)}
                    placeholder="Nairobi"
                    className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1.5">
                    Town / Estate
                  </label>
                  <input
                    type="text"
                    value={town}
                    onChange={(e) => setTown(e.target.value)}
                    placeholder="Kilimani"
                    className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm"
                  />
                </div>
              </div>
            </>
          )}

          {step === 2 && (
            <>
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1.5">
                    Default VAT / Tax Rate (%)
                  </label>
                  <input
                    type="number"
                    min="0"
                    max="50"
                    step="0.5"
                    value={taxRate}
                    onChange={(e) => setTaxRate(e.target.value)}
                    className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-700 mb-1.5">
                    M-PESA Paybill or Till
                  </label>
                  <input
                    type="text"
                    value={paybillOrTill}
                    onChange={(e) => setPaybillOrTill(e.target.value)}
                    placeholder="e.g. Till 542100 or Paybill 247247"
                    className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm"
                  />
                </div>
              </div>

              <label className="flex items-start gap-3 p-4 rounded-2xl border border-slate-200 bg-slate-50 cursor-pointer">
                <input
                  type="checkbox"
                  checked={taxInclusive}
                  onChange={(e) => setTaxInclusive(e.target.checked)}
                  className="mt-1 w-4 h-4 rounded text-brand-blue"
                />
                <div>
                  <div className="text-sm font-semibold text-slate-900">Prices are Tax-Inclusive</div>
                  <div className="text-xs text-slate-600 mt-0.5">
                    Shelf selling prices already contain VAT (recommended for retail/KRA receipts).
                  </div>
                </div>
              </label>

              <label className="flex items-start gap-3 p-4 rounded-2xl border border-slate-200 bg-slate-50 cursor-pointer">
                <input
                  type="checkbox"
                  checked={inventoryEnabled}
                  onChange={(e) => setInventoryEnabled(e.target.checked)}
                  className="mt-1 w-4 h-4 rounded text-brand-blue"
                />
                <div>
                  <div className="text-sm font-semibold text-slate-900">Track Stock & COGS Ledger</div>
                  <div className="text-xs text-slate-600 mt-0.5">
                    Automatically deduct stock on POS checkout and prevent double-counting Stock Purchases in P&L.
                  </div>
                </div>
              </label>
            </>
          )}

          {step === 3 && (
            <>
              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-1.5">
                  Branches (comma-separated)
                </label>
                <input
                  type="text"
                  value={branchText}
                  onChange={(e) => setBranchText(e.target.value)}
                  placeholder="Main Branch, Westlands Branch"
                  className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm"
                />
                <p className="text-xs text-slate-500 mt-1">
                  You can add more branches later from Settings.
                </p>
              </div>

              <div>
                <label className="block text-xs font-semibold text-slate-700 mb-2">
                  Accepted Payment Methods
                </label>
                <div className="flex flex-wrap gap-2">
                  {['CASH', 'MPESA', 'BANK', 'CREDIT', 'SPLIT'].map((m) => {
                    const selected = paymentMethods.includes(m);
                    return (
                      <button
                        key={m}
                        type="button"
                        onClick={() => toggleMethod(m)}
                        className={`px-4 py-2.5 rounded-xl text-xs font-semibold border transition ${
                          selected
                            ? 'bg-navy text-white border-navy'
                            : 'bg-white text-slate-600 border-slate-300 hover:bg-slate-50'
                        }`}
                      >
                        {m}
                      </button>
                    );
                  })}
                </div>
              </div>
            </>
          )}

          {step === 4 && (
            <>
              <label className="flex items-center justify-between p-4 rounded-2xl border border-slate-200 bg-slate-50 cursor-pointer">
                <div>
                  <div className="text-sm font-semibold text-slate-900">Add First Catalog Item Now</div>
                  <div className="text-xs text-slate-600">Optional — seeds your POS & opening stock movement</div>
                </div>
                <input
                  type="checkbox"
                  checked={addOpeningItem}
                  onChange={(e) => setAddOpeningItem(e.target.checked)}
                  className="w-4 h-4"
                />
              </label>

              {addOpeningItem && (
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  <div className="sm:col-span-2">
                    <label className="block text-xs font-semibold text-slate-700 mb-1">Item Name</label>
                    <input
                      type="text"
                      value={itemName}
                      onChange={(e) => setItemName(e.target.value)}
                      placeholder="e.g. Maize Flour 2kg"
                      className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-700 mb-1">
                      Buying Price ({selectedCountry.currency})
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={buyingPrice}
                      onChange={(e) => setBuyingPrice(e.target.value)}
                      placeholder="140"
                      className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-700 mb-1">
                      Selling Price ({selectedCountry.currency})
                    </label>
                    <input
                      type="number"
                      min="0"
                      value={sellingPrice}
                      onChange={(e) => setSellingPrice(e.target.value)}
                      placeholder="185"
                      className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-700 mb-1">Opening Quantity</label>
                    <input
                      type="number"
                      min="0"
                      value={openingQty}
                      onChange={(e) => setOpeningQty(e.target.value)}
                      className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-700 mb-1">Unit</label>
                    <input
                      type="text"
                      value={itemUnit}
                      onChange={(e) => setItemUnit(e.target.value)}
                      placeholder="Pcs, Kg, Plate..."
                      className="w-full rounded-xl border border-slate-300 px-4 py-2.5 text-sm"
                    />
                  </div>
                </div>
              )}
            </>
          )}
        </div>

        {/* Footer Controls */}
        <div className="px-6 py-4 bg-slate-50 border-t border-slate-200 flex items-center justify-between">
          <button
            type="button"
            disabled={step === 1 || saving}
            onClick={() => setStep((s) => Math.max(1, s - 1))}
            className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl border border-slate-300 bg-white text-sm font-semibold text-slate-700 hover:bg-slate-100 disabled:opacity-40"
          >
            <ArrowLeft className="w-4 h-4" />
            Back
          </button>

          {step < 4 ? (
            <button
              type="button"
              onClick={() => {
                if (step === 1 && !name.trim()) {
                  onError('Business name is required.');
                  return;
                }
                setStep((s) => s + 1);
              }}
              className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-brand-blue hover:bg-blue-700 text-white text-sm font-semibold shadow-sm"
            >
              Next Step
              <ArrowRight className="w-4 h-4" />
            </button>
          ) : (
            <button
              type="button"
              disabled={saving}
              onClick={handleFinish}
              className="inline-flex items-center gap-2 px-6 py-2.5 rounded-xl bg-brand-emerald hover:bg-emerald-700 text-white text-sm font-semibold shadow-sm disabled:opacity-60"
            >
              <Check className="w-4 h-4" />
              {saving ? 'Launching Workspace...' : 'Create Workspace'}
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
