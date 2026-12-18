package com.airesumeanalyzer.service;

import com.airesumeanalyzer.exception.BadRequestException;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ResumeTextExtractorServiceTest {

    private final ResumeTextExtractorService extractor = new ResumeTextExtractorService();

    @Test
    void extractsTxtResume() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "resume.txt",
                "text/plain",
                "Jane Doe\nJava Spring Boot Developer\nSkills: Java, MySQL, React".getBytes(StandardCharsets.UTF_8)
        );

        var result = extractor.extract(file);
        assertThat(result.fileType()).isEqualTo("TXT");
        assertThat(result.text()).contains("Java Spring Boot Developer");
    }

    @Test
    void extractsPdfResume() throws Exception {
        byte[] pdfBytes;
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("Alex Mercer - Senior Java Engineer - Spring Boot and MySQL");
                cs.endText();
            }
            doc.save(baos);
            pdfBytes = baos.toByteArray();
        }

        MockMultipartFile file = new MockMultipartFile("file", "alex.pdf", "application/pdf", pdfBytes);
        var result = extractor.extract(file);
        assertThat(result.fileType()).isEqualTo("PDF");
        assertThat(result.text()).contains("Alex Mercer");
        assertThat(result.text()).contains("Spring Boot");
    }

    @Test
    void extractsDocxResume() throws Exception {
        byte[] docxBytes;
        try (XWPFDocument doc = new XWPFDocument(); ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            var p = doc.createParagraph();
            p.createRun().setText("Priya Sharma - React.js and Gemini AI Engineer");
            doc.write(baos);
            docxBytes = baos.toByteArray();
        }

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "priya.docx",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                docxBytes
        );
        var result = extractor.extract(file);
        assertThat(result.fileType()).isEqualTo("DOCX");
        assertThat(result.text()).contains("Priya Sharma");
    }

    @Test
    void rejectsUnsupportedExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "resume.exe", "application/octet-stream", "abc".getBytes());
        assertThatThrownBy(() -> extractor.extract(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsupported file format");
    }

    @Test
    void rejectsEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.txt", "text/plain", new byte[0]);
        assertThatThrownBy(() -> extractor.extract(file))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("cannot be empty");
    }
}
