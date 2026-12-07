package com.bagu.pdf;

import com.bagu.storage.ImageStorageService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.contentstream.PDFGraphicsStreamEngine;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.io.RandomAccessReadBufferedFile;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.graphics.image.PDImage;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.apache.pdfbox.util.Matrix;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

@Service
public class PdfParserService {
    private static final Pattern PURE_PAGE_NUM = Pattern.compile("^\\d{1,4}$");
    private static final Pattern NUMBERED_Q = Pattern.compile("^(\\d+[.、)）]|Q\\d*[:：]|问[:：]|###+\\s*).+");
    private static final Pattern SECTION_KEYWORDS = Pattern.compile(
            ".*(面试题|面试篇|基础篇|进阶篇|原理篇|实战篇|Java基础|Java集合|Java并发|JVM|Java虚拟机|Spring|MySQL|Redis|网络|操作系统|消息队列|分布式).*"
    );

    private final ImageStorageService imageStorageService;

    public PdfParserService(ImageStorageService imageStorageService) {
        this.imageStorageService = imageStorageService;
    }

    public PdfDtos.ParseResult parse(File pdfFile, String draftId, String fallbackCategory) throws IOException {
        List<Block> allBlocks = new ArrayList<>();
        List<String> savedImageUrls = new ArrayList<>();
        Map<String, Integer> imageHashCounts = new HashMap<>();
        Map<String, String> imageHashToUrl = new HashMap<>();
        int[] imgSeq = {0};

        try (PDDocument doc = Loader.loadPDF(
                new RandomAccessReadBufferedFile(pdfFile),
                IOUtils.createTempFileOnlyStreamCache()
        )) {
            int totalPages = doc.getNumberOfPages();
            for (int pageIdx = 0; pageIdx < totalPages; pageIdx++) {
                PDPage page = doc.getPage(pageIdx);
                float pageHeight = page.getMediaBox().getHeight();

                LineStripper stripper = new LineStripper();
                stripper.setStartPage(pageIdx + 1);
                stripper.setEndPage(pageIdx + 1);
                stripper.setSortByPosition(true);
                stripper.getText(doc);

                ImageCollector imgCollector = new ImageCollector(page, pageHeight);
                imgCollector.processPage(page);

                List<Block> pageBlocks = new ArrayList<>();
                for (TextLine line : stripper.lines) {
                    String normalized = normalizeText(line.text);
                    if (normalized.isEmpty() || PURE_PAGE_NUM.matcher(normalized).matches()) {
                        continue;
                    }
                    pageBlocks.add(Block.text(pageIdx, line.yTop, normalized, line.fontSize, line.bold));
                }

                for (ExtractedImage img : imgCollector.images) {
                    if (img.width < 48 || img.height < 48) {
                        continue;
                    }
                    String hash = sha256Hex(img.bytes);
                    int count = imageHashCounts.merge(hash, 1, Integer::sum);
                    if (count > 3) {
                        // Likely repeated watermark/logo/QR banner
                        continue;
                    }
                    String url = imageHashToUrl.get(hash);
                    if (url == null) {
                        imgSeq[0]++;
                        String filename = "p" + (pageIdx + 1) + "_img" + imgSeq[0] + "." + img.ext;
                        url = imageStorageService.saveImage(draftId, filename, img.bytes);
                        imageHashToUrl.put(hash, url);
                        savedImageUrls.add(url);
                    }
                    pageBlocks.add(Block.image(pageIdx, img.yTop, url));
                }

                pageBlocks.sort(Comparator.comparingDouble(b -> b.yTop));
                allBlocks.addAll(pageBlocks);
            }
        }

        List<PdfDtos.ParsedQuestionItem> items = splitBlocksIntoQuestions(allBlocks, fallbackCategory);
        return new PdfDtos.ParseResult(items, savedImageUrls);
    }

    static String normalizeText(String raw) {
        if (raw == null) return "";
        String nfkc = Normalizer.normalize(raw, Normalizer.Form.NFKC);
        return nfkc.replace('\u00A0', ' ').trim();
    }

    private List<PdfDtos.ParsedQuestionItem> splitBlocksIntoQuestions(List<Block> blocks, String fallbackCategory) {
        float bodyFontSize = estimateBodyFontSize(blocks);
        float categoryThreshold = bodyFontSize * 1.55f;
        float questionThreshold = bodyFontSize * 1.15f;

        String defaultCat = (fallbackCategory != null && !fallbackCategory.isBlank())
                ? fallbackCategory.replaceFirst("(?i)\\.pdf$", "").trim()
                : "默认分类";

        String currentCategory = defaultCat;
        String currentTitle = null;
        StringBuilder currentAnswer = new StringBuilder();
        List<PdfDtos.ParsedQuestionItem> items = new ArrayList<>();

        for (Block b : blocks) {
            if (b.isImage) {
                if (currentTitle != null) {
                    if (!currentAnswer.isEmpty()) currentAnswer.append("\n\n");
                    currentAnswer.append("![配图](").append(b.imageUrl).append(")\n");
                }
                continue;
            }

            String text = b.text;
            if (isBoilerplateLine(text)) {
                continue;
            }

            boolean isLargeHeading = b.fontSize >= categoryThreshold && text.length() <= 60;
            boolean isQuestionHeading = isQuestionLine(b, questionThreshold, categoryThreshold);

            if (isLargeHeading && !text.endsWith("？") && !text.endsWith("?")) {
                String major = detectMajorCategory(text);
                if (major != null) {
                    flushQuestion(items, currentCategory, currentTitle, currentAnswer);
                    currentTitle = null;
                    currentAnswer.setLength(0);
                    currentCategory = major;
                    continue;
                }
                // Non-major large headings stay inside the current major category
                if (currentTitle == null && (SECTION_KEYWORDS.matcher(text).matches() || text.length() <= 30)) {
                    currentCategory = cleanHeading(text);
                    continue;
                }
            }

            if (isQuestionHeading) {
                flushQuestion(items, currentCategory, currentTitle, currentAnswer);
                currentTitle = cleanHeading(text);
                currentAnswer.setLength(0);
                continue;
            }

            if (currentTitle != null) {
                if (!currentAnswer.isEmpty()) {
                    currentAnswer.append("\n");
                }
                currentAnswer.append(text);
            }
        }
        flushQuestion(items, currentCategory, currentTitle, currentAnswer);
        return items;
    }

    private boolean isQuestionLine(Block b, float questionThreshold, float categoryThreshold) {
        String text = b.text;
        if (text.length() < 3 || text.length() > 120) {
            return false;
        }
        if (b.fontSize >= questionThreshold && b.fontSize < categoryThreshold) {
            return true;
        }
        if ((text.endsWith("？") || text.endsWith("?")) && (b.bold || b.fontSize >= questionThreshold * 0.96f || text.length() <= 55)) {
            // Avoid body sentences that happen to be rhetorical questions unless bold/heading-sized or concise
            if (b.bold || b.fontSize >= questionThreshold * 0.96f || NUMBERED_Q.matcher(text).matches()) {
                return true;
            }
        }
        if (NUMBERED_Q.matcher(text).matches() && (text.endsWith("？") || text.endsWith("?") || b.bold)) {
            return true;
        }
        return false;
    }

    private boolean isBoilerplateLine(String text) {
        return text.startsWith("在线网站阅读")
                || text.startsWith("登记飞书表格")
                || text.equals("面试题名称")
                || text.equals("题目数量")
                || text.equals("字数统计")
                || text.matches("^\\d+\\s*题$")
                || text.matches("^[\\d.]+w\\s*字$");
    }

    static String detectMajorCategory(String heading) {
        if (heading == null) return null;
        String s = heading.trim();
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.contains("java基础") || lower.contains("java 基础") || lower.equals("javase") || lower.equals("java basics")) return "JavaSE";
        if (lower.contains("java集合") || lower.contains("java 集合") || lower.contains("集合面试题")) return "Java集合";
        if (lower.contains("java并发") || lower.contains("java 并发") || lower.contains("并发编程")) return "Java并发";
        if (lower.contains("jvm") || lower.contains("java虚拟机") || lower.contains("java 虚拟机")) return "JVM";
        if (lower.contains("spring")) return "Spring";
        if (lower.contains("mysql")) return "MySQL";
        if (lower.contains("redis")) return "Redis";
        if (lower.contains("消息队列") || lower.contains("kafka") || lower.contains("rabbitmq") || lower.contains("rocketmq")) return "消息队列";
        if (lower.contains("计算机网络") || lower.contains("网络面试题")) return "计算机网络";
        if (lower.contains("操作系统")) return "操作系统";
        if (lower.contains("分布式")) return "分布式";
        if (lower.contains("系统设计")) return "系统设计";
        return null;
    }

    private String cleanHeading(String text) {
        return text.replaceFirst("^#+\\s*", "").trim();
    }

    private void flushQuestion(List<PdfDtos.ParsedQuestionItem> items, String category, String title, StringBuilder answer) {
        if (title == null || title.isBlank()) {
            return;
        }
        String ans = answer.toString().trim();
        if (ans.length() < 8) {
            // Skip TOC lines or empty headings with no real answer body
            return;
        }
        items.add(new PdfDtos.ParsedQuestionItem(category, title, ans));
    }

    private float estimateBodyFontSize(List<Block> blocks) {
        Map<Integer, Integer> freq = new HashMap<>();
        for (Block b : blocks) {
            if (!b.isImage && b.text.length() >= 15) {
                int bucket = Math.round(b.fontSize * 2); // 0.5pt precision
                freq.merge(bucket, b.text.length(), Integer::sum);
            }
        }
        return freq.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .map(e -> e.getKey() / 2.0f)
                .orElse(11.0f);
    }

    private String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(bytes);
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(Arrays.hashCode(bytes));
        }
    }

    private record TextLine(float yTop, String text, float fontSize, boolean bold) {}

    private record ExtractedImage(float yTop, int width, int height, byte[] bytes, String ext) {}

    private record Block(int page, float yTop, boolean isImage, String text, float fontSize, boolean bold, String imageUrl) {
        static Block text(int page, float yTop, String text, float fontSize, boolean bold) {
            return new Block(page, yTop, false, text, fontSize, bold, null);
        }
        static Block image(int page, float yTop, String imageUrl) {
            return new Block(page, yTop, true, null, 0f, false, imageUrl);
        }
    }

    private static class LineStripper extends PDFTextStripper {
        final List<TextLine> lines = new ArrayList<>();

        @Override
        protected void writeString(String text, List<TextPosition> textPositions) throws IOException {
            if (text == null || text.isBlank() || textPositions == null || textPositions.isEmpty()) {
                return;
            }
            float maxFont = 0f;
            boolean bold = false;
            float y = textPositions.getFirst().getYDirAdj();
            for (TextPosition tp : textPositions) {
                float sz = tp.getFontSizeInPt();
                if (sz <= 0) sz = tp.getFontSize();
                if (sz > maxFont) maxFont = sz;
                if (tp.getFont() != null && tp.getFont().getName() != null) {
                    String fn = tp.getFont().getName().toLowerCase(Locale.ROOT);
                    if (fn.contains("bold") || fn.contains("semibold") || fn.contains("medium") || fn.contains("heavy")) {
                        bold = true;
                    }
                }
            }
            lines.add(new TextLine(y, text, maxFont, bold));
        }
    }

    private static class ImageCollector extends PDFGraphicsStreamEngine {
        final float pageHeight;
        final List<ExtractedImage> images = new ArrayList<>();

        ImageCollector(PDPage page, float pageHeight) {
            super(page);
            this.pageHeight = pageHeight;
        }

        @Override
        public void drawImage(PDImage pdImage) throws IOException {
            if (pdImage instanceof PDImageXObject ximg) {
                BufferedImage bim = ximg.getImage();
                if (bim == null) return;
                Matrix ctm = getGraphicsState().getCurrentTransformationMatrix();
                float yTop = Math.max(0f, pageHeight - ctm.getTranslateY() - Math.abs(ctm.getScalingFactorY()));
                String ext = bim.getColorModel().hasAlpha() ? "png" : "jpg";
                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                ImageIO.write(bim, ext, baos);
                images.add(new ExtractedImage(yTop, bim.getWidth(), bim.getHeight(), baos.toByteArray(), ext));
            }
        }

        @Override public void appendRectangle(Point2D p0, Point2D p1, Point2D p2, Point2D p3) {}
        @Override public void clip(int windingRule) {}
        @Override public void moveTo(float x, float y) {}
        @Override public void lineTo(float x, float y) {}
        @Override public void curveTo(float x1, float y1, float x2, float y2, float x3, float y3) {}
        @Override public Point2D getCurrentPoint() { return new Point2D.Float(0, 0); }
        @Override public void closePath() {}
        @Override public void endPath() {}
        @Override public void strokePath() {}
        @Override public void fillPath(int windingRule) {}
        @Override public void fillAndStrokePath(int windingRule) {}
        @Override public void shadingFill(COSName shadingName) {}
    }
}
