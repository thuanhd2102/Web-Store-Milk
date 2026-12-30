package com.n3.mebe.shared.storage.service;

import org.springframework.web.multipart.MultipartFile;

public interface ICloudinaryService {

    /**
     * Tải file lên, trả về URL https của ảnh.
     *
     * @throws com.n3.mebe.shared.exception.AppException FILE_UPLOAD_FAILED nếu không tải lên được
     */
    String saveFileToFolder(MultipartFile file, String folder);
}
