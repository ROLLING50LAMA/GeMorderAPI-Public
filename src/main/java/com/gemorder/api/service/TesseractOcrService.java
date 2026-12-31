package com.gemorder.api.service;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * OCR fallback service for scanned/image-only PDFs.
 * Renders each PDF page to a temporary PNG image via PDFBox and runs the native
 * Tesseract CLI streaming output from stdout.
 */
@Service
public class TesseractOcrService {

    private static final Logger log = LoggerFactory.getLogger(TesseractOcrService.class);

    @Value("${app.ocr.tesseract-cmd:tesseract}")
    private String tesseractCmd;

    @Value("${app.ocr.language:eng}")
    private String ocrLanguage;

    @Value("${app.ocr.render-scale:2.0}")
    private float renderScale;

    public String extractText(File pdfFile) throws IOException {
        log.info("Starting OCR processing for scanned PDF: {}", pdfFile.getName());
        List<String> pageTexts = new ArrayList<>();

        try (PDDocument document = Loader.loadPDF(pdfFile)) {
            PDFRenderer pdfRenderer = new PDFRenderer(document);
            int totalPages = document.getNumberOfPages();
            log.info("PDF loaded for OCR. Total pages to render: {}", totalPages);

            for (int pageNum = 0; pageNum < totalPages; pageNum++) {
                log.info("Rendering page {}/{} to image...", pageNum + 1, totalPages);
                BufferedImage image = pdfRenderer.renderImage(pageNum, renderScale);

                File tempImageFile = Files.createTempFile("gem-ocr-page-", ".png").toFile();
                try {
                    ImageIO.write(image, "PNG", tempImageFile);
                    pageTexts.add(runTesseractCli(tempImageFile));
                } finally {
                    if (tempImageFile.exists() && !tempImageFile.delete()) {
                        log.warn("Failed to delete temp OCR image: {}", tempImageFile.getAbsolutePath());
                    }
                }
            }
        }

        return String.join("\n--- PAGE BREAK ---\n", pageTexts);
    }

    private String runTesseractCli(File imageFile) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(
                tesseractCmd,
                imageFile.getAbsolutePath(),
                "stdout",
                "-l",
                ocrLanguage
        );
        pb.redirectErrorStream(true);

        log.info("Executing OCR command: {} {} stdout -l {}", tesseractCmd, imageFile.getName(), ocrLanguage);
        Process process = pb.start();

        StringBuilder textBuffer = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                textBuffer.append(line).append("\n");
            }
        }

        try {
            int exitCode = process.waitFor();
            if (exitCode != 0) {
                log.error("Tesseract exited with code {}. Output: {}", exitCode, textBuffer);
                throw new IOException("Tesseract OCR process failed with exit code " + exitCode);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("OCR process execution was interrupted", e);
        }

        return textBuffer.toString().trim();
    }
}
