package com.tiny;

import com.tiny.utils.RecognitionResultHandler;
import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import javax.sound.sampled.*;
import java.io.*;
import java.time.LocalDateTime;
import java.util.*;

public class ImprovedVoskRecognition {


    public static void main(String[] args) {



        String audioPath = "audio/关于影视飓风近期舆情_哔哩哔哩_bilibili.mp3";
        String outputFileName ="recognition_output.txt";

        try {
            // 初始化结果处理器

            RecognitionResultHandler resultHandler = new RecognitionResultHandler(audioPath,outputFileName);
            System.out.println("LocalDateTime.now() = " + LocalDateTime.now());
            // 1. 首先预处理音频
            String processedAudio = enhancedPreprocessAudio(audioPath);

            // 2. 使用优化后的识别
            recognizeWithOptimization(processedAudio,resultHandler);

            // 3. 将所有识别结果保存到文件
             resultHandler.saveResults();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    /**
     * 增强版音频预处理
     */
    private static String enhancedPreprocessAudio(String originalPath) {
        String processedPath = "audio/enhanced_processed.wav";

        try {
            System.out.println("🎵 开始增强音频预处理...");

            // 多阶段处理管道
            List<String> commands = new ArrayList<>(Arrays.asList("D:\\software\\ffmpeg-master-latest-win64-gpl" +
                            "-shared\\bin\\ffmpeg.exe", "-i", originalPath, "-af",
                    // 完整的音频处理链
                    "highpass=f=200,lowpass=f=3500," +           // 更精确的带宽限制
                            "afftdn=nf=-20," +                           // 自适应降噪
                            "compand=attacks=0.1:decays=0.1:points=-80/-80|-30/-10|0/0," + // 动态范围压缩
                            "speechnorm=e=6:r=0.0001:l=1," +            // 语音标准化
                            "volume=2.0",                                // 音量增益
                    "-ar", "16000", "-ac", "1", "-acodec", "pcm_s16le", "-ac", "1",
                    // 确保单声道
                    "-sample_fmt", "s16",                        // 明确的采样格式
                    "-y", processedPath));

            ProcessBuilder pb = new ProcessBuilder(commands);
            Process process = pb.start();

            // 读取错误流获取进度
            Thread errorThread = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.contains("time=")) {
                            System.out.print("\r🔄 音频增强处理中: " + line);
                        }
                    }
                } catch (IOException e) {
                    // 忽略
                }
            });
            errorThread.start();

            int exitCode = process.waitFor();
            errorThread.join();

            if (exitCode == 0) {
                System.out.println("\n✅ 音频增强预处理完成");
                return processedPath;
            }

        } catch (Exception e) {
            System.out.println("⚠️ 增强预处理失败: " + e.getMessage());
        }

        // 降级到基础预处理
        return preprocessAudio(originalPath);
    }

    /**
     * 音频预处理 - 关键步骤！
     */
    private static String preprocessAudio(String originalPath) {
        String processedPath = "audio/processed_audio.wav";

        try {
            System.out.println("🎵 开始音频预处理...");
            // 针对语音识别的优化参数
            List<String> commands = new ArrayList<>(Arrays.asList(
                    "D:\\software\\ffmpeg-master-latest-win64-gpl-shared\\bin\\ffmpeg.exe",
                    "-i", originalPath,
                    "-af",
                    // 语音优化处理链
                    "highpass=f=80,lowpass=f=8000," +           // 更宽的频带保留更多语音特征
                            "anlmdn=s=0.3:p=0.5:r=0.1," +              // 非局部均值降噪
                            "compand=attacks=0.05:decays=0.2:points=-80/-80|-45/-15|-20/-10|0/0," +
                            "dynaudnorm=p=0.5:m=100:s=12:r=1," +       // 动态标准化
                            "aresample=resampler=soxr",                // 高质量重采样
                    "-ar", "16000",
                    "-ac", "1",
                    "-acodec", "pcm_s16le",
                    "-sample_fmt", "s16",
                    "-fflags", "+genpts",           // 生成时间戳
                    "-flags", "+low_delay",         // 低延迟
                    "-y",
                    processedPath
            ));

            ProcessBuilder pb = new ProcessBuilder(commands);
            Process process = pb.start();

            // 读取处理进度
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.contains("time=")) {
                        System.out.print("\r🔄 音频处理中: " + line);
                    }
                }
            }

            int exitCode = process.waitFor();
            if (exitCode == 0) {
                System.out.println("\n✅ 音频预处理完成");
                return processedPath;
            } else {
                System.out.println("\n❌ 音频预处理失败，使用原始文件");
                return originalPath;
            }

        } catch (Exception e) {
            System.out.println("⚠️ 预处理失败，使用原始文件: " + e.getMessage());
            return originalPath;
        }
    }

    /**
     * 优化后的识别逻辑
     */
    private static void recognizeWithOptimization(String audioPath, RecognitionResultHandler resultHandler) {
        // 设置日志级别为 WARN 减少输出噪音
        LibVosk.setLogLevel(LogLevel.WARNINGS);

        // 尝试加载更好的模型
        String modelPath = getBestAvailableModel();
        System.out.println("🧠 使用模型: " + new File(modelPath).getName());

        try (Model model = new Model(modelPath); Recognizer recognizer = new Recognizer(model, 16000.0f)) {

            // 设置识别参数 - 重要！
            recognizer.setWords(true);
            recognizer.setPartialWords(true);
            recognizer.setMaxAlternatives(5); // 获取更多候选

            File audioFile = new File(audioPath);
            if (!audioFile.exists()) {
                System.out.println("❌ 音频文件不存在: " + audioPath);
                return;
            }
            AudioInputStream audioInputStream = getAudioInputStream(audioFile);
            // 预读取整个音频文件到内存（适用于较小文件）
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] tempBuffer = new byte[4096];
            int bytesRead;
            while ((bytesRead = audioInputStream.read(tempBuffer)) != -1) {
                baos.write(tempBuffer, 0, bytesRead);
            }
            byte[] audioData = baos.toByteArray();



            byte[] buffer = new byte[2048]; // 更小的缓冲区提高实时性
            int totalBytes = 0;
            long startTime = System.nanoTime();
            System.out.println("\n🎤 开始语音识别... "+ LocalDateTime.now());
            System.out.println("=".repeat(50));
            while ((bytesRead = audioInputStream.read(buffer)) >= 0) {
                totalBytes = totalBytes + bytesRead;
                if (bytesRead > 0) {
                    if (recognizer.acceptWaveForm(buffer, bytesRead)) {
                        // 最终结果
                        String result = extractCleanText(recognizer.getResult());
                        if (!result.isEmpty()) {
                            String cleanedResult = enhancedTextCleanup(result);
                            System.out.println("✅ 识别结果: " + cleanedResult);
                            // 将结果添加到全局变量中
                            resultHandler.addResult(cleanedResult);
                        }
                    }
                }
            }

            // 统计信息
            double duration = (double) totalBytes / (16000 * 2); // 16kHz, 16bit = 2 bytes
            System.out.printf("📈 音频时长: %.2f 秒\n", duration,LocalDateTime.now());
            long endTime = System.nanoTime();
             duration = (endTime - startTime) / 1_000_000_000.0; // 转换为秒
            System.out.println("总耗时: " + String.format("%.2f", duration) + " 秒");

            audioInputStream.close();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static AudioInputStream getAudioInputStream(File audioFile) throws UnsupportedAudioFileException, IOException {
        AudioInputStream audioInputStream = AudioSystem.getAudioInputStream(audioFile);
        AudioFormat format = audioInputStream.getFormat();

        // 详细音频信息
        System.out.println("📊 音频格式信息:");
        System.out.println("   采样率: " + format.getSampleRate() + "Hz");
        System.out.println("   位深度: " + format.getSampleSizeInBits() + "bit");
        System.out.println("   声道数: " + format.getChannels());
        System.out.println("   编码格式: " + format.getEncoding());
        System.out.println("   帧长: " + format.getFrameSize() + " bytes");
        System.out.println("   帧率: " + format.getFrameRate() + " Hz");

        // 验证格式
        if (format.getSampleRate() != 16000 || format.getSampleSizeInBits() != 16 || format.getChannels() != 1) {
            System.out.println("⚠️ 音频格式不标准，可能影响识别效果");
        }
        return audioInputStream;
    }

    /**
     * 选择最佳可用模型
     */
    private static String getBestAvailableModel() {
        // 按优先级尝试不同的模型
        String[] modelPaths = {
                // "models/vosk-model-small-cn-0.22",     //小模型
                "models/vosk-model-cn-0.22",     // 大模型，准确率更高
        };

        for (String path : modelPaths) {
            File modelDir = new File(path);
            if (modelDir.exists() && modelDir.isDirectory()) {
                System.out.println("✅ 找到模型: " + path);
                return path;
            }
        }

        // 如果都没有，使用默认的
        System.out.println("⚠️ 使用默认模型");
        return "models/vosk-model-cn-0.22";
    }

    /**
     * 从 JSON 中提取并清理文本
     */
    private static String extractCleanText(String json) {
        if (json == null || json.isEmpty()) return "";

        try {
            String text = "";
            if (json.contains("\"text\" : \"")) {
                int start = json.indexOf("\"text\" : \"") + 10;
                int end = json.indexOf("\"", start);
                text = json.substring(start, end).trim();
            }

            return filterMeaninglessText(text);

        } catch (Exception e) {
            return "";
        }
    }

    /**
     * 过滤无意义的识别结果
     */
    private static String filterMeaninglessText(String text) {
        if (text == null || text.isEmpty()) return "";

        // 过滤无意义的重复词和噪音
        String[] noisePatterns = {"嗯嗯嗯", "啊啊啊", "哈哈哈", "行行行", "[unk]", "嗯 嗯 嗯", "啊 啊 啊", "哈哈哈 哈哈哈", "呵呵呵", "嘻嘻嘻",
                "额额额", "呃呃呃", "啧啧啧"};

        for (String noise : noisePatterns) {
            if (text.contains(noise)) {
                return "";
            }
        }

        // 过滤过短的文本（去除空格和标点后）
        String cleanText = text.replaceAll("[\\s\\pP]", "");
        if (cleanText.length() < 2) {
            return "";
        }

        return text;
    }


    /**
     * 增强版文本清理
     */
    private static String enhancedTextCleanup(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "";
        }
        text = text.replaceAll("\\s+", "");
        return text;
    }



}