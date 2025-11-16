package com.tiny;

import org.vosk.LibVosk;
import org.vosk.LogLevel;
import org.vosk.Model;
import org.vosk.Recognizer;

import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.tiny.App.*;

public class VoskRecognition {

    public static Model model;

    // 初始化模型
    static {
        String modelPath = chooseBestAvailableModel();
        try {
            LibVosk.setLogLevel(LogLevel.WARNINGS);
            System.out.println("🎵 模型加载中: " + modelPath);
            model = new Model(modelPath);
            System.out.println("🎵 模型加载完成");

        } catch (IOException e) {
            throw new Error("模型加载失败", e);
        }
    }

    /**
     * 增强版音频预处理
     */
    public static void enhancedPreprocessAudio(RecognitionResultHandler resultHandler) {


        try {
            Path tempDir = null;
            // 创建临时文件夹
            tempDir = Files.createTempDirectory("resultHandler");
            String processedPath = tempDir.resolve("segment_%03d.wav").toString();
            System.out.println("🎵 开始增强音频预处理...");
            // 多阶段处理管道
            Process process = getProcess(resultHandler, processedPath);
            // 读取错误流获取进度
            Thread errorThread = thread(process);

            int exitCode = process.waitFor();
            errorThread.join();

            if (exitCode == 0) {
                System.out.println("\n✅ 音频增强预处理完成");
                resultHandler.setInputFiles(collectFilesFromTempDir(tempDir));
                // 注册JVM关闭钩子，在程序退出时清理临时文件
                registerCleanupHook(tempDir);
            } else {

                throw new Error("⚠️ 增强预处理失败 exitCode: " + exitCode);
            }

        } catch (Exception e) {
            throw new Error("⚠️ 增强预处理失败: " + e.getMessage());
        }

    }

    private static Thread thread(Process process) {
        Thread errorThread = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.contains("time=")) {
                        System.out.print("\r🔄 音频增强处理中: " + line);
                    }
                }
            } catch (IOException e) {
                e.printStackTrace();
            }
        });
        errorThread.start();
        return errorThread;
    }

    /**
     * 从临时目录收集所有wav文件（按数字顺序）
     */
    private static List<String> collectFilesFromTempDir(Path tempDir) throws IOException {
        try (Stream<Path> files = Files.list(tempDir)) {
            return files
                    .filter(path -> path.toString().endsWith(".wav"))
                    .map(Path::toAbsolutePath)
                    .map(Path::toString)
                    .collect(Collectors.toList());
        }
    }

    /**
     * 注册JVM关闭钩子，自动清理临时文件
     */
    private static void registerCleanupHook(Path tempDir) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                if (Files.exists(tempDir)) {
                    cleanupTempDir(tempDir);
                    System.out.println("🧹 已清理临时目录: " + tempDir);
                }
            } catch (Exception e) {
                System.out.println("⚠️ 清理临时目录失败: " + e.getMessage());
            }
        }));
    }

    /**
     * 清理临时目录
     */
    public static void cleanupTempDir(Path tempDir) {
        if (tempDir == null || !Files.exists(tempDir)) {
            return;
        }

        try {
            // 递归删除临时目录中的所有文件
            Files.walk(tempDir)
                    .sorted(Comparator.reverseOrder()) // 先删除文件，再删除目录
                    .map(Path::toFile)
                    .forEach(File::delete);
        } catch (IOException e) {
            System.out.println("⚠️ 清理临时目录失败: " + e.getMessage());
        }
    }

    /**
     * 从segment_list文件读取输出文件（最优雅的方式）
     */
    private static List<String> getOutputFilesFromList(String segmentListPath) {
        List<String> files = new ArrayList<>();
        try {
            Path listPath = Paths.get(segmentListPath);

            if (Files.exists(listPath)) {
                files = Files.readAllLines(listPath)
                        .stream()
                        .filter(line -> !line.trim().isEmpty())
                        .map(File::new)
                        .filter(File::exists)
                        .map(File::getAbsolutePath)
                        .collect(Collectors.toList());

                // 清理列表文件
                Files.deleteIfExists(listPath);
            }
        } catch (IOException e) {
            System.out.println("⚠️ 无法读取segment列表: " + e.getMessage());
        }
        return files;
    }

    private static Process getProcess(RecognitionResultHandler resultHandler, String processedPath) throws IOException {

        List<String> commands = new ArrayList<>(Arrays.asList(FFMPEG_PATH, "-i", resultHandler.getInputFilePath(), "-af",
                // 完整的音频处理链
                "highpass=f=200,lowpass=f=3500," +           // 更精确的带宽限制
                        "afftdn=nf=-20," +                           // 自适应降噪
                        "compand=attacks=0.1:decays=0.1:points=-80/-80|-30/-10|0/0," + // 动态范围压缩
                        "speechnorm=e=6:r=0.0001:l=1," +            // 语音标准化
                        "volume=2.0",                                // 音量增益
                "-ar", "16000", "-ac", "1", "-acodec", "pcm_s16le", "-ac", "1", // 确保单声道
                "-sample_fmt", "s16",                        // 明确的采样格式
                "-f", "segment",                      // 分段输出
                "-segment_time", SEGMENT_TIME,           // 每段30秒
                "-reset_timestamps", "1",             // 重置时间戳
                "-y", // 覆盖输出文件
                processedPath));

        ProcessBuilder pb = new ProcessBuilder(commands);
        Process process = pb.start();
        return process;
    }


    /**
     * 优化后的识别逻辑
     */
    public static void recognizeWithOptimization(ThreadPoolExecutor cpuThreadPoolExecutor,
                                                 RecognitionResultHandler resultHandler) {
        List<String> inputFiles = resultHandler.getInputFiles();
        List<CompletableFuture<Void>> futures = new ArrayList<>();

        for (String inputFile : inputFiles) {
            CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                executor(resultHandler, inputFile);
            }, cpuThreadPoolExecutor);
            futures.add(future);
        }

        // 等待所有任务完成
        try {
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            System.out.println("✅ 所有音频识别任务已完成");
        } catch (Exception e) {
            System.out.println("❌ 任务执行出错: " + e.getMessage());
        }
    }

    private static void executor(RecognitionResultHandler resultHandler, String audioPath) {
        try {
            File audioFile = new File(audioPath);
            if (!audioFile.exists()) {
                System.out.println("❌ 音频文件不存在: " + audioPath);
                return;
            }
            AudioInputStream audioInputStream = getAudioInputStream(audioFile);
            Recognizer recognizer = new Recognizer(model, 16000.0f);
            // 设置识别参数 - 重要！
            recognizer.setWords(true);
            recognizer.setPartialWords(true);
            recognizer.setMaxAlternatives(5); // 获取更多候选
            byte[] buffer = new byte[2048]; // 更小的缓冲区提高实时性
            int totalBytes = 0;
            int bytesRead;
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
                            resultHandler.addResult(audioPath, cleanedResult);
                        }
                    }
                }
            }
            // 🔥 重要：处理最后剩余的音频数据
            String finalResult = extractCleanText(recognizer.getFinalResult());
            if (!finalResult.isEmpty()) {
                String cleanedFinalResult = enhancedTextCleanup(finalResult);
                System.out.println("✅ 最终识别结果: " + cleanedFinalResult);
                resultHandler.addResult(audioPath, cleanedFinalResult);
            }

            // 统计信息
            audioInputStream.close();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static AudioInputStream getAudioInputStream(File audioFile) throws UnsupportedAudioFileException,
            IOException {
        AudioInputStream audioInputStream = AudioSystem.getAudioInputStream(audioFile);
        AudioFormat format = audioInputStream.getFormat();

        // // 详细音频信息
        // System.out.println("📊 音频格式信息:");
        // System.out.println("   采样率: " + format.getSampleRate() + "Hz");
        // System.out.println("   位深度: " + format.getSampleSizeInBits() + "bit");
        // System.out.println("   声道数: " + format.getChannels());
        // System.out.println("   编码格式: " + format.getEncoding());
        // System.out.println("   帧长: " + format.getFrameSize() + " bytes");
        // System.out.println("   帧率: " + format.getFrameRate() + " Hz");

        // 验证格式
        if (format.getSampleRate() != 16000 || format.getSampleSizeInBits() != 16 || format.getChannels() != 1) {
            System.out.println("⚠️ 音频格式不标准，可能影响识别效果");
        }
        return audioInputStream;
    }

    /**
     * 选择最佳可用模型
     */
    private static String chooseBestAvailableModel() {

        for (String path : VOSK_MODEL_PATHS) {
            File modelDir = new File(path);
            if (modelDir.exists() && modelDir.isDirectory()) {
                System.out.println("✅ 找到模型: " + path);
                return path;
            }
        }

        // 如果都没有，使用默认的
        throw new Error("❌ 没有找到任何模型，请确保模型文件存在");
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