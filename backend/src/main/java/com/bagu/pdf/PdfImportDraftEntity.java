package com.bagu.pdf;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;

@TableName("pdf_import_drafts")
public class PdfImportDraftEntity {
    @TableId
    private String id;
    private Long adminUserId;
    private String fileName;
    private String parsedPayloadJson;
    private String imagePathsJson;
    private String status;
    private String errorMessage;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public Long getAdminUserId() { return adminUserId; }
    public void setAdminUserId(Long adminUserId) { this.adminUserId = adminUserId; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getParsedPayloadJson() { return parsedPayloadJson; }
    public void setParsedPayloadJson(String parsedPayloadJson) { this.parsedPayloadJson = parsedPayloadJson; }
    public String getImagePathsJson() { return imagePathsJson; }
    public void setImagePathsJson(String imagePathsJson) { this.imagePathsJson = imagePathsJson; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
