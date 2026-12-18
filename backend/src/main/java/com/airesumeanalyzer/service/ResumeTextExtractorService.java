package com.airesumeanalyzer.service;

import com.airesumeanalyzer.exception.BadRequestException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;

@Service
public class ResumeTextExtractorService {

    private static final Set<String> SUPPORTED_EXTENSIONS = Set.of("pdf", "docx", "txt", "md");
    private static final int MAX_EXTRACTED_CHARS = 60_000;

    public ExtractionResult extract(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Resume file is required and cannot be empty.");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename().trim() : "resume.txt";
        String extension = resolveExtension(originalName);
        if (!SUPPORTED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException("Unsupported file format '." + extension + "'. Supported formats: PDF, DOCX, TXT, MD.");
        }

        try {
            byte[] bytes = file.getBytes();
            String rawText = switch (extension) {
                case "pdf" -> extractPdf(bytes);
                case "docx" -> extractDocx(bytes);
                default -> new String(bytes, StandardCharsets.UTF_8);
            };

            String normalized = normalizeText(rawText);
            if (normalized.isBlank()) {
                throw new BadRequestException("Could not extract readable text from '" + originalName + "'. Ensure the file is not image-only or corrupted.");
            }
            if (normalized.length() > MAX_EXTRACTED_CHARS) {
                normalized = normalized.substring(0, MAX_EXTRACTED_CHARS);
            }

            return new ExtractionResult(originalName, extension.toUpperCase(Locale.ROOT), file.getSize(), normalized);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new BadRequestException("Failed to read resume file '" + originalName + "': " + ex.getMessage());
        }
    }

    private String extractPdf(byte[] bytes) throws IOException {
        try (PDDocument document = Loader.loadPDF(bytes)) {
            PDFTextStripper stripper = new PDFTextStripper();
            return stripper.getText(document);
        }
    }

    private String extractDocx(byte[] bytes) throws IOException {
        try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes);
             XWPFDocument doc = new XWPFDocument(bais);
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            return extractor.getText();
        }
    }

    private String resolveExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot < 0 || lastDot == filename.length() - 1) {
            return "";
        }
        return filename.substring(lastDot + 1).toLowerCase(Locale.ROOT);
    }

    private String normalizeText(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\r\n", "\n")
                .replaceAll("[\\t\\x0B\\f]+", " ")
                .replaceAll("\n{3,}", "\n\n")
                .trim();
    }

    public record ExtractionResult(String filename, String fileType, long fileSizeBytes, String text) {
    }
}
