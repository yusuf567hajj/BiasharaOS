import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  getRedirectResult,
  onAuthStateChanged,
  signInWithPopup,
  signInWithRedirect,
  signOut as firebaseSignOut,
  type User
} from 'firebase/auth';
import type { Content } from 'firebase/ai';
import { firebaseAuth, googleProvider, PLATFORM_ADMIN_EMAIL } from '../firebase/config';
import * as fs from '../services/firestoreService';
import * as aiSvc from '../services/aiService';
import {
  DATE_FILTERS,
  getCategoryInfo,
  getPlanInfo,
  getRoleInfo,
  type AiChatMessage,
  type AiInsightReport,
  type AppNotificationItem,
  type AuditLog,
  type Business,
  type CartItem,
  type Customer,
  type DateRangeFilter,
  type Expense,
  type FinancialSummary,
  type IndustryRecord,
  type MarketplaceListing,
  type OfflineQueuedSale,
  type Product,
  type PurchaseOrder,
  type Sale,
  type StaffMember,
  type StockMovement,
  type SubscriptionOrder,
  type SubscriptionPlanInfo,
  type Supplier,
  type UserProfile
} from '../types/biashara';
import { computeFinancialSummary, filterByDateRange, formatMoney } from '../utils/formatters';

export type WebTab =
  | 'overview'
  | 'pos'
  | 'inventory'
  | 'finance'
  | 'customers'
  | 'industry'
  | 'marketplace'
  | 'billing'
  | 'staff'
  | 'settings'
  | 'ai'
  | 'admin';

export interface StatusBanner {
  id: number;
  message: string;
  tone: 'info' | 'success' | 'error';
}

export function useBiasharaWorkspace() {
  const [authUser, setAuthUser] = useState<User | null>(null);
  const [authLoading, setAuthLoading] = useState(true);
  const [authBusy, setAuthBusy] = useState(false);
  const [authError, setAuthError] = useState<string | null>(null);

  const [userProfile, setUserProfile] = useState<UserProfile | null>(null);
  const [businesses, setBusinesses] = useState<Business[]>([]);
  const [businessesLoaded, setBusinessesLoaded] = useState(false);
  const [activeBusinessId, setActiveBusinessId] = useState<string>('');
  const [activeBranch, setActiveBranch] = useState<string>('All Branches');
  const [dateFilter, setDateFilter] = useState<DateRangeFilter>('THIRTY_DAYS');
  const [activeTab, setActiveTab] = useState<WebTab>('overview');
  const [showOnboarding, setShowOnboarding] = useState(false);

  const [products, setProducts] = useState<Product[]>([]);
  const [stockMovements, setStockMovements] = useState<StockMovement[]>([]);
  const [sales, setSales] = useState<Sale[]>([]);
  const [expenses, setExpenses] = useState<Expense[]>([]);
  const [customers, setCustomers] = useState<Customer[]>([]);
  const [suppliers, setSuppliers] = useState<Supplier[]>([]);
  const [purchaseOrders, setPurchaseOrders] = useState<PurchaseOrder[]>([]);
  const [industryRecords, setIndustryRecords] = useState<IndustryRecord[]>([]);
  const [staffMembers, setStaffMembers] = useState<StaffMember[]>([]);
  const [auditLogs, setAuditLogs] = useState<AuditLog[]>([]);
  const [subscriptionOrders, setSubscriptionOrders] = useState<SubscriptionOrder[]>([]);
  const [marketplaceListings, setMarketplaceListings] = useState<MarketplaceListing[]>([]);

  const [isOnline, setIsOnline] = useState<boolean>(() =>
    typeof navigator !== 'undefined' ? navigator.onLine : true
  );
  const [offlineOutbox, setOfflineOutbox] = useState<OfflineQueuedSale[]>([]);
  const [syncingOutbox, setSyncingOutbox] = useState(false);

  const [cart, setCart] = useState<CartItem[]>([]);
  const [lastReceiptSale, setLastReceiptSale] = useState<Sale | null>(null);
  const [statusBanner, setStatusBanner] = useState<StatusBanner | null>(null);

  // Biashara AI state
  const [aiMessages, setAiMessages] = useState<AiChatMessage[]>([]);
  const [aiStreaming, setAiStreaming] = useState(false);
  const [aiBrief, setAiBrief] = useState<AiInsightReport | null>(null);
  const [aiBriefLoading, setAiBriefLoading] = useState(false);

  const bannerCounter = useRef(1);

  const notifyBanner = useCallback((message: string, tone: StatusBanner['tone'] = 'info') => {
    const id = bannerCounter.current++;
    setStatusBanner({ id, message, tone });
    setTimeout(() => {
      setStatusBanner((prev) => (prev?.id === id ? null : prev));
    }, 5500);
  }, []);

  // Online / Offline connectivity listeners
  useEffect(() => {
    const onOnline = () => setIsOnline(true);
    const onOffline = () => setIsOnline(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
    };
  }, []);

  // Handle redirect completion if mobile browser used signInWithRedirect
  useEffect(() => {
    getRedirectResult(firebaseAuth).catch((err) => {
      if (err?.message) setAuthError(err.message);
    });
  }, []);

  // Auth listener
  useEffect(() => {
    const unsub = onAuthStateChanged(firebaseAuth, async (user) => {
      setAuthUser(user);
      setAuthLoading(false);
      if (user) {
        try {
          await fs.ensureUserProfile({
            fullName: user.displayName || 'Biashara Owner',
            email: user.email || ''
          });
        } catch (err) {
          console.warn('[BiasharaOS] Profile bootstrap warning:', err);
        }
      } else {
        setUserProfile(null);
        setBusinesses([]);
        setBusinessesLoaded(false);
        setActiveBusinessId('');
        setCart([]);
        setAiMessages([]);
        setAiBrief(null);
      }
    });
    return unsub;
  }, []);

  // Observe profile + businesses when authenticated
  useEffect(() => {
    if (!authUser) return;
    const unsubProfile = fs.observeUserProfile(
      authUser.uid,
      (profile) => setUserProfile(profile),
      (err) => console.warn('[BiasharaOS] Profile stream error:', err.message)
    );
    const unsubBiz = fs.observeBusinesses(
      authUser.uid,
      (list) => {
        setBusinesses(list);
        setBusinessesLoaded(true);
      },
      (err) => {
        setBusinessesLoaded(true);
        notifyBanner(err.message, 'error');
      }
    );
    const unsubMarket = fs.observeMarketplaceListings(setMarketplaceListings);
    return () => {
      unsubProfile();
      unsubBiz();
      unsubMarket();
    };
  }, [authUser, notifyBanner]);

  // Resolve activeBusinessId seamlessly across Android & Web
  useEffect(() => {
    if (!businessesLoaded) return;
    if (businesses.length === 0) {
      setActiveBusinessId('');
      return;
    }
    const preferred = userProfile?.activeBusinessId;
    const currentValid = businesses.some((b) => b.id === activeBusinessId);
    if (!currentValid) {
      const next = businesses.find((b) => b.id === preferred)?.id ?? businesses[0].id;
      setActiveBusinessId(next);
      setActiveBranch('All Branches');
    }
  }, [businesses, businessesLoaded, userProfile?.activeBusinessId, activeBusinessId]);

  const activeBusiness = useMemo(
    () => businesses.find((b) => b.id === activeBusinessId),
    [businesses, activeBusinessId]
  );

  // Subscribe to all subcollections of activeBusiness
  useEffect(() => {
    if (!authUser || !activeBusiness) {
      setProducts([]);
      setStockMovements([]);
      setSales([]);
      setExpenses([]);
      setCustomers([]);
      setSuppliers([]);
      setPurchaseOrders([]);
      setIndustryRecords([]);
      setStaffMembers([]);
      setAuditLogs([]);
      setSubscriptionOrders([]);
      setOfflineOutbox([]);
      return;
    }

    const bid = activeBusiness.id;
    const uid = authUser.uid;
    setOfflineOutbox(fs.loadOfflineOutbox(bid));

    const unsubs = [
      fs.observeProducts(bid, uid, setProducts),
      fs.observeStockMovements(bid, uid, setStockMovements),
      fs.observeSales(bid, uid, setSales),
      fs.observeExpenses(bid, uid, setExpenses),
      fs.observeCustomers(bid, uid, setCustomers),
      fs.observeSuppliers(bid, uid, setSuppliers),
      fs.observePurchaseOrders(bid, uid, setPurchaseOrders),
      fs.observeIndustryRecords(bid, uid, setIndustryRecords),
      fs.observeStaffMembers(bid, uid, setStaffMembers),
      fs.observeAuditLogs(bid, uid, setAuditLogs),
      fs.observeSubscriptionOrders(bid, uid, setSubscriptionOrders)
    ];

    return () => unsubs.forEach((u) => u());
  }, [authUser, activeBusiness]);

  const branchSales = useMemo(
    () =>
      activeBranch === 'All Branches'
        ? sales
        : sales.filter((s) => (s.branchName || 'Main Branch') === activeBranch),
    [sales, activeBranch]
  );

  const branchExpenses = useMemo(
    () =>
      activeBranch === 'All Branches'
        ? expenses
        : expenses.filter((e) => (e.branchName || 'Main Branch') === activeBranch),
    [expenses, activeBranch]
  );

  const filteredSales = useMemo(
    () => filterByDateRange(branchSales, dateFilter, (s) => s.createdAt),
    [branchSales, dateFilter]
  );

  const filteredExpenses = useMemo(
    () => filterByDateRange(branchExpenses, dateFilter, (e) => e.createdAt),
    [branchExpenses, dateFilter]
  );

  const financialSummary: FinancialSummary = useMemo(
    () =>
      computeFinancialSummary(
        activeBusiness,
        filteredSales,
        filteredExpenses,
        products,
        customers,
        suppliers
      ),
    [activeBusiness, filteredSales, filteredExpenses, products, customers, suppliers]
  );

  const currentStaffRole = useMemo(() => {
    if (!authUser || !activeBusiness) return getRoleInfo('OWNER');
    if (activeBusiness.ownerId === authUser.uid) return getRoleInfo('OWNER');
    const staff = staffMembers.find(
      (s) => s.staffUid === authUser.uid || (authUser.email && s.email.toLowerCase() === authUser.email.toLowerCase())
    );
    return getRoleInfo(staff?.role || 'CASHIER');
  }, [authUser, activeBusiness, staffMembers]);

  const isPlatformAdmin = useMemo(
    () => (authUser?.email || '').toLowerCase() === PLATFORM_ADMIN_EMAIL.toLowerCase(),
    [authUser?.email]
  );

  const notifications: AppNotificationItem[] = useMemo(() => {
    const cur = activeBusiness?.currency || 'KES';
    const list: AppNotificationItem[] = [];
    const pendingSync = offlineOutbox.filter((o) => o.syncState !== 'SYNCED').length;
    if (pendingSync > 0) {
      list.push({
        id: 'offline-sync',
        title: `${pendingSync} offline sale(s) queued`,
        body: 'Sync queued sales to Firestore once your internet connection is stable.',
        severity: 'WARNING',
        category: 'SYNC'
      });
    }
    const lowStock = products.filter((p) => p.quantity <= p.minStock);
    if (lowStock.length > 0) {
      list.push({
        id: 'low-stock',
        title: `${lowStock.length} item(s) at or below min stock`,
        body: lowStock
          .slice(0, 3)
          .map((p) => `${p.name} (${p.quantity} ${p.unit})`)
          .join(', '),
        severity: 'CRITICAL',
        category: 'INVENTORY'
      });
    }
    const debtors = customers.filter((c) => c.outstandingBalance > 0);
    if (debtors.length > 0) {
      const totalDebt = debtors.reduce((acc, c) => acc + c.outstandingBalance, 0);
      list.push({
        id: 'debt-due',
        title: `${debtors.length} customer credit balance(s)`,
        body: `Total receivable: ${formatMoney(totalDebt, cur)}. Follow up via WhatsApp or record repayments.`,
        severity: 'INFO',
        category: 'CRM'
      });
    }
    const pendingSubs = subscriptionOrders.filter(
      (s) => s.status === 'PENDING_DARAJA_CALLBACK' || s.status === 'MANUAL_REVIEW'
    );
    if (pendingSubs.length > 0) {
      list.push({
        id: 'sub-review',
        title: 'Subscription payment awaiting verification',
        body: `${pendingSubs[0].planId} (${formatMoney(pendingSubs[0].amount, 'KES')}) is ${pendingSubs[0].status.replace(/_/g, ' ')}.`,
        severity: 'INFO',
        category: 'BILLING'
      });
    }
    return list;
  }, [activeBusiness?.currency, offlineOutbox, products, customers, subscriptionOrders]);

  // Actions
  const signInWithGoogle = useCallback(async () => {
    setAuthBusy(true);
    setAuthError(null);
    try {
      await signInWithPopup(firebaseAuth, googleProvider);
    } catch (err: unknown) {
      const code = (err as { code?: string })?.code || '';
      if (code === 'auth/popup-blocked' || code === 'auth/operation-not-supported-in-this-environment') {
        await signInWithRedirect(firebaseAuth, googleProvider);
        return;
      }
      if (code !== 'auth/popup-closed-by-user') {
        setAuthError(err instanceof Error ? err.message : 'Google Sign-In failed.');
      }
    } finally {
      setAuthBusy(false);
    }
  }, []);

  const signOut = useCallback(async () => {
    await firebaseSignOut(firebaseAuth);
    setActiveTab('overview');
  }, []);

  const selectBusiness = useCallback(
    async (biz: Business) => {
      setActiveBusinessId(biz.id);
      setActiveBranch('All Branches');
      setCart([]);
      setLastReceiptSale(null);
      setAiMessages([]);
      setAiBrief(null);
      if (userProfile) {
        try {
          await fs.updateUserProfilePreferences({
            fullName: userProfile.fullName,
            phone: userProfile.phone,
            country: userProfile.country,
            language: userProfile.language,
            activeBusinessId: biz.id
          });
        } catch {
          // Non-fatal
        }
      }
    },
    [userProfile]
  );

  // Cart helpers
  const addToCart = useCallback((product: Product) => {
    setCart((prev) => {
      const idx = prev.findIndex((i) => i.product.id === product.id);
      if (idx >= 0) {
        const copy = [...prev];
        copy[idx] = { ...copy[idx], qty: copy[idx].qty + 1 };
        return copy;
      }
      return [...prev, { product, qty: 1 }];
    });
  }, []);

  const updateCartQty = useCallback((productId: string, qty: number) => {
    setCart((prev) => {
      if (qty <= 0) return prev.filter((i) => i.product.id !== productId);
      return prev.map((i) => (i.product.id === productId ? { ...i, qty } : i));
    });
  }, []);

  const clearCart = useCallback(() => setCart([]), []);

  const syncOutboxNow = useCallback(async () => {
    if (!activeBusiness) return;
    setSyncingOutbox(true);
    try {
      const count = await fs.syncOfflineSales(activeBusiness, products, customers);
      setOfflineOutbox(fs.loadOfflineOutbox(activeBusiness.id));
      if (count > 0) {
        notifyBanner(`Synced ${count} offline sale(s) to Firestore.`, 'success');
      } else {
        notifyBanner('No pending offline sales to sync.', 'info');
      }
    } catch (err) {
      notifyBanner(err instanceof Error ? err.message : 'Sync failed', 'error');
    } finally {
      setSyncingOutbox(false);
    }
  }, [activeBusiness, products, customers, notifyBanner]);

  // Auto-sync queued sales when connection restores
  useEffect(() => {
    const hasPending = offlineOutbox.some((o) => o.syncState !== 'SYNCED');
    if (isOnline && activeBusiness && hasPending && !syncingOutbox) {
      syncOutboxNow();
    }
  }, [isOnline, activeBusiness, offlineOutbox, syncingOutbox, syncOutboxNow]);

  const checkoutCart = useCallback(
    async (params: {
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
    }): Promise<Sale | null> => {
      if (!activeBusiness) return null;
      const branch =
        activeBranch === 'All Branches' ? activeBusiness.branches[0] || 'Main Branch' : activeBranch;

      if (!isOnline || params.forceOfflineQueue) {
        const queued = fs.queueSaleOffline({
          business: activeBusiness,
          cartItems: cart,
          ...params,
          branchName: branch
        });
        setOfflineOutbox(fs.loadOfflineOutbox(activeBusiness.id));
        setCart([]);
        const pseudoSale: Sale = {
          id: queued.clientTxnId,
          businessId: activeBusiness.id,
          ownerId: activeBusiness.ownerId,
          memberUids: activeBusiness.memberUids,
          clientTxnId: queued.clientTxnId,
          receiptNumber: queued.receiptNumber,
          itemsSummary: queued.itemsSummary,
          itemCount: queued.itemCount,
          subtotal: queued.subtotal,
          discountAmount: queued.discountAmount,
          taxAmount: queued.taxAmount,
          totalAmount: queued.totalAmount,
          cogsTotal: queued.cogsTotal,
          amountPaid: queued.amountPaid,
          balanceDue: queued.balanceDue,
          paymentMethod: queued.paymentMethod,
          paymentReference: queued.paymentReference,
          customerId: queued.customerId,
          customerName: queued.customerName,
          branchName: queued.branchName,
          cashierUid: queued.cashierUid,
          cashierName: queued.cashierName,
          status: queued.balanceDue > 0.01 ? 'CREDIT_PARTIAL' : 'COMPLETED',
          syncStatus: 'PENDING_SYNC'
        };
        setLastReceiptSale(pseudoSale);
        notifyBanner(`Saved offline (${queued.receiptNumber}). Will auto-sync when online.`, 'info');
        return pseudoSale;
      }

      const sale = await fs.recordPosSale({
        business: activeBusiness,
        cartItems: cart,
        ...params,
        branchName: branch
      });
      setCart([]);
      setLastReceiptSale(sale);
      notifyBanner(`Sale recorded: ${sale.receiptNumber}`, 'success');
      return sale;
    },
    [activeBusiness, activeBranch, cart, isOnline, notifyBanner]
  );

  // Biashara AI actions
  const sendAiPrompt = useCallback(
    async (question: string) => {
      if (!activeBusiness || !question.trim() || aiStreaming) return;
      const plan = getPlanInfo(activeBusiness.subscriptionPlan);
      if (activeBusiness.aiQueriesUsedMonth >= plan.aiMonthlyLimit) {
        notifyBanner(
          `Monthly AI quota reached (${plan.aiMonthlyLimit} queries on ${plan.title}). Upgrade in Billing.`,
          'error'
        );
        return;
      }

      const periodLabel = DATE_FILTERS.find((d) => d.id === dateFilter)?.label ?? '30 Days';
      const snapshot = aiSvc.buildBusinessContextSnapshot({
        business: activeBusiness,
        periodLabel,
        summary: financialSummary,
        products,
        sales: filteredSales,
        expenses: filteredExpenses,
        customers
      });

      const userMsg: AiChatMessage = { id: `u_${Date.now()}`, isUser: true, text: question.trim() };
      const botId = `b_${Date.now() + 1}`;
      const history: Content[] = aiMessages.slice(-8).map((m) => ({
        role: m.isUser ? 'user' : 'model',
        parts: [{ text: m.text }]
      }));

      setAiMessages((prev) => [...prev, userMsg, { id: botId, isUser: false, text: '' }]);
      setAiStreaming(true);

      try {
        const finalAnswer = await aiSvc.streamBiasharaAiReply({
          history,
          contextSnapshot: snapshot,
          userQuestion: question.trim(),
          onChunk: (partial) => {
            setAiMessages((prev) => prev.map((m) => (m.id === botId ? { ...m, text: partial } : m)));
          }
        });
        setAiMessages((prev) =>
          prev.map((m) => (m.id === botId ? { ...m, text: finalAnswer || 'Done.' } : m))
        );
        await fs.incrementAiUsage(activeBusiness.id);
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Biashara AI request failed.';
        setAiMessages((prev) =>
          prev.map((m) => (m.id === botId ? { ...m, text: `Unable to complete AI query: ${msg}` } : m))
        );
        notifyBanner(msg, 'error');
      } finally {
        setAiStreaming(false);
      }
    },
    [
      activeBusiness,
      aiStreaming,
      dateFilter,
      financialSummary,
      products,
      filteredSales,
      filteredExpenses,
      customers,
      aiMessages,
      notifyBanner
    ]
  );

  const generateAiBrief = useCallback(async () => {
    if (!activeBusiness || aiBriefLoading) return;
    const plan = getPlanInfo(activeBusiness.subscriptionPlan);
    if (activeBusiness.aiQueriesUsedMonth >= plan.aiMonthlyLimit) {
      notifyBanner(`Monthly AI quota reached (${plan.aiMonthlyLimit}).`, 'error');
      return;
    }

    setAiBriefLoading(true);
    try {
      const periodLabel = DATE_FILTERS.find((d) => d.id === dateFilter)?.label ?? '30 Days';
      const snapshot = aiSvc.buildBusinessContextSnapshot({
        business: activeBusiness,
        periodLabel,
        summary: financialSummary,
        products,
        sales: filteredSales,
        expenses: filteredExpenses,
        customers
      });
      const brief = await aiSvc.generateBiasharaExecutiveBrief(snapshot);
      setAiBrief(brief);
      await fs.incrementAiUsage(activeBusiness.id);
    } catch (err) {
      notifyBanner(err instanceof Error ? err.message : 'Failed to generate Executive Brief.', 'error');
    } finally {
      setAiBriefLoading(false);
    }
  }, [
    activeBusiness,
    aiBriefLoading,
    dateFilter,
    financialSummary,
    products,
    filteredSales,
    filteredExpenses,
    customers,
    notifyBanner
  ]);

  const categoryInfo = useMemo(
    () => getCategoryInfo(activeBusiness?.category || 'Retail & Kiosk'),
    [activeBusiness?.category]
  );

  const planInfo = useMemo(
    () => getPlanInfo(activeBusiness?.subscriptionPlan || 'STARTER'),
    [activeBusiness?.subscriptionPlan]
  );

  return {
    // Auth & profile
    authUser,
    authLoading,
    authBusy,
    authError,
    signInWithGoogle,
    signOut,
    userProfile,
    isPlatformAdmin,
    // Workspaces
    businesses,
    businessesLoaded,
    activeBusiness,
    selectBusiness,
    activeBranch,
    setActiveBranch,
    dateFilter,
    setDateFilter,
    activeTab,
    setActiveTab,
    showOnboarding,
    setShowOnboarding,
    // Domain data
    products,
    stockMovements,
    sales,
    filteredSales,
    expenses,
    filteredExpenses,
    customers,
    suppliers,
    purchaseOrders,
    industryRecords,
    staffMembers,
    auditLogs,
    subscriptionOrders,
    marketplaceListings,
    financialSummary,
    categoryInfo,
    planInfo,
    currentStaffRole,
    notifications,
    // Offline & sync
    isOnline,
    offlineOutbox,
    syncingOutbox,
    syncOutboxNow,
    // POS
    cart,
    addToCart,
    updateCartQty,
    clearCart,
    checkoutCart,
    lastReceiptSale,
    setLastReceiptSale,
    // Banner
    statusBanner,
    notifyBanner,
    // Biashara AI
    aiMessages,
    aiStreaming,
    sendAiPrompt,
    aiBrief,
    aiBriefLoading,
    generateAiBrief,
    // Helpers for subscriptions
    subscribeAction: async (params: {
      plan: SubscriptionPlanInfo;
      billingCycle: 'MONTHLY' | 'ANNUAL';
      mpesaPhone: string;
      manualReceiptCode?: string;
    }) => {
      if (!activeBusiness) return;
      const order = await fs.submitSubscriptionPaymentRequest({
        business: activeBusiness,
        ...params
      });
      notifyBanner(
        `Submitted ${params.plan.title} payment request (${order.status.replace(/_/g, ' ')}).`,
        'success'
      );
    }
  };
}
