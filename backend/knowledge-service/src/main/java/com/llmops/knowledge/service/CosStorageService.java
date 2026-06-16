package com.llmops.knowledge.service;

import com.llmops.knowledge.config.CosConfig;
import com.qcloud.cos.COSClient;
import com.qcloud.cos.ClientConfig;
import com.qcloud.cos.auth.BasicCOSCredentials;
import com.qcloud.cos.auth.COSCredentials;
import com.qcloud.cos.exception.CosClientException;
import com.qcloud.cos.exception.CosServiceException;
import com.qcloud.cos.http.HttpProtocol;
import com.qcloud.cos.model.CannedAccessControlList;
import com.qcloud.cos.model.ObjectMetadata;
import com.qcloud.cos.model.PutObjectRequest;
import com.qcloud.cos.model.PutObjectResult;
import com.qcloud.cos.region.Region;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Date;
import java.util.UUID;

/**
 * 腾讯云 COS 文件存储服务
 */
@Slf4j
@Service
public class CosStorageService {

    @Autowired
    private CosConfig cosConfig;

    private COSClient cosClient;

    /**
     * 初始化 COS 客户端
     */
    private void initCosClient() {
        if (cosClient == null) {
            COSCredentials cred = new BasicCOSCredentials(cosConfig.getSecretId(), cosConfig.getSecretKey());
            ClientConfig clientConfig = new ClientConfig(new Region(cosConfig.getRegion()));
            
            // 设置协议
            if ("https".equalsIgnoreCase(cosConfig.getScheme())) {
                clientConfig.setHttpProtocol(HttpProtocol.https);
            } else {
                clientConfig.setHttpProtocol(HttpProtocol.http);
            }
            
            cosClient = new COSClient(cred, clientConfig);
            log.info("COS 客户端初始化完成，bucket: {}", cosConfig.getBucket());
        }
    }

    /**
     * 获取 COS 客户端（延迟初始化）
     */
    private COSClient getCosClient() {
        if (cosClient == null) {
            initCosClient();
        }
        return cosClient;
    }

    /**
     * 上传文件到 COS
     *
     * @param file 文件
     * @return 文件访问 URL
     */
    public String uploadFile(MultipartFile file) {
        String originalFilename = file.getOriginalFilename();
        String extension = getFileExtension(originalFilename);
        String key = cosConfig.getPathPrefix() + generateUniqueFileName(extension);

        try (InputStream inputStream = file.getInputStream()) {
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(file.getSize());
            metadata.setContentType(file.getContentType());

            PutObjectRequest putObjectRequest = new PutObjectRequest(
                    cosConfig.getBucket(),
                    key,
                    inputStream,
                    metadata
            );
            // 设置文件为公有读权限
            putObjectRequest.setCannedAcl(CannedAccessControlList.PublicRead);

            PutObjectResult result = getCosClient().putObject(putObjectRequest);
            log.info("文件上传成功: key={}, etag={}", key, result.getETag());

            // 生成访问 URL
            return generateAccessUrl(key);

        } catch (IOException e) {
            log.error("读取文件流失败: {}", originalFilename, e);
            throw new RuntimeException("文件上传失败: " + e.getMessage());
        } catch (CosServiceException e) {
            log.error("COS 服务异常: {}, errorCode={}", e.getMessage(), e.getErrorCode(), e);
            throw new RuntimeException("文件存储服务异常: " + e.getMessage());
        } catch (CosClientException e) {
            log.error("COS 客户端异常: {}", e.getMessage(), e);
            throw new RuntimeException("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 上传文件流到 COS
     *
     * @param inputStream 文件流
     * @param filename    文件名
     * @param contentType 内容类型
     * @param size        文件大小
     * @return 文件访问 URL
     */
    public String uploadInputStream(InputStream inputStream, String filename, String contentType, long size) {
        String extension = getFileExtension(filename);
        String key = cosConfig.getPathPrefix() + generateUniqueFileName(extension);

        try {
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(size);
            metadata.setContentType(contentType);

            PutObjectRequest putObjectRequest = new PutObjectRequest(
                    cosConfig.getBucket(),
                    key,
                    inputStream,
                    metadata
            );
            // 设置文件为公有读权限
            putObjectRequest.setCannedAcl(CannedAccessControlList.PublicRead);

            PutObjectResult result = getCosClient().putObject(putObjectRequest);
            log.info("文件流上传成功: key={}, etag={}", key, result.getETag());

            return generateAccessUrl(key);

        } catch (CosServiceException e) {
            log.error("COS 服务异常: {}, errorCode={}", e.getMessage(), e.getErrorCode(), e);
            throw new RuntimeException("文件存储服务异常: " + e.getMessage());
        } catch (CosClientException e) {
            log.error("COS 客户端异常: {}", e.getMessage(), e);
            throw new RuntimeException("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 删除文件
     *
     * @param fileUrl 文件 URL
     */
    public void deleteFile(String fileUrl) {
        try {
            String key = extractKeyFromUrl(fileUrl);
            if (key != null) {
                getCosClient().deleteObject(cosConfig.getBucket(), key);
                log.info("文件删除成功: key={}", key);
            }
        } catch (Exception e) {
            log.error("文件删除失败: {}", fileUrl, e);
        }
    }

    /**
     * 生成唯一文件名
     */
    private String generateUniqueFileName(String extension) {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        String timestamp = String.valueOf(System.currentTimeMillis());
        if (extension != null && !extension.isEmpty()) {
            return timestamp + "_" + uuid + "." + extension;
        }
        return timestamp + "_" + uuid;
    }

    /**
     * 获取文件扩展名
     */
    private String getFileExtension(String filename) {
        if (filename == null || filename.lastIndexOf(".") == -1) {
            return "";
        }
        return filename.substring(filename.lastIndexOf(".") + 1);
    }

    /**
     * 生成访问 URL
     */
    private String generateAccessUrl(String key) {
        // 使用默认域名访问
        return String.format("%s://%s.cos.%s.myqcloud.com/%s",
                cosConfig.getScheme(),
                cosConfig.getBucket(),
                cosConfig.getRegion(),
                key);
    }

    /**
     * 从 URL 中提取 key
     */
    private String extractKeyFromUrl(String fileUrl) {
        try {
            URL url = new URL(fileUrl);
            String path = url.getPath();
            // 移除开头的 /
            if (path.startsWith("/")) {
                path = path.substring(1);
            }
            return path;
        } catch (Exception e) {
            log.error("解析文件 URL 失败: {}", fileUrl, e);
            return null;
        }
    }
}
