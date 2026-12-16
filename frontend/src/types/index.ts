// Auth Types
export interface UserInfo {
  customerId: string;
  firstName: string;
  lastName: string;
  email: string;
  roles: string[];
}

export interface AuthState {
  user: UserInfo | null;
  token: string | null;
  isAuthenticated: boolean;
  loading: boolean;
}

export interface LoginResponse {
  token: string;
  tokenType: string;
  expiresIn: number;
  customerId: string;
  firstName: string;
  lastName: string;
  email: string;
  roles: string[];
}

export interface RegisterData {
  firstName: string;
  lastName: string;
  email: string;
  phoneNumber: string;
  password: string;
  dateOfBirth?: string;
  nationalId?: string;
  address?: string;
}

export interface RegisterResponse {
  customerId: string;
  message: string;
  success: boolean;
}

export interface OtpRequest {
  phone: string;
}

export interface OtpVerifyRequest {
  phone: string;
  otp: string;
}

// Account Types
export type AccountType = 'SAVINGS' | 'CHECKING' | 'CURRENT';
export type AccountStatus =
  | 'PENDING'
  | 'PENDING_KYC'
  | 'ACTIVE'
  | 'SUSPENDED'
  | 'CLOSED'
  | 'KYC_PENDING'
  | 'KYC_IN_PROGRESS'
  | 'KYC_APPROVED'
  | 'KYC_REJECTED';

export interface CustomerInfo {
  customerId: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
}

export interface AccountResponse {
  accountId: string;
  accountNumber: string;
  accountType: AccountType;
  accountStatus: AccountStatus;
  balance: number;
  currency: string;
  createdAt: string;
  updatedAt: string;
  customer: CustomerInfo;
  kycStatus?: string;
}

export interface BalanceResponse {
  accountId: string;
  balance: number;
  // accountNumber, currency, lastUpdated not returned by backend — use defaults where needed
  accountNumber?: string;
  currency?: string;
  lastUpdated?: string;
}

export interface OpenAccountRequest {
  customerId: string;
  firstName: string;
  lastName: string;
  email: string;
  phone: string;
  dateOfBirth: string;
  nationalId: string;
  address: string;
  accountType: AccountType;
  initialDeposit: number;
  currency: string;
}

// KYC Types
export type KycStatus =
  | 'PENDING'
  | 'DOCUMENT_SUBMITTED'
  | 'UNDER_REVIEW'
  | 'VERIFICATION_IN_PROGRESS'
  | 'APPROVED'
  | 'REJECTED'
  | 'FLAGGED';

export interface KycVerificationStep {
  stepName: string;
  status: 'PENDING' | 'PASSED' | 'FAILED' | 'IN_PROGRESS';
  message?: string;
  completedAt?: string;
}

export interface KycStatusResponse {
  accountId: string;
  kycId: string;
  status: KycStatus;
  riskScore: number;
  riskLevel: 'LOW' | 'MEDIUM' | 'HIGH';
  verificationSteps: KycVerificationStep[];
  submittedAt: string;
  updatedAt: string;
  rejectionReason?: string;
  expiresAt?: string;
}

// Analytics Types
export interface AccountMetrics {
  totalAccounts: number;
  activeAccounts: number;
  pendingKyc: number;
  approvedToday: number;
}

export interface KycMetrics {
  total: number;
  approved: number;
  rejected: number;
  pending: number;
  approvalRate: number;
}

export interface FraudMetrics {
  totalChecks: number;
  flaggedTransactions: number;
  fraudRate: number;
  blockedAccounts: number;
}

export interface DashboardSummary {
  accountMetrics: AccountMetrics;
  kycMetrics: KycMetrics;
  fraudMetrics: FraudMetrics;
  date: string;
}

export interface DailyAnalyticsEntry {
  date: string;
  accountsOpened: number;
  kycApproved: number;
  kycRejected: number;
  fraudFlagged: number;
}

export interface DailyAnalytics {
  entries: DailyAnalyticsEntry[];
  startDate: string;
  endDate: string;
}

// Customer Journey / Audit Types
export interface JourneyEvent {
  eventId: string;
  eventType: string;
  timestamp: string;
  actor: string;
  description: string;
  metadata?: Record<string, unknown>;
  status: 'SUCCESS' | 'FAILURE' | 'WARNING' | 'INFO';
}

export interface CustomerJourney {
  accountId: string;
  accountNumber: string;
  customerId: string;
  events: JourneyEvent[];
  currentStatus: string;
  startedAt: string;
  completedAt?: string;
}

// Audit Trail Types
export interface AuditEvent {
  auditId: string;
  eventId: string;
  eventType: string;
  aggregateId: string;
  timestamp: string;
  actor: string;
  action: string;
  details: string;
  status?: string;
  ipAddress?: string;
  userAgent?: string;
  checksum: string;
  integrityValid: boolean;
  metadata?: Record<string, unknown>;
}

export interface AuditTrailResponse {
  accountId: string;
  events: AuditEvent[];
  totalEvents: number;
  integrityVerified: boolean;
}

// Notification Types
export interface Notification {
  notificationId: string;
  type: 'EMAIL' | 'SMS' | 'PUSH';
  status: 'SENT' | 'DELIVERED' | 'FAILED' | 'PENDING';
  message: string;
  createdAt: string;
}

// API Response wrapper
export interface ApiResponse<T> {
  data: T;
  message: string;
  success: boolean;
  timestamp: string;
}

export interface ApiError {
  message: string;
  errorCode: string;
  timestamp: string;
  path: string;
}

// Form State Types
export interface StepState {
  currentStep: number;
  completedSteps: number[];
}

// Transaction Types
export type TransactionType =
  | 'DEPOSIT'
  | 'WITHDRAWAL'
  | 'TRANSFER'
  | 'BILL_PAYMENT'
  | 'LOAN_PAYMENT'
  | 'INTEREST_CREDIT';

export type TransactionStatus =
  | 'INITIATED'
  | 'PENDING'
  | 'PROCESSING'
  | 'COMPLETED'
  | 'FAILED'
  | 'REVERSED';

export type TransactionChannel = 'MOBILE_APP' | 'WEB' | 'API' | 'BRANCH' | 'ATM';

export interface TransactionRequest {
  idempotencyKey?: string;
  sourceAccountId: string;
  targetAccountId?: string;
  sourceAccountNumber: string;
  targetAccountNumber?: string;
  amount: number;
  currency?: string;
  type: TransactionType;
  description?: string;
  channel?: TransactionChannel;
  metadata?: string;
}

export interface TransactionResponse {
  id: string;
  referenceNumber: string;
  sourceAccountId: string;
  targetAccountId?: string;
  sourceAccountNumber: string;
  targetAccountNumber?: string;
  amount: number;
  currency: string;
  feeAmount?: number;
  type: TransactionType;
  status: TransactionStatus;
  description?: string;
  channel?: TransactionChannel;
  failureReason?: string;
  correlationId?: string;
  initiatedAt: string;
  completedAt?: string;
  createdAt: string;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
  first: boolean;
  last: boolean;
}

export interface BulkTransferItem {
  targetAccountId?: string;
  targetAccountNumber?: string;
  amount: number;
  description?: string;
}

export interface BulkTransferRequest {
  idempotencyKey: string;
  sourceAccountId: string;
  sourceAccountNumber: string;
  items: BulkTransferItem[];
}

// User Profile Types (pulsepay-user-service)
export interface UserProfileResponse {
  id: string;
  firstName: string;
  lastName: string;
  fullName: string;
  email: string;
  phoneNumber: string;
  status: string;
  emailVerified: boolean;
  phoneVerified: boolean;
  createdAt: string;
  lastLoginAt?: string;
}

export interface UpdateProfileRequest {
  firstName?: string;
  lastName?: string;
}

export interface ChangePasswordRequest {
  currentPassword: string;
  newPassword: string;
  confirmPassword: string;
}

// Notification Types (pulsepay-notification-service)
export interface NotificationItem {
  id: string;
  type: 'TRANSACTION' | 'KYC' | 'SECURITY' | 'FRAUD' | 'SYSTEM';
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
  icon: string;
  status?: 'PENDING' | 'SENT' | 'DELIVERED' | 'FAILED' | 'RETRYING';
  channel?: 'EMAIL' | 'SMS' | 'PUSH';
  retryCount?: number;
  failureReason?: string;
}
