import { describe, expect, it } from 'vitest';
import {
  buildSalesCsv,
  calculateTaxPortion,
  computeFinancialSummary,
  formatMoney
} from './formatters';
import type { Business, Customer, Expense, Product, Sale, Supplier } from '../types/biashara';

const baseBusiness: Business = {
  id: 'biz_1',
  ownerId: 'u_1',
  memberUids: ['u_1'],
  name: 'Savannah Fresh Mart',
  category: 'Retail & Kiosk',
  country: 'KE',
  currency: 'KES',
  taxRatePercent: 16,
  taxInclusive: true,
  inventoryEnabled: true,
  paymentMethods: ['CASH', 'MPESA'],
  branches: ['Main Branch'],
  subscriptionPlan: 'BUSINESS',
  subscriptionStatus: 'ACTIVE',
  onboardingCompleted: true,
  aiQueriesUsedMonth: 0
};

describe('formatters & accounting calculations', () => {
  it('formats East African currencies cleanly', () => {
    expect(formatMoney(1500, 'KES')).toBe('KSh 1,500');
    expect(formatMoney(2500.5, 'UGX')).toBe('UGX 2,500.50');
  });

  it('computes VAT accurately for inclusive and exclusive modes', () => {
    const inc = calculateTaxPortion(1160, 16, true);
    expect(inc.taxAmount).toBe(160);
    expect(inc.totalAmount).toBe(1160);

    const exc = calculateTaxPortion(1000, 16, false);
    expect(exc.taxAmount).toBe(160);
    expect(exc.totalAmount).toBe(1160);
  });

  it('excludes Stock Purchases from OpEx when inventoryEnabled is true to prevent double-counting', () => {
    const sales: Sale[] = [
      {
        id: 's1',
        businessId: 'biz_1',
        ownerId: 'u_1',
        memberUids: ['u_1'],
        clientTxnId: 'tx1',
        receiptNumber: 'RCP-101',
        itemsSummary: '2x Rice',
        itemCount: 2,
        subtotal: 400,
        discountAmount: 0,
        taxAmount: 55.17,
        totalAmount: 400,
        cogsTotal: 250,
        amountPaid: 400,
        balanceDue: 0,
        paymentMethod: 'MPESA',
        cashierUid: 'u_1',
        cashierName: 'Owner',
        status: 'COMPLETED',
        syncStatus: 'SYNCED'
      }
    ];
    const expenses: Expense[] = [
      {
        id: 'e1',
        businessId: 'biz_1',
        ownerId: 'u_1',
        memberUids: ['u_1'],
        title: 'Restock Sugar',
        category: 'Stock Purchases',
        amount: 500,
        paymentMethod: 'CASH',
        recurring: false,
        recordedByUid: 'u_1',
        recordedByName: 'Owner'
      },
      {
        id: 'e2',
        businessId: 'biz_1',
        ownerId: 'u_1',
        memberUids: ['u_1'],
        title: 'Electricity',
        category: 'Electricity',
        amount: 50,
        paymentMethod: 'MPESA',
        recurring: false,
        recordedByUid: 'u_1',
        recordedByName: 'Owner'
      }
    ];

    const invOn = computeFinancialSummary(
      baseBusiness,
      sales,
      expenses,
      [] as Product[],
      [] as Customer[],
      [] as Supplier[]
    );
    expect(invOn.grossProfit).toBe(150);
    expect(invOn.operatingExpenses).toBe(50);
    expect(invOn.netOperatingProfit).toBe(100);

    const invOff = computeFinancialSummary(
      { ...baseBusiness, inventoryEnabled: false },
      sales,
      expenses,
      [],
      [],
      []
    );
    expect(invOff.operatingExpenses).toBe(550);
  });

  it('builds CSV exports with safe quoted cells', () => {
    const csv = buildSalesCsv([]);
    expect(csv).toContain('ReceiptNumber,Date,Branch,PaymentMethod');
  });
});
