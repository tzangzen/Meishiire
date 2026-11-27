// 自动化检验脚本：用于离线验证合成生成器输出与评测标准的一致性与严谨性
const fs = require("fs");
const path = require("path");
const vm = require("vm");
const engine = require("./synthesizer_logic.js");

const LEGACY_JSON_PATH = path.resolve(__dirname, "legacy_cases.json");

console.log("=== 开始执行 Meishiire 生成器自动化核验 ===");

let passed = true;
function fail(msg) {
  console.error("[\x1b[31mFAIL\x1b[0m] " + msg);
  passed = false;
}
function ok(msg) {
  console.log("[\x1b[32mPASS\x1b[0m] " + msg);
}

if (!fs.existsSync(LEGACY_JSON_PATH)) {
  fail("旧用例权威数据源不存在: " + LEGACY_JSON_PATH);
  process.exit(1);
}
const legacyBenchmark = JSON.parse(fs.readFileSync(LEGACY_JSON_PATH, "utf-8"));
const allCases = engine.ALL_200_CASES;
const exportedGt = engine.exportGroundTruthList(allCases);

if (exportedGt.length !== 200) {
  fail(`用例总数应为 200，实际为 ${exportedGt.length}`);
} else {
  ok("用例总数校验通过: 恰好 200 条");
}

// 2. ID 格式与连续性检查
const seenIds = new Set();
let idFormatOk = true;
for (let i = 0; i < exportedGt.length; i++) {
  const item = exportedGt[i];
  const expectedId = "case_" + String(i + 1).padStart(3, "0");
  if (item.id !== expectedId) {
    fail(`用例索引 ${i} 的 ID 格式不符合要求: 期望 ${expectedId}，实际 ${item.id}`);
    idFormatOk = false;
  }
  if (seenIds.has(item.id)) {
    fail(`发现重复 ID: ${item.id}`);
    idFormatOk = false;
  }
  seenIds.add(item.id);
}
if (idFormatOk) ok("ID 格式与连续性检查全部通过 (case_001..case_200)");

// 3. 旧用例 (case_001..case_057) 期望值不退步、与权威 legacy_cases.json 严格一致
let legacyOk = true;
for (let i = 0; i < 57; i++) {
  const expItem = exportedGt[i];
  const benchItem = legacyBenchmark[i];
  const cid = `case_${String(i + 1).padStart(3, "0")}`;

  if (!benchItem) {
    fail(`权威旧用例基准中缺失 ${cid}`);
    legacyOk = false;
    break;
  }
  if (expItem.set !== benchItem.set) {
    fail(`[${cid}] set 被篡改: 期望 ${benchItem.set}, 实际 ${expItem.set}`);
    legacyOk = false;
  }
  if (expItem.origin !== "legacy") {
    fail(`[${cid}] origin 必须为 legacy, 实际 ${expItem.origin}`);
    legacyOk = false;
  }

  const fields = [
    "lastName", "firstName", "lastNameKana", "firstNameKana",
    "company", "department", "title", "phoneMain", "phoneDirect",
    "phoneMobile", "fax", "email", "website", "address", "extraNotes"
  ];
  for (const f of fields) {
    const eVal = expItem.expected ? expItem.expected[f] || "" : "";
    const bVal = benchItem.expected ? benchItem.expected[f] || "" : "";
    if (eVal !== bVal) {
      fail(`[${cid}] expected.${f} 与旧用例基准不一致: 基准="${bVal}", 实际="${eVal}"`);
      legacyOk = false;
    }
  }

  if (expItem.expected.company === "株式会社サンプル" && benchItem.expected.company !== "株式会社サンプル") {
    fail(`[${cid}] 检测到使用了占位公司名 "株式会社サンプル"！`);
    legacyOk = false;
  }
}
if (legacyOk) ok("旧用例 (case_001..case_057) 期望值与权威基准逐字完全一致，无占位默认值");

// 4. 全局所有邮箱严格纯 ASCII 检查
const asciiEmailRegex = /^[a-zA-Z0-9]+([._-][a-zA-Z0-9]+)*@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/;
let emailOk = true;
let emailCount = 0;
for (const item of exportedGt) {
  const email = item.expected?.email;
  if (email) {
    emailCount++;
    if (!asciiEmailRegex.test(email) || /[^\x00-\x7F]/.test(email)) {
      fail(`[${item.id}] 邮箱不合规 (包含汉字/非ASCII/空用户名): "${email}"`);
      emailOk = false;
    }
    const [user] = email.split("@");
    if (!user || user.length === 0 || user === ".") {
      fail(`[${item.id}] 邮箱用户名非法: "${email}"`);
      emailOk = false;
    }
  }
}
if (emailOk) ok(`全量用例邮箱检查通过 (共检查 ${emailCount} 个邮箱，均为纯 ASCII 合法格式)`);

// 5. Node vm 模块沙盒：完全模拟浏览器环境加载
console.log("- 正在通过 vm 沙盒模拟浏览器环境加载流程...");
const legacyJsCode = fs.readFileSync(path.resolve(__dirname, "legacy_cases.js"), "utf-8");
const logicJsCode = fs.readFileSync(path.resolve(__dirname, "synthesizer_logic.js"), "utf-8");

const sandbox = {
  window: {},
  console: console,
  Math: Math,
  Date: Date,
  parseInt: parseInt,
  parseFloat: parseFloat,
  Number: Number,
  String: String,
  Array: Array,
  Object: Object,
  Set: Set,
  Map: Map,
  RegExp: RegExp,
  Error: Error,
  JSON: JSON
};
sandbox.window = sandbox;

const ctx = vm.createContext(sandbox);

try {
  vm.runInContext(legacyJsCode, ctx);
  vm.runInContext(logicJsCode, ctx);

  const browserExportFn = vm.runInContext("window.exportGroundTruthList || exportGroundTruthList", ctx);
  const browserAllCases = vm.runInContext("window.ALL_200_CASES || ALL_200_CASES", ctx);

  if (!browserExportFn || !browserAllCases) {
    fail("vm 浏览器沙盒中未找到 exportGroundTruthList 或 ALL_200_CASES");
  } else {
    const browserGt = browserExportFn(browserAllCases);
    if (!Array.isArray(browserGt) || browserGt.length !== 200) {
      fail(`vm 浏览器沙盒导出结果条数异常: ${browserGt ? browserGt.length : 0}`);
    } else {
      let vmDiff = 0;
      for (let i = 0; i < 200; i++) {
        const bItem = browserGt[i];
        const nItem = exportedGt[i];
        if (JSON.stringify(bItem) !== JSON.stringify(nItem)) {
          fail(`vm 浏览器沙盒与 Node 导出在 case_${String(i + 1).padStart(3, "0")} 处不一致！`);
          vmDiff++;
        }
      }
      if (vmDiff === 0) {
        ok("Node vm 浏览器沙盒仿真通过: 浏览器执行路径与 Node 路径结果 100% 逐字完全一致！");
      }
    }
  }
} catch (vmErr) {
  fail("vm 浏览器沙盒执行抛出异常: " + vmErr.stack);
}

const langStats = {};
const templateStats = {};
for (const item of exportedGt) {
  langStats[item.lang] = (langStats[item.lang] || 0) + 1;
  templateStats[item.template_id] = (templateStats[item.template_id] || 0) + 1;
}
console.log("   语言分布情况:", langStats);
console.log("   模板使用频次:", templateStats);

console.log("-----------------------------------------");
if (passed) {
  console.log("[\x1b[32mALL PASS\x1b[0m] 生成器所有自动化核验全部通过！");
  process.exit(0);
} else {
  console.error("[\x1b[31mSOME FAILED\x1b[0m] 核验存在失败项目，请查看上方红色报错。");
  process.exit(1);
}
