#!/usr/bin/env bash
set -euo pipefail

PROPS_FILE="version.properties"

if [ ! -f "$PROPS_FILE" ]; then
    echo "错误: 未找到 $PROPS_FILE" >&2
    exit 1
fi

CURRENT_CODE=$(grep "^VERSION_CODE=" "$PROPS_FILE" | cut -d'=' -f2 | tr -d '[:space:]')

if [ -z "$CURRENT_CODE" ]; then
    echo "错误: $PROPS_FILE 中未读取到有效的 VERSION_CODE" >&2
    exit 1
fi

NEW_CODE=$((CURRENT_CODE + 2))
echo "VERSION_CODE=$NEW_CODE" > "$PROPS_FILE"

if [ "$NEW_CODE" -eq 20 ]; then
    NEW_NAME="0.02"
else
    NEW_NAME=$(printf "0.%03d" "$NEW_CODE")
fi

echo "============================================"
echo "版本号已成功递增:"
echo "  versionCode: $CURRENT_CODE -> $NEW_CODE"
echo "  versionName: $NEW_NAME"
echo "============================================"
