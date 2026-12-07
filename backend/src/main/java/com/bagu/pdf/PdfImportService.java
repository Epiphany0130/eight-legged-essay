package com.bagu.pdf;

import com.bagu.category.CategoryEntity;
import com.bagu.common.ApiException;
import com.bagu.question.QuestionEntity;
import com.bagu.question.QuestionMapper;
import com.bagu.question.QuestionService;
import com.bagu.storage.ImageStorageService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Service
public class PdfImportService {
    private final PdfImportDraftMapper draftMapper;
    private final PdfParserService parserService;
    private final QuestionService questionService;
    private final QuestionMapper questionMapper;
    private final ImageStorageService imageStorageService;
    private final ObjectMapper objectMapper;
    // Concurrency = 1 to protect small-VPS RAM during large PDF parsing
    private final ExecutorService parseExecutor = Executors.newSingleThreadExecutor();

    public PdfImportService(
            PdfImportDraftMapper draftMapper,
            PdfParserService parserService,
            QuestionService questionService,
            QuestionMapper questionMapper,
            ImageStorageService imageStorageService,
            ObjectMapper objectMapper
    ) {
        this.draftMapper = draftMapper;
        this.parserService = parserService;
        this.questionService = questionService;
        this.questionMapper = questionMapper;
        this.imageStorageService = imageStorageService;
        this.objectMapper = objectMapper;
    }

    public PdfDtos.DraftResponse submitPdf(Long adminUserId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("请上传 PDF 文件");
        }
        String fileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "upload.pdf";
        if (!fileName.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw ApiException.badRequest("仅支持 .pdf 格式文件");
        }

        String draftId = UUID.randomUUID().toString();
        File tempFile;
        try {
            tempFile = Files.createTempFile("bagu-pdf-" + draftId, ".pdf").toFile();
            file.transferTo(tempFile);
        } catch (IOException e) {
            throw ApiException.badRequest("保存上传文件失败: " + e.getMessage());
        }

        PdfImportDraftEntity draft = new PdfImportDraftEntity();
        draft.setId(draftId);
        draft.setAdminUserId(adminUserId);
        draft.setFileName(fileName);
        draft.setStatus("PARSING");
        draft.setCreatedAt(LocalDateTime.now());
        draft.setUpdatedAt(LocalDateTime.now());
        draftMapper.insert(draft);

        parseExecutor.submit(() -> runParseJob(draftId, tempFile, fileName));
        return new PdfDtos.DraftResponse(draftId, fileName, "PARSING", null, List.of(), 0, 0);
    }

    void runParseJob(String draftId, File tempFile, String fileName) {
        try {
            PdfDtos.ParseResult result = parserService.parse(tempFile, draftId, fileName);
            PdfImportDraftEntity draft = draftMapper.selectById(draftId);
            if (draft == null || "DISCARDED".equals(draft.getStatus())) {
                imageStorageService.deleteDraftImages(draftId);
                return;
            }
            draft.setParsedPayloadJson(objectMapper.writeValueAsString(result.items()));
            draft.setImagePathsJson(objectMapper.writeValueAsString(result.imageUrls()));
            draft.setStatus("READY");
            draft.setUpdatedAt(LocalDateTime.now());
            draftMapper.updateById(draft);
        } catch (Exception e) {
            PdfImportDraftEntity draft = draftMapper.selectById(draftId);
            if (draft != null) {
                draft.setStatus("FAILED");
                draft.setErrorMessage(e.getMessage() != null ? e.getMessage() : "PDF 解析失败");
                draft.setUpdatedAt(LocalDateTime.now());
                draftMapper.updateById(draft);
            }
            imageStorageService.deleteDraftImages(draftId);
        } finally {
            try {
                Files.deleteIfExists(tempFile.toPath());
            } catch (IOException ignored) {
            }
        }
    }

    public PdfDtos.DraftResponse getDraft(String draftId) {
        PdfImportDraftEntity draft = draftMapper.selectById(draftId);
        if (draft == null) {
            throw ApiException.notFound("解析草稿不存在");
        }
        List<PdfDtos.ParsedQuestionItem> items = readJsonList(draft.getParsedPayloadJson(), new TypeReference<>() {});
        List<String> images = readJsonList(draft.getImagePathsJson(), new TypeReference<>() {});
        return new PdfDtos.DraftResponse(
                draft.getId(), draft.getFileName(), draft.getStatus(),
                draft.getErrorMessage(), items, items.size(), images.size()
        );
    }

    public PdfDtos.ConfirmImportResponse confirmDraft(String draftId, PdfDtos.ConfirmImportRequest req) {
        PdfImportDraftEntity draft = draftMapper.selectById(draftId);
        if (draft == null) {
            throw ApiException.notFound("解析草稿不存在");
        }
        if (!"READY".equals(draft.getStatus())) {
            throw ApiException.badRequest("当前草稿状态不可入库: " + draft.getStatus());
        }

        int inserted = 0, updated = 0, skipped = 0;
        Map<String, CategoryEntity> catCache = new HashMap<>();
        int catSort = 10;
        int qSort = 1;
        StringBuilder allConfirmedContent = new StringBuilder();

        for (PdfDtos.ParsedQuestionItem item : req.items()) {
            if (item.title() == null || item.title().isBlank() || item.answerMarkdown() == null || item.answerMarkdown().isBlank()) {
                continue;
            }
            String catName = (item.categoryName() == null || item.categoryName().isBlank()) ? "默认分类" : item.categoryName().trim();
            final int sortForCat = catSort;
            CategoryEntity cat = catCache.computeIfAbsent(catName, k -> questionService.getOrCreateCategory(k, sortForCat));
            catSort += 10;

            String title = item.title().trim();
            QuestionEntity existing = questionMapper.selectOne(
                    new LambdaQueryWrapper<QuestionEntity>()
                            .eq(QuestionEntity::getCategoryId, cat.getId())
                            .eq(QuestionEntity::getTitle, title)
            );
            allConfirmedContent.append(item.answerMarkdown()).append("\n");

            if (existing != null) {
                if (req.overwriteDuplicates()) {
                    existing.setAnswerMarkdown(item.answerMarkdown());
                    existing.setSourceFile(draft.getFileName());
                    existing.setUpdatedAt(LocalDateTime.now());
                    questionMapper.updateById(existing);
                    updated++;
                } else {
                    skipped++;
                }
            } else {
                QuestionEntity q = new QuestionEntity();
                q.setCategoryId(cat.getId());
                q.setTitle(title);
                q.setAnswerMarkdown(item.answerMarkdown());
                q.setSourceFile(draft.getFileName());
                q.setSortOrder(qSort++);
                q.setCreatedAt(LocalDateTime.now());
                q.setUpdatedAt(LocalDateTime.now());
                questionMapper.insert(q);
                inserted++;
            }
        }

        // Clean up any extracted images not referenced by confirmed answers
        List<String> extractedImages = readJsonList(draft.getImagePathsJson(), new TypeReference<>() {});
        String confirmedStr = allConfirmedContent.toString();
        int cleaned = 0;
        for (String imgUrl : extractedImages) {
            if (!confirmedStr.contains(imgUrl)) {
                imageStorageService.deleteImageByUrl(imgUrl);
                cleaned++;
            }
        }

        draft.setStatus("CONFIRMED");
        draft.setUpdatedAt(LocalDateTime.now());
        draftMapper.updateById(draft);
        return new PdfDtos.ConfirmImportResponse(inserted, updated, skipped, cleaned);
    }

    public void discardDraft(String draftId) {
        PdfImportDraftEntity draft = draftMapper.selectById(draftId);
        if (draft == null) {
            throw ApiException.notFound("解析草稿不存在");
        }
        draft.setStatus("DISCARDED");
        draft.setUpdatedAt(LocalDateTime.now());
        draftMapper.updateById(draft);
        imageStorageService.deleteDraftImages(draftId);
    }

    private <T> List<T> readJsonList(String json, TypeReference<List<T>> typeRef) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, typeRef);
        } catch (Exception e) {
            return List.of();
        }
    }
}
