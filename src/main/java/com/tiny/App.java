package com.tiny;

/**
 * Hello world!
 */
public class App {

    /**
     * 需自行下载vosk模型并放到指定目录，支持相互对路劲和绝对路径
     * 参考链接 ：https://alphacephei.com/vosk/models
     */
    public static final  String[] VOSK_MODEL_PATHS = {
            "models/vosk-model-cn-0.22",     // 大模型，准确率更高（体积1.3G左右）
            "models/vosk-model-small-cn-0.22",     //小模型
    };
    /**
     * 需自行下载 ffmpeg 并放到指定目录，支持相互对路劲和绝对路径
     * 参考链接 ：https://github.com/BtbN/FFmpeg-Builds/releases
     */
    public static final String FFMPEG_PATH ="ffmpeg-master-latest-win64-gpl-shared/bin//ffmpeg.exe";

    /**
     * vosk 识别单个音频文件无法利用多核cpu，将文件创建多个任务进行处理能显著提高效率
     * 但是将音频文件分片处理后有可能出现一句话截断的情况，分片时长太小会影响识别效果
     */
    public static String SEGMENT_TIME ="30";

    public static void main(String[] args) {
        String inputFileName = "audio/《新闻联播》首位90后主播来啦！_哔哩哔哩_bilibili.mp3";
        String outputFileName = "output/recognition_output.LICENSE.txt";
        try {

            RecognitionResultHandler resultHandler = new RecognitionResultHandler(inputFileName, outputFileName);
             // 1. 预处理音频
            VoskRecognition.enhancedPreprocessAudio(resultHandler);
            long startTime = System.nanoTime();
            // 2. 使用优化后的识别
            VoskRecognition.recognizeWithOptimization(ThreadTool.cpuThreadPoolExecutor,resultHandler);
            // 3. 将所有识别结果保存到文件
            resultHandler.saveResults();

            long endTime = System.nanoTime();
            double duration = (endTime - startTime) / 1_000_000_000.0; // 转换为秒
            System.out.println("总耗时: " + String.format("%.2f", duration) + " 秒");
        } catch (Exception e) {
            e.printStackTrace();
        }
        System.exit(0);
    }

}
