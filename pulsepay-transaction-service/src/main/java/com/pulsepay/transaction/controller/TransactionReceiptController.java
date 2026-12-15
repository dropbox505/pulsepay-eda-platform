package com.pulsepay.transaction.controller;

import com.pulsepay.transaction.pdf.PdfReceiptService;
import com.pulsepay.transaction.pdf.PdfReceiptService.RequestMetadata;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * REST controller for generating and serving PDF transaction receipts and HTML previews.
 *
 * @author hamaridi
 * @date 11-12-2026
 */
@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Transaction Receipt API", description = "PDF receipt generation and HTML preview")
public class TransactionReceiptController {

    private final PdfReceiptService pdfReceiptService;

    // ── Download PDF Receipt ────────────────────────────────────────────────

    /** Generates a PDF receipt for the transaction and returns it as a downloadable attachment. */
    @GetMapping(value = "/{id}/receipt",
                produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(
        summary     = "Download PDF receipt",
        description = "Generates and downloads a professional PDF receipt for the given transaction. " +
                      "Includes customer details, account info, full transaction breakdown, " +
                      "audit trail, digital hash, and RBI-compliant disclaimers."
    )
    @ApiResponses({
        @ApiResponse(responseCode = "200", description = "PDF receipt returned",
                     content = @Content(mediaType = "application/pdf")),
        @ApiResponse(responseCode = "404", description = "Transaction not found"),
        @ApiResponse(responseCode = "500", description = "PDF generation failed")
    })
    public ResponseEntity<byte[]> downloadReceipt(
            @Parameter(description = "Transaction UUID") @PathVariable UUID id,
            HttpServletRequest request) {

        log.info("Receipt download requested: txnId={} ip={}", id, extractIp(request));

        byte[] pdf = pdfReceiptService.generateReceiptById(
                id,
                extractIp(request),
                extractDevice(request));

        String filename = "PulsePay-Receipt-" + id + ".pdf";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CACHE_CONTROL,
                        "no-cache, no-store, must-revalidate, private")
                .header(HttpHeaders.PRAGMA, "no-cache")
                .header("X-Content-Type-Options", "nosniff")
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(pdf.length)
                .body(pdf);
    }

    // ── Inline PDF (view in browser) ────────────────────────────────────────

    /** Generates a PDF receipt and returns it as an inline response for direct browser rendering. */
    @GetMapping(value = "/{id}/receipt/inline",
                produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(
        summary     = "View PDF receipt inline",
        description = "Same as /receipt but sets Content-Disposition to inline " +
                      "so browsers render the PDF directly instead of downloading."
    )
    public ResponseEntity<byte[]> viewReceiptInline(
            @PathVariable UUID id,
            HttpServletRequest request) {

        byte[] pdf = pdfReceiptService.generateReceiptById(
                id,
                extractIp(request),
                extractDevice(request));

        String filename = "PulsePay-Receipt-" + id + ".pdf";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + filename + "\"")
                .header(HttpHeaders.CACHE_CONTROL,
                        "no-cache, no-store, must-revalidate, private")
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(pdf.length)
                .body(pdf);
    }

    // ── HTML Preview ────────────────────────────────────────────────────────

    /** Renders and returns the receipt template as HTML for browser-based preview without PDF conversion. */
    @GetMapping(value = "/{id}/receipt/preview",
                produces = MediaType.TEXT_HTML_VALUE)
    @Operation(
        summary     = "HTML preview of receipt",
        description = "Returns the receipt as rendered HTML. Useful for debugging " +
                      "the template without PDF conversion overhead."
    )
    public ResponseEntity<String> previewReceiptHtml(@PathVariable UUID id) {
        log.info("Receipt HTML preview: txnId={}", id);
        String html = pdfReceiptService.previewHtml(id);
        return ResponseEntity.ok()
                .contentType(MediaType.TEXT_HTML)
                .body(html);
    }

    // ── Reference-number-based endpoint ────────────────────────────────────

    /** Generates and downloads a PDF receipt identified by the transaction reference number. */
    @GetMapping(value = "/reference/{referenceNumber}/receipt",
                produces = MediaType.APPLICATION_PDF_VALUE)
    @Operation(
        summary     = "Download receipt by reference number",
        description = "Same as /{id}/receipt but accepts the human-readable reference " +
                      "number (e.g. TXN20261209A4F2) instead of the UUID."
    )
    public ResponseEntity<byte[]> downloadReceiptByReference(
            @Parameter(description = "Reference number, e.g. TXN20261209A4F2")
            @PathVariable String referenceNumber,
            HttpServletRequest request) {

        log.info("Receipt download by reference: ref={}", referenceNumber);

        // Delegate via repository lookup inside the service
        // (Service throws 404 if reference not found)
        byte[] pdf = pdfReceiptService.generateReceiptByReference(
                referenceNumber,
                extractIp(request),
                extractDevice(request));

        String filename = "PulsePay-Receipt-" + referenceNumber + ".pdf";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CACHE_CONTROL,
                        "no-cache, no-store, must-revalidate, private")
                .contentType(MediaType.APPLICATION_PDF)
                .contentLength(pdf.length)
                .body(pdf);
    }

    // ── Helpers ─────────────────────────────────────────────────────────────

    /** Extracts the client IP address from X-Forwarded-For or X-Real-IP headers, falling back to the remote address. */
    private String extractIp(HttpServletRequest req) {
        String forwarded = req.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        String realIp = req.getHeader("X-Real-IP");
        return realIp != null ? realIp : req.getRemoteAddr();
    }

    /** Extracts a simplified device description from the User-Agent header for the receipt audit trail. */
    private String extractDevice(HttpServletRequest req) {
        String ua = req.getHeader("User-Agent");
        if (ua == null) return "Unknown";
        // Summarise User-Agent to avoid long strings in PDF
        if (ua.contains("Mobile")) return "Mobile Browser";
        if (ua.contains("Chrome"))  return "Chrome / Desktop";
        if (ua.contains("Firefox")) return "Firefox / Desktop";
        if (ua.contains("Safari"))  return "Safari / Desktop";
        return "Web Browser";
    }
}
