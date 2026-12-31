package com.gemorder.api.service;

import com.gemorder.api.model.OrderData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;

/**
 * Coordinates the PDF extraction pipeline:
 * 1. Attempts fast digital text extraction via {@link PdfBoxService}.
 * 2. Falls back to {@link TesseractOcrService} when extracted text is below threshold.
 * 3. Parses raw text into {@link OrderData} via {@link FieldParserService}.
 * 4. Computes a heuristic confidence score based on critical field completeness.
 */
@Service
public class ExtractionService {

    private static final Logger log = LoggerFactory.getLogger(ExtractionService.class);

    @Value("${app.ocr.digital-text-threshold:50}")
    private int digitalTextThreshold;

    @Autowired
    private PdfBoxService pdfBoxService;

    @Autowired
    private TesseractOcrService tesseractOcrService;

    @Autowired
    private FieldParserService fieldParserService;

    public OrderData extract(File pdfFile) throws IOException {
        log.info("Starting extraction pipeline for file: {}", pdfFile.getName());

        String rawText;
        String extractionMethod;

        try {
            rawText = pdfBoxService.extractText(pdfFile);
        } catch (Exception e) {
            log.warn("Digital text extraction failed: {}. Falling back to OCR.", e.getMessage());
            rawText = "";
        }

        if (rawText != null && rawText.trim().length() >= digitalTextThreshold) {
            log.info("Digital PDF detected. Extracted {} characters directly.", rawText.length());
            extractionMethod = "digital_pdf";
        } else {
            log.info("Scanned PDF detected (character count < {}). Falling back to OCR...", digitalTextThreshold);
            rawText = tesseractOcrService.extractText(pdfFile);
            extractionMethod = "ocr_scanned";
            log.info("OCR extraction completed. Extracted {} characters.", rawText.length());
        }

        OrderData orderData = fieldParserService.parse(rawText);
        orderData.setExtractionMethod(extractionMethod);
        orderData.setConfidenceScore(calculateConfidence(orderData));

        return orderData;
    }

    private double calculateConfidence(OrderData data) {
        int found = 0;
        int totalCriticalFields = 5;

        if (isNotEmpty(data.getOrderInfo().getGemOrderNumber())) found++;
        if (isNotEmpty(data.getOrderInfo().getOrderDate())) found++;
        if (isNotEmpty(data.getBuyer().getGstin())) found++;
        if (isNotEmpty(data.getSeller().getName())) found++;
        if (isNotEmpty(data.getFinancials().getTotalAmount())) found++;

        double score = (double) found / totalCriticalFields;
        return Math.round(score * 100.0) / 100.0;
    }

    private boolean isNotEmpty(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
