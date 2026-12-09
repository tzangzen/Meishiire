#!/usr/bin/env node
// P53a 合成名片离线全量校验脚本（依赖 @napi-rs/canvas 做 fillText 审计）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53.js tools/eval/output/s53

const fs = require("fs");
const path = require("path");
const vm = require("vm");
const { createCanvas, GlobalFonts } = require(process.env.P53_CANVAS || "@napi-rs/canvas");
const logic = require("./synth53_logic.js");
const legacyEngine = require("./synthesizer_logic.js");

const FONT_DIR = process.env.P53_FONT_DIR || "/mnt/c/Windows/Fonts";
const FONT_CONFIG = {
  ja: {
    regular: { file: "meiryo.ttc", family: "S53_VAL_JA_REG" },
    bold: { file: "meiryob.ttc", family: "S53_VAL_JA_BOLD" }
  },
  "zh-CN": {
    regular: { file: "msyh.ttc", family: "S53_VAL_ZHCN_REG" },
    bold: { file: "msyhbd.ttc", family: "S53_VAL_ZHCN_BOLD" }
  },
  "zh-TW": {
    regular: { file: "msjh.ttc", family: "S53_VAL_ZHTW_REG" },
    bold: { file: "msjhbd.ttc", family: "S53_VAL_ZHTW_BOLD" }
  },
  en: {
    regular: { file: "arial.ttf", family: "S53_VAL_EN_REG" },
    bold: { file: "arialbd.ttf", family: "S53_VAL_EN_BOLD" }
  }
};

let failCount = 0;
function ok(msg) {
  console.log(`[PASS] ${msg}`);
}
function fail(msg) {
  console.error(`[FAIL] ${msg}`);
  failCount++;
}

function registerFontsForAudit() {
  for (const [lang, pair] of Object.entries(FONT_CONFIG)) {
    for (const w of ["regular", "bold"]) {
      const p = path.join(FONT_DIR, pair[w].file);
      if (!fs.existsSync(p)) {
        fail(`缺少字体文件 (${lang}/${w}): ${p}`);
        return false;
      }
      GlobalFonts.registerFromPath(p, pair[w].family);
    }
  }
  return true;
}

function normNoSpace(s) {
  return String(s || "").replace(/[\s\u3000]+/g, "");
}

function digitsOnly(s) {
  return String(s || "").replace(/\D/g, "");
}

function normalizeNameCompanyKey(lastName, firstName, company) {
  const full = normNoSpace(`${lastName || ""}${firstName || ""}`).toLowerCase();
  const fullRev = normNoSpace(`${firstName || ""}${lastName || ""}`).toLowerCase();
  const co = normNoSpace(company || "").toLowerCase();
  return { k1: `${full}|${co}`, k2: `${fullRev}|${co}` };
}

function main() {
  const targetArg = process.argv[2];
  if (!targetArg) {
    console.error("用法: P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53.js <输出目录>");
    process.exit(1);
  }
  const outDir = path.resolve(process.cwd(), targetArg);
  if (!fs.existsSync(outDir) || !fs.statSync(outDir).isDirectory()) {
    console.error(`[FAIL] 输出目录不存在: ${outDir}`);
    process.exit(1);
  }

  console.log(`=== P53a 合成库校验: ${outDir} ===`);

  const gtPath = path.join(outDir, "ground_truth.json");
  const manifestPath = path.join(outDir, "manifest.json");
  const splitsPath = path.join(outDir, "splits.json");

  for (const p of [gtPath, manifestPath, splitsPath]) {
    if (!fs.existsSync(p)) {
      console.error(`[FAIL] 缺少必需文件: ${p}`);
      process.exit(1);
    }
  }

  const diskGt = JSON.parse(fs.readFileSync(gtPath, "utf-8"));
  const diskManifest = JSON.parse(fs.readFileSync(manifestPath, "utf-8"));
  const diskSplits = JSON.parse(fs.readFileSync(splitsPath, "utf-8"));

  // 1. 数量、集合、ID、文件一一对应
  if (!Array.isArray(diskGt) || diskGt.length !== 600) {
    fail(`ground_truth.json 条数应为 600，实际为 ${Array.isArray(diskGt) ? diskGt.length : "非数组"}`);
  } else {
    ok("ground_truth.json 总数恰好 600 条");
  }

  if (!Array.isArray(diskManifest) || diskManifest.length !== 600) {
    fail(`manifest.json 条数应为 600，实际为 ${Array.isArray(diskManifest) ? diskManifest.length : "非数组"}`);
  } else {
    ok("manifest.json 总数恰好 600 条");
  }

  if (diskSplits.total !== 600) {
    fail(`splits.json total 应为 600，实际为 ${diskSplits.total}`);
  }

  const seenIds = new Set();
  const setCounts = { tune: 0, val: 0, holdout: 0 };
  const langCounts = {};
  const langSetCounts = {};
  let correspondenceOk = true;
  let jpgOk = true;

  for (let i = 0; i < Math.min(diskGt.length, diskManifest.length); i++) {
    const g = diskGt[i];
    const m = diskManifest[i];
    const expId = "s53_" + String(i + 1).padStart(4, "0");

    if (g.id !== expId || m.id !== expId) {
      fail(`索引 ${i} ID 不连续或不匹配: gt=${g.id}, manifest=${m.id}, expected=${expId}`);
      correspondenceOk = false;
    }
    if (seenIds.has(g.id)) {
      fail(`重复 ID: ${g.id}`);
      correspondenceOk = false;
    }
    seenIds.add(g.id);

    if (g.lang !== m.lang || g.set !== m.set || g.template_id !== m.template_id ||
        JSON.stringify(g.features) !== JSON.stringify(m.features)) {
      fail(`[${g.id}] ground_truth 与 manifest 元数据不一致`);
      correspondenceOk = false;
    }
    if (g.origin !== "s53") {
      fail(`[${g.id}] origin 应为 s53，实际为 ${g.origin}`);
      correspondenceOk = false;
    }
    if (g.image_filename !== `${g.id}.jpg`) {
      fail(`[${g.id}] image_filename 异常: ${g.image_filename}`);
      correspondenceOk = false;
    }
    if (g.lang === "ja" && (g.expected?.lastNameKana !== "" || g.expected?.firstNameKana !== "")) {
      fail(`[${g.id}] ja 卡不允许填假名: lastNameKana=${g.expected?.lastNameKana}, firstNameKana=${g.expected?.firstNameKana}`);
      correspondenceOk = false;
    }

    const jpgPath = path.join(outDir, `${g.id}.jpg`);
    if (!fs.existsSync(jpgPath) || fs.statSync(jpgPath).size === 0) {
      fail(`[${g.id}] 图片缺失或空文件: ${jpgPath}`);
      jpgOk = false;
    }

    setCounts[g.set] = (setCounts[g.set] || 0) + 1;
    langCounts[g.lang] = (langCounts[g.lang] || 0) + 1;
    langSetCounts[g.lang] = langSetCounts[g.lang] || { tune: 0, val: 0, holdout: 0 };
    langSetCounts[g.lang][g.set]++;
  }

  if (correspondenceOk) ok("ID 连续唯一且 ground_truth / manifest 一一对应");
  if (jpgOk) ok("全部 600 张 .jpg 文件存在且非空");

  if (setCounts.tune !== 320 || setCounts.val !== 140 || setCounts.holdout !== 140) {
    fail(`三份数量异常: tune=${setCounts.tune}, val=${setCounts.val}, holdout=${setCounts.holdout}`);
  } else {
    ok("三份数量校验通过: tune=320, val=140, holdout=140");
  }

  for (const lang of logic.S53_LANGS) {
    const ls = langSetCounts[lang] || {};
    if (langCounts[lang] !== 150 || ls.tune !== 80 || ls.val !== 35 || ls.holdout !== 35) {
      fail(`语言 ${lang} 分布异常: total=${langCounts[lang]}, tune=${ls.tune}, val=${ls.val}, holdout=${ls.holdout}`);
    }
  }
  ok("各语言配额校验通过 (ja/en/zh-CN/zh-TW 各 tune 80 / val 35 / holdout 35)");

  // 2. 可复现性（内存重算 + vm 沙盒校验）
  const memCards = logic.build600Cases();
  const memGt = memCards.map(logic.formatForGroundTruth);
  const memManifest = memCards.map(logic.formatForManifest);
  if (JSON.stringify(memGt) !== JSON.stringify(diskGt)) {
    fail("ground_truth.json 与同种子内存重算结果不一致");
  } else {
    ok("ground_truth.json 可复现性校验通过（逐字一致）");
  }
  if (JSON.stringify(memManifest) !== JSON.stringify(diskManifest)) {
    fail("manifest.json 与同种子内存重算结果不一致");
  } else {
    ok("manifest.json 可复现性校验通过（逐字一致）");
  }

  const logicCode = fs.readFileSync(path.resolve(__dirname, "synth53_logic.js"), "utf-8");
  const sandbox = {
    window: {}, console, Math, Date, parseInt, parseFloat,
    Number, String, Array, Object, Set, Map, RegExp, Error, JSON
  };
  sandbox.window = sandbox;
  const vmCtx = vm.createContext(sandbox);
  vm.runInContext(logicCode, vmCtx);
  const vmGt = vm.runInContext("build600Cases().map(formatForGroundTruth)", vmCtx);
  if (JSON.stringify(vmGt) !== JSON.stringify(diskGt)) {
    fail("vm 沙盒执行结果与磁盘 ground_truth.json 不一致");
  } else {
    ok("vm 沙盒仿真与 Node 结果 100% 逐字一致");
  }

  // 3. 画了什么就答什么（包一层 fillText 做渲染审计）
  const fontsReady = registerFontsForAudit();
  if (fontsReady) {
    let forwardOk = true;
    let reverseOk = true;
    let heroOk = true;
    let boundsOk = true;
    let overlapOk = true;
    let fontSizeOk = true;

    for (const card of memCards) {
      const { w, h } = logic.getCardDimensions(card.template_id);
      const canvas = createCanvas(w, h);
      const ctx = canvas.getContext("2d");
      const drawnCalls = [];
      const drawnBoxes = [];
      const isVerticalTpl = card.template_id === logic.S53_JA_VERTICAL_TEMPLATE;
      const origFillText = ctx.fillText.bind(ctx);
      ctx.fillText = function auditedFillText(text, x, y, maxW) {
        const str = String(text);
        drawnCalls.push(str);
        if (!isVerticalTpl || str.length > 1) {
          const fontMatch = /(\d+(?:\.\d+)?)px\b/.exec(ctx.font || "");
          const parsedFs = fontMatch ? parseFloat(fontMatch[1]) : NaN;
          if (!Number.isFinite(parsedFs) || parsedFs < 20) {
            fail(`[${card.id}] 字号过小审计失败: "${str}" ctx.font="${ctx.font}" (< 20px)`);
            fontSizeOk = false;
          }
          const metrics = ctx.measureText(str);
          const align = ctx.textAlign || "left";
          let left = x;
          if (align === "center") {
            left = x - metrics.width / 2;
          } else if (align === "right" || align === "end") {
            left = x - metrics.width;
          }
          const right = left + metrics.width;
          const ascent = metrics.actualBoundingBoxAscent || 0;
          const descent = metrics.actualBoundingBoxDescent || 0;
          const top = y - ascent;
          const bottom = y + descent;
          drawnBoxes.push({ text: str, left, top, right, bottom });
          if (left < 0 || top < 0 || right > w || bottom > h) {
            fail(`[${card.id}] 包围盒越界审计失败: "${str}" [${left.toFixed(1)}, ${top.toFixed(1)}, ${right.toFixed(1)}, ${bottom.toFixed(1)}] 超出画布 ${w}x${h}`);
            boundsOk = false;
          }
        }
        if (maxW !== undefined) return origFillText(text, x, y, maxW);
        return origFillText(text, x, y);
      };

      const pair = FONT_CONFIG[card.lang];
      const fontResolver = isBold => (isBold ? pair.bold.family : pair.regular.family);
      logic.renderCardContent(ctx, w, h, card, fontResolver);

      for (let i = 0; i < drawnBoxes.length; i++) {
        const a = drawnBoxes[i];
        for (let j = i + 1; j < drawnBoxes.length; j++) {
          const b = drawnBoxes[j];
          const overlapW = Math.min(a.right, b.right) - Math.max(a.left, b.left);
          const overlapH = Math.min(a.bottom, b.bottom) - Math.max(a.top, b.top);
          if (overlapW > 1 && overlapH > 1) {
            fail(`[${card.id}] 包围盒重叠审计失败: "${a.text}" 与 "${b.text}" 相交 ${overlapW.toFixed(1)}x${overlapH.toFixed(1)}px`);
            overlapOk = false;
          }
        }
      }

      const compactRendered = normNoSpace(drawnCalls.join(""));
      const digitsRendered = digitsOnly(drawnCalls.join(""));
      const exp = card.expected;

      // 正向：每个非空期望字段都能在渲染文字里找到
      const textFieldsToCheck = [
        ["lastName", exp.lastName],
        ["firstName", exp.firstName],
        ["company", exp.company],
        ["department", exp.department],
        ["email", exp.email],
        ["website", exp.website],
        ["address", exp.address]
      ];
      for (const [fname, fval] of textFieldsToCheck) {
        if (!fval) continue;
        const needle = normNoSpace(fval);
        if (!compactRendered.includes(needle)) {
          fail(`[${card.id}] 正向审计失败: expected.${fname}="${fval}" 未出现在实际绘制字符串中`);
          forwardOk = false;
        }
      }
      if (exp.title) {
        for (const tPart of exp.title.split("\n")) {
          if (tPart && !compactRendered.includes(normNoSpace(tPart))) {
            fail(`[${card.id}] 正向审计失败: expected.title 片段 "${tPart}" 未出现在实际绘制字符串中`);
            forwardOk = false;
          }
        }
      }
      for (const pField of ["phoneMain", "phoneDirect", "phoneMobile", "fax"]) {
        if (!exp[pField]) continue;
        const d = digitsOnly(exp[pField]);
        if (!digitsRendered.includes(d)) {
          fail(`[${card.id}] 正向审计失败: expected.${pField}="${exp[pField]}" 数字未出现在绘制文本中`);
          forwardOk = false;
        }
      }

      // 反向：非联系/非装饰文本都能对应到期望姓名/公司/部门/职位
      const r = card.render;
      const contactSet = new Set([
        r.mainLine, r.directLine, r.mobileLine, r.faxLine,
        r.emailLine, r.webLine, r.addrLine1, r.addrLine2, r.addrSingle
      ].filter(Boolean).map(normNoSpace));
      const decorativeSet = new Set((r.decorativeTexts || []).map(normNoSpace));
      const expectedParts = [
        exp.lastName, exp.firstName, exp.company, exp.department,
        ...(exp.title ? exp.title.split("\n") : [])
      ].filter(Boolean).map(normNoSpace);

      if (card.template_id !== logic.S53_JA_VERTICAL_TEMPLATE) {
        for (const rawStr of drawnCalls) {
          const ns = normNoSpace(rawStr);
          if (!ns || contactSet.has(ns) || decorativeSet.has(ns)) continue;
          const matchesExpected = expectedParts.some(p => ns.includes(p) || p.includes(ns));
          if (!matchesExpected) {
            fail(`[${card.id}] 反向审计失败: 实际绘制文本 "${rawStr}" 既不是装饰/联系行，也无法对应期望字段`);
            reverseOk = false;
          }
        }
      } else {
        // 竖排模板单字调用（跳过已在上方 contact/decorative 出现过的横向行）
        const horizSkip = new Set([...contactSet, ...decorativeSet]);
        const vertChars = [];
        for (const rawStr of drawnCalls) {
          const ns = normNoSpace(rawStr);
          if (!ns || horizSkip.has(ns)) continue;
          vertChars.push(ns);
        }
        const vertJoined = vertChars.join("");
        for (const p of expectedParts) {
          if (!vertJoined.includes(p)) {
            fail(`[${card.id}] 竖排反向审计失败: 竖排绘制文本未包含期望 "${p}"`);
            reverseOk = false;
          }
        }
      }

      if (card.features.includes("company_hero") && !(r.coFontSize > r.nameFontSize)) {
        fail(`[${card.id}] company_hero 字体大小异常: co=${r.coFontSize} <= name=${r.nameFontSize}`);
        heroOk = false;
      }
    }

    if (forwardOk) ok("正向渲染审计通过（全部 600 张卡非空期望字段 100% 在 fillText 中出现）");
    if (reverseOk) ok("反向渲染审计通过（姓名/公司/部门/职位绘制文本均对应期望或明确装饰行）");
    if (heroOk) ok("company_hero 字号约束校验通过 (coFontSize > nameFontSize)");
    if (boundsOk) ok("包围盒画布越界审计通过（全部非竖排及竖排横排行均在画布范围内）");
    if (overlapOk) ok("包围盒重叠审计通过（同一张卡内任意两段文本无相交）");
    if (fontSizeOk) ok("最小字号审计通过（全部非竖排及竖排横排行字号均 >= 20px）");
  }

  // 4. 未见段隔离 & (姓名, 公司) 全局唯一
  let unseenOk = true;
  let valHasUnseenWord = false;
  let holdoutHasUnseenWord = false;
  let valHasUnseenTpl = false;
  let holdoutHasUnseenTpl = false;

  const unseenSetsByLang = {};
  for (const lang of logic.S53_LANGS) {
    const v = logic.S53_VOCAB[lang];
    unseenSetsByLang[lang] = {
      ln: new Set(v.lastNames.unseen.map(x => typeof x === "string" ? x : x.t)),
      fn: new Set(v.firstNames.unseen.map(x => typeof x === "string" ? x : x.t)),
      co: new Set(v.companies.unseen.map(x => x.base)),
      coFull: new Set(v.companies.unseen.map(x => x.prefixSuffix ? `${x.suffix}${x.base}` : (lang === "en" ? `${x.base} ${x.suffix}` : `${x.base}${x.suffix}`))),
      deptMod: new Set(v.deptModifiers.unseen),
      deptHead: new Set(v.deptHeads.unseen),
      titleMod: new Set(v.titleModifiers.unseen),
      titleHead: new Set(v.titleHeads.unseen),
      addr1: new Set(v.addresses.unseen.map(x => x.line1)),
      slogan: new Set(v.slogans.unseen),
      bilingualTitle: v.bilingualTitles ? new Set(v.bilingualTitles.unseen) : new Set(),
      enFn: v.enFirstNames ? new Set(v.enFirstNames.unseen) : new Set()
    };
  }

  const s53PairSet = new Set();
  let pairUniqueOk = true;

  for (const card of memCards) {
    const u = unseenSetsByLang[card.lang];
    const exp = card.expected;
    const m = card._meta;
    const lnPlain = card.lang === "en" ? exp.lastName.toUpperCase() : exp.lastName;
    const fnPlain = card.lang === "en" ? exp.firstName.split(" ")[0].toUpperCase() : exp.firstName;
    const isUnseenLn = card.lang === "en"
      ? Array.from(u.ln).some(x => x.toUpperCase() === lnPlain)
      : u.ln.has(exp.lastName);
    const isUnseenFn = card.lang === "en"
      ? Array.from(u.fn).some(x => x.toUpperCase() === fnPlain)
      : u.fn.has(exp.firstName);
    const isUnseenCo = u.co.has(exp.company) || u.coFull.has(exp.company);
    const isUnseenDept = u.deptMod.has(m.deptMod) || u.deptHead.has(m.deptHead);
    const isUnseenTitle = m.titleMods.some(x => u.titleMod.has(x)) || m.titleHeads.some(x => u.titleHead.has(x));
    const isUnseenAddr = u.addr1.has(card.render.addrLine1);
    const isUnseenSlogan = u.slogan.has(card.render.slogan);
    const isUnseenBilingual = u.bilingualTitle.has(card.render.bilingualTitle) ||
      (card.render.bilingualName && Array.from(u.enFn).some(fn => card.render.bilingualName.startsWith(fn + " ")));

    const usedAnyUnseenWord = isUnseenLn || isUnseenFn || isUnseenCo || isUnseenDept || isUnseenTitle || isUnseenAddr || isUnseenSlogan || isUnseenBilingual;

    if (card.set === "tune") {
      if (card.template_id === logic.S53_UNSEEN_TEMPLATE) {
        fail(`[${card.id}] tune 不得出现未见模板 ${logic.S53_UNSEEN_TEMPLATE}`);
        unseenOk = false;
      }
      if (usedAnyUnseenWord) {
        fail(`[${card.id}] tune 出现了未见词库成分`);
        unseenOk = false;
      }
    } else if (card.set === "val") {
      if (usedAnyUnseenWord) valHasUnseenWord = true;
      if (card.template_id === logic.S53_UNSEEN_TEMPLATE) valHasUnseenTpl = true;
    } else if (card.set === "holdout") {
      if (usedAnyUnseenWord) holdoutHasUnseenWord = true;
      if (card.template_id === logic.S53_UNSEEN_TEMPLATE) holdoutHasUnseenTpl = true;
    }

    const keys = normalizeNameCompanyKey(exp.lastName, exp.firstName, exp.company);
    if (s53PairSet.has(keys.k1) || s53PairSet.has(keys.k2)) {
      fail(`[${card.id}] 新库内 (姓名, 公司) 重复: ${keys.k1}`);
      pairUniqueOk = false;
    }
    s53PairSet.add(keys.k1);
    s53PairSet.add(keys.k2);
  }

  if (!valHasUnseenWord || !holdoutHasUnseenWord) {
    fail(`val 或 holdout 未包含未见词: val=${valHasUnseenWord}, holdout=${holdoutHasUnseenWord}`);
    unseenOk = false;
  }
  if (!valHasUnseenTpl || !holdoutHasUnseenTpl) {
    fail(`val 或 holdout 未包含未见模板: val=${valHasUnseenTpl}, holdout=${holdoutHasUnseenTpl}`);
    unseenOk = false;
  }
  if (unseenOk) ok("未见词与未见模板隔离校验通过（tune 零污染，val/holdout 均覆盖）");

  // 与回归集 200 张检查 (姓名, 公司) 不重复
  const reg200 = legacyEngine.ALL_200_CASES;
  let overlapCount = 0;
  for (const r of reg200) {
    const e = r.expected || {};
    const keys = normalizeNameCompanyKey(e.lastName, e.firstName, e.company);
    if (s53PairSet.has(keys.k1) || s53PairSet.has(keys.k2)) {
      fail(`与回归集 ${r.caseId} (姓名, 公司) 碰撞: ${keys.k1}`);
      overlapCount++;
    }
  }
  if (pairUniqueOk && overlapCount === 0) {
    ok("600 张新库内部及与 200 张回归集之间 (姓名, 公司) 100% 不重复");
  }

  // 5. 特征下限、模板覆盖、邮箱 ASCII、电话前缀、扰动参数范围
  const summary = logic.computeSplitSummary(memCards);
  let featCountOk = true;
  for (const lang of logic.S53_LANGS) {
    const applicable = logic.S53_APPLICABLE_FEATURES[lang];
    for (const f of applicable) {
      const st = summary.byLangFeature[lang]?.[f] || { tune: 0, val: 0, holdout: 0 };
      if (st.tune < 8 || st.val < 3 || st.holdout < 3) {
        fail(`特征计数不足 (${lang}/${f}): tune=${st.tune}, val=${st.val}, holdout=${st.holdout}`);
        featCountOk = false;
      }
    }
  }
  for (const card of memCards) {
    if (card.features.length < 1 || card.features.length > 3) {
      fail(`[${card.id}] 特征数超出 1-3: ${card.features.length}`);
      featCountOk = false;
    }
  }
  if (featCountOk) ok("特征计数下限校验通过 (每卡 1-3 个，每语言适用特征 tune>=8 / val>=3 / holdout>=3)");

  // 模板 × 语言覆盖校验
  let tplCoverOk = true;
  for (const lang of logic.S53_LANGS) {
    const expectedSetsByTpl = {};
    for (const t of logic.S53_SEEN_TEMPLATES_COMMON) expectedSetsByTpl[t] = ["tune", "val", "holdout"];
    if (lang === "ja") expectedSetsByTpl[logic.S53_JA_VERTICAL_TEMPLATE] = ["tune", "val", "holdout"];
    expectedSetsByTpl[logic.S53_UNSEEN_TEMPLATE] = ["val", "holdout"];

    for (const [tpl, reqSets] of Object.entries(expectedSetsByTpl)) {
      for (const s of reqSets) {
        const cnt = memCards.filter(c => c.lang === lang && c.template_id === tpl && c.set === s).length;
        if (cnt === 0) {
          fail(`模板覆盖缺失: ${lang} / ${tpl} / ${s} 计数为 0`);
          tplCoverOk = false;
        }
      }
    }
  }
  if (tplCoverOk) ok("模板 × 语言 × 集合覆盖校验通过");

  // 邮箱、电话前缀、扰动参数
  const asciiEmailRegex = /^[a-zA-Z0-9]+([._-][a-zA-Z0-9]+)*@[a-zA-Z0-9.-]+\.[a-zA-Z]{2,}$/;
  let contactFormatOk = true;
  let distortOk = true;
  let cleanCount = 0;

  for (const card of memCards) {
    const e = card.expected;
    if (!e.email || !asciiEmailRegex.test(e.email) || /[^\x00-\x7F]/.test(e.email)) {
      fail(`[${card.id}] 邮箱非纯 ASCII 或格式非法: "${e.email}"`);
      contactFormatOk = false;
    }
    const allowedPres = logic.S53_ALLOWED_PHONE_PREFIXES[card.lang];
    for (const pf of ["phoneMain", "phoneDirect", "phoneMobile", "fax"]) {
      const val = e[pf];
      if (!val) continue;
      if (!allowedPres.some(pre => val.startsWith(pre))) {
        fail(`[${card.id}] ${pf}="${val}" 不符合 ${card.lang} 允许前缀表`);
        contactFormatOk = false;
      }
    }

    const d = card.distortion;
    if (d.type === "clean") {
      cleanCount++;
    } else if (d.type === "photo") {
      const absRot = Math.abs(d.rotation_deg);
      if (absRot < 1.5 || absRot > 4.0) {
        fail(`[${card.id}] rotation_deg 超出 ±1.5-4°: ${d.rotation_deg}`);
        distortOk = false;
      }
      if (d.blur_px < 0.6 || d.blur_px > 1.4) {
        fail(`[${card.id}] blur_px 超出 0.6-1.4: ${d.blur_px}`);
        distortOk = false;
      }
      if (d.jpeg_quality < 0.8 || d.jpeg_quality > 0.9) {
        fail(`[${card.id}] jpeg_quality 超出 0.8-0.9: ${d.jpeg_quality}`);
        distortOk = false;
      }
      for (const [dx, dy] of Object.values(d.perspective_pct)) {
        if (Math.abs(dx) > 0.02 || Math.abs(dy) > 0.02) {
          fail(`[${card.id}] 透视偏移超过 2%: (${dx}, ${dy})`);
          distortOk = false;
        }
      }
    } else {
      fail(`[${card.id}] 未知 distortion.type: ${d.type}`);
      distortOk = false;
    }
  }
  if (contactFormatOk) ok("全量邮箱纯 ASCII 与电话前缀校验通过");
  if (distortOk) ok(`扰动参数范围校验通过 (clean=${cleanCount}/${memCards.length}, 约 ${((cleanCount / memCards.length) * 100).toFixed(1)}%)`);

  // 6. 汇总打印
  console.log("\n--- 1) 语言 × 集合 计数 ---");
  console.table(summary.byLangSet);

  console.log("\n--- 2) 语言 × 模板 计数 ---");
  console.table(summary.byLangTemplate);

  console.log("\n--- 3) 语言 × 特征 计数 (total / tune / val / holdout) ---");
  for (const lang of logic.S53_LANGS) {
    console.log(`[${lang}]`);
    console.table(summary.byLangFeature[lang]);
  }

  if (failCount > 0) {
    console.error(`\n[FAILED] 共发现 ${failCount} 项错误`);
    process.exit(1);
  }
  console.log("\n[ALL PASS] P53a 合成库全量校验通过！");
  process.exit(0);
}

main();
