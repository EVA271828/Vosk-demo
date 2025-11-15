package com.tiny.utils;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.util.Date;

// 新增一个识别结果处理类
public class RecognitionResultHandler {
    private final String inputFileName;
    private final StringBuilder recognizedText;
    private final String outputFileName;

    public RecognitionResultHandler(String inputFileName,  String outputFileName) {
        this.inputFileName = inputFileName;
        this.recognizedText = new StringBuilder();
        this.outputFileName = outputFileName;
    }

    public void addResult(String text) {
        recognizedText.append(text).append("\n");
    }

    public void saveResults() {
        if (recognizedText.length() == 0) {
            System.out.println("⚠️ 没有识别结果可以保存");
            return;
        }

        try (PrintWriter writer = new PrintWriter(new FileWriter(outputFileName, false))) {
            writer.println("语音识别结果");
            writer.println("=".repeat(50));
            writer.println("识别时间: " + new Date());
            writer.println("=".repeat(50));
            writer.println();
            writer.println(recognizedText.toString());
            System.out.println("✅ 识别结果已保存到文件: " + new File(outputFileName).getAbsolutePath());

        } catch (IOException e) {
            System.err.println("❌ 保存文件失败: " + e.getMessage());
        }
    }
}

