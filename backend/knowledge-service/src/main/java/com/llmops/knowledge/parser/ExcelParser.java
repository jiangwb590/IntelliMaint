package com.llmops.knowledge.parser;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.util.*;

@Slf4j
@Component
public class ExcelParser implements DocumentParser {

    @Override
    public boolean supports(String fileType) {
        return "xlsx".equalsIgnoreCase(fileType) || "xls".equalsIgnoreCase(fileType);
    }

    @Override
    public ParseResult parse(byte[] fileContent, String fileName) {
        try (Workbook workbook = WorkbookFactory.create(new ByteArrayInputStream(fileContent))) {
            StringBuilder text = new StringBuilder();
            List<Table> tables = new ArrayList<>();

            for (int i = 0; i < workbook.getNumberOfSheets(); i++) {
                Sheet sheet = workbook.getSheetAt(i);
                String sheetName = sheet.getSheetName();

                text.append("Sheet: ").append(sheetName).append("\n");

                List<List<String>> rows = new ArrayList<>();
                for (Row row : sheet) {
                    List<String> rowData = new ArrayList<>();
                    for (Cell cell : row) {
                        rowData.add(getCellValue(cell));
                    }
                    rows.add(rowData);
                    text.append(String.join(" | ", rowData)).append("\n");
                }

                tables.add(Table.builder()
                    .pageNumber(i)
                    .rows(rows)
                    .caption(sheetName)
                    .build());
            }

            Map<String, Object> metadata = new HashMap<>();
            metadata.put("fileName", fileName);
            metadata.put("sheets", workbook.getNumberOfSheets());

            return ParseResult.builder()
                .text(text.toString())
                .tables(tables)
                .images(new ArrayList<>())
                .metadata(metadata)
                .build();
        } catch (Exception e) {
            log.error("Failed to parse Excel: {}", fileName, e);
            throw new RuntimeException("Failed to parse Excel", e);
        }
    }

    private String getCellValue(Cell cell) {
        if (cell == null) return "";

        return switch (cell.getCellType()) {
            case STRING -> cell.getStringCellValue();
            case NUMERIC -> String.valueOf(cell.getNumericCellValue());
            case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
            case FORMULA -> cell.getCellFormula();
            default -> "";
        };
    }
}
