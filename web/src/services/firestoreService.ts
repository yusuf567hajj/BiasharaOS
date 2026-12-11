import {
  collection,
  doc,
  getDoc,
  getDocs,
  increment,
  limit,
  onSnapshot,
  query,
  runTransaction,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
  type Unsubscribe
} from 'firebase/firestore';
import { firebaseAuth, firestoreDb } from '../firebase/config';
import type {
  AuditLog,
  Business,
  CartItem,
  Customer,
  Expense,
  IndustryRecord,
  MarketplaceListing,
  OfflineQueuedSale,
  Product,
  PurchaseOrder,
  Sale,
  StaffMember,
  StockMovement,
  SubscriptionOrder,
  SubscriptionPlanInfo,
  Supplier,
  UserProfile
} from '../types/biashara';
import { round2, timestampToMillis } from '../utils/formatters';

function stripUndefined(obj: Record<string, unknown>): Record<string, unknown> {
  const out: Record<string, unknown> = {};
  for (const [key, val] of Object.entries(obj)) {
    if (val !== undefined && val !== null) {
      if (typeof val === 'string' && val.trim() === '' && !['description', 'subtitle', 'notes'].includes(key)) {
        continue;
      }
      out[key] = val;
    }
  }
  return out;
}

function requireUid(): string {
  const uid = firebaseAuth.currentUser?.uid;
  if (!uid) throw new Error('User must be signed in with Google before accessing Firestore.');
  return uid;
}

function actorName(): string {
  const u = firebaseAuth.currentUser;
  return u?.displayName?.trim() || u?.email?.split('@')[0] || 'Owner';
}

function outboxKey(businessId: string): string {
  return `biashara_offline_outbox_${businessId}`;
}

export function loadOfflineOutbox(businessId: string): OfflineQueuedSale[] {
  try {
    const raw = localStorage.getItem(outboxKey(businessId));
    if (!raw) return [];
    const parsed = JSON.parse(raw) as OfflineQueuedSale[];
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function saveOfflineOutbox(businessId: string, items: OfflineQueuedSale[]): void {
  localStorage.setItem(outboxKey(businessId), JSON.stringify(items));
}

export function observeUserProfile(
  uid: string,
  onData: (profile: UserProfile | null) => void,
  onError: (err: Error) => void
): Unsubscribe {
  return onSnapshot(
    doc(firestoreDb, 'user_profiles', uid),
    (snap) => {
      if (!snap.exists()) {
        onData(null);
      } else {
        onData({ id: snap.id, ...(snap.data() as Omit<UserProfile, 'id'>) });
      }
    },
    (err) => onError(err)
  );
}

export async function ensureUserProfile(params: {
  fullName: string;
  email: string;
  country?: string;
  language?: string;
}): Promise<void> {
  const uid = requireUid();
  const ref = doc(firestoreDb, 'user_profiles', uid);
  const snap = await getDoc(ref);
  if (!snap.exists()) {
    await setDoc(
      ref,
      stripUndefined({
        userId: uid,
        fullName: (params.fullName || 'Biashara User').slice(0, 120),
        email: (params.email || 'user@biasharaos.com').slice(0, 180),
        country: params.country || 'KE',
        language: params.language || 'en',
        consentAccepted: true,
        deletionRequested: false,
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );
  }
}

export async function updateUserProfilePreferences(params: {
  fullName: string;
  phone?: string;
  country: string;
  language: string;
  activeBusinessId?: string;
  deletionRequested?: boolean;
}): Promise<void> {
  const uid = requireUid();
  const updates: Record<string, unknown> = {
    fullName: params.fullName.trim().slice(0, 120),
    country: params.country,
    language: params.language,
    updatedAt: serverTimestamp()
  };
  if (params.phone?.trim()) updates.phone = params.phone.trim().slice(0, 30);
  if (params.activeBusinessId?.trim()) updates.activeBusinessId = params.activeBusinessId.trim();
  if (params.deletionRequested !== undefined) updates.deletionRequested = params.deletionRequested;
  await updateDoc(doc(firestoreDb, 'user_profiles', uid), updates);
}

export function observeBusinesses(
  uid: string,
  onData: (list: Business[]) => void,
  onError: (err: Error) => void
): Unsubscribe {
  const q = query(collection(firestoreDb, 'businesses'), where('memberUids', 'array-contains', uid));
  return onSnapshot(
    q,
    (snap) => {
      const list = snap.docs
        .map((d) => ({ id: d.id, ...(d.data() as Omit<Business, 'id'>) }))
        .sort((a, b) => timestampToMillis(b.createdAt) - timestampToMillis(a.createdAt));
      onData(list);
    },
    (err) => onError(err)
  );
}

function observeBusinessSubcollection<T extends { id: string }>(
  businessId: string,
  uid: string,
  subcol: string,
  onData: (list: T[]) => void,
  sortFn?: (a: T, b: T) => number,
  filterFn?: (item: T) => boolean
): Unsubscribe {
  const q = query(
    collection(firestoreDb, 'businesses', businessId, subcol),
    where('memberUids', 'array-contains', uid)
  );
  return onSnapshot(
    q,
    (snap) => {
      let items = snap.docs.map((d) => ({ id: d.id, ...(d.data() as Omit<T, 'id'>) }) as T);
      if (filterFn) items = items.filter(filterFn);
      if (sortFn) items = items.sort(sortFn);
      onData(items);
    },
    (err) => {
      console.warn(`[BiasharaOS] Stream warning (${subcol}):`, err.message);
      onData([]);
    }
  );
}

export const observeProducts = (businessId: string, uid: string, cb: (d: Product[]) => void) =>
  observeBusinessSubcollection<Product>(
    businessId,
    uid,
    'products',
    cb,
    (a, b) => a.name.localeCompare(b.name),
    (p) => !p.archived
  );

export const observeStockMovements = (businessId: string, uid: string, cb: (d: StockMovement[]) => void) =>
  observeBusinessSubcollection<StockMovement>(
    businessId,
    uid,
    'stock_movements',
    cb,
    (a, b) => timestampToMillis(b.createdAt) - timestampToMillis(a.createdAt)
  );

export const observeSales = (businessId: string, uid: string, cb: (d: Sale[]) => void) =>
  observeBusinessSubcollection<Sale>(
    businessId,
    uid,
    'sales',
    cb,
    (a, b) => timestampToMillis(b.createdAt) - timestampToMillis(a.createdAt)
  );

export const observeExpenses = (businessId: string, uid: string, cb: (d: Expense[]) => void) =>
  observeBusinessSubcollection<Expense>(
    businessId,
    uid,
    'expenses',
    cb,
    (a, b) => timestampToMillis(b.createdAt) - timestampToMillis(a.createdAt)
  );

export const observeCustomers = (businessId: string, uid: string, cb: (d: Customer[]) => void) =>
  observeBusinessSubcollection<Customer>(
    businessId,
    uid,
    'customers',
    cb,
    (a, b) => b.outstandingBalance - a.outstandingBalance
  );

export const observeSuppliers = (businessId: string, uid: string, cb: (d: Supplier[]) => void) =>
  observeBusinessSubcollection<Supplier>(
    businessId,
    uid,
    'suppliers',
    cb,
    (a, b) => a.name.localeCompare(b.name)
  );

export const observePurchaseOrders = (businessId: string, uid: string, cb: (d: PurchaseOrder[]) => void) =>
  observeBusinessSubcollection<PurchaseOrder>(
    businessId,
    uid,
    'purchase_orders',
    cb,
    (a, b) => timestampToMillis(b.createdAt) - timestampToMillis(a.createdAt)
  );

export const observeIndustryRecords = (businessId: string, uid: string, cb: (d: IndustryRecord[]) => void) =>
  observeBusinessSubcollection<IndustryRecord>(
    businessId,
    uid,
    'industry_records',
    cb,
    (a, b) => timestampToMillis(b.createdAt) - timestampToMillis(a.createdAt)
  );

export const observeStaffMembers = (businessId: string, uid: string, cb: (d: StaffMember[]) => void) =>
  observeBusinessSubcollection<StaffMember>(businessId, uid, 'staff_members', cb);

export const observeAuditLogs = (businessId: string, uid: string, cb: (d: AuditLog[]) => void) =>
  observeBusinessSubcollection<AuditLog>(
    businessId,
    uid,
    'audit_logs',
    cb,
    (a, b) => timestampToMillis(b.createdAt) - timestampToMillis(a.createdAt)
  );

export const observeSubscriptionOrders = (businessId: string, uid: string, cb: (d: SubscriptionOrder[]) => void) =>
  observeBusinessSubcollection<SubscriptionOrder>(
    businessId,
    uid,
    'subscription_orders',
    cb,
    (a, b) => timestampToMillis(b.createdAt) - timestampToMillis(a.createdAt)
  );

export function observeMarketplaceListings(cb: (d: MarketplaceListing[]) => void): Unsubscribe {
  return onSnapshot(
    collection(firestoreDb, 'marketplace_listings'),
    (snap) => {
      const list = snap.docs
        .map((d) => ({ id: d.id, ...(d.data() as Omit<MarketplaceListing, 'id'>) }))
        .sort((a, b) => timestampToMillis(b.createdAt) - timestampToMillis(a.createdAt));
      cb(list);
    },
    () => cb([])
  );
}

async function logAudit(
  businessId: string,
  ownerId: string,
  memberUids: string[],
  action: string,
  module: string,
  summary: string
): Promise<void> {
  const uid = firebaseAuth.currentUser?.uid;
  if (!uid) return;
  const ref = doc(collection(firestoreDb, 'businesses', businessId, 'audit_logs'));
  await setDoc(ref, {
    businessId,
    ownerId,
    memberUids: memberUids.length ? memberUids : [ownerId],
    action: action.slice(0, 80),
    module: module.slice(0, 60),
    summary: summary.slice(0, 320),
    actorUid: uid,
    actorName: actorName().slice(0, 120),
    createdAt: serverTimestamp()
  });
}

export async function createBusinessWithOnboarding(
  input: Omit<Business, 'id' | 'ownerId' | 'memberUids' | 'subscriptionPlan' | 'subscriptionStatus' | 'aiQueriesUsedMonth'>,
  openingProduct?: Omit<Product, 'id' | 'businessId' | 'ownerId' | 'memberUids' | 'archived'> | null
): Promise<string> {
  const uid = requireUid();
  if (!input.name.trim()) throw new Error('Business name is required');
  const bizRef = doc(collection(firestoreDb, 'businesses'));
  const bizId = bizRef.id;
  const memberUids = [uid];

  await setDoc(
    bizRef,
    stripUndefined({
      ownerId: uid,
      memberUids,
      name: input.name.trim().slice(0, 120),
      category: input.category.slice(0, 60),
      description: input.description?.slice(0, 400),
      country: input.country,
      county: input.county?.slice(0, 80),
      town: input.town?.slice(0, 80),
      phone: input.phone?.slice(0, 30),
      currency: input.currency,
      taxRatePercent: Math.min(50, Math.max(0, input.taxRatePercent)),
      taxInclusive: input.taxInclusive,
      inventoryEnabled: input.inventoryEnabled,
      mpesaPaybillOrTill: input.mpesaPaybillOrTill?.slice(0, 40),
      paymentMethods: input.paymentMethods.length ? input.paymentMethods : ['CASH', 'MPESA'],
      branches: input.branches.length ? input.branches : ['Main Branch'],
      subscriptionPlan: 'STARTER',
      subscriptionStatus: 'ACTIVE',
      onboardingCompleted: true,
      aiQueriesUsedMonth: 0,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  await setDoc(doc(collection(firestoreDb, 'businesses', bizId, 'staff_members')), {
    businessId: bizId,
    ownerId: uid,
    memberUids,
    staffUid: uid,
    displayName: actorName().slice(0, 120),
    email: (firebaseAuth.currentUser?.email || 'owner@biasharaos.com').slice(0, 160),
    role: 'OWNER',
    branchName: input.branches[0] || 'Main Branch',
    active: true,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });

  if (openingProduct && openingProduct.name.trim()) {
    await addProduct(bizId, uid, memberUids, {
      ...openingProduct,
      archived: false
    });
  }

  await updateDoc(doc(firestoreDb, 'user_profiles', uid), {
    activeBusinessId: bizId,
    updatedAt: serverTimestamp()
  });

  await logAudit(
    bizId,
    uid,
    memberUids,
    'BUSINESS_CREATED',
    'ONBOARDING',
    `Onboarded ${input.name} (${input.category}, ${input.currency})`
  );

  return bizId;
}

export async function addProduct(
  businessId: string,
  ownerId: string,
  memberUids: string[],
  product: Omit<Product, 'id' | 'businessId' | 'ownerId' | 'memberUids'>
): Promise<string> {
  const uid = requireUid();
  if (!product.name.trim()) throw new Error('Product name is required');
  const members = memberUids.length ? memberUids : [ownerId];
  const prodRef = doc(collection(firestoreDb, 'businesses', businessId, 'products'));
  const qty = Math.max(0, product.quantity);

  await setDoc(
    prodRef,
    stripUndefined({
      businessId,
      ownerId,
      memberUids: members,
      name: product.name.trim().slice(0, 140),
      sku: (product.sku || `SKU-${Date.now() % 100000}`).slice(0, 64),
      barcode: product.barcode?.slice(0, 80),
      category: (product.category || 'General').slice(0, 80),
      unit: (product.unit || 'Pcs').slice(0, 30),
      buyingPrice: Math.max(0, product.buyingPrice),
      sellingPrice: Math.max(0, product.sellingPrice),
      quantity: qty,
      minStock: Math.max(0, product.minStock),
      reorderQty: Math.max(0, product.reorderQty),
      supplierName: product.supplierName?.slice(0, 120),
      batchNumber: product.batchNumber?.slice(0, 60),
      expiryDateLabel: product.expiryDateLabel?.slice(0, 40),
      archived: false,
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  if (qty > 0) {
    await setDoc(doc(collection(firestoreDb, 'businesses', businessId, 'stock_movements')), {
      businessId,
      ownerId,
      memberUids: members,
      productId: prodRef.id,
      productName: product.name.trim().slice(0, 140),
      movementType: 'OPENING_STOCK',
      quantityDelta: qty,
      previousQty: 0,
      newQty: qty,
      reason: 'Initial product stock',
      actorUid: uid,
      actorName: actorName().slice(0, 120),
      createdAt: serverTimestamp()
    });
  }

  await logAudit(businessId, ownerId, members, 'PRODUCT_CREATED', 'INVENTORY', `Added ${product.name} (${qty} ${product.unit})`);
  return prodRef.id;
}

export async function adjustStockTraceably(
  businessId: string,
  product: Product,
  delta: number,
  movementType: StockMovement['movementType'],
  reason: string,
  branchName?: string
): Promise<void> {
  const uid = requireUid();
  if (!reason.trim()) throw new Error('Audit reason is required for stock changes.');
  if (delta === 0) throw new Error('Adjustment quantity cannot be zero.');
  const prodRef = doc(firestoreDb, 'businesses', businessId, 'products', product.id);
  const movRef = doc(collection(firestoreDb, 'businesses', businessId, 'stock_movements'));

  await runTransaction(firestoreDb, async (txn) => {
    const snap = await txn.get(prodRef);
    const prevQty = Number(snap.data()?.quantity ?? 0);
    const newQty = Math.max(0, prevQty + delta);

    txn.update(prodRef, {
      quantity: newQty,
      updatedAt: serverTimestamp()
    });

    txn.set(
      movRef,
      stripUndefined({
        businessId,
        ownerId: product.ownerId,
        memberUids: product.memberUids,
        productId: product.id,
        productName: product.name.slice(0, 140),
        movementType,
        quantityDelta: delta,
        previousQty: Math.max(0, prevQty),
        newQty,
        reason: reason.trim().slice(0, 200),
        branchName: branchName?.slice(0, 80),
        actorUid: uid,
        actorName: actorName().slice(0, 120),
        createdAt: serverTimestamp()
      })
    );
  });

  await logAudit(businessId, product.ownerId, product.memberUids, `STOCK_${movementType}`, 'INVENTORY', `${product.name}: ${delta} (${reason.trim()})`);
}

export async function archiveProduct(businessId: string, product: Product): Promise<void> {
  requireUid();
  await updateDoc(doc(firestoreDb, 'businesses', businessId, 'products', product.id), {
    archived: true,
    updatedAt: serverTimestamp()
  });
}

export async function recordPosSale(params: {
  business: Business;
  cartItems: CartItem[];
  subtotal: number;
  discountAmount: number;
  taxAmount: number;
  totalAmount: number;
  cogsTotal: number;
  amountPaid: number;
  paymentMethod: Sale['paymentMethod'];
  paymentReference?: string;
  customer?: Customer | null;
  branchName: string;
  clientTxnId?: string;
  receiptNumber?: string;
}): Promise<Sale> {
  const uid = requireUid();
  const { business, cartItems, customer } = params;
  if (cartItems.length === 0) throw new Error('Cart cannot be empty');

  const clientTxnId = params.clientTxnId || crypto.randomUUID();
  const receiptNumber = params.receiptNumber || `RCP-${Date.now() % 1_000_000}`;
  const salesCol = collection(firestoreDb, 'businesses', business.id, 'sales');

  // Idempotency check matching Android
  const dupSnap = await getDocs(
    query(salesCol, where('memberUids', 'array-contains', uid), where('clientTxnId', '==', clientTxnId), limit(1))
  );
  if (!dupSnap.empty) {
    const d = dupSnap.docs[0];
    return { id: d.id, ...(d.data() as Omit<Sale, 'id'>) };
  }

  const itemsSummary = cartItems
    .map((item) => `${Number.isInteger(item.qty) ? item.qty : item.qty.toFixed(2)}x ${item.product.name}`)
    .join(', ')
    .slice(0, 580);
  const itemCount = cartItems.reduce((acc, i) => acc + Math.max(1, Math.round(i.qty)), 0);
  const balanceDue = Math.max(0, round2(params.totalAmount - params.amountPaid));
  const status: Sale['status'] = balanceDue > 0.01 ? 'CREDIT_PARTIAL' : 'COMPLETED';
  const cashier = actorName();
  const newSaleRef = doc(salesCol);

  await runTransaction(firestoreDb, async (txn) => {
    // 1. ALL READS FIRST
    const productReads = business.inventoryEnabled
      ? await Promise.all(
          cartItems
            .filter((i) => i.product.id)
            .map(async (item) => ({
              item,
              snap: await txn.get(doc(firestoreDb, 'businesses', business.id, 'products', item.product.id))
            }))
        )
      : [];

    const customerSnap = customer?.id
      ? await txn.get(doc(firestoreDb, 'businesses', business.id, 'customers', customer.id))
      : null;

    // 2. ALL WRITES AFTER READS
    txn.set(
      newSaleRef,
      stripUndefined({
        businessId: business.id,
        ownerId: business.ownerId,
        memberUids: business.memberUids,
        clientTxnId,
        receiptNumber: receiptNumber.slice(0, 64),
        itemsSummary,
        itemCount,
        subtotal: Math.max(0, params.subtotal),
        discountAmount: Math.max(0, params.discountAmount),
        taxAmount: Math.max(0, params.taxAmount),
        totalAmount: Math.max(0, params.totalAmount),
        cogsTotal: Math.max(0, params.cogsTotal),
        amountPaid: Math.max(0, params.amountPaid),
        balanceDue,
        paymentMethod: params.paymentMethod,
        paymentReference: params.paymentReference?.slice(0, 80),
        customerId: customer?.id,
        customerName: customer?.name?.slice(0, 120),
        branchName: params.branchName.slice(0, 80),
        cashierUid: uid,
        cashierName: cashier.slice(0, 120),
        status,
        syncStatus: 'SYNCED',
        createdAt: serverTimestamp(),
        updatedAt: serverTimestamp()
      })
    );

    for (const { item, snap } of productReads) {
      if (snap.exists()) {
        const prevQty = Number(snap.data()?.quantity ?? 0);
        const newQty = Math.max(0, prevQty - item.qty);
        txn.update(snap.ref, {
          quantity: newQty,
          updatedAt: serverTimestamp()
        });
        txn.set(
          doc(collection(firestoreDb, 'businesses', business.id, 'stock_movements')),
          stripUndefined({
            businessId: business.id,
            ownerId: business.ownerId,
            memberUids: business.memberUids,
            productId: item.product.id,
            productName: item.product.name.slice(0, 140),
            movementType: 'SALE_DEDUCTION',
            quantityDelta: -item.qty,
            previousQty: Math.max(0, prevQty),
            newQty,
            reason: `POS Sale ${receiptNumber}`,
            branchName: params.branchName.slice(0, 80),
            referenceId: newSaleRef.id,
            actorUid: uid,
            actorName: cashier.slice(0, 120),
            createdAt: serverTimestamp()
          })
        );
      }
    }

    if (customerSnap && customerSnap.exists()) {
      const data = customerSnap.data();
      const prevBal = Number(data?.outstandingBalance ?? 0);
      const prevSpent = Number(data?.totalSpent ?? 0);
      const prevPts = Number(data?.loyaltyPoints ?? 0);
      const earned = Math.max(0, Math.floor(params.amountPaid / 100));
      txn.update(customerSnap.ref, {
        outstandingBalance: prevBal + balanceDue,
        totalSpent: prevSpent + params.totalAmount,
        loyaltyPoints: prevPts + earned,
        updatedAt: serverTimestamp()
      });
    }

    txn.set(doc(collection(firestoreDb, 'businesses', business.id, 'audit_logs')), {
      businessId: business.id,
      ownerId: business.ownerId,
      memberUids: business.memberUids,
      action: 'POS_SALE',
      module: 'POS',
      summary: `${receiptNumber} • ${params.paymentMethod} • Total ${params.totalAmount} (Paid ${params.amountPaid})`.slice(0, 320),
      actorUid: uid,
      actorName: cashier.slice(0, 120),
      createdAt: serverTimestamp()
    });
  });

  return {
    id: newSaleRef.id,
    businessId: business.id,
    ownerId: business.ownerId,
    memberUids: business.memberUids,
    clientTxnId,
    receiptNumber,
    itemsSummary,
    itemCount,
    subtotal: params.subtotal,
    discountAmount: params.discountAmount,
    taxAmount: params.taxAmount,
    totalAmount: params.totalAmount,
    cogsTotal: params.cogsTotal,
    amountPaid: params.amountPaid,
    balanceDue,
    paymentMethod: params.paymentMethod,
    paymentReference: params.paymentReference,
    customerId: customer?.id,
    customerName: customer?.name,
    branchName: params.branchName,
    cashierUid: uid,
    cashierName: cashier,
    status,
    syncStatus: 'SYNCED'
  };
}

export function queueSaleOffline(params: {
  business: Business;
  cartItems: CartItem[];
  subtotal: number;
  discountAmount: number;
  taxAmount: number;
  totalAmount: number;
  cogsTotal: number;
  amountPaid: number;
  paymentMethod: Sale['paymentMethod'];
  paymentReference?: string;
  customer?: Customer | null;
  branchName: string;
}): OfflineQueuedSale {
  const uid = requireUid();
  const clientTxnId = crypto.randomUUID();
  const receiptNumber = `OFF-${Date.now() % 1_000_000}`;
  const itemsSummary = params.cartItems
    .map((item) => `${Number.isInteger(item.qty) ? item.qty : item.qty.toFixed(2)}x ${item.product.name}`)
    .join(', ')
    .slice(0, 580);
  const entry: OfflineQueuedSale = {
    clientTxnId,
    businessId: params.business.id,
    ownerId: params.business.ownerId,
    receiptNumber,
    itemsSummary,
    itemCount: params.cartItems.reduce((acc, i) => acc + Math.max(1, Math.round(i.qty)), 0),
    items: params.cartItems.map((i) => ({
      productId: i.product.id,
      productName: i.product.name,
      qty: i.qty,
      sellingPrice: i.product.sellingPrice,
      buyingPrice: i.product.buyingPrice
    })),
    subtotal: params.subtotal,
    discountAmount: params.discountAmount,
    taxAmount: params.taxAmount,
    totalAmount: params.totalAmount,
    cogsTotal: params.cogsTotal,
    amountPaid: params.amountPaid,
    balanceDue: Math.max(0, round2(params.totalAmount - params.amountPaid)),
    paymentMethod: params.paymentMethod,
    paymentReference: params.paymentReference,
    customerId: params.customer?.id,
    customerName: params.customer?.name,
    branchName: params.branchName,
    cashierUid: uid,
    cashierName: actorName(),
    syncState: 'PENDING_SYNC',
    createdAtEpochMs: Date.now()
  };
  const current = loadOfflineOutbox(params.business.id);
  saveOfflineOutbox(params.business.id, [entry, ...current]);
  return entry;
}

export async function syncOfflineSales(
  business: Business,
  products: Product[],
  customers: Customer[]
): Promise<number> {
  const list = loadOfflineOutbox(business.id);
  const pending = list.filter((i) => i.syncState !== 'SYNCED');
  if (pending.length === 0) return 0;

  let syncedCount = 0;
  const updated = [...list];

  for (const item of pending) {
    const idx = updated.findIndex((x) => x.clientTxnId === item.clientTxnId);
    try {
      const cartItems: CartItem[] = item.items.map((it) => {
        const prod = products.find((p) => p.id === it.productId) ?? {
          id: it.productId,
          businessId: business.id,
          ownerId: business.ownerId,
          memberUids: business.memberUids,
          name: it.productName,
          sku: 'OFF',
          category: business.category,
          unit: 'Unit',
          buyingPrice: it.buyingPrice,
          sellingPrice: it.sellingPrice,
          quantity: 0,
          minStock: 0,
          reorderQty: 0,
          archived: false
        };
        return { product: prod, qty: it.qty };
      });
      const customer = item.customerId ? customers.find((c) => c.id === item.customerId) ?? null : null;
      await recordPosSale({
        business,
        cartItems,
        subtotal: item.subtotal,
        discountAmount: item.discountAmount,
        taxAmount: item.taxAmount,
        totalAmount: item.totalAmount,
        cogsTotal: item.cogsTotal,
        amountPaid: item.amountPaid,
        paymentMethod: item.paymentMethod,
        paymentReference: item.paymentReference,
        customer,
        branchName: item.branchName,
        clientTxnId: item.clientTxnId,
        receiptNumber: item.receiptNumber
      });
      if (idx >= 0) updated[idx] = { ...item, syncState: 'SYNCED', errorMessage: undefined };
      syncedCount++;
    } catch (err) {
      if (idx >= 0) {
        updated[idx] = {
          ...item,
          syncState: 'FAILED',
          errorMessage: err instanceof Error ? err.message : 'Sync failed'
        };
      }
    }
  }

  saveOfflineOutbox(business.id, updated);
  return syncedCount;
}

export async function refundSale(business: Business, sale: Sale): Promise<void> {
  requireUid();
  if (sale.status === 'REFUNDED') throw new Error('Sale already refunded');
  await updateDoc(doc(firestoreDb, 'businesses', business.id, 'sales', sale.id), {
    status: 'REFUNDED',
    updatedAt: serverTimestamp()
  });
  await logAudit(business.id, business.ownerId, business.memberUids, 'SALE_REFUNDED', 'POS', `Refunded ${sale.receiptNumber} (${sale.totalAmount})`);
}

export async function addExpense(
  business: Business,
  input: Omit<Expense, 'id' | 'businessId' | 'ownerId' | 'memberUids' | 'recordedByUid' | 'recordedByName'>
): Promise<void> {
  const uid = requireUid();
  if (!input.title.trim() || input.amount <= 0) throw new Error('Title and positive amount required.');
  await setDoc(
    doc(collection(firestoreDb, 'businesses', business.id, 'expenses')),
    stripUndefined({
      businessId: business.id,
      ownerId: business.ownerId,
      memberUids: business.memberUids,
      title: input.title.trim().slice(0, 140),
      category: input.category.slice(0, 60),
      amount: Math.max(0.01, input.amount),
      paymentMethod: input.paymentMethod.slice(0, 40),
      reference: input.reference?.slice(0, 80),
      branchName: input.branchName?.slice(0, 80),
      recurring: input.recurring,
      notes: input.notes?.slice(0, 300),
      recordedByUid: uid,
      recordedByName: actorName().slice(0, 120),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  await logAudit(business.id, business.ownerId, business.memberUids, 'EXPENSE_RECORDED', 'FINANCE', `${input.category}: ${input.title} (${input.amount})`);
}

export async function addCustomer(
  business: Business,
  input: Omit<Customer, 'id' | 'businessId' | 'ownerId' | 'memberUids' | 'loyaltyPoints' | 'totalSpent'>
): Promise<void> {
  requireUid();
  if (!input.name.trim() || input.phone.trim().length < 3) throw new Error('Customer name and phone required');
  await setDoc(
    doc(collection(firestoreDb, 'businesses', business.id, 'customers')),
    stripUndefined({
      businessId: business.id,
      ownerId: business.ownerId,
      memberUids: business.memberUids,
      name: input.name.trim().slice(0, 120),
      phone: input.phone.trim().slice(0, 30),
      email: input.email?.slice(0, 160),
      address: input.address?.slice(0, 200),
      segment: input.segment,
      creditLimit: Math.max(0, input.creditLimit),
      outstandingBalance: Math.max(0, input.outstandingBalance),
      loyaltyPoints: 0,
      totalSpent: 0,
      notes: input.notes?.slice(0, 300),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
}

export async function recordCustomerDebtPayment(
  business: Business,
  customer: Customer,
  paymentAmount: number,
  method: string
): Promise<void> {
  requireUid();
  if (paymentAmount <= 0) throw new Error('Payment amount must be positive');
  const newBal = Math.max(0, customer.outstandingBalance - paymentAmount);
  await updateDoc(doc(firestoreDb, 'businesses', business.id, 'customers', customer.id), {
    outstandingBalance: newBal,
    updatedAt: serverTimestamp()
  });
  await logAudit(
    business.id,
    business.ownerId,
    business.memberUids,
    'DEBT_REPAYMENT',
    'CRM',
    `${customer.name} paid ${paymentAmount} via ${method} (New bal: ${newBal})`
  );
}

export async function addSupplier(
  business: Business,
  input: Omit<Supplier, 'id' | 'businessId' | 'ownerId' | 'memberUids'>
): Promise<void> {
  requireUid();
  if (!input.name.trim() || input.phone.trim().length < 3) throw new Error('Supplier name & phone required');
  await setDoc(
    doc(collection(firestoreDb, 'businesses', business.id, 'suppliers')),
    stripUndefined({
      businessId: business.id,
      ownerId: business.ownerId,
      memberUids: business.memberUids,
      name: input.name.trim().slice(0, 120),
      phone: input.phone.trim().slice(0, 30),
      email: input.email?.slice(0, 160),
      category: input.category.slice(0, 80),
      productsSummary: input.productsSummary.slice(0, 300),
      unitPriceHint: Math.max(0, input.unitPriceHint),
      balanceOwed: Math.max(0, input.balanceOwed),
      rating: Math.min(5, Math.max(0, input.rating)),
      notes: input.notes?.slice(0, 300),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
}

export async function createPurchaseOrder(
  business: Business,
  input: Omit<PurchaseOrder, 'id' | 'businessId' | 'ownerId' | 'memberUids' | 'status'>
): Promise<void> {
  requireUid();
  if (!input.itemsSummary.trim() || input.totalCost <= 0) throw new Error('Items and positive cost required');
  await setDoc(
    doc(collection(firestoreDb, 'businesses', business.id, 'purchase_orders')),
    stripUndefined({
      businessId: business.id,
      ownerId: business.ownerId,
      memberUids: business.memberUids,
      supplierId: input.supplierId,
      supplierName: input.supplierName.slice(0, 120),
      itemsSummary: input.itemsSummary.slice(0, 400),
      totalCost: Math.max(0.01, input.totalCost),
      status: 'ORDERED',
      branchName: input.branchName?.slice(0, 80),
      invoiceRef: input.invoiceRef?.slice(0, 80),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
  await logAudit(business.id, business.ownerId, business.memberUids, 'PO_CREATED', 'SUPPLIERS', `PO to ${input.supplierName}: ${input.totalCost}`);
}

export async function advancePurchaseOrderStatus(
  business: Business,
  po: PurchaseOrder,
  newStatus: PurchaseOrder['status']
): Promise<void> {
  requireUid();
  if (po.status === 'PAID') throw new Error('Paid PO cannot be modified');
  await updateDoc(doc(firestoreDb, 'businesses', business.id, 'purchase_orders', po.id), {
    status: newStatus,
    updatedAt: serverTimestamp()
  });
  await logAudit(business.id, business.ownerId, business.memberUids, `PO_${newStatus}`, 'SUPPLIERS', `PO ${po.supplierName} -> ${newStatus}`);
}

export async function addIndustryRecord(
  business: Business,
  input: Omit<IndustryRecord, 'id' | 'businessId' | 'ownerId' | 'memberUids'>
): Promise<void> {
  requireUid();
  if (!input.title.trim()) throw new Error('Title is required');
  await setDoc(
    doc(collection(firestoreDb, 'businesses', business.id, 'industry_records')),
    stripUndefined({
      businessId: business.id,
      ownerId: business.ownerId,
      memberUids: business.memberUids,
      moduleType: input.moduleType.slice(0, 60),
      title: input.title.trim().slice(0, 140),
      subtitle: input.subtitle.slice(0, 240),
      status: input.status.slice(0, 40),
      amount: Math.max(0, input.amount),
      scheduledLabel: input.scheduledLabel?.slice(0, 80),
      assigneeName: input.assigneeName?.slice(0, 100),
      notes: input.notes?.slice(0, 300),
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );
}

export async function updateIndustryRecordStatus(
  business: Business,
  recordId: string,
  newStatus: string
): Promise<void> {
  requireUid();
  await updateDoc(doc(firestoreDb, 'businesses', business.id, 'industry_records', recordId), {
    status: newStatus,
    updatedAt: serverTimestamp()
  });
}

export async function addStaffMember(
  business: Business,
  member: Pick<StaffMember, 'displayName' | 'email' | 'role' | 'branchName'>
): Promise<void> {
  requireUid();
  if (!member.displayName.trim() || !member.email.includes('@')) throw new Error('Valid name and email required');
  await setDoc(doc(collection(firestoreDb, 'businesses', business.id, 'staff_members')), {
    businessId: business.id,
    ownerId: business.ownerId,
    memberUids: business.memberUids,
    staffUid: `pending_${crypto.randomUUID().slice(0, 8)}`,
    displayName: member.displayName.trim().slice(0, 120),
    email: member.email.trim().slice(0, 160),
    role: member.role,
    branchName: member.branchName.slice(0, 80),
    active: true,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
  await logAudit(business.id, business.ownerId, business.memberUids, 'STAFF_ADDED', 'ACCESS', `Added ${member.displayName} as ${member.role}`);
}

export async function addBranchToBusiness(business: Business, branchName: string): Promise<void> {
  requireUid();
  const trimmed = branchName.trim();
  if (!trimmed || trimmed.length > 60) throw new Error('Invalid branch name');
  const branches = Array.from(new Set([...business.branches, trimmed])).slice(0, 20);
  await updateDoc(doc(firestoreDb, 'businesses', business.id), {
    branches,
    updatedAt: serverTimestamp()
  });
  await logAudit(business.id, business.ownerId, business.memberUids, 'BRANCH_ADDED', 'SETTINGS', `Added branch ${trimmed}`);
}

export async function updateBusinessSettings(params: {
  business: Business;
  name: string;
  taxRatePercent: number;
  taxInclusive: boolean;
  mpesaPaybillOrTill?: string;
  inventoryEnabled: boolean;
}): Promise<void> {
  requireUid();
  if (!params.name.trim()) throw new Error('Business name required');
  const updates: Record<string, unknown> = {
    name: params.name.trim().slice(0, 120),
    taxRatePercent: Math.min(50, Math.max(0, params.taxRatePercent)),
    taxInclusive: params.taxInclusive,
    inventoryEnabled: params.inventoryEnabled,
    updatedAt: serverTimestamp()
  };
  if (params.mpesaPaybillOrTill?.trim()) {
    updates.mpesaPaybillOrTill = params.mpesaPaybillOrTill.trim().slice(0, 40);
  }
  await updateDoc(doc(firestoreDb, 'businesses', params.business.id), updates);
}

export async function submitSubscriptionPaymentRequest(params: {
  business: Business;
  plan: SubscriptionPlanInfo;
  billingCycle: 'MONTHLY' | 'ANNUAL';
  mpesaPhone: string;
  manualReceiptCode?: string;
}): Promise<SubscriptionOrder> {
  requireUid();
  const phone = params.mpesaPhone.trim();
  if (phone.length < 9) throw new Error('Enter a valid M-PESA phone number (e.g. 2547...)');
  const amount = params.billingCycle === 'ANNUAL' ? params.plan.annualKes : params.plan.monthlyKes;
  const code = params.manualReceiptCode?.trim();
  const status: SubscriptionOrder['status'] = code ? 'MANUAL_REVIEW' : 'PENDING_DARAJA_CALLBACK';
  const ref = doc(collection(firestoreDb, 'businesses', params.business.id, 'subscription_orders'));
  const checkoutRequestId = `ws_CO_${Date.now()}`;

  await setDoc(
    ref,
    stripUndefined({
      businessId: params.business.id,
      ownerId: params.business.ownerId,
      memberUids: params.business.memberUids,
      planId: params.plan.id,
      billingCycle: params.billingCycle,
      amount,
      currency: 'KES',
      mpesaPhone: phone.slice(0, 20),
      checkoutRequestId,
      mpesaReceipt: code?.slice(0, 60),
      status,
      notes:
        status === 'PENDING_DARAJA_CALLBACK'
          ? 'Awaiting Safaricom Daraja STK callback verification on backend.'
          : 'Submitted M-PESA reference for admin reconciliation.',
      createdAt: serverTimestamp(),
      updatedAt: serverTimestamp()
    })
  );

  await logAudit(
    params.business.id,
    params.business.ownerId,
    params.business.memberUids,
    'SUBSCRIPTION_REQUESTED',
    'BILLING',
    `${params.plan.title} (${params.billingCycle}) • KSh ${amount} • ${status}`
  );

  return {
    id: ref.id,
    businessId: params.business.id,
    ownerId: params.business.ownerId,
    memberUids: params.business.memberUids,
    planId: params.plan.id,
    billingCycle: params.billingCycle,
    amount,
    currency: 'KES',
    mpesaPhone: phone,
    checkoutRequestId,
    mpesaReceipt: code,
    status
  };
}

export async function adminVerifySubscriptionOrder(
  businessId: string,
  order: SubscriptionOrder,
  mpesaReceipt: string
): Promise<void> {
  requireUid();
  if (!mpesaReceipt.trim()) throw new Error('M-PESA receipt code required');
  await updateDoc(doc(firestoreDb, 'businesses', businessId, 'subscription_orders', order.id), {
    status: 'VERIFIED',
    mpesaReceipt: mpesaReceipt.trim(),
    notes: 'Verified & reconciled by Platform Admin',
    updatedAt: serverTimestamp()
  });
  await updateDoc(doc(firestoreDb, 'businesses', businessId), {
    subscriptionPlan: order.planId,
    subscriptionStatus: 'ACTIVE',
    updatedAt: serverTimestamp()
  });
}

export async function publishMarketplaceListing(params: {
  business: Business;
  productName: string;
  category: string;
  unit: string;
  wholesalePrice: number;
  minOrderQty: number;
}): Promise<void> {
  const uid = requireUid();
  if (!params.productName.trim() || params.wholesalePrice <= 0) {
    throw new Error('Product name and positive wholesale price required');
  }
  await setDoc(doc(collection(firestoreDb, 'marketplace_listings')), {
    supplierBusinessId: params.business.id,
    ownerId: uid,
    supplierName: params.business.name.slice(0, 120),
    productName: params.productName.trim().slice(0, 140),
    category: (params.category || 'Wholesale').slice(0, 80),
    unit: (params.unit || 'Unit').slice(0, 30),
    wholesalePrice: Math.max(0.01, params.wholesalePrice),
    currency: params.business.currency,
    minOrderQty: Math.max(1, params.minOrderQty),
    county: (params.business.county || 'Nairobi').slice(0, 80),
    verified: false,
    rating: 4.6,
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp()
  });
}

export async function adminVerifyMarketplaceListing(listingId: string): Promise<void> {
  requireUid();
  await updateDoc(doc(firestoreDb, 'marketplace_listings', listingId), {
    verified: true,
    updatedAt: serverTimestamp()
  });
}

export async function incrementAiUsage(businessId: string): Promise<void> {
  if (!businessId) return;
  await updateDoc(doc(firestoreDb, 'businesses', businessId), {
    aiQueriesUsedMonth: increment(1),
    updatedAt: serverTimestamp()
  });
}
