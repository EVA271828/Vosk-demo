package com.tiny;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

// 结果处理类
public class RecognitionResultHandler {
    /**
     * 输入文件名
     */
    private final String inputFilePath;
    /**
     * 输出文件名
     */
    private final String outputFilePath;

    /**
     * 分片音频文件
     */
    private List<String> inputFiles;

    /**
     * 分片结果
     */
    private final Map<String, StringBuilder> shardingTextMap = new HashMap<>();


    public RecognitionResultHandler(String inputFilePath, String outputFilePath) {
        // if(!Files.exists(Path.of(inputFilePath))){
        //     throw new RuntimeException("输入文件不存在");
        // } ;
        this.inputFilePath = inputFilePath;
        this.outputFilePath = outputFilePath;
    }

    public void addResult(String fileName, String text) {
        StringBuilder stringBuilder;
        if (shardingTextMap.containsKey(fileName)) {
            stringBuilder = shardingTextMap.get(fileName);
        } else {
            stringBuilder = new StringBuilder();
            shardingTextMap.put(fileName, stringBuilder);
        }
        stringBuilder.append(text);
    }

    public void saveResults() {
        if (shardingTextMap.isEmpty()) {
            System.out.println("⚠️ 没有识别结果可以保存");
            return;
        }

        try (PrintWriter writer = new PrintWriter(new FileWriter(outputFilePath, false))) {
            writer.println("语音识别结果");
            writer.println("=".repeat(50));
            writer.println("识别时间: " + new Date());
            writer.println("=".repeat(50));
            writer.println();
            // 将各个分片保存到最终文档中
            shardingTextMap.keySet().stream()
                    .sorted(String::compareTo)
                    .forEach(fileName -> {
                        writer.println(shardingTextMap.get(fileName).toString());
                    });
            System.out.println("✅ 识别结果已保存到文件: " + new File(outputFilePath).getAbsolutePath());
        } catch (IOException e) {
            System.err.println("❌ 保存文件失败: " + e.getMessage());
        }
    }

    public String getInputFilePath() {
        return inputFilePath;
    }

    public String getOutputFilePath() {
        return outputFilePath;
    }

    public List<String> getInputFiles() {
        return inputFiles;
    }

    public void setInputFiles(List<String> inputFiles) {
        this.inputFiles = inputFiles;
    }

}

