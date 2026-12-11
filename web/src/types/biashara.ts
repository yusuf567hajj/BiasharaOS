import type { Timestamp } from 'firebase/firestore';

export interface BusinessCategoryInfo {
  id: string;
  displayName: string;
  industryModuleTitle: string;
  defaultItemsLabel: string;
  defaultUnit: string;
}

export const BUSINESS_CATEGORIES: BusinessCategoryInfo[] = [
  {
    id: 'RETAIL_KIOSK',
    displayName: 'Retail & Kiosk',
    industryModuleTitle: 'Quick Shelf & Bundle Deals',
    defaultItemsLabel: 'Products',
    defaultUnit: 'Pcs'
  },
  {
    id: 'SUPERMARKET',
    displayName: 'Supermarket & Wholesale',
    industryModuleTitle: 'Branch Stock & Bulk Tiers',
    defaultItemsLabel: 'SKUs',
    defaultUnit: 'Pcs'
  },
  {
    id: 'RESTAURANT',
    displayName: 'Restaurant & Cafe',
    industryModuleTitle: 'Tables & Kitchen Tickets',
    defaultItemsLabel: 'Menu & Ingredients',
    defaultUnit: 'Plate'
  },
  {
    id: 'HOTEL',
    displayName: 'Hotel & Accommodation',
    industryModuleTitle: 'Rooms & Guest Check-In',
    defaultItemsLabel: 'Rooms & Services',
    defaultUnit: 'Night'
  },
  {
    id: 'SALON',
    displayName: 'Salon & Barbershop',
    industryModuleTitle: 'Bookings & Staff Commissions',
    defaultItemsLabel: 'Services',
    defaultUnit: 'Session'
  },
  {
    id: 'PHARMACY',
    displayName: 'Pharmacy & Chemist',
    industryModuleTitle: 'Batch & Expiry Compliance',
    defaultItemsLabel: 'Medicines & Items',
    defaultUnit: 'Pack'
  },
  {
    id: 'HARDWARE',
    displayName: 'Hardware Store',
    industryModuleTitle: 'Bulk Quotes & Contractor Accounts',
    defaultItemsLabel: 'Materials',
    defaultUnit: 'Unit'
  },
  {
    id: 'AGRICULTURE',
    displayName: 'Agriculture & Produce',
    industryModuleTitle: 'Crop Batches & Harvests',
    defaultItemsLabel: 'Produce',
    defaultUnit: 'Kg'
  },
  {
    id: 'SERVICES',
    displayName: 'Professional Services',
    industryModuleTitle: 'Client Projects & Time Logs',
    defaultItemsLabel: 'Services',
    defaultUnit: 'Hr'
  }
];

export function getCategoryInfo(labelOrId: string): BusinessCategoryInfo {
  const lower = labelOrId.trim().toLowerCase();
  return (
    BUSINESS_CATEGORIES.find(
      (c) => c.displayName.toLowerCase() === lower || c.id.toLowerCase() === lower
    ) ?? BUSINESS_CATEGORIES[0]
  );
}

export interface CountryConfig {
  code: 'KE' | 'UG' | 'TZ' | 'RW';
  displayName: string;
  currency: 'KES' | 'UGX' | 'TZS' | 'RWF';
  defaultTaxPercent: number;
}

export const COUNTRIES: CountryConfig[] = [
  { code: 'KE', displayName: 'Kenya', currency: 'KES', defaultTaxPercent: 16 },
  { code: 'UG', displayName: 'Uganda', currency: 'UGX', defaultTaxPercent: 18 },
  { code: 'TZ', displayName: 'Tanzania', currency: 'TZS', defaultTaxPercent: 18 },
  { code: 'RW', displayName: 'Rwanda', currency: 'RWF', defaultTaxPercent: 18 }
];

export type SubscriptionPlanId = 'STARTER' | 'BASIC' | 'BUSINESS' | 'GROWTH' | 'ENTERPRISE';

export interface SubscriptionPlanInfo {
  id: SubscriptionPlanId;
  title: string;
  monthlyKes: number;
  annualKes: number;
  aiMonthlyLimit: number;
  highlights: string[];
}

export const SUBSCRIPTION_PLANS: SubscriptionPlanInfo[] = [
  {
    id: 'STARTER',
    title: 'Starter',
    monthlyKes: 0,
    annualKes: 0,
    aiMonthlyLimit: 10,
    highlights: ['1 business', 'Basic POS & sales', 'Expense tracking', 'Customer records']
  },
  {
    id: 'BASIC',
    title: 'Basic',
    monthlyKes: 199,
    annualKes: 1990,
    aiMonthlyLimit: 40,
    highlights: ['Full inventory & alerts', 'POS & discounts', 'Customer debts', 'Digital receipts']
  },
  {
    id: 'BUSINESS',
    title: 'Business',
    monthlyKes: 499,
    annualKes: 4990,
    aiMonthlyLimit: 200,
    highlights: ['Biashara AI assistant', 'Suppliers & POs', 'Employee roles', 'P&L + Cash-flow reports']
  },
  {
    id: 'GROWTH',
    title: 'Growth',
    monthlyKes: 999,
    annualKes: 9990,
    aiMonthlyLimit: 1000,
    highlights: ['Multiple branches', 'Stock transfers', 'Advanced permissions', 'Priority support']
  },
  {
    id: 'ENTERPRISE',
    title: 'Enterprise',
    monthlyKes: 4999,
    annualKes: 49990,
    aiMonthlyLimit: 10000,
    highlights: ['Custom workflows', 'Multi-branch consolidation', 'Dedicated onboarding', 'Enterprise SLA']
  }
];

export function getPlanInfo(id: string): SubscriptionPlanInfo {
  return SUBSCRIPTION_PLANS.find((p) => p.id === id.toUpperCase()) ?? SUBSCRIPTION_PLANS[0];
}

export interface StaffRoleInfo {
  id: 'OWNER' | 'ADMIN' | 'MANAGER' | 'CASHIER' | 'ACCOUNTANT' | 'INVENTORY_MANAGER' | 'SALES';
  title: string;
  canRecordSales: boolean;
  canManageStock: boolean;
  canViewFinance: boolean;
  canManageStaff: boolean;
  canManageSubscription: boolean;
}

export const STAFF_ROLES: StaffRoleInfo[] = [
  { id: 'OWNER', title: 'Business Owner', canRecordSales: true, canManageStock: true, canViewFinance: true, canManageStaff: true, canManageSubscription: true },
  { id: 'ADMIN', title: 'Business Admin', canRecordSales: true, canManageStock: true, canViewFinance: true, canManageStaff: true, canManageSubscription: true },
  { id: 'MANAGER', title: 'Manager', canRecordSales: true, canManageStock: true, canViewFinance: true, canManageStaff: true, canManageSubscription: false },
  { id: 'CASHIER', title: 'Cashier', canRecordSales: true, canManageStock: false, canViewFinance: false, canManageStaff: false, canManageSubscription: false },
  { id: 'ACCOUNTANT', title: 'Accountant', canRecordSales: false, canManageStock: false, canViewFinance: true, canManageStaff: false, canManageSubscription: false },
  { id: 'INVENTORY_MANAGER', title: 'Inventory Manager', canRecordSales: false, canManageStock: true, canViewFinance: false, canManageStaff: false, canManageSubscription: false },
  { id: 'SALES', title: 'Sales Employee', canRecordSales: true, canManageStock: false, canViewFinance: false, canManageStaff: false, canManageSubscription: false }
];

export function getRoleInfo(role: string): StaffRoleInfo {
  return STAFF_ROLES.find((r) => r.id === role.toUpperCase()) ?? STAFF_ROLES[3];
}

export type DateRangeFilter = 'TODAY' | 'SEVEN_DAYS' | 'THIRTY_DAYS' | 'ALL';

export const DATE_FILTERS: { id: DateRangeFilter; label: string; daysBack: number | null }[] = [
  { id: 'TODAY', label: 'Today', daysBack: 0 },
  { id: 'SEVEN_DAYS', label: '7 Days', daysBack: 7 },
  { id: 'THIRTY_DAYS', label: '30 Days', daysBack: 30 },
  { id: 'ALL', label: 'All Time', daysBack: null }
];

export const EXPENSE_CATEGORIES = [
  'Rent',
  'Electricity',
  'Water',
  'Transport',
  'Salaries',
  'Internet',
  'Repairs',
  'Marketing',
  'Stock Purchases',
  'Other'
];

export interface UserProfile {
  id: string;
  userId: string;
  fullName: string;
  email: string;
  phone?: string;
  country: string;
  language: string;
  activeBusinessId?: string;
  consentAccepted: boolean;
  deletionRequested: boolean;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface Business {
  id: string;
  ownerId: string;
  memberUids: string[];
  name: string;
  category: string;
  description?: string;
  country: string;
  county?: string;
  town?: string;
  address?: string;
  phone?: string;
  email?: string;
  currency: string;
  taxRatePercent: number;
  taxInclusive: boolean;
  inventoryEnabled: boolean;
  mpesaPaybillOrTill?: string;
  openingHours?: string;
  financialYearStart?: string;
  paymentMethods: string[];
  branches: string[];
  subscriptionPlan: string;
  subscriptionStatus: string;
  onboardingCompleted: boolean;
  aiQueriesUsedMonth: number;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface Product {
  id: string;
  businessId: string;
  ownerId: string;
  memberUids: string[];
  name: string;
  sku: string;
  barcode?: string;
  description?: string;
  category: string;
  brand?: string;
  unit: string;
  buyingPrice: number;
  sellingPrice: number;
  quantity: number;
  minStock: number;
  reorderQty: number;
  supplierName?: string;
  batchNumber?: string;
  expiryDateLabel?: string;
  archived: boolean;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface StockMovement {
  id: string;
  businessId: string;
  ownerId: string;
  memberUids: string[];
  productId: string;
  productName: string;
  movementType: 'OPENING_STOCK' | 'SALE_DEDUCTION' | 'RESTOCK' | 'ADJUSTMENT' | 'RETURN' | 'TRANSFER';
  quantityDelta: number;
  previousQty: number;
  newQty: number;
  reason: string;
  branchName?: string;
  referenceId?: string;
  actorUid: string;
  actorName: string;
  createdAt?: Timestamp | null;
}

export interface Sale {
  id: string;
  businessId: string;
  ownerId: string;
  memberUids: string[];
  clientTxnId: string;
  receiptNumber: string;
  itemsSummary: string;
  itemCount: number;
  subtotal: number;
  discountAmount: number;
  taxAmount: number;
  totalAmount: number;
  cogsTotal: number;
  amountPaid: number;
  balanceDue: number;
  paymentMethod: 'CASH' | 'MPESA' | 'BANK' | 'CREDIT' | 'SPLIT';
  paymentReference?: string;
  customerId?: string;
  customerName?: string;
  branchName?: string;
  cashierUid: string;
  cashierName: string;
  status: 'COMPLETED' | 'CREDIT_PARTIAL' | 'REFUNDED';
  syncStatus: 'SYNCED' | 'PENDING_SYNC' | 'FAILED';
  notes?: string;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface Expense {
  id: string;
  businessId: string;
  ownerId: string;
  memberUids: string[];
  title: string;
  category: string;
  amount: number;
  paymentMethod: string;
  reference?: string;
  branchName?: string;
  recurring: boolean;
  notes?: string;
  recordedByUid: string;
  recordedByName: string;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface Customer {
  id: string;
  businessId: string;
  ownerId: string;
  memberUids: string[];
  name: string;
  phone: string;
  email?: string;
  address?: string;
  segment: 'REGULAR' | 'VIP' | 'WHOLESALE' | 'CREDIT';
  creditLimit: number;
  outstandingBalance: number;
  loyaltyPoints: number;
  totalSpent: number;
  notes?: string;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface Supplier {
  id: string;
  businessId: string;
  ownerId: string;
  memberUids: string[];
  name: string;
  phone: string;
  email?: string;
  category: string;
  productsSummary: string;
  unitPriceHint: number;
  balanceOwed: number;
  rating: number;
  notes?: string;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface PurchaseOrder {
  id: string;
  businessId: string;
  ownerId: string;
  memberUids: string[];
  supplierId: string;
  supplierName: string;
  itemsSummary: string;
  totalCost: number;
  status: 'ORDERED' | 'RECEIVED' | 'PAID';
  branchName?: string;
  invoiceRef?: string;
  notes?: string;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface IndustryRecord {
  id: string;
  businessId: string;
  ownerId: string;
  memberUids: string[];
  moduleType: string;
  title: string;
  subtitle: string;
  status: string;
  amount: number;
  scheduledLabel?: string;
  assigneeName?: string;
  notes?: string;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface StaffMember {
  id: string;
  businessId: string;
  ownerId: string;
  memberUids: string[];
  staffUid: string;
  displayName: string;
  email: string;
  role: string;
  branchName: string;
  active: boolean;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface AuditLog {
  id: string;
  businessId: string;
  ownerId: string;
  memberUids: string[];
  action: string;
  module: string;
  summary: string;
  actorUid: string;
  actorName: string;
  createdAt?: Timestamp | null;
}

export interface SubscriptionOrder {
  id: string;
  businessId: string;
  ownerId: string;
  memberUids: string[];
  planId: string;
  billingCycle: 'MONTHLY' | 'ANNUAL';
  amount: number;
  currency: string;
  mpesaPhone: string;
  checkoutRequestId?: string;
  mpesaReceipt?: string;
  status: 'PENDING_DARAJA_CALLBACK' | 'MANUAL_REVIEW' | 'VERIFIED' | 'FAILED';
  notes?: string;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface MarketplaceListing {
  id: string;
  supplierBusinessId: string;
  ownerId: string;
  supplierName: string;
  productName: string;
  category: string;
  unit: string;
  wholesalePrice: number;
  currency: string;
  minOrderQty: number;
  county: string;
  verified: boolean;
  rating: number;
  createdAt?: Timestamp | null;
  updatedAt?: Timestamp | null;
}

export interface CartItem {
  product: Product;
  qty: number;
}

export interface FinancialSummary {
  grossSales: number;
  cogsTotal: number;
  grossProfit: number;
  operatingExpenses: number;
  netOperatingProfit: number;
  cashAndMpesaReceived: number;
  creditSalesTotal: number;
  outstandingReceivables: number;
  supplierPayables: number;
  stockValuationCost: number;
  stockValuationRetail: number;
  lowStockCount: number;
  totalTransactions: number;
}

export interface AppNotificationItem {
  id: string;
  title: string;
  body: string;
  severity: 'INFO' | 'WARNING' | 'CRITICAL';
  category: string;
}

export interface OfflineQueuedSale {
  clientTxnId: string;
  businessId: string;
  ownerId: string;
  receiptNumber: string;
  itemsSummary: string;
  itemCount: number;
  items: Array<{
    productId: string;
    productName: string;
    qty: number;
    sellingPrice: number;
    buyingPrice: number;
  }>;
  subtotal: number;
  discountAmount: number;
  taxAmount: number;
  totalAmount: number;
  cogsTotal: number;
  amountPaid: number;
  balanceDue: number;
  paymentMethod: Sale['paymentMethod'];
  paymentReference?: string;
  customerId?: string;
  customerName?: string;
  branchName: string;
  cashierUid: string;
  cashierName: string;
  syncState: 'PENDING_SYNC' | 'SYNCED' | 'FAILED';
  errorMessage?: string;
  createdAtEpochMs: number;
}

export interface AiInsightReport {
  headline: string;
  healthStatus: 'GROWING' | 'STEADY' | 'ATTENTION_NEEDED' | 'NEW_WORKSPACE';
  recommendations: string[];
  restockPriority: string[];
}

export interface AiChatMessage {
  id: string;
  isUser: boolean;
  text: string;
}
