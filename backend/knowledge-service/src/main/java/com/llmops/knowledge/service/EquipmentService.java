package com.llmops.knowledge.service;

import com.llmops.knowledge.dto.EquipmentDTO;
import com.llmops.knowledge.dto.EquipmentImportResultDTO;
import com.llmops.knowledge.dto.mobile.EquipmentMobileDTO;
import com.llmops.knowledge.dto.mobile.ScanResultDTO;
import com.llmops.knowledge.entity.Equipment;
import com.llmops.knowledge.repository.EquipmentRepository;
import com.llmops.knowledge.repository.FaultCaseRepository;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class EquipmentService {

    private final EquipmentRepository equipmentRepository;
    private final FaultCaseRepository faultCaseRepository;

    public List<EquipmentDTO> listEquipment(UUID workspaceId) {
        return equipmentRepository.findByWorkspaceId(workspaceId)
                .stream()
                .map(this::convertToDTO)
                .collect(Collectors.toList());
    }

    public EquipmentDTO getEquipment(UUID id, UUID workspaceId) {
        return equipmentRepository.findByIdAndWorkspaceId(id, workspaceId)
                .map(this::convertToDTO)
                .orElse(null);
    }

    @Transactional
    public EquipmentDTO createEquipment(UUID workspaceId, EquipmentDTO dto) {
        Equipment equipment = new Equipment();
        equipment.setWorkspaceId(workspaceId);
        equipment.setName(dto.getName());
        equipment.setEquipmentCode(dto.getEquipmentCode());
        equipment.setEquipmentType(dto.getEquipmentType());
        equipment.setModel(dto.getModel());
        equipment.setManufacturer(dto.getManufacturer());
        equipment.setLocation(dto.getLocation());
        equipment.setPurchaseDate(dto.getPurchaseDate());
        equipment.setDescription(dto.getDescription());
        equipment.setTechnicalParams(dto.getTechnicalParams());
        equipment.setStatus(dto.getStatus() != null ? dto.getStatus() : "normal");

        Equipment saved = equipmentRepository.save(equipment);
        return convertToDTO(saved);
    }

    @Transactional
    public EquipmentDTO updateEquipment(UUID id, UUID workspaceId, EquipmentDTO dto) {
        Equipment equipment = equipmentRepository.findByIdAndWorkspaceId(id, workspaceId).orElseThrow();
        equipment.setName(dto.getName());
        equipment.setEquipmentCode(dto.getEquipmentCode());
        equipment.setEquipmentType(dto.getEquipmentType());
        equipment.setModel(dto.getModel());
        equipment.setManufacturer(dto.getManufacturer());
        equipment.setLocation(dto.getLocation());
        equipment.setPurchaseDate(dto.getPurchaseDate());
        equipment.setDescription(dto.getDescription());
        equipment.setTechnicalParams(dto.getTechnicalParams());
        equipment.setStatus(dto.getStatus());
        return convertToDTO(equipmentRepository.save(equipment));
    }

    @Transactional
    public void deleteEquipment(UUID id, UUID workspaceId) {
        Equipment equipment = equipmentRepository.findByIdAndWorkspaceId(id, workspaceId).orElseThrow();
        equipmentRepository.deleteById(equipment.getId());
    }

    // ================== Excel导入功能 ==================

    /**
     * Excel批量导入设备
     */
    @Transactional
    public EquipmentImportResultDTO importFromExcel(UUID workspaceId, MultipartFile file) throws IOException {
        log.info("开始导入设备台账: workspaceId={}, filename={}", workspaceId, file.getOriginalFilename());

        EquipmentImportResultDTO.EquipmentImportResultDTOBuilder resultBuilder = EquipmentImportResultDTO.builder();
        List<EquipmentImportResultDTO.ImportError> errors = new ArrayList<>();
        List<String> importedIds = new ArrayList<>();
        int successCount = 0;
        int updatedCount = 0;

        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            Sheet sheet = workbook.getSheetAt(0);
            int totalRows = sheet.getPhysicalNumberOfRows() - 1; // 减去标题行
            resultBuilder.totalRows(totalRows);

            // 遍历数据行（跳过标题行）
            for (int i = 1; i <= sheet.getPhysicalNumberOfRows(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;

                try {
                    EquipmentDTO dto = parseRowToDTO(row, i + 1);
                    if (dto == null) continue;

                    // 检查设备编码是否已存在
                    Optional<Equipment> existing = Optional.empty();
                    if (dto.getEquipmentCode() != null && !dto.getEquipmentCode().isEmpty()) {
                        existing = equipmentRepository.findByEquipmentCodeAndWorkspaceId(
                                dto.getEquipmentCode(), workspaceId);
                    }

                    Equipment equipment;
                    if (existing.isPresent()) {
                        // 更新已存在的设备
                        equipment = existing.get();
                        updateEquipmentFromDTO(equipment, dto);
                        updatedCount++;
                    } else {
                        // 创建新设备
                        equipment = new Equipment();
                        equipment.setWorkspaceId(workspaceId);
                        updateEquipmentFromDTO(equipment, dto);
                        equipment.setStatus("normal");
                        successCount++;
                    }

                    equipment = equipmentRepository.save(equipment);
                    importedIds.add(equipment.getId().toString());

                } catch (Exception e) {
                    log.error("导入第{}行失败: {}", i + 1, e.getMessage());
                    errors.add(EquipmentImportResultDTO.ImportError.builder()
                            .rowNumber(i + 1)
                            .equipmentName(getCellValueAsString(row.getCell(0)))
                            .equipmentCode(getCellValueAsString(row.getCell(1)))
                            .errorMessage(e.getMessage())
                            .build());
                }
            }
        }

        log.info("设备导入完成: 成功={}, 更新={}, 失败={}", successCount, updatedCount, errors.size());

        return resultBuilder
                .successCount(successCount)
                .updatedCount(updatedCount)
                .failedCount(errors.size())
                .errors(errors)
                .importedIds(importedIds)
                .build();
    }

    /**
     * 解析Excel行数据为DTO
     */
    private EquipmentDTO parseRowToDTO(Row row, int rowNumber) {
        // 必填字段检查
        String name = getCellValueAsString(row.getCell(0));
        if (name == null || name.isEmpty()) {
            throw new IllegalArgumentException("设备名称不能为空");
        }

        EquipmentDTO dto = new EquipmentDTO();
        dto.setName(name);
        dto.setEquipmentCode(getCellValueAsString(row.getCell(1)));
        dto.setModel(getCellValueAsString(row.getCell(2)));
        dto.setManufacturer(getCellValueAsString(row.getCell(3)));
        dto.setLocation(getCellValueAsString(row.getCell(4)));
        
        // 购买日期
        Cell dateCell = row.getCell(5);
        if (dateCell != null) {
            try {
                if (dateCell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(dateCell)) {
                    dto.setPurchaseDate(dateCell.getLocalDateTimeCellValue().toLocalDate());
                } else {
                    String dateStr = getCellValueAsString(dateCell);
                    if (dateStr != null && !dateStr.isEmpty()) {
                        dto.setPurchaseDate(java.time.LocalDate.parse(dateStr));
                    }
                }
            } catch (Exception ignored) {
                // 日期解析失败，忽略
            }
        }

        dto.setDescription(getCellValueAsString(row.getCell(6)));

        return dto;
    }

    /**
     * 从DTO更新设备属性
     */
    private void updateEquipmentFromDTO(Equipment equipment, EquipmentDTO dto) {
        equipment.setName(dto.getName());
        if (dto.getEquipmentCode() != null) equipment.setEquipmentCode(dto.getEquipmentCode());
        if (dto.getEquipmentType() != null) equipment.setEquipmentType(dto.getEquipmentType());
        if (dto.getModel() != null) equipment.setModel(dto.getModel());
        if (dto.getManufacturer() != null) equipment.setManufacturer(dto.getManufacturer());
        if (dto.getLocation() != null) equipment.setLocation(dto.getLocation());
        if (dto.getPurchaseDate() != null) equipment.setPurchaseDate(dto.getPurchaseDate());
        if (dto.getDescription() != null) equipment.setDescription(dto.getDescription());
        if (dto.getTechnicalParams() != null) equipment.setTechnicalParams(dto.getTechnicalParams());
    }

    /**
     * 获取单元格字符串值
     */
    private String getCellValueAsString(Cell cell) {
        if (cell == null) return null;
        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue().trim();
            case NUMERIC -> String.valueOf((long) cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            default -> null;
        };
    }

    /**
     * 下载导入模板
     */
    public void downloadImportTemplate(HttpServletResponse response) {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("设备台账导入模板");

            // 创建标题行
            Row headerRow = sheet.createRow(0);
            String[] headers = {"设备名称*", "设备编码", "设备型号", "制造商", "安装位置", "购买日期", "备注说明"};
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                CellStyle style = workbook.createCellStyle();
                Font font = workbook.createFont();
                font.setBold(true);
                style.setFont(font);
                style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
                style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                cell.setCellStyle(style);
                sheet.setColumnWidth(i, 20 * 256);
            }

            // 示例数据行
            Row exampleRow = sheet.createRow(1);
            exampleRow.createCell(0).setCellValue("数控机床A");
            exampleRow.createCell(1).setCellValue("CNC-001");
            exampleRow.createCell(2).setCellValue("VMC850");
            exampleRow.createCell(3).setCellValue("发那科");
            exampleRow.createCell(4).setCellValue("1号车间-01区");
            exampleRow.createCell(5).setCellValue("2024-01-15");
            exampleRow.createCell(6).setCellValue("五轴联动加工中心");

            // 设置响应头
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            String filename = URLEncoder.encode("设备台账导入模板.xlsx", StandardCharsets.UTF_8);
            response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");

            OutputStream out = response.getOutputStream();
            workbook.write(out);
            out.flush();

        } catch (IOException e) {
            log.error("生成导入模板失败", e);
        }
    }

    /**
     * MES系统数据批量同步
     */
    @Transactional
    public EquipmentImportResultDTO batchSyncFromMES(UUID workspaceId, List<EquipmentDTO> equipmentList) {
        log.info("开始MES数据同步: workspaceId={}, count={}", workspaceId, equipmentList.size());

        List<EquipmentImportResultDTO.ImportError> errors = new ArrayList<>();
        List<String> importedIds = new ArrayList<>();
        int successCount = 0;
        int updatedCount = 0;

        for (int i = 0; i < equipmentList.size(); i++) {
            EquipmentDTO dto = equipmentList.get(i);
            try {
                // 校验必填字段
                if (dto.getName() == null || dto.getName().isEmpty()) {
                    throw new IllegalArgumentException("设备名称不能为空");
                }

                // 查找已存在的设备
                Optional<Equipment> existing = Optional.empty();
                if (dto.getEquipmentCode() != null && !dto.getEquipmentCode().isEmpty()) {
                    existing = equipmentRepository.findByEquipmentCodeAndWorkspaceId(
                            dto.getEquipmentCode(), workspaceId);
                }

                Equipment equipment;
                if (existing.isPresent()) {
                    equipment = existing.get();
                    updateEquipmentFromDTO(equipment, dto);
                    updatedCount++;
                } else {
                    equipment = new Equipment();
                    equipment.setWorkspaceId(workspaceId);
                    updateEquipmentFromDTO(equipment, dto);
                    equipment.setStatus(dto.getStatus() != null ? dto.getStatus() : "normal");
                    successCount++;
                }

                equipment = equipmentRepository.save(equipment);
                importedIds.add(equipment.getId().toString());

            } catch (Exception e) {
                log.error("同步第{}条数据失败: {}", i + 1, e.getMessage());
                errors.add(EquipmentImportResultDTO.ImportError.builder()
                        .rowNumber(i + 1)
                        .equipmentName(dto.getName())
                        .equipmentCode(dto.getEquipmentCode())
                        .errorMessage(e.getMessage())
                        .build());
            }
        }

        log.info("MES同步完成: 成功={}, 更新={}, 失败={}", successCount, updatedCount, errors.size());

        return EquipmentImportResultDTO.builder()
                .totalRows(equipmentList.size())
                .successCount(successCount)
                .updatedCount(updatedCount)
                .failedCount(errors.size())
                .errors(errors)
                .importedIds(importedIds)
                .build();
    }

    private EquipmentDTO convertToDTO(Equipment equipment) {
        EquipmentDTO dto = new EquipmentDTO();
        dto.setId(equipment.getId());
        dto.setName(equipment.getName());
        dto.setEquipmentCode(equipment.getEquipmentCode());
        dto.setEquipmentType(equipment.getEquipmentType());
        dto.setModel(equipment.getModel());
        dto.setManufacturer(equipment.getManufacturer());
        dto.setLocation(equipment.getLocation());
        dto.setPurchaseDate(equipment.getPurchaseDate());
        dto.setDescription(equipment.getDescription());
        dto.setTechnicalParams(equipment.getTechnicalParams());
        dto.setStatus(equipment.getStatus());
        dto.setFaultCount(equipment.getFaultCount());
        return dto;
    }

    // ================== 移动端专用方法 ==================

    /**
     * 扫码查询
     */
    public ScanResultDTO scanCode(UUID workspaceId, String code) {
        // 尝试按设备编码查找
        Equipment equipment = equipmentRepository.findByEquipmentCodeAndWorkspaceId(code, workspaceId)
                .orElse(null);

        if (equipment == null) {
            // 返回空结果，前端提示"未识别的二维码"
            return ScanResultDTO.builder()
                    .scanType("UNKNOWN")
                    .build();
        }

        // 获取最近30天故障次数
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        Integer recentFaultCount = faultCaseRepository.countByEquipmentIdAndCreatedAtAfter(
                equipment.getId(), thirtyDaysAgo);

        // 构建设备信息
        ScanResultDTO.EquipmentInfo equipmentInfo = ScanResultDTO.EquipmentInfo.builder()
                .id(equipment.getId())
                .code(equipment.getEquipmentCode())
                .name(equipment.getName())
                .model(equipment.getModel())
                .department(extractDepartment(equipment.getLocation()))
                .location(equipment.getLocation())
                .status(equipment.getStatus())
                .recentFaultCount(recentFaultCount)
                .healthScore(calculateHealthScore(equipment, recentFaultCount))
                .build();

        // 构建快捷操作
        List<ScanResultDTO.QuickAction> actions = new ArrayList<>();
        actions.add(ScanResultDTO.QuickAction.builder()
                .action("REPAIR")
                .label("快速报修")
                .icon("tool")
                .targetUrl("/mobile/repair?equipmentId=" + equipment.getId())
                .build());
        actions.add(ScanResultDTO.QuickAction.builder()
                .action("VIEW_SOP")
                .label("查看SOP")
                .icon("file-text")
                .targetUrl("/mobile/sop/" + equipment.getId())
                .build());
        actions.add(ScanResultDTO.QuickAction.builder()
                .action("VIEW_HISTORY")
                .label("故障历史")
                .icon("history")
                .targetUrl("/mobile/equipment/" + equipment.getId() + "/history")
                .build());

        return ScanResultDTO.builder()
                .scanType("EQUIPMENT")
                .equipment(equipmentInfo)
                .quickActions(actions)
                .build();
    }

    /**
     * 获取设备详情（移动端）
     */
    public EquipmentMobileDTO getDetailForMobile(UUID equipmentId) {
        Equipment equipment = equipmentRepository.findById(equipmentId).orElse(null);
        if (equipment == null) {
            return null;
        }

        // 获取故障统计
        Integer totalFaultCount = equipment.getFaultCount();
        LocalDateTime thirtyDaysAgo = LocalDateTime.now().minusDays(30);
        Integer recentFaultCount = faultCaseRepository.countByEquipmentIdAndCreatedAtAfter(
                equipmentId, thirtyDaysAgo);

        return EquipmentMobileDTO.builder()
                .id(equipment.getId().toString())
                .code(equipment.getEquipmentCode())
                .name(equipment.getName())
                .model(equipment.getModel())
                .manufacturer(equipment.getManufacturer())
                .department(extractDepartment(equipment.getLocation()))
                .location(equipment.getLocation())
                .status(equipment.getStatus())
                .healthScore(calculateHealthScore(equipment, recentFaultCount))
                .totalFaultCount(totalFaultCount)
                .recentFaultCount(recentFaultCount)
                .build();
    }

    private String extractDepartment(String location) {
        if (location == null) return "";
        // 简单提取，实际可根据业务规则解析
        String[] parts = location.split("-");
        return parts.length > 0 ? parts[0] : location;
    }

    private Integer calculateHealthScore(Equipment equipment, Integer recentFaultCount) {
        // 简单的健康度计算：基础分100，每次故障扣5分，最低0分
        int baseScore = 100;
        int deduction = (recentFaultCount != null ? recentFaultCount : 0) * 5;
        return Math.max(0, baseScore - deduction);
    }
}
