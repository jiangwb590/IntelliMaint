package com.llmops.workflow.engine.node;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.llmops.workflow.dto.WorkflowNode;
import com.llmops.workflow.engine.ExecutionContext;
import com.llmops.workflow.engine.NodeExecutionResult;
import com.llmops.workflow.engine.NodeExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.script.ScriptEngine;
import javax.script.ScriptEngineManager;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 代码执行节点执行器
 * 支持 Python 和 JavaScript 代码执行
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CodeNodeExecutor implements NodeExecutor {

    private final ObjectMapper objectMapper;
    
    @Value("${workflow.code.timeout:30}")
    private int defaultTimeout;
    
    @Value("${workflow.code.python-path:python}")
    private String pythonPath;
    
    @Value("${workflow.code.node-path:node}")
    private String nodePath;
    
    @Value("${workflow.code.enabled:true}")
    private boolean codeExecutionEnabled;

    @Override
    public String getNodeType() {
        return "code";
    }

    @Override
    public NodeExecutionResult execute(WorkflowNode node, ExecutionContext context) {
        log.info("===== 代码执行节点开始执行 =====");
        log.info("节点ID: {}", node.getId());
        
        if (!codeExecutionEnabled) {
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage("代码执行功能已禁用")
                    .build();
        }
        
        // 获取配置 - 优先从 config 获取，如果为空则从 data.config 获取
        Map<String, Object> config = node.getConfig();
        if (config == null && node.getData() != null) {
            config = (Map<String, Object>) node.getData().get("config");
        }
        if (config == null) {
            config = new HashMap<>();
        }
        
        String language = (String) config.getOrDefault("language", "python");
        String code = (String) config.get("code");
        Integer timeout = config.get("timeout") != null ? 
            ((Number) config.get("timeout")).intValue() : defaultTimeout;
        
        log.info("代码执行配置: language={}, codeLength={}, timeout={}", language, code != null ? code.length() : 0, timeout);
        
        if (code == null || code.trim().isEmpty()) {
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage("代码内容不能为空")
                    .build();
        }
        
        // 获取输入变量
        Map<String, Object> inputs = extractInputs(node, config, context);
        log.info("代码执行输入: {}", inputs.keySet());
        
        try {
            Map<String, Object> outputs;
            
            switch (language.toLowerCase()) {
                case "python":
                    outputs = executePython(code, inputs, timeout);
                    break;
                case "javascript":
                case "js":
                    outputs = executeJavaScript(code, inputs, timeout);
                    break;
                default:
                    return NodeExecutionResult.builder()
                            .success(false)
                            .errorMessage("不支持的语言: " + language)
                            .build();
            }
            
            log.info("代码执行完成，输出: {}", outputs.keySet());
            
            return NodeExecutionResult.builder()
                    .success(true)
                    .outputs(outputs)
                    .build();
                    
        } catch (TimeoutException e) {
            log.error("代码执行超时: {}秒", timeout);
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage("代码执行超时（" + timeout + "秒）")
                    .build();
        } catch (Exception e) {
            log.error("代码执行失败", e);
            return NodeExecutionResult.builder()
                    .success(false)
                    .errorMessage("代码执行失败: " + e.getMessage())
                    .build();
        }
    }
    
    /**
     * 提取输入变量
     */
    private Map<String, Object> extractInputs(WorkflowNode node, Map<String, Object> config, ExecutionContext context) {
        Map<String, Object> inputs = new HashMap<>();
        
        // 从配置中获取输入映射
        @SuppressWarnings("unchecked")
        Map<String, Object> inputMappings = (Map<String, Object>) config.get("inputs");
        
        if (inputMappings != null) {
            for (Map.Entry<String, Object> entry : inputMappings.entrySet()) {
                String inputName = entry.getKey();
                Object mapping = entry.getValue();
                
                Object value = resolveValue(mapping, context);
                if (value != null) {
                    inputs.put(inputName, value);
                }
            }
        }
        
        return inputs;
    }
    
    /**
     * 解析值
     */
    private Object resolveValue(Object mapping, ExecutionContext context) {
        if (mapping == null) return null;
        
        if (mapping instanceof String) {
            String str = (String) mapping;
            // 变量引用格式: {{variableName}} 或 {{nodeId.output}}
            if (str.startsWith("{{") && str.endsWith("}}")) {
                String varName = str.substring(2, str.length() - 2).trim();
                if (varName.contains(".")) {
                    String[] parts = varName.split("\\.", 2);
                    Map<String, Object> nodeOutput = context.getNodeOutput(parts[0]);
                    if (nodeOutput != null) {
                        return nodeOutput.get(parts[1]);
                    }
                } else {
                    return context.getVariable(varName);
                }
            }
            return str;
        }
        
        return mapping;
    }
    
    /**
     * 执行 Python 代码
     */
    private Map<String, Object> executePython(String code, Map<String, Object> inputs, int timeout) 
            throws Exception {
        
        // 创建临时文件
        Path tempDir = Files.createTempDirectory("python_exec_");
        Path scriptFile = tempDir.resolve("script.py");
        Path inputFile = tempDir.resolve("inputs.json");
        Path outputFile = tempDir.resolve("outputs.json");
        
        try {
            // 准备包装代码
            String wrappedCode = wrapPythonCode(code, inputs);
            Files.writeString(scriptFile, wrappedCode, StandardCharsets.UTF_8);
            
            // 执行 Python
            ProcessBuilder pb = new ProcessBuilder(pythonPath, scriptFile.toString());
            pb.directory(tempDir.toFile());
            pb.redirectErrorStream(true);
            // 设置 Python 输出编码为 UTF-8
            pb.environment().put("PYTHONIOENCODING", "utf-8");
            pb.environment().put("PYTHONUTF8", "1");
            
            Process process = pb.start();
            
            // 读取输出
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }
            
            // 等待完成
            boolean finished = process.waitFor(timeout, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new TimeoutException();
            }
            
            // 优先从标准输出解析 JSON
            String outputStr = output.toString().trim();
            log.info("Python 标准输出: {}", outputStr);
            
            if (!outputStr.isEmpty()) {
                try {
                    // 尝试解析 stdout 中的 JSON
                    @SuppressWarnings("unchecked")
                    Map<String, Object> outputs = objectMapper.readValue(outputStr, Map.class);
                    outputs.put("_stdout", outputStr);
                    return outputs;
                } catch (Exception e) {
                    log.warn("解析标准输出 JSON 失败，尝试从输出文件读取: {}", e.getMessage());
                }
            }
            
            // 读取输出文件（备选方案）
            if (Files.exists(outputFile)) {
                String outputJson = Files.readString(outputFile, StandardCharsets.UTF_8);
                @SuppressWarnings("unchecked")
                Map<String, Object> outputs = objectMapper.readValue(outputJson, Map.class);
                outputs.put("_stdout", outputStr);
                return outputs;
            }
            
            // 如果都失败，返回标准输出
            Map<String, Object> outputs = new HashMap<>();
            outputs.put("result", outputStr);
            outputs.put("_stdout", outputStr);
            return outputs;
            
        } finally {
            // 清理临时文件
            deleteDirectory(tempDir);
        }
    }
    
    /**
     * 包装 Python 代码
     */
    private String wrapPythonCode(String code, Map<String, Object> inputs) {
        StringBuilder wrapped = new StringBuilder();
        
        wrapped.append("# -*- coding: utf-8 -*-\n");
        wrapped.append("import json\n");
        wrapped.append("import sys\n");
        wrapped.append("import io\n");
        wrapped.append("\n");
        // 设置 stdout 编码为 UTF-8
        wrapped.append("# 设置标准输出编码\n");
        wrapped.append("sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')\n");
        wrapped.append("sys.stderr = io.TextIOWrapper(sys.stderr.buffer, encoding='utf-8')\n");
        wrapped.append("\n");
        
        // 注入输入变量
        wrapped.append("# 输入变量\n");
        try {
            String inputsJson = objectMapper.writeValueAsString(inputs);
            wrapped.append("_inputs = ").append(inputsJson).append("\n");
            wrapped.append("globals().update(_inputs)\n");
        } catch (Exception e) {
            wrapped.append("_inputs = {}\n");
        }
        wrapped.append("\n");
        
        // 输出收集
        wrapped.append("# 输出收集\n");
        wrapped.append("_outputs = {}\n");
        wrapped.append("def output(key, value):\n");
        wrapped.append("    _outputs[key] = value\n");
        wrapped.append("\n");
        
        // 用户代码
        wrapped.append("# 用户代码\n");
        wrapped.append(code);
        wrapped.append("\n\n");
        
        // 输出结果
        wrapped.append("# 输出结果\n");
        wrapped.append("print(json.dumps(_outputs, ensure_ascii=False, default=str))\n");
        
        return wrapped.toString();
    }
    
    /**
     * 执行 JavaScript 代码
     */
    private Map<String, Object> executeJavaScript(String code, Map<String, Object> inputs, int timeout) 
            throws Exception {
        
        // 创建临时文件
        Path tempDir = Files.createTempDirectory("js_exec_");
        Path scriptFile = tempDir.resolve("script.js");
        
        try {
            // 准备包装代码
            String wrappedCode = wrapJavaScriptCode(code, inputs);
            Files.writeString(scriptFile, wrappedCode, StandardCharsets.UTF_8);
            
            // 执行 Node.js
            ProcessBuilder pb = new ProcessBuilder(nodePath, scriptFile.toString());
            pb.directory(tempDir.toFile());
            pb.redirectErrorStream(true);
            
            Process process = pb.start();
            
            // 读取输出
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append("\n");
                }
            }
            
            // 等待完成
            boolean finished = process.waitFor(timeout, TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new TimeoutException();
            }
            
            // 解析输出
            String outputStr = output.toString().trim();
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> outputs = objectMapper.readValue(outputStr, Map.class);
                return outputs;
            } catch (Exception e) {
                Map<String, Object> outputs = new HashMap<>();
                outputs.put("result", outputStr);
                return outputs;
            }
            
        } finally {
            deleteDirectory(tempDir);
        }
    }
    
    /**
     * 包装 JavaScript 代码
     */
    private String wrapJavaScriptCode(String code, Map<String, Object> inputs) {
        StringBuilder wrapped = new StringBuilder();
        
        // 输入变量
        wrapped.append("// 输入变量\n");
        try {
            String inputsJson = objectMapper.writeValueAsString(inputs);
            wrapped.append("const _inputs = ").append(inputsJson).append(";\n");
            wrapped.append("Object.assign(globalThis, _inputs);\n");
        } catch (Exception e) {
            wrapped.append("const _inputs = {};\n");
        }
        wrapped.append("\n");
        
        // 输出收集
        wrapped.append("// 输出收集\n");
        wrapped.append("const _outputs = {};\n");
        wrapped.append("function output(key, value) {\n");
        wrapped.append("  _outputs[key] = value;\n");
        wrapped.append("}\n");
        wrapped.append("\n");
        
        // 用户代码
        wrapped.append("// 用户代码\n");
        wrapped.append(code);
        wrapped.append("\n\n");
        
        // 输出结果
        wrapped.append("// 输出结果\n");
        wrapped.append("console.log(JSON.stringify(_outputs, null, 2));\n");
        
        return wrapped.toString();
    }
    
    /**
     * 删除目录
     */
    private void deleteDirectory(Path path) {
        try {
            if (Files.exists(path)) {
                Files.walk(path)
                    .sorted(Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.delete(p);
                        } catch (IOException e) {
                            // ignore
                        }
                    });
            }
        } catch (Exception e) {
            log.warn("清理临时目录失败: {}", path, e);
        }
    }
}
