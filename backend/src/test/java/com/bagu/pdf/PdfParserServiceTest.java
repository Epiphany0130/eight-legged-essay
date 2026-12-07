package com.bagu.pdf;

import com.bagu.config.AppProperties;
import com.bagu.storage.LocalImageStorageService;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class PdfParserServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void normalizeTextFixesKangxiRadicals() {
        String normalized = PdfParserService.normalizeText("⼩林⼋股⾯试题汇总");
        assertThat(normalized).isEqualTo("小林八股面试题汇总");
    }

    @Test
    void parseExtractsCategoriesQuestionsAndInterleavedImagesAndCleansUp() throws Exception {
        AppProperties props = new AppProperties();
        props.getStorage().setImageDir(tempDir.resolve("images").toString());
        props.getStorage().setImageUrlPrefix("/eightleggedessay/uploads/images");

        LocalImageStorageService storage = new LocalImageStorageService(props);
        PdfParserService parser = new PdfParserService(storage);

        File samplePdf = tempDir.resolve("sample.pdf").toFile();
        try (PDDocument doc = new PDDocument()) {
            PDPage page = new PDPage();
            doc.addPage(page);

            BufferedImage diagram = new BufferedImage(120, 80, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = diagram.createGraphics();
            g.setColor(Color.BLUE);
            g.fillRect(0, 0, 120, 80);
            g.dispose();
            var pdImage = LosslessFactory.createFromImage(doc, diagram);

            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                var boldFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
                var bodyFont = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

                cs.beginText();
                cs.setFont(boldFont, 20);
                cs.newLineAtOffset(50, 740);
                cs.showText("Java Basics");
                cs.endText();

                cs.beginText();
                cs.setFont(boldFont, 14);
                cs.newLineAtOffset(50, 700);
                cs.showText("What is JVM?");
                cs.endText();

                cs.beginText();
                cs.setFont(bodyFont, 10);
                cs.newLineAtOffset(50, 675);
                cs.showText("JVM executes Java bytecode across platforms as shown below.");
                cs.endText();

                cs.drawImage(pdImage, 50, 560, 120, 80);

                cs.beginText();
                cs.setFont(boldFont, 14);
                cs.newLineAtOffset(50, 520);
                cs.showText("What is HashMap?");
                cs.endText();

                cs.beginText();
                cs.setFont(bodyFont, 10);
                cs.newLineAtOffset(50, 495);
                cs.showText("HashMap uses an array of buckets plus linked lists or red-black trees.");
                cs.endText();
            }
            doc.save(samplePdf);
        }

        String draftId = "draft-test-1";
        PdfDtos.ParseResult result = parser.parse(samplePdf, draftId, "sample.pdf");

        assertThat(result.items()).hasSize(2);
        assertThat(result.imageUrls()).hasSize(1);
        assertThat(result.items().get(0).categoryName()).isEqualTo("Java Basics");
        assertThat(result.items().get(0).title()).isEqualTo("What is JVM?");
        assertThat(result.items().get(0).answerMarkdown()).contains("![配图](/eightleggedessay/uploads/images/draft-test-1/");
        assertThat(result.items().get(1).title()).isEqualTo("What is HashMap?");

        // Verify file actually saved on disk and deleted on cleanup
        Path draftFolder = tempDir.resolve("images").resolve(draftId);
        assertThat(Files.exists(draftFolder)).isTrue();
        storage.deleteDraftImages(draftId);
        assertThat(Files.exists(draftFolder)).isFalse();
    }
}
