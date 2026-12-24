#!/usr/bin/env bash
set -euo pipefail

PROPS_FILE="version.properties"
FORCE=0
INPUT_ARG=""

# Parse arguments
for arg in "$@"; do
    if [[ "$arg" == "--force" ]]; then
        FORCE=1
    elif [[ -z "$INPUT_ARG" ]]; then
        INPUT_ARG="$arg"
    else
        echo "Error: unknown argument '$arg'" >&2
        echo "Usage: $0 <version, e.g. 0.804 or 804> [--force]" >&2
        exit 1
    fi
done

if [[ -z "$INPUT_ARG" ]]; then
    echo "Error: missing version argument." >&2
    echo "Usage: $0 <version, e.g. 0.804 or 804> [--force]" >&2
    exit 1
fi

# Validate format and convert to integer VERSION_CODE
NEW_CODE=0
if [[ "$INPUT_ARG" =~ ^[0-9]+$ ]]; then
    # Plain integer format (e.g. 804)
    NEW_CODE=$((10#$INPUT_ARG))
elif [[ "$INPUT_ARG" =~ ^([0-9]+)\.([0-9]{1,3})$ ]]; then
    # 0.xxx or x.xxx format
    MAJOR="${BASH_REMATCH[1]}"
    MINOR_STR="${BASH_REMATCH[2]}"
    # Pad to 3 digits (e.g. .8 -> 800, .80 -> 800, .804 -> 804)
    if [[ ${#MINOR_STR} -eq 1 ]]; then
        MINOR_STR="${MINOR_STR}00"
    elif [[ ${#MINOR_STR} -eq 2 ]]; then
        MINOR_STR="${MINOR_STR}0"
    fi
    NEW_CODE=$(( 10#$MAJOR * 1000 + 10#$MINOR_STR ))
else
    echo "Error: invalid version format '$INPUT_ARG'. Expected integer or 'x.xxx' (e.g. 0.804 or 804)." >&2
    exit 1
fi

if [[ ! -f "$PROPS_FILE" ]]; then
    echo "Error: $PROPS_FILE not found." >&2
    exit 1
fi

# Read previous version
OLD_CODE_STR=$(grep -E '^VERSION_CODE=' "$PROPS_FILE" | cut -d'=' -f2 | tr -d '[:space:]')
if [[ -z "$OLD_CODE_STR" || ! "$OLD_CODE_STR" =~ ^[0-9]+$ ]]; then
    echo "Error: invalid VERSION_CODE format in $PROPS_FILE." >&2
    exit 1
fi
OLD_CODE=$((10#$OLD_CODE_STR))

# Verify version increases
if [[ $NEW_CODE -le $OLD_CODE && $FORCE -eq 0 ]]; then
    echo "Error: new version ($NEW_CODE) must be greater than current version ($OLD_CODE)." >&2
    echo "Pass --force to lower or keep the version." >&2
    exit 1
fi

# Write version.properties
sed -i "s/^VERSION_CODE=.*/VERSION_CODE=${NEW_CODE}/" "$PROPS_FILE"

# Read back to confirm
VERIFIED_CODE_STR=$(grep -E '^VERSION_CODE=' "$PROPS_FILE" | cut -d'=' -f2 | tr -d '[:space:]')
VERIFIED_CODE=$((10#$VERIFIED_CODE_STR))
if [[ $VERIFIED_CODE -ne $NEW_CODE ]]; then
    echo "Error: write verification failed! Read $VERIFIED_CODE, expected $NEW_CODE." >&2
    exit 1
fi

# Format output (integer arithmetic)
OLD_MAJOR=$(( OLD_CODE / 1000 ))
OLD_MINOR=$(( OLD_CODE % 1000 ))
OLD_NAME=$(printf "%d.%03d" "$OLD_MAJOR" "$OLD_MINOR")

NEW_MAJOR=$(( NEW_CODE / 1000 ))
NEW_MINOR=$(( NEW_CODE % 1000 ))
NEW_NAME=$(printf "%d.%03d" "$NEW_MAJOR" "$NEW_MINOR")

echo "Old ($OLD_NAME / $OLD_CODE) -> New ($NEW_NAME / $NEW_CODE), versionName=${NEW_NAME}, versionCode=${NEW_CODE}"
