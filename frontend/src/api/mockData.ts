/**
 * Demo-mode mock data — mirrors exact backend DTO shapes (not frontend types).
 * Account, KYC, Audit mocks match the Java record/DTO field names so that
 * the mapping functions in each api file exercise the same code path as production.
 */

export const MOCK_LOGIN_RESPONSE: import('../types').LoginResponse = {
  token: 'eyJhbGciOiJIUzI1NiJ9.demo.pulsepay',
  tokenType: 'Bearer',
  expiresIn: 86400,
  customerId: 'CUST-001',
  firstName: 'Ravi',
  lastName: 'Kumar',
  email: 'ravi.kumar@gmail.com',
  roles: ['ROLE_CUSTOMER', 'ROLE_ADMIN'],
};

export const MOCK_REGISTER_RESPONSE: import('../types').RegisterResponse = {
  customerId: 'CUST-001',
  message: 'Registration successful. Please verify your phone number.',
  success: true,
};

// Backend-shaped AccountResponse (flat — no nested customer object)
const ACCOUNTS = [
  {
    accountId: 'PP-SAV-4821',
    accountNumber: 'PPSA00004821',
    customerId: 'CUST-001',
    customerName: 'Ravi Kumar',
    customerEmail: 'ravi.kumar@gmail.com',
    accountType: 'SAVINGS',
    accountStatus: 'ACTIVE',
    balance: 185240.50,
    currency: 'INR',
    interestRate: 4.5,
    overdraftLimit: 0,
    createdAt: '2025-12-09T09:14:33',
    updatedAt: '2025-12-09T11:00:00',
  },
  {
    accountId: 'PP-CUR-7392',
    accountNumber: 'PPCU00007392',
    customerId: 'CUST-001',
    customerName: 'Ravi Kumar',
    customerEmail: 'ravi.kumar@gmail.com',
    accountType: 'CURRENT',
    accountStatus: 'ACTIVE',
    balance: 60650.00,
    currency: 'INR',
    interestRate: 2.0,
    overdraftLimit: 50000,
    createdAt: '2025-12-08T10:00:00',
    updatedAt: '2025-12-09T10:30:00',
  },
];

// Backend-shaped KycStatusResponse (kycStatus enum, createdAt, no riskLevel/verificationSteps)
const KYC_STATUS = {
  kycId: 'KYC-001',
  accountId: 'PP-SAV-4821',
  customerId: 'CUST-001',
  kycStatus: 'VERIFICATION_IN_PROGRESS',
  riskScore: 25,
  rejectionReason: null,
  createdAt: '2025-12-09T09:02:11',
  updatedAt: '2025-12-09T09:30:00',
};

// Backend-shaped AuditLogPageResponse (content[], totalElements)
const AUDIT_PAGE = {
  content: [
    {
      id: 'evt_9f2a4b1c', auditId: 'AUD-001', aggregateId: 'PP-SAV-4821',
      eventType: 'FRAUD_ALERT_RAISED', action: 'FRAUD_ALERT_RAISED',
      actorId: 'fraud-service',
      eventTimestamp: '2025-12-09T11:42:18',
      newValue: 'Suspicious transaction pattern detected. Fraud score: 68/100 — FRAUDULENT threshold exceeded.',
      ipAddress: '10.0.1.4', checksum: 'a3f7c82e1b9d', integrityValid: true,
    },
    {
      id: 'evt_1c8e3d9f', auditId: 'AUD-002', aggregateId: 'PP-SAV-4821',
      eventType: 'ACCOUNT_OPENED', action: 'ACCOUNT_OPENED',
      actorId: 'account-service',
      eventTimestamp: '2025-12-09T09:14:33',
      newValue: 'Account PP-SAV-4821 successfully opened. Type: SAVINGS. Initial deposit ₹5,000. Saga completed.',
      ipAddress: '10.0.1.2', checksum: 'c82ea3f71b4d', integrityValid: true,
    },
    {
      id: 'evt_2b3c4d5e', auditId: 'AUD-003', aggregateId: 'KYC-001',
      eventType: 'KYC_INITIATED', action: 'KYC_INITIATED',
      actorId: 'kyc-service',
      eventTimestamp: '2025-12-09T09:02:11',
      newValue: '5-step KYC verification initiated. Steps: DOCUMENT_CHECK, IDENTITY, ADDRESS, SANCTIONS, PEP.',
      ipAddress: '10.0.1.3', checksum: 'd93fb1a2c8e4', integrityValid: true,
    },
    {
      id: 'evt_3c4d5e6f', auditId: 'AUD-004', aggregateId: 'CUST-001',
      eventType: 'CUSTOMER_REGISTERED', action: 'CUSTOMER_REGISTERED',
      actorId: 'account-service',
      eventTimestamp: '2025-12-09T08:55:04',
      newValue: 'New customer Ravi Kumar registered successfully.',
      ipAddress: '103.21.44.14', checksum: 'e04gc2b3d9f1', integrityValid: true,
    },
    {
      id: 'evt_4d5e6f7a', auditId: 'AUD-005', aggregateId: 'CUST-001',
      eventType: 'AUTH_LOGIN_SUCCESS', action: 'AUTH_LOGIN_SUCCESS',
      actorId: 'account-service',
      eventTimestamp: '2025-12-09T08:50:22',
      newValue: 'OTP verified. JWT issued. Roles: [ROLE_CUSTOMER, ROLE_ADMIN].',
      ipAddress: '103.21.44.14', checksum: 'f15hd3c4e0g2', integrityValid: true,
    },
  ],
  totalElements: 48291,
};

const DASHBOARD_SUMMARY = {
  accountMetrics: { totalAccounts: 9241, activeAccounts: 8847, pendingKyc: 394, approvedToday: 48 },
  kycMetrics: { total: 9241, approved: 8747, rejected: 100, pending: 394, approvalRate: 94.7 },
  fraudMetrics: { totalChecks: 9241, flaggedTransactions: 213, fraudRate: 2.3, blockedAccounts: 48 },
  date: '2025-12-09',
};

// Mock data in backend shape (AccountAnalyticsResponse field names)
const ANALYTICS_RANGE = [
  { date: '2025-12-03', totalAccountsOpened: 980,  totalKycApproved: 920,  totalKycRejected: 10, totalFraudDetected: 8 },
  { date: '2025-12-04', totalAccountsOpened: 1180, totalKycApproved: 1100, totalKycRejected: 15, totalFraudDetected: 12 },
  { date: '2025-12-05', totalAccountsOpened: 1050, totalKycApproved: 990,  totalKycRejected: 12, totalFraudDetected: 9 },
  { date: '2025-12-06', totalAccountsOpened: 1420, totalKycApproved: 1350, totalKycRejected: 18, totalFraudDetected: 14 },
  { date: '2025-12-07', totalAccountsOpened: 1280, totalKycApproved: 1210, totalKycRejected: 16, totalFraudDetected: 11 },
  { date: '2025-12-08', totalAccountsOpened: 1680, totalKycApproved: 1590, totalKycRejected: 22, totalFraudDetected: 18 },
  { date: '2025-12-09', totalAccountsOpened: 1340, totalKycApproved: 1270, totalKycRejected: 17, totalFraudDetected: 13 },
];

const BALANCE = {
  accountId: 'PP-SAV-4821',
  balance: 185240.50,
};

// Backend-shaped open-account response (flat, no nested customer)
const OPEN_ACCOUNT_RESPONSE = {
  accountId: 'PP-SAV-9999',
  accountNumber: 'PPSA00009999',
  customerId: 'CUST-001',
  customerName: 'Ravi Kumar',
  customerEmail: 'ravi.kumar@gmail.com',
  accountType: 'SAVINGS',
  accountStatus: 'KYC_PENDING',
  balance: 5000,
  currency: 'INR',
  interestRate: 4.5,
  overdraftLimit: 0,
  createdAt: new Date().toISOString(),
  updatedAt: new Date().toISOString(),
};

const delay = (ms: number) => new Promise<void>((r) => setTimeout(r, ms));

// Route matcher — returns [mockData, delayMs] or null if not mocked
export function resolveMock(url: string, method: string): [unknown, number] | null {
  const m = method.toLowerCase();
  const p = url.split('?')[0];

  // Auth — handled separately in authApi (never reaches apiClient for demo)
  if (p.startsWith('/auth/')) return null;

  // Accounts
  if (m === 'get' && p.match(/\/accounts\/customer\//)) return [ACCOUNTS, 150];
  if (m === 'get' && p === '/accounts/PP-SAV-4821/balance') return [BALANCE, 100];
  if (m === 'get' && p === '/accounts/PP-SAV-4821') return [ACCOUNTS[0], 120];
  if (m === 'get' && p === '/accounts/PP-CUR-7392') return [ACCOUNTS[1], 120];
  if (m === 'get' && p === '/accounts') return [ACCOUNTS, 150];
  if (m === 'post' && p === '/accounts') return [OPEN_ACCOUNT_RESPONSE, 1800];

  // KYC — path is /kyc/status/{accountId}
  if (m === 'get' && p.match(/\/kyc\/status\//)) return [KYC_STATUS, 200];

  // Analytics
  if (m === 'get' && p === '/analytics/dashboard') return [DASHBOARD_SUMMARY, 180];
  if (m === 'get' && p === '/analytics/range') return [ANALYTICS_RANGE, 200];
  if (m === 'get' && p.match(/\/analytics\/daily\//)) return [ANALYTICS_RANGE[ANALYTICS_RANGE.length - 1], 150];
  if (m === 'get' && p.match(/\/analytics\/journey\//)) return [{
    accountId: 'PP-SAV-4821', accountNumber: 'PPSA00004821',
    customerId: 'CUST-001', events: [], currentStatus: 'ACTIVE',
    startedAt: '2025-12-09T08:50:22',
  }, 150];

  // Audit — verify must come before the general /audit/ match
  if (m === 'get' && p.match(/\/audit\/verify\//)) return [{ valid: true, message: 'All checksums verified' }, 100];
  if (m === 'get' && p.match(/\/audit\//)) return [AUDIT_PAGE, 200];

  // Notifications — real mode uses /notifications/{accountId}; demo uses in-memory array in notificationApi
  if (m === 'get' && p.match(/\/notifications\//)) return [[], 100];

  // Transactions
  if (m === 'get' && p.startsWith('/transactions')) return [{
    content: [
      { id: 'TXN-001', referenceNumber: 'REF-001', sourceAccountId: 'PP-SAV-4821', sourceAccountNumber: 'PPSA00004821', amount: 5000.0,   currency: 'INR', type: 'DEPOSIT',    status: 'COMPLETED', description: 'Initial Deposit',           initiatedAt: '2025-12-09T09:14:33', createdAt: '2025-12-09T09:14:33' },
      { id: 'TXN-002', referenceNumber: 'REF-002', sourceAccountId: 'PP-SAV-4821', sourceAccountNumber: 'PPSA00004821', amount: 180000.0, currency: 'INR', type: 'DEPOSIT',    status: 'COMPLETED', description: 'NEFT from HDFC ••••3721',   initiatedAt: '2025-12-08T14:30:00', createdAt: '2025-12-08T14:30:00' },
      { id: 'TXN-003', referenceNumber: 'REF-003', sourceAccountId: 'PP-SAV-4821', sourceAccountNumber: 'PPSA00004821', amount: 2499.0,   currency: 'INR', type: 'WITHDRAWAL', status: 'COMPLETED', description: 'Amazon Pay — Online Purchase', initiatedAt: '2025-12-07T16:22:00', createdAt: '2025-12-07T16:22:00' },
      { id: 'TXN-004', referenceNumber: 'REF-004', sourceAccountId: 'PP-SAV-4821', sourceAccountNumber: 'PPSA00004821', amount: 760.5,    currency: 'INR', type: 'WITHDRAWAL', status: 'COMPLETED', description: 'Swiggy — Food Delivery',    initiatedAt: '2025-12-06T20:10:00', createdAt: '2025-12-06T20:10:00' },
    ],
    totalElements: 4, totalPages: 1, number: 0, size: 20, first: true, last: true,
  }, 180];

  if (m === 'post' && p === '/transactions/bulk') return [{
    data: [
      {
        id: 'TXN-BULK-001',
        referenceNumber: 'REF-BULK-001',
        sourceAccountId: 'PP-SAV-4821',
        sourceAccountNumber: 'PPSA00004821',
        amount: 1000,
        currency: 'INR',
        type: 'TRANSFER',
        status: 'COMPLETED',
        createdAt: new Date().toISOString(),
        initiatedAt: new Date().toISOString(),
      },
    ],
  }, 250];

  if (m === 'post' && p === '/transactions') return [{
    data: {
      id: 'TXN-DEMO-001',
      referenceNumber: 'REF-DEMO-001',
      sourceAccountId: 'PP-SAV-4821',
      sourceAccountNumber: 'PPSA00004821',
      amount: 100,
      currency: 'INR',
      type: 'TRANSFER',
      status: 'COMPLETED',
      createdAt: new Date().toISOString(),
      initiatedAt: new Date().toISOString(),
    },
  }, 250];

  return null;
}

export { delay };
