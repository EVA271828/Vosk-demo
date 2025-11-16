# Vosk 语音识别演示项目

## 项目简介

本项目是一个基于Vosk语音识别引擎的Java应用程序，用于将音频文件转换为文本。该项目采用了多线程并行处理和音频预处理技术，提高了语音识别的效率和准确性。

## 功能特点

- 支持中文语音识别
- 采用多线程并行处理，提高识别效率
- 音频预处理增强，提高识别准确性
- 支持音频文件分片处理
- 自动清理临时文件
- 结果自动保存到文本文件

## 项目结构

```
vosk-demo/
├── audio/                         # 音频文件目录
│   └── 《新闻联播》首位90后主播来啦！_哔哩哔哩_bilibili.mp3
├── ffmpeg-master-latest-win64-gpl-shared/  # FFmpeg工具目录
├── models/                        # Vosk模型目录
│   ├── vosk-model-cn-0.22/       # 大模型（高准确率）
│   └── vosk-model-small-cn-0.22/  # 小模型（低资源占用）
├── output/                        # 输出目录
│   └── recognition_output.txt
├── pom.xml                        # Maven配置文件
├── src/                           # 源代码目录
│   └── main/
│       └── java/
│           └── com/
│               └── tiny/
│                   ├── App.java                 # 主程序入口
│                   ├── RecognitionResultHandler.java  # 结果处理类
│                   ├── ThreadTool.java          # 线程工具类
│                   └── VoskRecognition.java     # 语音识别核心类
└── README.md                      # 本文件
```

## 环境要求

- Java 17 或更高版本
- Maven 3.6 或更高版本
- FFmpeg（已包含在项目中）
- Vosk语音识别模型（需自行下载）

## 安装与配置

### 1. 克隆项目

```bash
git clone https://github.com/yourusername/vosk-demo.git
cd vosk-demo
```

### 2. 下载Vosk模型

从[Vosk官方模型库](https://alphacephei.com/vosk/models)下载中文模型，推荐以下模型：

- 大模型（高准确率）：vosk-model-cn-0.22
- 小模型（低资源占用）：vosk-model-small-cn-0.22

将下载的模型解压到项目的`models/`目录下。

### 3. 编译项目

```bash
mvn clean package
```

## 使用方法

### 运行程序

```bash
java -jar target/vosk-demo-1.0-SNAPSHOT.jar
```

### 自定义音频文件

修改`App.java`中的`inputFileName`变量，指定您要识别的音频文件路径：

```java
String inputFileName = "audio/您的音频文件.mp3";
String outputFileName = "output/识别结果.LICENSE.txt";
```

## 核心类说明

### App.java

主程序入口类，负责初始化和调用语音识别功能。

### VoskRecognition.java

语音识别核心类，包含以下主要功能：
- 音频预处理（降噪、标准化等）
- 语音识别
- 结果清理和优化
- 多线程处理

### RecognitionResultHandler.java

结果处理类，负责：
- 管理输入输出文件
- 收集识别结果
- 保存结果到文件

### ThreadTool.java

线程工具类，提供线程池配置：
- CPU密集型任务线程池
- IO密集型任务线程池

## 参数配置

### 模型路径

在`App.java`中配置Vosk模型路径：

```java
public static final String[] VOSK_MODEL_PATHS = {
    "models/vosk-model-cn-0.22",     // 大模型，准确率更高（体积1.3G左右）
    "models/vosk-model-small-cn-0.22",     //小模型
};
```

### FFmpeg路径

在`App.java`中配置FFmpeg路径：

```java
public static final String FFMPEG_PATH ="ffmpeg-master-latest-win64-gpl-shared/bin//ffmpeg.exe";
```

### 音频分片时长

在`App.java`中配置音频分片时长（单位：秒）：

```java
public static String SEGMENT_TIME ="30";
```

## 注意事项

1. 音频分片时长不宜过短，否则可能导致一句话被截断，影响识别效果。
2. 首次运行时，Vosk模型加载可能需要一些时间。
3. 程序会自动创建临时目录处理音频，并在程序退出时清理这些临时文件。
4. 识别结果会自动保存到指定的输出文件中。

## 技术栈

- Java 17
- Maven
- Vosk 语音识别引擎
- FFmpeg 音频处理工具

## 许可证

本项目采用MIT许可证，详见[LICENSE](LICENSE)文件。

## 贡献

欢迎提交Issue和Pull Request来改进本项目。
