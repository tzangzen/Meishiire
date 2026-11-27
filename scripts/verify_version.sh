#!/usr/bin/env bash
set -euo pipefail

PROPS_FILE="version.properties"

if [[ ! -f "$PROPS_FILE" ]]; then
    echo "MISMATCH: 未找到 $PROPS_FILE" >&2
    exit 1
fi

# 1. 查找 aapt2 工具
AAPT2_BIN=""
if command -v aapt2 &>/dev/null; then
    AAPT2_BIN=$(command -v aapt2)
elif [[ -x "/workspaces/Meishiire/.android-sdk/build-tools/34.0.0/aapt2" ]]; then
    AAPT2_BIN="/workspaces/Meishiire/.android-sdk/build-tools/34.0.0/aapt2"
elif [[ -n "${ANDROID_HOME:-}" && -d "${ANDROID_HOME:-}/build-tools" ]]; then
    AAPT2_BIN=$(find "${ANDROID_HOME:-}/build-tools" -name aapt2 -type f -perm -111 2>/dev/null | sort -V | tail -n1 || true)
fi

if [[ -z "$AAPT2_BIN" || ! -x "$AAPT2_BIN" ]]; then
    echo "错误: 未找到可执行的 aapt2 工具。" >&2
    exit 1
fi

# 2. 确定待测 APK 路径
APK_PATH="${1:-}"
if [[ -z "$APK_PATH" ]]; then
    APK_PATH="app/build/outputs/apk/debug/app-debug.apk"
    if [[ ! -f "$APK_PATH" ]]; then
        echo "未检测到现有 APK，正在执行 ./gradlew assembleDebug 编译..."
        ./gradlew assembleDebug
    fi
fi

if [[ ! -f "$APK_PATH" ]]; then
    echo "错误: APK 文件不存在: $APK_PATH" >&2
    exit 1
fi

# 3. 读取预期版本
EXP_CODE_STR=$(grep -E '^VERSION_CODE=' "$PROPS_FILE" | cut -d'=' -f2 | tr -d '[:space:]')
EXP_CODE=$((10#$EXP_CODE_STR))
EXP_MAJOR=$(( EXP_CODE / 1000 ))
EXP_MINOR=$(( EXP_CODE % 1000 ))
EXP_NAME=$(printf "%d.%03d" "$EXP_MAJOR" "$EXP_MINOR")

# 4. 使用 aapt2 读取 APK 内实际值
BADGING_OUTPUT=$("$AAPT2_BIN" dump badging "$APK_PATH" 2>/dev/null || true)

ACT_CODE=$(echo "$BADGING_OUTPUT" | grep -o "versionCode='[^']*'" | head -n1 | cut -d"'" -f2)
ACT_NAME_RAW=$(echo "$BADGING_OUTPUT" | grep -o "versionName='[^']*'" | head -n1 | cut -d"'" -f2)

# 剥离 debug 后缀（如有）
ACT_NAME="${ACT_NAME_RAW%-debug}"

# 5. 严格比对
if [[ "$ACT_CODE" == "$EXP_CODE" && "$ACT_NAME" == "$EXP_NAME" ]]; then
    echo "OK: APK 版本验证一致！[versionCode=$ACT_CODE, versionName=$ACT_NAME_RAW, file=$APK_PATH]"
    # Phase 48: Debug Keystore Signature Verification
# ==========================================
EXPECTED_FINGERPRINT_FILE="app/debug.keystore.sha256"
if [ -f "$EXPECTED_FINGERPRINT_FILE" ]; then
    EXPECTED_SHA256=$(cat "$EXPECTED_FINGERPRINT_FILE" | tr -d '[:space:]' | tr '[:lower:]' '[:upper:]')
    
    APKSIGNER_CMD=""
    if command -v apksigner >/dev/null 2>&1; then
        APKSIGNER_CMD="apksigner"
    elif [ -n "${ANDROID_HOME:-}" ] && [ -d "${ANDROID_HOME:-}/build-tools" ]; then
        APKSIGNER_CMD=$(find "${ANDROID_HOME:-}/build-tools" -name apksigner -type f | sort -V | tail -n 1)
    fi
    
    if [ -z "$APKSIGNER_CMD" ] && [ -d "/workspaces/Meishiire/.android-sdk/build-tools" ]; then
        APKSIGNER_CMD=$(find "/workspaces/Meishiire/.android-sdk/build-tools" -name apksigner -type f | sort -V | tail -n 1)
    fi

    if [ -n "$APKSIGNER_CMD" ] && [ -x "$APKSIGNER_CMD" ]; then
        ACTUAL_SHA256=$("$APKSIGNER_CMD" verify --print-certs "$APK_PATH" 2>/dev/null | grep -i "SHA-256 digest:" | head -n 1 | sed 's/.*SHA-256 digest:[[:space:]]*//' | tr -d '[:space:]' | tr '[:lower:]' '[:upper:]')
        
        FORMATTED_ACTUAL=$(echo "$ACTUAL_SHA256" | sed -E 's/..(?!$)/&:/g' 2>/dev/null || echo "$ACTUAL_SHA256")
        
        echo "=== Signature Verification ==="
        echo "Expected SHA-256: $EXPECTED_SHA256"
        echo "Actual SHA-256  : $FORMATTED_ACTUAL"
        
        RAW_EXPECTED=$(echo "$EXPECTED_SHA256" | tr -d ':')
        RAW_ACTUAL=$(echo "$ACTUAL_SHA256" | tr -d ':')
        
        if [ "$RAW_EXPECTED" != "$RAW_ACTUAL" ]; then
            echo "ERROR: Signature fingerprint mismatch!"
            exit 1
        else
            echo "SUCCESS: Signature fingerprint verified."
        fi
    else
        echo "WARNING: apksigner not found, skipping signature fingerprint verification."
    fi
fi

exit 0
else
    echo "MISMATCH: 版本不一致！" >&2
    echo "  预期 (来自 version.properties): versionCode=$EXP_CODE, versionName=$EXP_NAME" >&2
    echo "  实际 (来自 APK 内部元数据):  versionCode=$ACT_CODE, versionName=$ACT_NAME_RAW" >&2
    echo "  目标文件: $APK_PATH" >&2
    exit 1
fi

# ==========================================
