#!/bin/bash
# 未使用资源清理脚本
# 运行: ./remove_unused_resources.sh

echo "查找未使用的资源..."

# 查找在代码中未被引用的资源
for res in $(find app/src/main/res -name "*.xml" -o -name "*.png" -o -name "*.jpg"); do
    res_name=$(basename "$res" | sed 's/\.[^.]*$//')
    if ! grep -r "$res_name" app/src/main/java --include="*.kt" --include="*.xml" > /dev/null 2>&1; then
        echo "可能未使用: $res"
    fi
done
