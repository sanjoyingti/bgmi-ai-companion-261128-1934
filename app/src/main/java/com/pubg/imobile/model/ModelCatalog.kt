package com.pubg.imobile.model

data class ModelInfo(
    val id: String,
    val name: String,
    val description: String,
    val approxBytes: Long,
    val urls: List<String>,
    val labels: List<String>,
    val inputSize: Int,
    val providesHeadKeypoint: Boolean
)

/**
 * COCO labels the default detector emits, in index order. Index 0 is "person",
 * which is the only class the stock model can output; the extra BGMI classes
 * (bot, beast, snow_particle) light up when a model that actually outputs them is selected.
 */
val COCO_LABELS: List<String> = listOf(
    "person", "bicycle", "car", "motorcycle", "airplane", "bus", "train", "truck", "boat",
    "traffic light", "fire hydrant", "stop sign", "parking meter", "bench", "bird", "cat",
    "dog", "horse", "sheep", "cow", "elephant", "bear", "zebra", "giraffe", "backpack",
    "umbrella", "handbag", "tie", "suitcase", "frisbee", "skis", "snowboard", "sports ball",
    "kite", "baseball bat", "baseball glove", "skateboard", "surfboard", "tennis racket",
    "bottle", "wine glass", "cup", "fork", "knife", "spoon", "bowl", "banana", "apple",
    "sandwich", "orange", "broccoli", "carrot", "hot dog", "pizza", "donut", "cake", "chair",
    "couch", "potted plant", "bed", "dining table", "toilet", "tv", "laptop", "mouse",
    "remote", "keyboard", "cell phone", "microwave", "oven", "toaster", "sink",
    "refrigerator", "book", "clock", "vase", "scissors", "teddy bear", "hair drier",
    "toothbrush"
)

val MODEL_CATALOG: List<ModelInfo> = listOf(
    ModelInfo(
        id = "yolov8n",
        name = "YOLOv8n · person detector",
        description = "Stock YOLOv8 nano, 640×640, ONNX. Reliable person class, small file, runs on CPU/NNAPI.",
        approxBytes = 12_200_000L,
        urls = listOf(
            "https://github.com/ultralytics/assets/releases/download/v8.3.0/yolov8n.onnx",
            "https://github.com/ultralytics/assets/releases/download/v8.2.0/yolov8n.onnx",
            "https://huggingface.co/SpotLab/yolov8n-onnx/resolve/main/yolov8n.onnx"
        ),
        labels = COCO_LABELS,
        inputSize = 640,
        providesHeadKeypoint = false
    ),
    ModelInfo(
        id = "yolo11n",
        name = "YOLO11n · person detector",
        description = "Newer YOLO11 nano, 640×640, ONNX. Same person class, tighter boxes on small targets.",
        approxBytes = 11_400_000L,
        urls = listOf(
            "https://github.com/ultralytics/assets/releases/download/v8.3.0/yolo11n.onnx",
            "https://github.com/ultralytics/assets/releases/download/v8.2.0/yolo11n.onnx"
        ),
        labels = COCO_LABELS,
        inputSize = 640,
        providesHeadKeypoint = false
    )
)

fun modelById(id: String): ModelInfo = MODEL_CATALOG.firstOrNull { it.id == id } ?: MODEL_CATALOG[0]
