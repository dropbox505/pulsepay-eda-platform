package com.pulsepay.transaction.controller;

import com.pulsepay.transaction.pdf.PdfReceiptService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionReceiptControllerTest {

    @Mock
    PdfReceiptService pdfReceiptService;

    @InjectMocks
    TransactionReceiptController controller;

    @Test
    void downloadReceipt_returns_pdf_response() {
        UUID id = UUID.randomUUID();
        byte[] pdfBytes = {1, 2, 3};
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Forwarded-For", "192.168.1.1");
        request.addHeader("User-Agent", "Chrome");

        when(pdfReceiptService.generateReceiptById(eq(id), anyString(), anyString()))
                .thenReturn(pdfBytes);

        ResponseEntity<byte[]> response = controller.downloadReceipt(id, request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(response.getBody()).isEqualTo(pdfBytes);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .contains("attachment");
    }

    @Test
    void downloadReceipt_service_exception_propagates() {
        UUID id = UUID.randomUUID();
        MockHttpServletRequest request = new MockHttpServletRequest();

        when(pdfReceiptService.generateReceiptById(eq(id), any(), any()))
                .thenThrow(new RuntimeException("Transaction not found"));

        assertThatThrownBy(() -> controller.downloadReceipt(id, request))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("Transaction not found");
    }

    @Test
    void viewReceiptInline_returns_inline_pdf() {
        UUID id = UUID.randomUUID();
        byte[] pdfBytes = {4, 5, 6};
        MockHttpServletRequest request = new MockHttpServletRequest();

        when(pdfReceiptService.generateReceiptById(eq(id), any(), any()))
                .thenReturn(pdfBytes);

        ResponseEntity<byte[]> response = controller.viewReceiptInline(id, request);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
        assertThat(response.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
                .contains("inline");
    }

    @Test
    void previewReceiptHtml_returns_html() {
        UUID id = UUID.randomUUID();
        String html = "<html><body>Receipt</body></html>";
        when(pdfReceiptService.previewHtml(id)).thenReturn(html);

        ResponseEntity<String> response = controller.previewReceiptHtml(id);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getBody()).isEqualTo(html);
        assertThat(response.getHeaders().getContentType()).isEqualTo(MediaType.TEXT_HTML);
    }

    @Test
    void downloadReceiptByReference_calls_service_with_ref() {
        byte[] pdfBytes = {7, 8, 9};
        MockHttpServletRequest request = new MockHttpServletRequest();
        when(pdfReceiptService.generateReceiptByReference(eq("REF-001"), any(), any()))
                .thenReturn(pdfBytes);

        ResponseEntity<byte[]> response = controller.downloadReceiptByReference("REF-001", request);

        verify(pdfReceiptService).generateReceiptByReference(eq("REF-001"), any(), any());
        assertThat(response.getBody()).isEqualTo(pdfBytes);
    }
}
