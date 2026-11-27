#!/usr/bin/env bash
set -euo pipefail

git config core.hooksPath .githooks
chmod +x .githooks/* 2>/dev/null || true
echo "Git hooks 已成功配置到 .githooks/ 目录。"
