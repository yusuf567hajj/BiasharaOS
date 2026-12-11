import { useMemo, useState } from 'react';
import {
  BarChart3,
  Bell,
  Boxes,
  BrainCircuit,
  CreditCard,
  LayoutDashboard,
  Menu,
  Search,
  Settings,
  ShieldAlert,
  ShoppingCart,
  Store,
  UserCheck,
  Users,
  Wifi,
  WifiOff,
  Workflow,
  X
} from 'lucide-react';
import { useBiasharaWorkspace, type WebTab } from './hooks/useBiasharaWorkspace';
import { AuthPage } from './components/AuthPage';
import { OnboardingWizard } from './components/OnboardingWizard';
import { OverviewPage } from './components/OverviewPage';
import { PosPage } from './components/PosPage';
import { InventoryPage } from './components/InventoryPage';
import { FinancePage } from './components/FinancePage';
import { CustomersPage, IndustryWorkflowPage } from './components/CrmAndIndustryPages';
import {
  AdminPortalPage,
  BillingPage,
  MarketplacePage,
  SettingsPage,
  StaffAuditPage
} from './components/MarketplaceBillingAdminPages';
import { BiasharaAiPage } from './components/BiasharaAiPage';

export function App() {
  const ws = useBiasharaWorkspace();
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [showNotifications, setShowNotifications] = useState(false);
  const [showGlobalSearch, setShowGlobalSearch] = useState(false);
  const [globalQuery, setGlobalQuery] = useState('');

  const navItems: Array<{
    id: WebTab;
    label: string;
    icon: typeof LayoutDashboard;
    adminOnly?: boolean;
  }> = useMemo(
    () => [
      { id: 'overview', label: 'Overview', icon: LayoutDashboard },
      { id: 'pos', label: 'POS Register', icon: ShoppingCart },
      { id: 'inventory', label: 'Inventory & POs', icon: Boxes },
      { id: 'finance', label: 'Finance & Tax', icon: BarChart3 },
      { id: 'customers', label: 'Customers CRM', icon: Users },
      { id: 'industry', label: ws.categoryInfo.industryModuleTitle.split('&')[0].trim(), icon: Workflow },
      { id: 'marketplace', label: 'B2B Market', icon: Store },
      { id: 'ai', label: 'Biashara AI', icon: BrainCircuit },
      { id: 'billing', label: 'M-PESA Plans', icon: CreditCard },
      { id: 'staff', label: 'Staff & Audit', icon: UserCheck },
      { id: 'settings', label: 'Settings & DPA', icon: Settings },
      ...(ws.isPlatformAdmin ? [{ id: 'admin' as WebTab, label: 'Admin Portal', icon: ShieldAlert, adminOnly: true }] : [])
    ],
    [ws.categoryInfo.industryModuleTitle, ws.isPlatformAdmin]
  );

  const searchResults = useMemo(() => {
    const q = globalQuery.trim().toLowerCase();
    if (!q) return { products: [], customers: [], sales: [] };
    return {
      products: ws.products.filter(
        (p) => p.name.toLowerCase().includes(q) || p.sku.toLowerCase().includes(q)
      ).slice(0, 5),
      customers: ws.customers.filter(
        (c) => c.name.toLowerCase().includes(q) || c.phone.toLowerCase().includes(q)
      ).slice(0, 5),
      sales: ws.sales.filter(
        (s) => s.receiptNumber.toLowerCase().includes(q) || s.itemsSummary.toLowerCase().includes(q)
      ).slice(0, 5)
    };
  }, [globalQuery, ws.products, ws.customers, ws.sales]);

  if (ws.authLoading) {
    return (
      <div className="min-h-screen bg-navy-dark text-white flex flex-col items-center justify-center gap-4">
        <img src="/assets/biashara-icon.png" alt="BiasharaOS" className="w-16 h-16 rounded-2xl" />
        <div className="font-display font-bold text-lg">Connecting to BiasharaOS...</div>
      </div>
    );
  }

  if (!ws.authUser) {
    return (
      <AuthPage
        busy={ws.authBusy}
        error={ws.authError}
        onGoogleSignIn={ws.signInWithGoogle}
      />
    );
  }

  if (!ws.businessesLoaded) {
    return (
      <div className="min-h-screen bg-slate-50 flex flex-col items-center justify-center gap-3 text-slate-700">
        <div className="w-8 h-8 border-4 border-brand-blue border-t-transparent rounded-full animate-spin" />
        <div className="text-sm font-semibold">Loading your BiasharaOS workspaces...</div>
      </div>
    );
  }

  if (ws.businesses.length === 0 || ws.showOnboarding || !ws.activeBusiness) {
    return (
      <OnboardingWizard
        allowCancel={ws.businesses.length > 0}
        onCancel={() => ws.setShowOnboarding(false)}
        onCreated={() => {
          ws.setShowOnboarding(false);
          ws.setActiveTab('overview');
          ws.notifyBanner('Workspace created and synced with Firestore!', 'success');
        }}
        onError={(msg) => ws.notifyBanner(msg, 'error')}
      />
    );
  }

  const biz = ws.activeBusiness;

  const navigate = (tab: WebTab) => {
    ws.setActiveTab(tab);
    setMobileMenuOpen(false);
  };

  return (
    <div className="min-h-screen bg-[#F5F7FB] text-slate-900 flex">
      {/* Desktop Sidebar */}
      <aside className="hidden lg:flex lg:w-64 xl:w-68 flex-col bg-navy text-white shrink-0 sticky top-0 h-screen">
        <div className="px-5 py-4 border-b border-white/10 flex items-center gap-3">
          <img
            src="/assets/biashara-icon.png"
            alt="BiasharaOS logo"
            className="w-10 h-10 rounded-xl object-cover border border-white/15"
          />
          <div className="min-w-0">
            <div className="font-display font-bold text-base truncate">BiasharaOS</div>
            <div className="text-[11px] text-emerald-300 truncate">{biz.subscriptionPlan} PLAN</div>
          </div>
        </div>

        {/* Workspace & Branch Selector */}
        <div className="px-4 py-3 border-b border-white/10 space-y-2">
          <select
            aria-label="Active business"
            value={biz.id}
            onChange={(e) => {
              const target = ws.businesses.find((b) => b.id === e.target.value);
              if (target) ws.selectBusiness(target);
            }}
            className="w-full rounded-xl bg-navy-elevated border border-white/15 px-3 py-2 text-xs font-semibold text-white"
          >
            {ws.businesses.map((b) => (
              <option key={b.id} value={b.id}>
                {b.name} ({b.currency})
              </option>
            ))}
          </select>

          <select
            aria-label="Active branch"
            value={ws.activeBranch}
            onChange={(e) => ws.setActiveBranch(e.target.value)}
            className="w-full rounded-xl bg-navy-dark border border-white/10 px-3 py-1.5 text-[11px] text-slate-200"
          >
            <option value="All Branches">All Branches</option>
            {biz.branches.map((br) => (
              <option key={br} value={br}>
                {br}
              </option>
            ))}
          </select>
        </div>

        <nav className="flex-1 overflow-y-auto px-3 py-3 space-y-1">
          {navItems.map((item) => {
            const active = ws.activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => navigate(item.id)}
                className={`w-full flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-xs font-semibold transition ${
                  active
                    ? 'bg-brand-blue text-white shadow-sm'
                    : 'text-slate-300 hover:bg-white/10 hover:text-white'
                }`}
              >
                <item.icon className="w-4 h-4 shrink-0" />
                <span className="truncate">{item.label}</span>
              </button>
            );
          })}
        </nav>

        <div className="p-4 border-t border-white/10 text-xs text-slate-300">
          <div className="font-semibold text-white truncate">{ws.authUser.displayName || ws.authUser.email}</div>
          <div className="text-[11px] text-slate-400">Role: {ws.currentStaffRole.title}</div>
        </div>
      </aside>

      {/* Main Content Shell */}
      <div className="flex-1 flex flex-col min-w-0 pb-20 lg:pb-6">
        {/* Top Bar */}
        <header className="sticky top-0 z-30 bg-white/95 backdrop-blur border-b border-slate-200 px-4 sm:px-6 py-3 flex items-center justify-between gap-3">
          <div className="flex items-center gap-3 min-w-0">
            <button
              type="button"
              onClick={() => setMobileMenuOpen(true)}
              className="lg:hidden p-2 rounded-xl border border-slate-200 hover:bg-slate-100"
              aria-label="Open navigation menu"
            >
              <Menu className="w-5 h-5" />
            </button>
            <div className="min-w-0 lg:hidden">
              <div className="font-display font-bold text-sm truncate">{biz.name}</div>
              <div className="text-[11px] text-slate-500 truncate">{ws.activeBranch}</div>
            </div>
            <button
              type="button"
              onClick={() => setShowGlobalSearch(true)}
              className="hidden sm:inline-flex items-center gap-2 px-3.5 py-2 rounded-xl bg-slate-100 hover:bg-slate-200 text-xs text-slate-600 w-64"
            >
              <Search className="w-4 h-4 text-slate-400" />
              <span>Search SKU, receipts, customers...</span>
            </button>
          </div>

          <div className="flex items-center gap-2">
            <span
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-full text-[11px] font-bold ${
                ws.isOnline ? 'bg-emerald-50 text-brand-emerald' : 'bg-amber-50 text-amber-700'
              }`}
            >
              {ws.isOnline ? <Wifi className="w-3.5 h-3.5" /> : <WifiOff className="w-3.5 h-3.5" />}
              <span className="hidden sm:inline">{ws.isOnline ? 'Cloud Synced' : 'Offline Mode'}</span>
            </span>

            <button
              type="button"
              onClick={() => setShowGlobalSearch(true)}
              className="sm:hidden p-2 rounded-xl border border-slate-200 hover:bg-slate-100"
              aria-label="Search workspace"
            >
              <Search className="w-4 h-4" />
            </button>

            <button
              type="button"
              onClick={() => setShowNotifications(true)}
              className="relative p-2.5 rounded-xl border border-slate-200 hover:bg-slate-100"
              aria-label="Open notifications"
            >
              <Bell className="w-4 h-4 text-slate-700" />
              {ws.notifications.length > 0 && (
                <span className="absolute -top-1 -right-1 w-4 h-4 rounded-full bg-brand-red text-white text-[10px] font-bold flex items-center justify-center">
                  {ws.notifications.length}
                </span>
              )}
            </button>
          </div>
        </header>

        {/* Status Banner */}
        {ws.statusBanner && (
          <div
            className={`mx-4 sm:mx-6 mt-4 rounded-xl px-4 py-2.5 text-xs font-semibold border ${
              ws.statusBanner.tone === 'error'
                ? 'bg-red-50 border-red-200 text-brand-red'
                : ws.statusBanner.tone === 'success'
                  ? 'bg-emerald-50 border-emerald-200 text-brand-emerald'
                  : 'bg-blue-50 border-blue-200 text-brand-blue'
            }`}
          >
            {ws.statusBanner.message}
          </div>
        )}

        {/* Active Module Content */}
        <main className="flex-1 p-4 sm:p-6 max-w-7xl w-full mx-auto">
          {ws.activeTab === 'overview' && (
            <OverviewPage
              business={biz}
              categoryInfo={ws.categoryInfo}
              dateFilter={ws.dateFilter}
              onDateFilterChange={ws.setDateFilter}
              summary={ws.financialSummary}
              products={ws.products}
              sales={ws.filteredSales}
              customers={ws.customers}
              industryRecords={ws.industryRecords}
              offlineOutbox={ws.offlineOutbox}
              syncingOutbox={ws.syncingOutbox}
              onSyncOutbox={ws.syncOutboxNow}
              onNavigate={navigate}
              onSelectReceipt={(sale) => {
                ws.setLastReceiptSale(sale);
                navigate('pos');
              }}
            />
          )}

          {ws.activeTab === 'pos' && (
            <PosPage
              business={biz}
              products={ws.products}
              customers={ws.customers}
              sales={ws.filteredSales}
              cart={ws.cart}
              isOnline={ws.isOnline}
              lastReceiptSale={ws.lastReceiptSale}
              onAddToCart={ws.addToCart}
              onUpdateQty={ws.updateCartQty}
              onClearCart={ws.clearCart}
              onCheckout={ws.checkoutCart}
              onSelectReceipt={ws.setLastReceiptSale}
              onNotify={ws.notifyBanner}
            />
          )}

          {ws.activeTab === 'inventory' && (
            <InventoryPage
              business={biz}
              products={ws.products}
              stockMovements={ws.stockMovements}
              suppliers={ws.suppliers}
              purchaseOrders={ws.purchaseOrders}
              activeBranch={ws.activeBranch}
              onNotify={ws.notifyBanner}
            />
          )}

          {ws.activeTab === 'finance' && (
            <FinancePage
              business={biz}
              summary={ws.financialSummary}
              sales={ws.filteredSales}
              expenses={ws.filteredExpenses}
              activeBranch={ws.activeBranch}
              onNotify={ws.notifyBanner}
            />
          )}

          {ws.activeTab === 'customers' && (
            <CustomersPage business={biz} customers={ws.customers} onNotify={ws.notifyBanner} />
          )}

          {ws.activeTab === 'industry' && (
            <IndustryWorkflowPage
              business={biz}
              categoryInfo={ws.categoryInfo}
              records={ws.industryRecords}
              onNotify={ws.notifyBanner}
            />
          )}

          {ws.activeTab === 'marketplace' && (
            <MarketplacePage
              business={biz}
              listings={ws.marketplaceListings}
              onNotify={ws.notifyBanner}
            />
          )}

          {ws.activeTab === 'billing' && (
            <BillingPage
              business={biz}
              orders={ws.subscriptionOrders}
              onSubscribe={ws.subscribeAction}
            />
          )}

          {ws.activeTab === 'staff' && (
            <StaffAuditPage
              business={biz}
              staffMembers={ws.staffMembers}
              auditLogs={ws.auditLogs}
              onNotify={ws.notifyBanner}
            />
          )}

          {ws.activeTab === 'settings' && (
            <SettingsPage
              business={biz}
              userProfile={ws.userProfile}
              sales={ws.sales}
              onNewBusiness={() => ws.setShowOnboarding(true)}
              onSignOut={ws.signOut}
              onNotify={ws.notifyBanner}
            />
          )}

          {ws.activeTab === 'ai' && (
            <BiasharaAiPage
              business={biz}
              planInfo={ws.planInfo}
              messages={ws.aiMessages}
              streaming={ws.aiStreaming}
              brief={ws.aiBrief}
              briefLoading={ws.aiBriefLoading}
              onSendPrompt={ws.sendAiPrompt}
              onGenerateBrief={ws.generateAiBrief}
            />
          )}

          {ws.activeTab === 'admin' && ws.isPlatformAdmin && (
            <AdminPortalPage
              business={biz}
              orders={ws.subscriptionOrders}
              listings={ws.marketplaceListings}
              onNotify={ws.notifyBanner}
            />
          )}
        </main>
      </div>

      {/* Mobile Bottom Navigation */}
      <nav className="lg:hidden fixed bottom-0 inset-x-0 z-30 bg-white border-t border-slate-200 grid grid-cols-5">
        {[
          { id: 'overview' as WebTab, label: 'Home', icon: LayoutDashboard },
          { id: 'pos' as WebTab, label: 'POS', icon: ShoppingCart },
          { id: 'inventory' as WebTab, label: 'Stock', icon: Boxes },
          { id: 'finance' as WebTab, label: 'Finance', icon: BarChart3 },
          { id: 'ai' as WebTab, label: 'AI', icon: BrainCircuit }
        ].map((item) => {
          const active = ws.activeTab === item.id;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => navigate(item.id)}
              className={`min-h-[56px] flex flex-col items-center justify-center gap-0.5 text-[11px] font-semibold ${
                active ? 'text-brand-blue' : 'text-slate-500'
              }`}
            >
              <item.icon className="w-5 h-5" />
              <span>{item.label}</span>
            </button>
          );
        })}
      </nav>

      {/* Mobile Drawer */}
      {mobileMenuOpen && (
        <div className="lg:hidden fixed inset-0 z-50 flex">
          <div className="w-72 bg-navy text-white h-full flex flex-col p-4 overflow-y-auto">
            <div className="flex items-center justify-between pb-4 border-b border-white/10">
              <div className="font-display font-bold text-lg">BiasharaOS</div>
              <button type="button" onClick={() => setMobileMenuOpen(false)} aria-label="Close drawer">
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="py-3 space-y-2 border-b border-white/10">
              <select
                value={biz.id}
                onChange={(e) => {
                  const target = ws.businesses.find((b) => b.id === e.target.value);
                  if (target) ws.selectBusiness(target);
                }}
                className="w-full rounded-xl bg-navy-elevated px-3 py-2 text-xs text-white"
              >
                {ws.businesses.map((b) => (
                  <option key={b.id} value={b.id}>
                    {b.name}
                  </option>
                ))}
              </select>
            </div>
            <div className="py-3 space-y-1 flex-1">
              {navItems.map((item) => (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => navigate(item.id)}
                  className={`w-full flex items-center gap-3 px-3 py-2.5 rounded-xl text-xs font-semibold ${
                    ws.activeTab === item.id ? 'bg-brand-blue text-white' : 'text-slate-300'
                  }`}
                >
                  <item.icon className="w-4 h-4" />
                  <span>{item.label}</span>
                </button>
              ))}
            </div>
          </div>
          <button
            type="button"
            className="flex-1 bg-slate-950/60"
            onClick={() => setMobileMenuOpen(false)}
            aria-label="Backdrop"
          />
        </div>
      )}

      {/* Notifications Modal */}
      {showNotifications && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-center justify-center p-4">
          <div className="bg-white rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-4">
            <div className="flex items-center justify-between border-b border-slate-100 pb-3">
              <h3 className="font-display font-bold text-lg">Operational Alerts</h3>
              <button type="button" onClick={() => setShowNotifications(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            {ws.notifications.length === 0 ? (
              <p className="text-sm text-slate-500">All operations look healthy — no pending alerts.</p>
            ) : (
              <div className="space-y-3">
                {ws.notifications.map((n) => (
                  <div key={n.id} className="rounded-xl border border-slate-200 p-3 text-xs">
                    <div className="font-bold text-slate-900">{n.title}</div>
                    <div className="text-slate-600 mt-0.5">{n.body}</div>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {/* Global Search Modal */}
      {showGlobalSearch && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 flex items-start justify-center p-4 pt-16">
          <div className="bg-white rounded-2xl max-w-xl w-full p-5 shadow-2xl space-y-4">
            <div className="flex items-center gap-2 border-b border-slate-100 pb-3">
              <Search className="w-4 h-4 text-slate-400" />
              <input
                autoFocus
                value={globalQuery}
                onChange={(e) => setGlobalQuery(e.target.value)}
                placeholder="Search products, SKUs, customers, receipts..."
                className="flex-1 text-sm focus:outline-none"
              />
              <button type="button" onClick={() => setShowGlobalSearch(false)}>
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="space-y-3 text-xs max-h-80 overflow-y-auto">
              {searchResults.products.map((p) => (
                <button
                  key={p.id}
                  type="button"
                  onClick={() => {
                    setShowGlobalSearch(false);
                    navigate('inventory');
                  }}
                  className="w-full text-left p-2 rounded-lg hover:bg-slate-50 flex justify-between"
                >
                  <span className="font-semibold">{p.name}</span>
                  <span className="text-slate-500">Product • {p.quantity} {p.unit}</span>
                </button>
              ))}
              {searchResults.customers.map((c) => (
                <button
                  key={c.id}
                  type="button"
                  onClick={() => {
                    setShowGlobalSearch(false);
                    navigate('customers');
                  }}
                  className="w-full text-left p-2 rounded-lg hover:bg-slate-50 flex justify-between"
                >
                  <span className="font-semibold">{c.name}</span>
                  <span className="text-slate-500">Customer • {c.phone}</span>
                </button>
              ))}
              {searchResults.sales.map((s) => (
                <button
                  key={s.id}
                  type="button"
                  onClick={() => {
                    setShowGlobalSearch(false);
                    ws.setLastReceiptSale(s);
                    navigate('pos');
                  }}
                  className="w-full text-left p-2 rounded-lg hover:bg-slate-50 flex justify-between"
                >
                  <span className="font-semibold">{s.receiptNumber}</span>
                  <span className="text-slate-500">{s.itemsSummary}</span>
                </button>
              ))}
              {globalQuery.trim() &&
                searchResults.products.length === 0 &&
                searchResults.customers.length === 0 &&
                searchResults.sales.length === 0 && (
                  <p className="text-slate-500 text-center py-4">No matching records found.</p>
                )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

export default App;
