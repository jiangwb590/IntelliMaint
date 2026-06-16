package com.llmops.knowledge.controller;

import com.llmops.common.result.Result;
import com.llmops.knowledge.dto.MultimodalDiagnosisRequestDTO;
import com.llmops.knowledge.dto.MultimodalDiagnosisResultDTO;
import com.llmops.knowledge.service.MultimodalDiagnosisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 多模态诊断控制器
 */
@Slf4j
@RestController
@RequestMapping("/multimodal-diagnosis")
@RequiredArgsConstructor
@Tag(name = "多模态诊断", description = "支持图片、语音等多种输入的故障诊断API")
public class MultimodalDiagnosisController {

    private final MultimodalDiagnosisService multimodalDiagnosisService;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    /**
     * 上传诊断文件
     */
    @PostMapping("/upload")
    @Operation(summary = "上传诊断文件（图片/音频）")
    public Result<List<String>> uploadFiles(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam("files") MultipartFile[] files) {
        
        List<String> fileUrls = new ArrayList<>();
        
        try {
            // 使用绝对路径创建上传目录
            String userHome = System.getProperty("user.home");
            Path uploadPath = Paths.get(userHome, "llmops-uploads", workspaceId);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            for (MultipartFile file : files) {
                if (file.isEmpty()) continue;

                // 生成唯一文件名
                String originalFilename = file.getOriginalFilename();
                String extension = originalFilename != null && originalFilename.contains(".") 
                        ? originalFilename.substring(originalFilename.lastIndexOf(".")) 
                        : "";
                String newFilename = UUID.randomUUID().toString() + extension;

                // 保存文件
                Path filePath = uploadPath.resolve(newFilename);
                file.transferTo(filePath.toFile());

                // 返回文件URL
                fileUrls.add("/uploads/" + workspaceId + "/" + newFilename);
            }

            return Result.success(fileUrls);
        } catch (IOException e) {
            log.error("文件上传失败", e);
            return Result.error("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 执行多模态诊断
     */
    @PostMapping("/diagnose")
    @Operation(summary = "执行多模态诊断")
    public Result<MultimodalDiagnosisResultDTO> diagnose(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestBody MultimodalDiagnosisRequestDTO request) {
        
        return Result.success(multimodalDiagnosisService.diagnose(
                UUID.fromString(workspaceId), request));
    }

    /**
     * 快速图片诊断
     */
    @PostMapping("/diagnose-image")
    @Operation(summary = "快速图片诊断")
    public Result<MultimodalDiagnosisResultDTO> diagnoseImage(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "equipmentId", required = false) String equipmentId,
            @RequestParam(value = "description", required = false) String description) {
        
        try {
            // 使用绝对路径创建上传目录
            String userHome = System.getProperty("user.home");
            Path uploadPath = Paths.get(userHome, "llmops-uploads", workspaceId);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            String originalFilename = file.getOriginalFilename();
            String extension = originalFilename != null && originalFilename.contains(".") 
                    ? originalFilename.substring(originalFilename.lastIndexOf(".")) 
                    : ".jpg";
            String newFilename = UUID.randomUUID().toString() + extension;

            Path filePath = uploadPath.resolve(newFilename);
            file.transferTo(filePath.toFile());

            // 构建诊断请求
            MultimodalDiagnosisRequestDTO request = MultimodalDiagnosisRequestDTO.builder()
                    .diagnosisType("image")
                    .equipmentId(equipmentId)
                    .description(description)
                    .fileUrls(List.of("/uploads/" + workspaceId + "/" + newFilename))
                    .fileTypes(List.of(file.getContentType()))
                    .build();

            return Result.success(multimodalDiagnosisService.diagnose(
                    UUID.fromString(workspaceId), request));
        } catch (IOException e) {
            log.error("图片诊断失败", e);
            return Result.error("图片上传失败: " + e.getMessage());
        }
    }

    /**
     * 快速语音诊断
     */
    @PostMapping("/diagnose-audio")
    @Operation(summary = "快速语音诊断")
    public Result<MultimodalDiagnosisResultDTO> diagnoseAudio(
            @RequestHeader("X-Workspace-Id") String workspaceId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "equipmentId", required = false) String equipmentId) {
        
        try {
            // 使用绝对路径创建上传目录
            String userHome = System.getProperty("user.home");
            Path uploadPath = Paths.get(userHome, "llmops-uploads", workspaceId);
            if (!Files.exists(uploadPath)) {
                Files.createDirectories(uploadPath);
            }

            String originalFilename = file.getOriginalFilename();
            String extension = originalFilename != null && originalFilename.contains(".") 
                    ? originalFilename.substring(originalFilename.lastIndexOf(".")) 
                    : ".m4a";
            String newFilename = UUID.randomUUID().toString() + extension;

            Path filePath = uploadPath.resolve(newFilename);
            file.transferTo(filePath.toFile());

            // 构建诊断请求
            MultimodalDiagnosisRequestDTO request = MultimodalDiagnosisRequestDTO.builder()
                    .diagnosisType("audio")
                    .equipmentId(equipmentId)
                    .fileUrls(List.of("/uploads/" + workspaceId + "/" + newFilename))
                    .fileTypes(List.of(file.getContentType()))
                    .build();

            return Result.success(multimodalDiagnosisService.diagnose(
                    UUID.fromString(workspaceId), request));
        } catch (IOException e) {
            log.error("语音诊断失败", e);
            return Result.error("语音上传失败: " + e.getMessage());
        }
    }
}
