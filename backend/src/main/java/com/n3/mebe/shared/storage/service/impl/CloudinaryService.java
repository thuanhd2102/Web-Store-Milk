package com.n3.mebe.shared.storage.service.impl;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.n3.mebe.shared.exception.AppException;
import com.n3.mebe.shared.exception.ErrorCode;
import com.n3.mebe.shared.storage.service.ICloudinaryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CloudinaryService implements ICloudinaryService {

    private final Cloudinary cloudinary;

    @Override
    public String saveFileToFolder(MultipartFile file, String folder) {
        try {
            // Tên ngẫu nhiên: hai người tải lên cùng tên file không ghi đè ảnh của nhau
            Map<?, ?> result = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.asMap(
                    "resource_type", "auto",
                    "public_id", UUID.randomUUID().toString(),
                    "folder", folder.replace(" ", "_")));
            return (String) result.get("secure_url");
        } catch (IOException | RuntimeException e) {
            // Cloudinary báo lỗi (sai key, file hỏng...) bằng RuntimeException
            log.error("Không tải được ảnh lên thư mục {}", folder, e);
            throw new AppException(ErrorCode.FILE_UPLOAD_FAILED);
        }
    }
}
