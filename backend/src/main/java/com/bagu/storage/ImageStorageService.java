package com.bagu.storage;

import java.io.IOException;

public interface ImageStorageService {
    String saveImage(String draftId, String filename, byte[] bytes) throws IOException;
    void deleteDraftImages(String draftId);
    void deleteImageByUrl(String imageUrl);
}
