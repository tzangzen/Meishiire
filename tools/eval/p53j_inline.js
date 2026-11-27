#!/usr/bin/env node
// P53j 将过滤后的词池 p53j_vocab_filtered.json 内联写入 synth53i_logic.js 占位符（可重复执行）

const assert = require("assert");
const fs = require("fs");
const path = require("path");

const BEGIN_TAG = "/*P53J_VOCAB_BEGIN*/";
const END_TAG = "/*P53J_VOCAB_END*/";

function countOccurrences(haystack, needle) {
  let count = 0;
  let pos = 0;
  while (true) {
    const idx = haystack.indexOf(needle, pos);
    if (idx === -1) break;
    count++;
    pos = idx + needle.length;
  }
  return count;
}

function main() {
  const vocabPath = path.resolve(__dirname, "p53j_vocab_filtered.json");
  const logicPath = path.resolve(__dirname, "synth53i_logic.js");

  if (!fs.existsSync(vocabPath)) {
    console.error(`[FAIL] 缺少过滤词池文件: ${vocabPath}`);
    process.exit(1);
  }
  if (!fs.existsSync(logicPath)) {
    console.error(`[FAIL] 缺少逻辑文件: ${logicPath}`);
    process.exit(1);
  }

  const vocab = JSON.parse(fs.readFileSync(vocabPath, "utf-8"));
  const vocabLiteral = JSON.stringify(vocab, null, 2);
  assert(!vocabLiteral.includes("/*") && !vocabLiteral.includes("*/"), "词池 JSON 不得包含注释定界符");

  const src = fs.readFileSync(logicPath, "utf-8");
  const beginCount = countOccurrences(src, BEGIN_TAG);
  const endCount = countOccurrences(src, END_TAG);
  assert.strictEqual(beginCount, 1, `期望 ${BEGIN_TAG} 恰好出现 1 次，实际 ${beginCount}`);
  assert.strictEqual(endCount, 1, `期望 ${END_TAG} 恰好出现 1 次，实际 ${endCount}`);

  const beginIdx = src.indexOf(BEGIN_TAG);
  const endIdx = src.indexOf(END_TAG);
  assert(beginIdx < endIdx, `${BEGIN_TAG} 必须位于 ${END_TAG} 之前`);

  // 先还原占位符，再写入内联对象字面量，确保可重复执行
  const restored =
    src.slice(0, beginIdx + BEGIN_TAG.length) +
    " null " +
    src.slice(endIdx);
  const placeholder = `${BEGIN_TAG} null ${END_TAG}`;
  assert.strictEqual(countOccurrences(restored, placeholder), 1, "还原占位符后应恰好存在 1 处占位符");

  const replacement = `${BEGIN_TAG} ${vocabLiteral} ${END_TAG}`;
  const updated = restored.replace(placeholder, () => replacement);
  assert.strictEqual(countOccurrences(updated, BEGIN_TAG), 1, "写入后 BEGIN 标记数异常");
  assert.strictEqual(countOccurrences(updated, END_TAG), 1, "写入后 END 标记数异常");

  fs.writeFileSync(logicPath, updated, "utf-8");
  console.log("[PASS] 已将 p53j_vocab_filtered.json 内联写入 synth53i_logic.js");
}

main();
