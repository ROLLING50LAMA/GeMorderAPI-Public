package com.gemorder.api.service;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end integration tests verifying both Digital PDF (PDFBox) and
 * Scanned PDF (Tesseract OCR fallback) extraction pipelines through /api/extract.
 */
@SpringBootTest
@AutoConfigureMockMvc
public class ExtractionPipelineTest {

    private static final String TEST_API_KEY = "test-only-api-key-do-not-use-in-prod";

    private static final List<String> SAMPLE_CONTRACT_LINES = List.of(
            "Contract No: GEMC-511000000000001",
            "Generated Date : 15-Jan-2026",
            "Bid/RA/PBP No.: GEM/2026/B/1234567",
            "Procurement Mode: BID/RA",
            "Organisation Name : Example Engineering Corporation",
            "Buyer Details",
            "Email ID : buyer@example.gov.in",
            "Paying Authority Details",
            "Role: PAO",
            "Payment Mode: Online",
            "GSTIN : 29ABCDE1234F1Z5",
            "Seller Details",
            "GeM Seller ID : GEMSELLER123456",
            "Company Name : ACME INDUSTRIAL SUPPLIES PVT LTD",
            "Contact No. : 09999999999",
            "Email ID : vendor@example.com",
            "Address : Plot 10, Industrial Estate, Example City-400001",
            "GSTIN: 27PQRST5678G1Z9",
            "Consignee Detail",
            "Email ID : stores.lead@example.org",
            "Contact : 011-22334455",
            "Address : Central Receiving Stores, Example Plant, New Delhi",
            "Product Details",
            "Product Name : INDUSTRIAL GATE VALVE",
            "Brand : SampleBrand",
            "HSN Code: 84810000",
            "20 pieces 1,500",
            "GST (18%) : 4,576.27",
            "ITC on GST Cess 2 (0%) : 0",
            "30,000",
            "Total Order Value (in INR) 30,000"
    );

    @Autowired
    private MockMvc mockMvc;

    @Test
    public void extractsDigitalPdfEndToEnd() throws Exception {
        byte[] pdfBytes = createDigitalPdf(SAMPLE_CONTRACT_LINES);
        MockMultipartFile file = new MockMultipartFile("pdf", "digital-contract.pdf", "application/pdf", pdfBytes);

        mockMvc.perform(multipart("/api/extract")
                        .file(file)
                        .header("X-API-KEY", TEST_API_KEY)
                        .with(req -> {
                            req.setRemoteAddr("127.0.0.1");
                            return req;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.extractionMethod").value("digital_pdf"))
                .andExpect(jsonPath("$.data.confidenceScore").value(1.0))
                .andExpect(jsonPath("$.data.orderInfo.gemOrderNumber").value("GEMC-511000000000001"))
                .andExpect(jsonPath("$.data.orderInfo.orderDate").value("15-Jan-2026"))
                .andExpect(jsonPath("$.data.buyer.organization").value("Example Engineering Corporation"))
                .andExpect(jsonPath("$.data.buyer.gstin").value("29ABCDE1234F1Z5"))
                .andExpect(jsonPath("$.data.seller.name").value("ACME INDUSTRIAL SUPPLIES PVT LTD"))
                .andExpect(jsonPath("$.data.seller.gstin").value("27PQRST5678G1Z9"))
                .andExpect(jsonPath("$.data.items[0].quantity").value("20"))
                .andExpect(jsonPath("$.data.items[0].unit").value("pieces"))
                .andExpect(jsonPath("$.data.items[0].unitPrice").value("1,500"))
                .andExpect(jsonPath("$.data.financials.totalAmount").value("30,000"));
    }

    @Test
    public void extractsScannedPdfViaTesseractOcrEndToEnd() throws Exception {
        byte[] pdfBytes = createScannedImagePdf(SAMPLE_CONTRACT_LINES);
        MockMultipartFile file = new MockMultipartFile("pdf", "scanned-contract.pdf", "application/pdf", pdfBytes);

        mockMvc.perform(multipart("/api/extract")
                        .file(file)
                        .header("X-API-KEY", TEST_API_KEY)
                        .with(req -> {
                            req.setRemoteAddr("127.0.0.1");
                            return req;
                        }))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.extractionMethod").value("ocr_scanned"))
                .andExpect(jsonPath("$.data.confidenceScore").value(1.0))
                .andExpect(jsonPath("$.data.orderInfo.gemOrderNumber").value("GEMC-511000000000001"))
                .andExpect(jsonPath("$.data.orderInfo.orderDate").value("15-Jan-2026"))
                .andExpect(jsonPath("$.data.buyer.gstin").value("29ABCDE1234F1Z5"))
                .andExpect(jsonPath("$.data.seller.name").value("ACME INDUSTRIAL SUPPLIES PVT LTD"))
                .andExpect(jsonPath("$.data.items[0].quantity").value("20"))
                .andExpect(jsonPath("$.data.financials.totalAmount").value("30,000"));
    }

    @Test
    public void rejectsSpoofedNonPdfBytesWithPdfExtension() throws Exception {
        byte[] notAPdf = "NOT A REAL PDF FILE".getBytes(StandardCharsets.UTF_8);
        MockMultipartFile file = new MockMultipartFile("pdf", "fake.pdf", "application/pdf", notAPdf);

        mockMvc.perform(multipart("/api/extract")
                        .file(file)
                        .header("X-API-KEY", TEST_API_KEY)
                        .with(req -> {
                            req.setRemoteAddr("127.0.0.1");
                            return req;
                        }))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    private static byte[] createDigitalPdf(List<String> lines) throws Exception {
        try (PDDocument doc = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);

            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(font, 11);
                cs.setLeading(16f);
                cs.newLineAtOffset(40, 780);
                for (String line : lines) {
                    cs.showText(line);
                    cs.newLine();
                }
                cs.endText();
            }

            doc.save(out);
            return out.toByteArray();
        }
    }

    private static byte[] createScannedImagePdf(List<String> lines) throws Exception {
        int width = 1654;
        int height = 2338;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, width, height);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setColor(Color.BLACK);
            g.setFont(new Font("SansSerif", Font.PLAIN, 32));

            int y = 90;
            for (String line : lines) {
                g.drawString(line, 70, y);
                y += 58;
            }
        } finally {
            g.dispose();
        }

        try (PDDocument doc = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage(PDRectangle.A4);
            doc.addPage(page);

            PDImageXObject pdImage = LosslessFactory.createFromImage(doc, image);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.drawImage(pdImage, 0, 0, PDRectangle.A4.getWidth(), PDRectangle.A4.getHeight());
            }

            doc.save(out);
            return out.toByteArray();
        }
    }
}
