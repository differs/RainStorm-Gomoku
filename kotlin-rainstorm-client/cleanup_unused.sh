#!/bin/bash
# 未使用资源清理脚本
# 使用方法: ./cleanup_unused.sh

echo "🔍 查找 Android 项目中可能未使用的资源..."

PROJECT_DIR="app/src/main/res"

# 查找所有资源文件
for res in $(find "$PROJECT_DIR" -type f \( -name "*.xml" -o -name "*.png" -o -name "*.jpg" -o -name "*.webp" \)); do
    res_name=$(basename "$res" | sed 's/\.[^.]*$//')
    
    # 跳过 ic_launcher 等系统资源
    if [[ "$res_name" == ic_launcher* ]] || [[ "$res_name" == ic_* ]]; then
        continue
    fi
    
    # 检查是否被引用
    if ! grep -r "$res_name" app/src/main/java --include="*.kt" --include="*.xml" > /dev/null 2>&1; then
        echo "⚠️  可能未使用: $res"
    fi
done

echo ""
echo "✅ 检查完成。请手动确认上述资源是否需要删除。"
