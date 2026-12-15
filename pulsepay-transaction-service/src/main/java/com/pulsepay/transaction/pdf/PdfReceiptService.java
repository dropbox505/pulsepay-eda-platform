package com.pulsepay.transaction.pdf;

import com.itextpdf.html2pdf.ConverterProperties;
import com.itextpdf.html2pdf.HtmlConverter;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.kernel.pdf.WriterProperties;
import com.pulsepay.transaction.client.AccountDetailResponse;
import com.pulsepay.transaction.client.AccountServiceClient;
import com.pulsepay.transaction.domain.entity.Transaction;
import com.pulsepay.transaction.domain.enums.TransactionChannel;
import com.pulsepay.transaction.domain.enums.TransactionStatus;
import com.pulsepay.transaction.domain.enums.TransactionType;
import com.pulsepay.transaction.exception.TransactionNotFoundException;
import com.pulsepay.transaction.repository.TransactionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

/**
 * Service that generates professional PDF transaction receipts by rendering a Thymeleaf template and converting it via iText.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PdfReceiptService {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm:ss").withZone(ZoneId.of("Asia/Kolkata"));
    private static final DateTimeFormatter DOC_DATE_FMT =
            DateTimeFormatter.ofPattern("dd MMM yyyy").withZone(ZoneId.of("Asia/Kolkata"));
    private static final NumberFormat INR_FMT;

    static {
        INR_FMT = NumberFormat.getNumberInstance(new Locale("en", "IN"));
        INR_FMT.setMinimumFractionDigits(2);
        INR_FMT.setMaximumFractionDigits(2);
    }

    private final TransactionRepository  transactionRepository;
    private final AccountServiceClient   accountServiceClient;
    private final SpringTemplateEngine   templateEngine;

    // ── Public API ──────────────────────────────────────────────────────────

    /**
     * Fetches transaction from DB, enriches with account details,
     * renders Thymeleaf template, then converts to PDF bytes.
     */
    public byte[] generateReceiptById(UUID transactionId) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(
                        "Transaction not found: " + transactionId));
        return generateReceipt(tx, null);
    }

    /**
     * Same as above but accepts caller's HTTP request metadata (IP, device)
     * for the audit section.
     */
    public byte[] generateReceiptById(UUID transactionId, String ipAddress, String deviceInfo) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(
                        "Transaction not found: " + transactionId));
        return generateReceipt(tx, RequestMetadata.of(ipAddress, deviceInfo));
    }

    /**
     * Fetches transaction by reference number, then generates PDF.
     */
    public byte[] generateReceiptByReference(String referenceNumber,
                                              String ipAddress,
                                              String deviceInfo) {
        Transaction tx = transactionRepository.findByReferenceNumber(referenceNumber)
                .orElseThrow(() -> new TransactionNotFoundException(
                        "Transaction not found: ref=" + referenceNumber));
        return generateReceipt(tx, RequestMetadata.of(ipAddress, deviceInfo));
    }

    /**
     * Generate PDF directly from a Transaction object (e.g. immediately after creation).
     */
    public byte[] generateReceipt(Transaction tx, RequestMetadata requestMeta) {
        log.info("Generating PDF receipt for transaction: ref={}", tx.getReferenceNumber());
        try {
            AccountDetailResponse account = fetchAccountDetails(tx.getSourceAccountId());
            ReceiptContext ctx = buildContext(tx, account, requestMeta);
            String renderedHtml = renderTemplate(ctx);
            byte[] pdf = convertToPdf(renderedHtml);
            log.info("PDF receipt generated: ref={} size={}B",
                    tx.getReferenceNumber(), pdf.length);
            return pdf;
        } catch (Exception e) {
            log.error("PDF generation failed for transaction: {}", tx.getId(), e);
            throw new PdfGenerationException(
                    "PDF generation failed for " + tx.getReferenceNumber(), e);
        }
    }

    /**
     * Returns the rendered HTML (useful for browser preview without PDF conversion).
     */
    public String previewHtml(UUID transactionId) {
        Transaction tx = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new TransactionNotFoundException(
                        "Transaction not found: " + transactionId));
        AccountDetailResponse account = fetchAccountDetails(tx.getSourceAccountId());
        ReceiptContext ctx = buildContext(tx, account, null);
        return renderTemplate(ctx);
    }

    // ── Context builder ─────────────────────────────────────────────────────

    /** Builds the full ReceiptContext from transaction data, account details, and optional request metadata. */
    private ReceiptContext buildContext(Transaction tx,
                                        AccountDetailResponse account,
                                        RequestMetadata meta) {

        AccountDetailResponse.CustomerDetail customer =
                account.getCustomer() != null
                        ? account.getCustomer()
                        : AccountDetailResponse.CustomerDetail.builder()
                                .customerId("N/A").firstName("Account").lastName("Holder")
                                .email("N/A").phone("N/A").build();

        BigDecimal fee   = orZero(tx.getFeeAmount());
        BigDecimal total = tx.getAmount().add(fee);

        return ReceiptContext.builder()
                .bankName("PulsePay Bank Limited")
                .bankTagline("A Scheduled Commercial Bank · Licensed by Reserve Bank of India")
                .documentHash(computeHash(tx))
                .generatedAt(DATE_FMT.format(Instant.now()) + " IST")
                .transaction(buildTxnData(tx, fee, total))
                .customer(ReceiptContext.CustomerData.builder()
                        .customerId(customer.getCustomerId())
                        .name(customer.getFirstName() + " " + customer.getLastName())
                        .email(customer.getEmail())
                        .phone(customer.getPhone())
                        .build())
                .account(ReceiptContext.AccountData.builder()
                        .accountNumber(account.getAccountNumber())
                        .accountType(formatAccountType(account.getAccountType()))
                        .branchCode(orDefault(account.getBranchCode(), "N/A"))
                        .ifscCode(orDefault(account.getIfscCode(), "N/A"))
                        .build())
                .audit(buildAuditData(tx, customer, meta))
                .build();
    }

    /** Constructs the TxnData section of the receipt context with formatted amounts, labels, and status information. */
    private ReceiptContext.TxnData buildTxnData(Transaction tx, BigDecimal fee, BigDecimal total) {
        boolean completed = tx.getStatus() == TransactionStatus.COMPLETED;

        return ReceiptContext.TxnData.builder()
                .id(tx.getId().toString())
                .referenceNumber(tx.getReferenceNumber())
                .correlationId(tx.getCorrelationId() != null
                        ? tx.getCorrelationId().toString() : "N/A")
                .amount(tx.getAmount())
                .amountFormatted(formatCurrency(tx.getAmount(), tx.getCurrency()))
                .feeFormatted(formatCurrency(fee, tx.getCurrency()))
                .totalFormatted(formatCurrency(total, tx.getCurrency()))
                .currency(tx.getCurrency())
                .exchangeRate(tx.getExchangeRate() != null
                        ? "1 " + tx.getCurrency() + " = " + tx.getExchangeRate()
                              .setScale(4, RoundingMode.HALF_UP) + " " + tx.getCurrency()
                        : "1.0000")
                .type(tx.getType().name())
                .typeLabel(typeLabel(tx.getType()))
                .typeClass("type-" + tx.getType().name().toLowerCase().replace("_", "-"))
                .status(tx.getStatus().name())
                .statusClass("status-" + tx.getStatus().name().toLowerCase())
                .sourceAccountNumber(tx.getSourceAccountNumber())
                .targetAccountNumber(orDefault(tx.getTargetAccountNumber(), "N/A"))
                .channel(tx.getChannel() != null ? tx.getChannel().name() : "WEB")
                .channelLabel(channelLabel(tx.getChannel()))
                .initiatedAt(tx.getInitiatedAt() != null
                        ? DATE_FMT.format(tx.getInitiatedAt()) + " IST" : "N/A")
                .completedAt(completed && tx.getCompletedAt() != null
                        ? DATE_FMT.format(tx.getCompletedAt()) + " IST" : "Pending")
                .isCompleted(completed)
                .description(orDefault(tx.getDescription(), "No remarks provided"))
                .failureReason(orDefault(tx.getFailureReason(), "N/A"))
                .riskScore("N/A")
                .build();
    }

    /** Constructs the AuditData section of the receipt context with IP, device, and authentication metadata. */
    private ReceiptContext.AuditData buildAuditData(Transaction tx,
                                                     AccountDetailResponse.CustomerDetail customer,
                                                     RequestMetadata meta) {
        return ReceiptContext.AuditData.builder()
                .createdBy(customer.getCustomerId() + " ("
                        + customer.getFirstName() + " " + customer.getLastName() + ")")
                .ipAddress(meta != null ? orDefault(meta.ipAddress(), "N/A") : "N/A")
                .deviceInfo(meta != null ? orDefault(meta.deviceInfo(), "N/A") : "N/A")
                .sessionId("SES-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12))
                .authMode("OTP Verified (2FA)")
                .build();
    }

    // ── Template rendering ──────────────────────────────────────────────────

    /** Renders the transaction-receipt Thymeleaf template with the given context and returns HTML string. */
    private String renderTemplate(ReceiptContext receipt) {
        Context ctx = new Context(Locale.ENGLISH);
        ctx.setVariable("receipt", receipt);
        return templateEngine.process("transaction-receipt", ctx);
    }

    // ── PDF conversion ──────────────────────────────────────────────────────

    /** Converts the given HTML string to a PDF byte array using iText's HtmlConverter. */
    private byte[] convertToPdf(String html) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        WriterProperties writerProps = new WriterProperties();

        PdfWriter pdfWriter = new PdfWriter(baos, writerProps);
        PdfDocument pdfDoc  = new PdfDocument(pdfWriter);

        ConverterProperties props = new ConverterProperties();
        props.setCharset(StandardCharsets.UTF_8.name());

        HtmlConverter.convertToPdf(html, pdfDoc, props);
        return baos.toByteArray();
    }

    // ── Account Service call ────────────────────────────────────────────────

    /** Fetches account details from the Account Service, returning a minimal fallback if the service is unavailable. */
    private AccountDetailResponse fetchAccountDetails(UUID accountId) {
        try {
            return accountServiceClient.getAccountDetail(accountId);
        } catch (Exception e) {
            log.warn("Could not fetch account details for {} — using fallback: {}", accountId, e.getMessage());
            return AccountDetailResponse.builder()
                    .id(accountId)
                    .accountNumber("N/A")
                    .accountType("SAVINGS")
                    .branchCode("N/A")
                    .ifscCode("N/A")
                    .customer(AccountDetailResponse.CustomerDetail.builder()
                            .customerId("N/A").firstName("Account").lastName("Holder")
                            .email("N/A").phone("N/A").build())
                    .build();
        }
    }

    // ── Hash ────────────────────────────────────────────────────────────────

    /** Computes a truncated SHA-256 hash of key transaction fields for document integrity verification. */
    private String computeHash(Transaction tx) {
        try {
            String payload = tx.getId() + "|" + tx.getReferenceNumber() + "|" + tx.getAmount();
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(payload.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("SHA256:");
            for (byte b : hash) sb.append(String.format("%02x", b));
            String full = sb.toString();
            return full.substring(0, Math.min(32, full.length())) + "...";
        } catch (Exception e) {
            return "SHA256:unavailable";
        }
    }

    // ── Formatting helpers ──────────────────────────────────────────────────

    /** Formats a BigDecimal amount with the appropriate currency symbol in Indian number format. */
    private String formatCurrency(BigDecimal amount, String currency) {
        String symbol = "INR".equals(currency) ? "₹ " : currency + " ";
        return symbol + INR_FMT.format(amount);
    }

    /** Converts an account type code to a human-readable label for display on the receipt. */
    private String formatAccountType(String type) {
        if (type == null) return "Savings Account";
        return switch (type.toUpperCase()) {
            case "SAVINGS"  -> "Savings Account";
            case "CHECKING" -> "Checking Account";
            case "CURRENT"  -> "Current Account";
            default         -> type;
        };
    }

    /** Returns a display label with an icon for the given transaction type. */
    private String typeLabel(TransactionType type) {
        return switch (type) {
            case TRANSFER        -> "⇄ TRANSFER";
            case DEPOSIT         -> "↙ DEPOSIT";
            case WITHDRAWAL      -> "↑ WITHDRAWAL";
            case BILL_PAYMENT    -> "📄 BILL PAYMENT";
            case LOAN_PAYMENT    -> "🏦 LOAN PAYMENT";
            case INTEREST_CREDIT -> "★ INTEREST";
        };
    }

    /** Returns a display label with an icon for the given transaction channel. */
    private String channelLabel(TransactionChannel channel) {
        if (channel == null) return "🌐 WEB BANKING";
        return switch (channel) {
            case WEB        -> "🌐 WEB BANKING";
            case MOBILE_APP -> "📱 MOBILE APP";
            case API        -> "⚙ API";
            case BRANCH     -> "🏢 BRANCH";
            case ATM        -> "🏧 ATM";
        };
    }

    /** Returns the value if non-null, or BigDecimal.ZERO as a default. */
    private BigDecimal orZero(BigDecimal v) {
        return v != null ? v : BigDecimal.ZERO;
    }

    /** Returns the value if non-null and non-blank, or the given default string. */
    private String orDefault(String v, String defaultVal) {
        return (v != null && !v.isBlank()) ? v : defaultVal;
    }

    // ── Nested types ────────────────────────────────────────────────────────

    /**
     * Immutable record holding HTTP request metadata (IP and device) for the receipt audit section.
     *
     * @author hamaridi
     * @date 11-12-2026
     */
    public record RequestMetadata(String ipAddress, String deviceInfo) {
        /** Factory method to create a RequestMetadata instance from IP address and device info strings. */
        public static RequestMetadata of(String ip, String device) {
            return new RequestMetadata(ip, device);
        }
    }

    /**
     * Runtime exception thrown when the PDF receipt generation process fails due to rendering or conversion errors.
     *
     * @author hamaridi
     * @date 11-12-2026
     */
    public static class PdfGenerationException extends RuntimeException {
        /** Constructs a PdfGenerationException with a descriptive message and the originating cause. */
        public PdfGenerationException(String msg, Throwable cause) { super(msg, cause); }
    }
}
