package com.gemorder.api.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;

/**
 * Extracts text directly from digital PDFs containing an embedded text layer using Apache PDFBox.
 */
@Service
public class PdfBoxService {

    private static final Logger log = LoggerFactory.getLogger(PdfBoxService.class);

    public String extractText(File pdfFile) throws IOException {
        log.info("Attempting digital text extraction for: {}", pdfFile.getName());

        try (PDDocument document = Loader.loadPDF(pdfFile)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(document);
            return text != null ? text.trim() : "";
        } catch (Exception e) {
            log.error("Failed to extract digital text: {}", e.getMessage());
            throw new IOException("Failed to parse digital PDF: " + e.getMessage(), e);
        }
    }
}
