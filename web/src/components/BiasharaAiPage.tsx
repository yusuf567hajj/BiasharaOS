import { useState } from 'react';
import { BrainCircuit, Lock, Send, Sparkles, TrendingUp } from 'lucide-react';
import type { AiChatMessage, AiInsightReport, Business, SubscriptionPlanInfo } from '../types/biashara';
import { isWebAppIdConfigured } from '../firebase/config';

interface BiasharaAiPageProps {
  business: Business;
  planInfo: SubscriptionPlanInfo;
  messages: AiChatMessage[];
  streaming: boolean;
  brief: AiInsightReport | null;
  briefLoading: boolean;
  onSendPrompt: (q: string) => void;
  onGenerateBrief: () => void;
}

const QUICK_PROMPTS = [
  'Analyze my profit margin, COGS, and top operating expenses for this period.',
  'Which products should I restock first based on low-stock alerts?',
  'How much cash did I actually collect versus uncollected customer credit?'
];

export function BiasharaAiPage({
  business,
  planInfo,
  messages,
  streaming,
  brief,
  briefLoading,
  onSendPrompt,
  onGenerateBrief
}: BiasharaAiPageProps) {
  const [input, setInput] = useState('');
  const used = business.aiQueriesUsedMonth;
  const limit = planInfo.aiMonthlyLimit;
  const pct = Math.min(100, Math.round((used / Math.max(1, limit)) * 100));
  const webAppConfigured = isWebAppIdConfigured();

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!input.trim() || streaming) return;
    const q = input.trim();
    setInput('');
    onSendPrompt(q);
  };

  return (
    <div className="space-y-6">
      {/* Header Banner */}
      <div className="relative overflow-hidden rounded-3xl bg-navy text-white p-6 shadow-md">
        <div className="flex flex-col md:flex-row md:items-center justify-between gap-5">
          <div className="space-y-2 max-w-xl">
            <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-white/10 text-emerald-300 text-xs font-semibold">
              <Sparkles className="w-3.5 h-3.5" />
              Grounded Biashara AI • Read-Only Advisor
            </div>
            <h1 className="font-display text-2xl font-bold">Biashara AI Financial Copilot</h1>
            <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
              Uses verified live Firestore metrics for {business.name}. Biashara AI never fabricates
              figures or mutates transactions.
            </p>
          </div>
          <img
            src="/assets/biashara-ai-banner.jpg"
            alt="Biashara AI Analytics"
            className="w-full md:w-56 h-28 rounded-2xl object-cover border border-white/15"
          />
        </div>

        {/* Monthly Quota Bar */}
        <div className="mt-5 pt-4 border-t border-white/10">
          <div className="flex items-center justify-between text-xs text-slate-300 mb-1.5">
            <span>
              Monthly AI Quota ({planInfo.title} Plan):{' '}
              <strong className="text-white">
                {used} / {limit.toLocaleString()} queries
              </strong>
            </span>
            <span>{pct}% used</span>
          </div>
          <div className="h-2 rounded-full bg-white/15 overflow-hidden">
            <div className="h-full bg-brand-emerald transition-all" style={{ width: `${pct}%` }} />
          </div>
        </div>
      </div>

      {!webAppConfigured && (
        <div className="rounded-2xl bg-amber-50 border border-amber-200 p-4 text-xs text-amber-900 leading-relaxed">
          <strong>Setup Note for Browser AI Calls:</strong> Register a Web App in Firebase Console (
          <code>gen-lang-client-0218752675</code>) and set <code>VITE_FIREBASE_APP_ID</code> in{' '}
          <code>/web/.env</code> (or Cloud Run build env) to enable live browser Gemini AI Logic calls.
          All Auth, Firestore POS, Inventory, Finance & Billing features work immediately.
        </div>
      )}

      {/* Executive Health Brief */}
      <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <TrendingUp className="w-5 h-5 text-brand-blue" />
            <h2 className="font-display font-bold text-base text-slate-900">
              Structured Executive Health Brief
            </h2>
          </div>
          <button
            type="button"
            disabled={briefLoading}
            onClick={onGenerateBrief}
            className="px-4 py-2 rounded-xl bg-brand-blue hover:bg-blue-700 text-white text-xs font-semibold disabled:opacity-50"
          >
            {briefLoading ? 'Analyzing Metrics...' : 'Generate Executive Brief'}
          </button>
        </div>

        {brief && (
          <div className="rounded-2xl bg-slate-50 border border-slate-200 p-4 space-y-3">
            <div className="flex items-center justify-between gap-2">
              <div className="font-semibold text-sm text-slate-900">{brief.headline}</div>
              <span className="px-2.5 py-1 rounded-full bg-emerald-50 text-brand-emerald text-[11px] font-bold shrink-0">
                {brief.healthStatus}
              </span>
            </div>
            {brief.recommendations.length > 0 && (
              <div>
                <div className="text-xs font-bold text-slate-700 mb-1">Recommended Actions</div>
                <ul className="list-disc pl-5 text-xs text-slate-700 space-y-1">
                  {brief.recommendations.map((r, i) => (
                    <li key={i}>{r}</li>
                  ))}
                </ul>
              </div>
            )}
            {brief.restockPriority.length > 0 && (
              <div>
                <div className="text-xs font-bold text-amber-800 mb-1">Restock Priority</div>
                <ul className="list-disc pl-5 text-xs text-amber-800 space-y-1">
                  {brief.restockPriority.map((r, i) => (
                    <li key={i}>{r}</li>
                  ))}
                </ul>
              </div>
            )}
          </div>
        )}
      </div>

      {/* Chat Workspace */}
      <div className="bg-white rounded-2xl border border-slate-200 p-5 shadow-sm flex flex-col gap-4">
        <div className="flex flex-wrap gap-2">
          {QUICK_PROMPTS.map((qp) => (
            <button
              key={qp}
              type="button"
              disabled={streaming}
              onClick={() => onSendPrompt(qp)}
              className="px-3 py-1.5 rounded-full bg-slate-100 hover:bg-slate-200 text-xs font-medium text-slate-700 text-left"
            >
              {qp}
            </button>
          ))}
        </div>

        <div className="space-y-3 min-h-[220px] max-h-[420px] overflow-y-auto p-3 rounded-2xl bg-slate-50 border border-slate-100">
          {messages.length === 0 ? (
            <div className="h-44 flex flex-col items-center justify-center text-center text-slate-500 text-xs gap-2">
              <BrainCircuit className="w-7 h-7 text-brand-blue" />
              Ask any question about your sales, profit margins, stock alerts, or customer credit.
            </div>
          ) : (
            messages.map((msg) => (
              <div key={msg.id} className={`flex ${msg.isUser ? 'justify-end' : 'justify-start'}`}>
                <div
                  className={`max-w-[85%] rounded-2xl px-4 py-2.5 text-xs sm:text-sm whitespace-pre-wrap leading-relaxed ${
                    msg.isUser
                      ? 'bg-navy text-white'
                      : 'bg-white border border-slate-200 text-slate-800 shadow-sm'
                  }`}
                >
                  {msg.text || (streaming ? 'Thinking...' : '')}
                </div>
              </div>
            ))
          )}
        </div>

        <form onSubmit={handleSubmit} className="flex gap-2">
          <input
            value={input}
            onChange={(e) => setInput(e.target.value)}
            placeholder="Ask Biashara AI about your verified store numbers..."
            className="flex-1 rounded-xl border border-slate-300 px-4 py-2.5 text-sm focus:outline-none focus:ring-2 focus:ring-brand-blue"
          />
          <button
            type="submit"
            disabled={streaming || !input.trim()}
            className="px-5 py-2.5 rounded-xl bg-brand-blue hover:bg-blue-700 text-white text-xs font-semibold inline-flex items-center gap-1.5 disabled:opacity-50"
          >
            <Send className="w-4 h-4" />
            {streaming ? 'Streaming...' : 'Send'}
          </button>
        </form>

        <div className="flex items-center gap-1.5 text-[11px] text-slate-400">
          <Lock className="w-3.5 h-3.5" />
          Read-only safety: Biashara AI reads only your active tenant metrics and cannot alter stock, prices, or refunds.
        </div>
      </div>
    </div>
  );
}
