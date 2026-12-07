package com.bagu.question;

import com.bagu.category.CategoryEntity;
import com.bagu.category.CategoryMapper;
import com.bagu.common.ApiException;
import com.bagu.progress.MasteryStatus;
import com.bagu.progress.UserQuestionProgressEntity;
import com.bagu.progress.UserQuestionProgressMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class QuestionService {
    private final CategoryMapper categoryMapper;
    private final QuestionMapper questionMapper;
    private final UserQuestionProgressMapper progressMapper;

    public QuestionService(
            CategoryMapper categoryMapper,
            QuestionMapper questionMapper,
            UserQuestionProgressMapper progressMapper
    ) {
        this.categoryMapper = categoryMapper;
        this.questionMapper = questionMapper;
        this.progressMapper = progressMapper;
    }

    public List<QuestionDtos.CategoryStats> listCategoriesWithStats(Long userId) {
        List<CategoryEntity> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<CategoryEntity>().orderByAsc(CategoryEntity::getSortOrder, CategoryEntity::getId)
        );
        List<QuestionEntity> allQuestions = questionMapper.selectList(
                new LambdaQueryWrapper<QuestionEntity>().select(QuestionEntity::getId, QuestionEntity::getCategoryId)
        );
        Map<Long, String> progressMap = loadProgressMap(userId);
        Map<Long, List<QuestionEntity>> byCat = allQuestions.stream()
                .collect(Collectors.groupingBy(QuestionEntity::getCategoryId));

        return categories.stream().map(cat -> {
            List<QuestionEntity> qs = byCat.getOrDefault(cat.getId(), List.of());
            long mastered = 0, vague = 0, unknown = 0, unpracticed = 0;
            for (QuestionEntity q : qs) {
                String status = progressMap.getOrDefault(q.getId(), MasteryStatus.UNPRACTICED.name());
                switch (status) {
                    case "MASTERED" -> mastered++;
                    case "VAGUE" -> vague++;
                    case "UNKNOWN" -> unknown++;
                    default -> unpracticed++;
                }
            }
            return new QuestionDtos.CategoryStats(
                    cat.getId(), cat.getName(), cat.getSortOrder(),
                    qs.size(), mastered, vague, unknown, unpracticed
            );
        }).toList();
    }

    public QuestionDtos.QuestionListResponse listQuestions(
            Long userId,
            Long categoryId,
            String masteryStatus,
            String keyword
    ) {
        List<QuestionDtos.QuestionSummary> filtered = getFilteredSummaries(userId, categoryId, masteryStatus, keyword);
        return new QuestionDtos.QuestionListResponse(filtered, filtered.size());
    }

    public QuestionDtos.QuestionDetail drawNext(
            Long userId,
            Long categoryId,
            String masteryStatus,
            String mode,
            Long currentQuestionId
    ) {
        List<QuestionDtos.QuestionSummary> candidates = getFilteredSummaries(userId, categoryId, masteryStatus, null);
        if (candidates.isEmpty()) {
            throw ApiException.notFound("当前筛选条件下没有题目");
        }

        QuestionDtos.QuestionSummary chosen;
        boolean random = "RANDOM".equalsIgnoreCase(mode);
        if (random) {
            List<QuestionDtos.QuestionSummary> pool = candidates;
            if (currentQuestionId != null && candidates.size() > 1) {
                pool = candidates.stream().filter(q -> !q.id().equals(currentQuestionId)).toList();
            }
            chosen = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        } else {
            if (currentQuestionId == null) {
                chosen = candidates.getFirst();
            } else {
                int idx = -1;
                for (int i = 0; i < candidates.size(); i++) {
                    if (candidates.get(i).id().equals(currentQuestionId)) {
                        idx = i;
                        break;
                    }
                }
                chosen = (idx >= 0 && idx + 1 < candidates.size()) ? candidates.get(idx + 1) : candidates.getFirst();
            }
        }
        return getQuestionDetail(userId, chosen.id());
    }

    public QuestionDtos.QuestionDetail getQuestionDetail(Long userId, Long questionId) {
        QuestionEntity q = questionMapper.selectById(questionId);
        if (q == null) {
            throw ApiException.notFound("题目不存在");
        }
        CategoryEntity cat = categoryMapper.selectById(q.getCategoryId());
        String catName = cat != null ? cat.getName() : "未分类";
        UserQuestionProgressEntity progress = progressMapper.selectOne(
                new LambdaQueryWrapper<UserQuestionProgressEntity>()
                        .eq(UserQuestionProgressEntity::getUserId, userId)
                        .eq(UserQuestionProgressEntity::getQuestionId, questionId)
        );
        String status = progress != null ? progress.getMasteryStatus() : MasteryStatus.UNPRACTICED.name();
        return new QuestionDtos.QuestionDetail(
                q.getId(), q.getCategoryId(), catName,
                q.getTitle(), q.getAnswerMarkdown(), q.getSourceFile(),
                status, q.getSortOrder()
        );
    }

    public QuestionDtos.QuestionDetail updateMastery(Long userId, Long questionId, String statusRaw) {
        QuestionEntity q = questionMapper.selectById(questionId);
        if (q == null) {
            throw ApiException.notFound("题目不存在");
        }
        MasteryStatus status;
        try {
            status = MasteryStatus.fromString(statusRaw);
        } catch (IllegalArgumentException ex) {
            throw ApiException.badRequest("无效的掌握度状态: " + statusRaw);
        }

        UserQuestionProgressEntity existing = progressMapper.selectOne(
                new LambdaQueryWrapper<UserQuestionProgressEntity>()
                        .eq(UserQuestionProgressEntity::getUserId, userId)
                        .eq(UserQuestionProgressEntity::getQuestionId, questionId)
        );
        LocalDateTime now = LocalDateTime.now();
        if (existing == null) {
            UserQuestionProgressEntity p = new UserQuestionProgressEntity();
            p.setUserId(userId);
            p.setQuestionId(questionId);
            p.setMasteryStatus(status.name());
            p.setLastPracticedAt(now);
            p.setUpdatedAt(now);
            progressMapper.insert(p);
        } else {
            existing.setMasteryStatus(status.name());
            existing.setLastPracticedAt(now);
            existing.setUpdatedAt(now);
            progressMapper.updateById(existing);
        }
        return getQuestionDetail(userId, questionId);
    }

    // --- Admin CRUD ---

    public CategoryEntity createCategory(QuestionDtos.CategoryRequest req) {
        String name = req.name().trim();
        CategoryEntity existing = categoryMapper.selectOne(
                new LambdaQueryWrapper<CategoryEntity>().eq(CategoryEntity::getName, name)
        );
        if (existing != null) {
            throw ApiException.badRequest("分类名称已存在");
        }
        CategoryEntity cat = new CategoryEntity();
        cat.setName(name);
        cat.setSortOrder(req.sortOrder() != null ? req.sortOrder() : 0);
        cat.setCreatedAt(LocalDateTime.now());
        categoryMapper.insert(cat);
        return cat;
    }

    public CategoryEntity getOrCreateCategory(String name, int defaultSort) {
        String clean = name == null || name.isBlank() ? "默认分类" : name.trim();
        CategoryEntity existing = categoryMapper.selectOne(
                new LambdaQueryWrapper<CategoryEntity>().eq(CategoryEntity::getName, clean)
        );
        if (existing != null) {
            return existing;
        }
        CategoryEntity cat = new CategoryEntity();
        cat.setName(clean);
        cat.setSortOrder(defaultSort);
        cat.setCreatedAt(LocalDateTime.now());
        categoryMapper.insert(cat);
        return cat;
    }

    public CategoryEntity updateCategory(Long id, QuestionDtos.CategoryRequest req) {
        CategoryEntity cat = categoryMapper.selectById(id);
        if (cat == null) {
            throw ApiException.notFound("分类不存在");
        }
        cat.setName(req.name().trim());
        if (req.sortOrder() != null) {
            cat.setSortOrder(req.sortOrder());
        }
        categoryMapper.updateById(cat);
        return cat;
    }

    public void deleteCategory(Long id) {
        if (categoryMapper.selectById(id) == null) {
            throw ApiException.notFound("分类不存在");
        }
        categoryMapper.deleteById(id);
    }

    public QuestionEntity createQuestion(QuestionDtos.AdminQuestionRequest req) {
        if (categoryMapper.selectById(req.categoryId()) == null) {
            throw ApiException.badRequest("分类不存在");
        }
        QuestionEntity q = new QuestionEntity();
        q.setCategoryId(req.categoryId());
        q.setTitle(req.title().trim());
        q.setAnswerMarkdown(req.answerMarkdown());
        q.setSourceFile(req.sourceFile());
        q.setSortOrder(req.sortOrder() != null ? req.sortOrder() : 0);
        q.setCreatedAt(LocalDateTime.now());
        q.setUpdatedAt(LocalDateTime.now());
        questionMapper.insert(q);
        return q;
    }

    public QuestionEntity updateQuestion(Long id, QuestionDtos.AdminQuestionRequest req) {
        QuestionEntity q = questionMapper.selectById(id);
        if (q == null) {
            throw ApiException.notFound("题目不存在");
        }
        if (categoryMapper.selectById(req.categoryId()) == null) {
            throw ApiException.badRequest("分类不存在");
        }
        q.setCategoryId(req.categoryId());
        q.setTitle(req.title().trim());
        q.setAnswerMarkdown(req.answerMarkdown());
        if (req.sourceFile() != null) {
            q.setSourceFile(req.sourceFile());
        }
        if (req.sortOrder() != null) {
            q.setSortOrder(req.sortOrder());
        }
        q.setUpdatedAt(LocalDateTime.now());
        questionMapper.updateById(q);
        return q;
    }

    public void deleteQuestion(Long id) {
        QuestionEntity q = questionMapper.selectById(id);
        if (q == null) {
            throw ApiException.notFound("题目不存在");
        }
        questionMapper.deleteById(id);
    }

    private List<QuestionDtos.QuestionSummary> getFilteredSummaries(
            Long userId,
            Long categoryId,
            String masteryStatus,
            String keyword
    ) {
        LambdaQueryWrapper<QuestionEntity> qw = new LambdaQueryWrapper<QuestionEntity>()
                .select(QuestionEntity::getId, QuestionEntity::getCategoryId, QuestionEntity::getTitle, QuestionEntity::getSortOrder)
                .orderByAsc(QuestionEntity::getCategoryId, QuestionEntity::getSortOrder, QuestionEntity::getId);
        if (categoryId != null) {
            qw.eq(QuestionEntity::getCategoryId, categoryId);
        }
        if (keyword != null && !keyword.isBlank()) {
            qw.like(QuestionEntity::getTitle, keyword.trim());
        }
        List<QuestionEntity> questions = questionMapper.selectList(qw);
        List<CategoryEntity> allCats = categoryMapper.selectList(null);
        Map<Long, String> catNames = allCats.stream()
                .collect(Collectors.toMap(CategoryEntity::getId, CategoryEntity::getName, (a, b) -> a));
        Map<Long, Integer> catSortOrders = allCats.stream()
                .collect(Collectors.toMap(
                        CategoryEntity::getId,
                        c -> c.getSortOrder() != null ? c.getSortOrder() : Integer.MAX_VALUE,
                        (a, b) -> a
                ));
        questions.sort(Comparator
                .comparingInt((QuestionEntity q) -> catSortOrders.getOrDefault(q.getCategoryId(), Integer.MAX_VALUE))
                .thenComparingInt(q -> q.getSortOrder() != null ? q.getSortOrder() : 0)
                .thenComparingLong(QuestionEntity::getId));
        Map<Long, String> progressMap = loadProgressMap(userId);

        Set<String> statusFilter = null;
        if (masteryStatus != null && !masteryStatus.isBlank() && !"ALL".equalsIgnoreCase(masteryStatus)) {
            statusFilter = Arrays.stream(masteryStatus.split(","))
                    .map(s -> s.trim().toUpperCase())
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toSet());
        }

        List<QuestionDtos.QuestionSummary> result = new ArrayList<>();
        for (QuestionEntity q : questions) {
            String status = progressMap.getOrDefault(q.getId(), MasteryStatus.UNPRACTICED.name());
            if (statusFilter != null && !statusFilter.contains(status)) {
                continue;
            }
            result.add(new QuestionDtos.QuestionSummary(
                    q.getId(),
                    q.getCategoryId(),
                    catNames.getOrDefault(q.getCategoryId(), "未分类"),
                    q.getTitle(),
                    status,
                    q.getSortOrder()
            ));
        }
        return result;
    }

    private Map<Long, String> loadProgressMap(Long userId) {
        if (userId == null) {
            return Map.of();
        }
        return progressMapper.selectList(
                new LambdaQueryWrapper<UserQuestionProgressEntity>().eq(UserQuestionProgressEntity::getUserId, userId)
        ).stream().collect(Collectors.toMap(
                UserQuestionProgressEntity::getQuestionId,
                UserQuestionProgressEntity::getMasteryStatus,
                (a, b) -> b
        ));
    }
}
