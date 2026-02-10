#!/bin/bash
#===============================================================================
# 五子棋游戏测试 - YOLOv8 图像分析脚本
#===============================================================================

set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PYTHON_SCRIPT="$SCRIPT_DIR/yolo_analyzer.py"
IMAGE_PATH="$1"
MODEL_PATH="${2:-}"
VERBOSE=false
SAVE_DEBUG=false

# 颜色
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 帮助信息
show_help() {
    echo "用法: $0 <截图路径> [模型路径] [选项]"
    echo ""
    echo "选项:"
    echo "  -m, --model <路径>    YOLOv8 模型文件路径 (可选)"
    echo "  -v, --verbose        详细输出"
    echo "  -d, --debug          保存调试图像"
    echo "  -eb, --expected-black <数量>  预期黑子数量"
    echo "  -ew, --expected-white <数量>  预期白子数量"
    echo "  -h, --help           显示帮助信息"
    echo ""
    echo "示例:"
    echo "  $0 screenshot.png"
    echo "  $0 screenshot.png -m best.pt -v"
    echo "  $0 screenshot.png -eb 10 -ew 8"
}

# 检查 Python 环境
check_python() {
    if ! command -v python3 &> /dev/null; then
        echo -e "${RED}错误: 需要 Python 3${NC}"
        exit 1
    fi

    # 检查必要的库
    echo "检查 Python 依赖..."
    python3 -c "import cv2; print(f'  OpenCV: {cv2.__version__}')" 2>/dev/null || echo -e "  ${YELLOW}警告: OpenCV 未安装 (pip install opencv-python)${NC}"
    python3 -c "import numpy; print(f'  NumPy: {numpy.__version__}')" 2>/dev/null || echo -e "  ${YELLOW}警告: NumPy 未安装${NC}"
}

# 运行分析
run_analysis() {
    if [ ! -f "$IMAGE_PATH" ]; then
        echo -e "${RED}错误: 截图文件不存在: $IMAGE_PATH${NC}"
        exit 1
    fi

    echo ""
    echo -e "${GREEN}开始分析: $IMAGE_PATH${NC}"
    echo "================================"

    # 构建命令
    CMD="python3 $PYTHON_SCRIPT $IMAGE_PATH"
    [ -n "$MODEL_PATH" ] && CMD="$CMD --model $MODEL_PATH"
    [ "$VERBOSE" = true ] && CMD="$CMD --verbose"
    [ "$SAVE_DEBUG" = true ] && CMD="$CMD --save-debug"

    # 预期值
    [ -n "$EXPECTED_BLACK" ] && CMD="$CMD --expected-black $EXPECTED_BLACK"
    [ -n "$EXPECTED_WHITE" ] && CMD="$CMD --expected-white $EXPECTED_WHITE"

    # 执行
    eval $CMD
}

# 主函数
main() {
    # 解析参数
    while [[ $# -gt 0 ]]; do
        case $1 in
            -m|--model)
                MODEL_PATH="$2"
                shift 2
                ;;
            -v|--verbose)
                VERBOSE=true
                shift
                ;;
            -d|--debug)
                SAVE_DEBUG=true
                shift
                ;;
            -eb|--expected-black)
                EXPECTED_BLACK="$2"
                shift 2
                ;;
            -ew|--expected-white)
                EXPECTED_WHITE="$2"
                shift 2
                ;;
            -h|--help)
                show_help
                exit 0
                ;;
            *)
                IMAGE_PATH="$1"
                shift
                ;;
        esac
    done

    check_python
    run_analysis
}

main "$@"
