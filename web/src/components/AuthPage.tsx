import { useState } from 'react';
import {
  CheckCircle2,
  ShieldCheck,
  Smartphone,
  Sparkles,
  Store,
  TrendingUp,
  WifiOff,
  X
} from 'lucide-react';

interface AuthPageProps {
  busy: boolean;
  error: string | null;
  onGoogleSignIn: () => void;
}

export function AuthPage({ busy, error, onGoogleSignIn }: AuthPageProps) {
  const [showPrivacyModal, setShowPrivacyModal] = useState(false);

  return (
    <div className="min-h-screen bg-navy-dark text-white flex flex-col lg:flex-row">
      {/* Left Hero Column */}
      <div className="relative flex-1 flex flex-col justify-between p-6 sm:p-10 lg:p-14 bg-gradient-to-br from-navy via-navy-dark to-[#060D19] overflow-hidden">
        <div className="absolute -top-24 -right-24 w-96 h-96 rounded-full bg-brand-blue/15 blur-3xl pointer-events-none" />
        <div className="absolute bottom-0 left-0 w-80 h-80 rounded-full bg-brand-emerald/10 blur-3xl pointer-events-none" />

        <div className="relative z-10 flex items-center gap-3">
          <img
            src="/assets/biashara-icon.png"
            alt="BiasharaOS logo"
            className="w-11 h-11 rounded-2xl shadow-lg border border-white/15 object-cover"
          />
          <div>
            <div className="font-display font-bold text-xl tracking-tight text-white">BiasharaOS</div>
            <div className="text-xs text-emerald-300 font-medium tracking-wide uppercase">
              One Platform. Every Business.
            </div>
          </div>
        </div>

        <div className="relative z-10 my-10 max-w-xl">
          <div className="inline-flex items-center gap-2 px-3 py-1.5 rounded-full bg-white/10 border border-white/15 text-xs font-semibold text-emerald-200 mb-5">
            <Sparkles className="w-3.5 h-3.5 text-brand-emerald" />
            Synced in real time with BiasharaOS Android APK
          </div>

          <h1 className="font-display text-3xl sm:text-5xl font-bold leading-tight tracking-tight text-white">
            Run every branch, counter & ledger from one workspace.
          </h1>
          <p className="mt-4 text-slate-300 text-base sm:text-lg leading-relaxed">
            Built for East African SMEs — real-time POS with offline resilience, immutable stock ledgers,
            customer credit CRM, KRA VAT/eTIMS readiness, Safaricom M-PESA billing, and grounded Biashara AI.
          </p>

          <div className="mt-8 overflow-hidden rounded-2xl border border-white/10 shadow-2xl bg-navy-elevated/50">
            <img
              src="/assets/biashara-hero.jpg"
              alt="BiasharaOS merchant operating POS and analytics"
              className="w-full h-48 sm:h-60 object-cover"
            />
          </div>

          <div className="mt-8 grid grid-cols-1 sm:grid-cols-3 gap-3">
            {[
              { icon: Store, title: 'Multi-Industry', desc: 'Retail, Pharmacy, Hotel, Restaurant & Services' },
              { icon: WifiOff, title: 'Offline Queue', desc: 'Capture sales offline & sync to Firestore' },
              { icon: TrendingUp, title: 'Real Accounting', desc: 'True COGS & P&L without double-counting' }
            ].map((item) => (
              <div
                key={item.title}
                className="rounded-xl bg-white/5 border border-white/10 p-3.5 backdrop-blur-sm"
              >
                <item.icon className="w-5 h-5 text-brand-emerald mb-2" />
                <div className="font-semibold text-sm text-white">{item.title}</div>
                <div className="text-xs text-slate-400 mt-0.5 leading-snug">{item.desc}</div>
              </div>
            ))}
          </div>
        </div>

        <div className="relative z-10 flex flex-wrap items-center gap-4 text-xs text-slate-400">
          <span className="inline-flex items-center gap-1.5">
            <Smartphone className="w-3.5 h-3.5 text-brand-blue" />
            Shared Firebase Auth & Named Firestore DB
          </span>
          <span>•</span>
          <span>KES · UGX · TZS · RWF</span>
        </div>
      </div>

      {/* Right Sign-In Column */}
      <div className="w-full lg:w-[460px] xl:w-[500px] bg-slate-50 text-slate-900 flex items-center justify-center p-6 sm:p-10">
        <div className="w-full max-w-md bg-white rounded-3xl shadow-xl border border-slate-200/80 p-7 sm:p-9">
          <div className="flex items-center justify-between mb-6">
            <span className="px-3 py-1 rounded-full bg-blue-50 text-brand-blue text-xs font-semibold">
              Web & Mobile Unified
            </span>
            <ShieldCheck className="w-5 h-5 text-brand-emerald" />
          </div>

          <h2 className="font-display text-2xl font-bold text-slate-900">Sign in to BiasharaOS</h2>
          <p className="mt-2 text-sm text-slate-600 leading-relaxed">
            Use the same Google account from your Android app to access your live stores, inventory,
            POS register, and financial reports on desktop or mobile web.
          </p>

          {error && (
            <div className="mt-5 rounded-xl bg-red-50 border border-red-200 p-3.5 text-xs text-red-700 leading-relaxed">
              {error}
            </div>
          )}

          <button
            type="button"
            disabled={busy}
            onClick={onGoogleSignIn}
            className="mt-7 w-full min-h-[52px] px-5 py-3.5 rounded-2xl bg-navy hover:bg-navy-elevated active:scale-[0.99] transition text-white font-semibold text-sm shadow-lg shadow-navy/20 flex items-center justify-center gap-3 disabled:opacity-60"
          >
            <svg className="w-5 h-5" viewBox="0 0 24 24" aria-hidden="true">
              <path
                fill="#EA4335"
                d="M12 10.2v3.9h5.4c-.2 1.2-1.4 3.6-5.4 3.6-3.3 0-6-2.7-6-6s2.7-6 6-6c1.9 0 3.1.8 3.8 1.5l2.6-2.5C16.7 3.1 14.6 2.2 12 2.2 6.6 2.2 2.2 6.6 2.2 12s4.4 9.8 9.8 9.8c5.7 0 9.4-4 9.4-9.6 0-.6-.1-1.1-.2-1.6H12z"
              />
            </svg>
            {busy ? 'Connecting to Google...' : 'Continue with Google'}
          </button>

          <div className="mt-6 space-y-2.5 text-xs text-slate-600">
            {[
              'Tenant-isolated Cloud Firestore workspaces',
              'Server-verified M-PESA subscriptions & audit logs',
              'Kenya Data Protection Act (2019) compliant export'
            ].map((line) => (
              <div key={line} className="flex items-center gap-2">
                <CheckCircle2 className="w-4 h-4 text-brand-emerald shrink-0" />
                <span>{line}</span>
              </div>
            ))}
          </div>

          <div className="mt-7 pt-5 border-t border-slate-100 flex items-center justify-between text-xs text-slate-500">
            <span>BiasharaOS Web & Android</span>
            <button
              type="button"
              onClick={() => setShowPrivacyModal(true)}
              className="text-brand-blue font-semibold hover:underline"
            >
              Kenya DPA & Terms
            </button>
          </div>
        </div>
      </div>

      {showPrivacyModal && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 backdrop-blur-sm flex items-center justify-center p-4">
          <div className="bg-white text-slate-900 rounded-2xl max-w-lg w-full p-6 shadow-2xl border border-slate-200">
            <div className="flex items-center justify-between pb-3 border-b border-slate-100">
              <h3 className="font-display font-bold text-lg">Kenya Data Protection Act Notice</h3>
              <button
                type="button"
                onClick={() => setShowPrivacyModal(false)}
                className="p-2 rounded-lg hover:bg-slate-100"
                aria-label="Close privacy modal"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="mt-4 space-y-3 text-sm text-slate-600 leading-relaxed">
              <p>
                <strong>Data Controller & Ownership:</strong> Your business catalog, sales, customer credit
                ledgers, expenses, and staff logs remain strictly isolated to your workspace members in
                Cloud Firestore.
              </p>
              <p>
                <strong>Your Rights (Kenya DPA 2019):</strong> You may export your sales CSV ledger at any
                time from Overview/Finance or submit an account deletion & retention notice from Settings.
              </p>
              <p>
                <strong>Payment Integrity:</strong> Subscription upgrades via Safaricom M-PESA require
                backend callback or Platform Admin verification before plan activation.
              </p>
            </div>
            <div className="mt-6 flex justify-end">
              <button
                type="button"
                onClick={() => setShowPrivacyModal(false)}
                className="px-5 py-2.5 rounded-xl bg-navy text-white text-sm font-semibold hover:bg-navy-elevated"
              >
                Understood
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
