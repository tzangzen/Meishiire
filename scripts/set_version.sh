#!/usr/bin/env bash
set -euo pipefail

PROPS_FILE="version.properties"
FORCE=0
INPUT_ARG=""

# 参数解析
for arg in "$@"; do
    if [[ "$arg" == "--force" ]]; then
        FORCE=1
    elif [[ -z "$INPUT_ARG" ]]; then
        INPUT_ARG="$arg"
    else
        echo "错误: 未知参数 '$arg'" >&2
        echo "用法: $0 <版本号，如 0.804 或 804> [--force]" >&2
        exit 1
    fi
done

if [[ -z "$INPUT_ARG" ]]; then
    echo "错误: 缺少版本号参数。" >&2
    echo "用法: $0 <版本号，如 0.804 或 804> [--force]" >&2
    exit 1
fi

# 格式校验与转为纯整数 VERSION_CODE
NEW_CODE=0
if [[ "$INPUT_ARG" =~ ^[0-9]+$ ]]; then
    # 纯整数格式 (如 804)
    NEW_CODE=$((10#$INPUT_ARG))
elif [[ "$INPUT_ARG" =~ ^([0-9]+)\.([0-9]{1,3})$ ]]; then
    # 0.xxx 或 x.xxx 格式
    MAJOR="${BASH_REMATCH[1]}"
    MINOR_STR="${BASH_REMATCH[2]}"
    # 补齐三位数字 (例如 .8 -> 800, .80 -> 800, .804 -> 804)
    if [[ ${#MINOR_STR} -eq 1 ]]; then
        MINOR_STR="${MINOR_STR}00"
    elif [[ ${#MINOR_STR} -eq 2 ]]; then
        MINOR_STR="${MINOR_STR}0"
    fi
    NEW_CODE=$(( 10#$MAJOR * 1000 + 10#$MINOR_STR ))
else
    echo "错误: 非法版本号格式 '$INPUT_ARG'。仅接受纯整数或 'x.xxx' 格式（如 0.804 或 804）。" >&2
    exit 1
fi

if [[ ! -f "$PROPS_FILE" ]]; then
    echo "错误: 未找到 $PROPS_FILE 文件。" >&2
    exit 1
fi

# 读取旧版本号
OLD_CODE_STR=$(grep -E '^VERSION_CODE=' "$PROPS_FILE" | cut -d'=' -f2 | tr -d '[:space:]')
if [[ -z "$OLD_CODE_STR" || ! "$OLD_CODE_STR" =~ ^[0-9]+$ ]]; then
    echo "错误: $PROPS_FILE 中的 VERSION_CODE 格式无效。" >&2
    exit 1
fi
OLD_CODE=$((10#$OLD_CODE_STR))

# 递增性校验
if [[ $NEW_CODE -le $OLD_CODE && $FORCE -eq 0 ]]; then
    echo "错误: 新版本号 ($NEW_CODE) 必须严格大于当前版本号 ($OLD_CODE)。" >&2
    echo "若确需降低或维持版本，请追加 --force 参数。" >&2
    exit 1
fi

# 写入 version.properties
sed -i "s/^VERSION_CODE=.*/VERSION_CODE=${NEW_CODE}/" "$PROPS_FILE"

# 重新读回确认
VERIFIED_CODE_STR=$(grep -E '^VERSION_CODE=' "$PROPS_FILE" | cut -d'=' -f2 | tr -d '[:space:]')
VERIFIED_CODE=$((10#$VERIFIED_CODE_STR))
if [[ $VERIFIED_CODE -ne $NEW_CODE ]]; then
    echo "错误: 写入验证失败！读取到的值为 $VERIFIED_CODE，期望值为 $NEW_CODE。" >&2
    exit 1
fi

# 计算输出格式 (纯整数运算)
OLD_MAJOR=$(( OLD_CODE / 1000 ))
OLD_MINOR=$(( OLD_CODE % 1000 ))
OLD_NAME=$(printf "%d.%03d" "$OLD_MAJOR" "$OLD_MINOR")

NEW_MAJOR=$(( NEW_CODE / 1000 ))
NEW_MINOR=$(( NEW_CODE % 1000 ))
NEW_NAME=$(printf "%d.%03d" "$NEW_MAJOR" "$NEW_MINOR")

echo "旧版本 ($OLD_NAME / $OLD_CODE) → 新版本 ($NEW_NAME / $NEW_CODE)，versionName=${NEW_NAME}，versionCode=${NEW_CODE}"
