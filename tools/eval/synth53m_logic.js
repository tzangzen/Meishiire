// P53m 合成名片生成器纯逻辑模块（不依赖 canvas，可在 Node require 或 vm 沙盒运行）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53m.js tools/eval/output/s53m
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53m.js tools/eval/output/s53m

const S53_SEEDS = {
  m: 5371,
  shuffle: 5372
};

const S53_LANGS = ["ja", "en", "zh-CN", "zh-TW"];
const S53_SETS = ["m"];
const S53_SET_QUOTAS = { m: 150 }; // 每语言 150，合计 600

const S53_SEEN_TEMPLATES_COMMON = [
  "S53_T1_LEFT_BAR",
  "S53_T2_TOP_BAND",
  "S53_T3_CENTER_CLEAN",
  "S53_T4_RIGHT_ACCENT",
  "S53_T5_SPLIT_PANEL",
  "S53_T6_HERO_HEADER"
];
const S53_UNSEEN_TEMPLATE = "S53_T7_UNSEEN_CORNER";
const S53_JA_VERTICAL_TEMPLATE = "S53_T8_JA_VERTICAL";
const S53_ALL_TEMPLATES = [
  ...S53_SEEN_TEMPLATES_COMMON,
  S53_UNSEEN_TEMPLATE,
  S53_JA_VERTICAL_TEMPLATE
];

const S53_ALL_FEATURES = [
  "bilingual",
  "dept_title_one_line",
  "title_only",
  "title_before_dept",
  "multi_title",
  "name_middle_initial",
  "name_all_caps",
  "zh_with_en_name",
  "company_no_suffix",
  "company_hero",
  "multi_phone",
  "addr_two_lines",
  "with_url"
];

const S53_APPLICABLE_FEATURES = {
  ja: [
    "bilingual",
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ],
  en: [
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "name_middle_initial",
    "name_all_caps",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ],
  "zh-CN": [
    "bilingual",
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "zh_with_en_name",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ],
  "zh-TW": [
    "bilingual",
    "dept_title_one_line",
    "title_only",
    "title_before_dept",
    "multi_title",
    "zh_with_en_name",
    "company_no_suffix",
    "company_hero",
    "multi_phone",
    "addr_two_lines",
    "with_url"
  ]
};

const S53_ALLOWED_PHONE_PREFIXES = {
  ja: ["03-", "06-", "052-", "092-", "045-", "011-", "090-", "080-", "070-", "+81 "],
  "zh-CN": ["010-", "021-", "0755-", "0571-", "028-", "020-", "025-", "+86 "],
  "zh-TW": ["+886 2 ", "+886 3 ", "+886 4 ", "+886 7 ", "+886 9", "+852 "],
  en: ["+1 ", "+44 ", "+65 "]
};

function createRng(seed) {
  let s = seed >>> 0;
  return function rng() {
    let t = (s += 0x6d2b79f5);
    t = Math.imul(t ^ (t >>> 15), t | 1);
    t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function pickFrom(rng, arr) {
  return arr[Math.floor(rng() * arr.length)];
}

function shuffleWithRng(rng, arr) {
  const copy = arr.slice();
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1));
    const tmp = copy[i];
    copy[i] = copy[j];
    copy[j] = tmp;
  }
  return copy;
}

const S53_PALETTES = [
  { bg: "#ffffff", primary: "#172536", secondary: "#475569", accent: "#1d4ed8", brandBg: "#f1f5f9", brandText: "#0f172a" },
  { bg: "#fcfcfb", primary: "#1f2937", secondary: "#4b5563", accent: "#0f766e", brandBg: "#e2e8f0", brandText: "#111827" },
  { bg: "#ffffff", primary: "#0f172a", secondary: "#334155", accent: "#b45309", brandBg: "#1e293b", brandText: "#f8fafc" },
  { bg: "#f8fafc", primary: "#0c4a6e", secondary: "#334155", accent: "#0284c7", brandBg: "#e0f2fe", brandText: "#0c4a6e" },
  { bg: "#ffffff", primary: "#1e1b4b", secondary: "#3730a3", accent: "#4338ca", brandBg: "#312e81", brandText: "#ffffff" },
  { bg: "#faf9f6", primary: "#27272a", secondary: "#52525b", accent: "#be123c", brandBg: "#f4f4f5", brandText: "#18181b" }
];

// 全新封存词库（与 s53、synthesizer_logic、legacy_cases 零交集，不分 shared/unseen）
const S53_VOCAB = /*P60_VOCAB_BEGIN*/ {
  "ja": {
    "lastNames": [
      {
        "t": "青山",
        "r": "aoyama"
      },
      {
        "t": "赤坂",
        "r": "akasaka"
      },
      {
        "t": "赤羽",
        "r": "akabane"
      },
      {
        "t": "秋葉",
        "r": "akiba"
      },
      {
        "t": "秋元",
        "r": "akimoto"
      },
      {
        "t": "浅井",
        "r": "asai"
      },
      {
        "t": "朝倉",
        "r": "asakura"
      },
      {
        "t": "芦田",
        "r": "ashida"
      },
      {
        "t": "安部",
        "r": "abe"
      },
      {
        "t": "天野",
        "r": "amano"
      },
      {
        "t": "有馬",
        "r": "arima"
      },
      {
        "t": "飯島",
        "r": "iijima"
      },
      {
        "t": "池上",
        "r": "ikegami"
      },
      {
        "t": "石橋",
        "r": "ishibashi"
      },
      {
        "t": "石原",
        "r": "ishihara"
      },
      {
        "t": "石丸",
        "r": "ishimaru"
      },
      {
        "t": "泉",
        "r": "izumi"
      },
      {
        "t": "板垣",
        "r": "itagaki"
      },
      {
        "t": "市村",
        "r": "ichimura"
      },
      {
        "t": "稲田",
        "r": "inada"
      },
      {
        "t": "今村",
        "r": "imamura"
      },
      {
        "t": "岩井",
        "r": "iwai"
      },
      {
        "t": "上杉",
        "r": "uesugi"
      },
      {
        "t": "植木",
        "r": "ueki"
      },
      {
        "t": "植田",
        "r": "ueta"
      },
      {
        "t": "臼井",
        "r": "usui"
      },
      {
        "t": "内海",
        "r": "utsumi"
      },
      {
        "t": "梅田",
        "r": "umeda"
      },
      {
        "t": "浦田",
        "r": "urata"
      },
      {
        "t": "榎本",
        "r": "enomoto"
      },
      {
        "t": "及川",
        "r": "oikawa"
      },
      {
        "t": "大内",
        "r": "ouchi"
      }
    ],
    "firstNames": [
      {
        "t": "愛子",
        "r": "aiko"
      },
      {
        "t": "明夫",
        "r": "akio"
      },
      {
        "t": "晃弘",
        "r": "akihiro"
      },
      {
        "t": "篤志",
        "r": "atsushi"
      },
      {
        "t": "絢子",
        "r": "ayako"
      },
      {
        "t": "歩美",
        "r": "ayumi"
      },
      {
        "t": "育夫",
        "r": "ikuo"
      },
      {
        "t": "栄太",
        "r": "eita"
      },
      {
        "t": "和男",
        "r": "kazuo"
      },
      {
        "t": "和子",
        "r": "kazuko"
      },
      {
        "t": "和真",
        "r": "kazuma"
      },
      {
        "t": "加奈子",
        "r": "kanako"
      },
      {
        "t": "貴子",
        "r": "takako"
      },
      {
        "t": "喜久男",
        "r": "kikuo"
      },
      {
        "t": "紀子",
        "r": "noriko"
      },
      {
        "t": "清美",
        "r": "kiyomi"
      },
      {
        "t": "敬一",
        "r": "keiichi"
      },
      {
        "t": "健二",
        "r": "kenji"
      },
      {
        "t": "浩一",
        "r": "koichi"
      },
      {
        "t": "耕介",
        "r": "kosuke"
      },
      {
        "t": "航太",
        "r": "kota"
      },
      {
        "t": "幸太郎",
        "r": "kotaro"
      },
      {
        "t": "さゆり",
        "r": "sayuri"
      },
      {
        "t": "静香",
        "r": "shizuka"
      },
      {
        "t": "俊一",
        "r": "shunichi"
      },
      {
        "t": "昇平",
        "r": "shohei"
      },
      {
        "t": "慎一",
        "r": "shinichi"
      },
      {
        "t": "真悟",
        "r": "shingo"
      },
      {
        "t": "慎太郎",
        "r": "shintaro"
      },
      {
        "t": "進",
        "r": "susumu"
      },
      {
        "t": "正悟",
        "r": "seigo"
      },
      {
        "t": "節子",
        "r": "setsuko"
      }
    ],
    "companies": [
      {
        "base": "星川精密",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Hoshikawa Precision Co., Ltd.",
        "domain": "hoshikawa-prec.co.jp"
      },
      {
        "base": "蒼空テック",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Aozora Tech Inc.",
        "domain": "aozora-tech.jp"
      },
      {
        "base": "水無月工業",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Minazuki Industries Co., Ltd.",
        "domain": "minazuki-ind.co.jp"
      },
      {
        "base": "白樺システムズ",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Shirakaba Systems Inc.",
        "domain": "shirakaba-sys.jp"
      },
      {
        "base": "東雲電機",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Shinonome Electric Corp.",
        "domain": "shinonome-el.co.jp"
      },
      {
        "base": "萌黄商事",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Moegi Trading Co., Ltd.",
        "domain": "moegi-trd.co.jp"
      },
      {
        "base": "常盤光学",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Tokiwa Optics Inc.",
        "domain": "tokiwa-opt.co.jp"
      },
      {
        "base": "銀杏データ",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Icho Data Solutions Inc.",
        "domain": "icho-data.jp"
      },
      {
        "base": "千歳物産",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Chitose Products Corp.",
        "domain": "chitose-prod.co.jp"
      },
      {
        "base": "若葉ロジ",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Wakaba Logistics Co., Ltd.",
        "domain": "wakaba-logi.co.jp"
      },
      {
        "base": "翠嵐計測",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Suiran Metrology Inc.",
        "domain": "suiran-met.jp"
      },
      {
        "base": "春風環境",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Harukaze Eco Systems Ltd.",
        "domain": "harukaze-eco.co.jp"
      },
      {
        "base": "松風化工",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Matsukaze Chemical Co., Ltd.",
        "domain": "matsukaze-chem.jp"
      },
      {
        "base": "夕凪機電",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Yunagi Mechatronics Inc.",
        "domain": "yunagi-mech.co.jp"
      },
      {
        "base": "風見デザイン",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Kazami Design Studio Inc.",
        "domain": "kazami-dsn.jp"
      },
      {
        "base": "高嶺建設",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Takane Construction Co., Ltd.",
        "domain": "takane-const.co.jp"
      },
      {
        "base": "涼風マリン",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Suzukaze Marine Corp.",
        "domain": "suzukaze-marine.jp"
      },
      {
        "base": "紅梅食品",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kobai Foods Co., Ltd.",
        "domain": "kobai-foods.co.jp"
      },
      {
        "base": "鳴海通信",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Narumi Telecom Inc.",
        "domain": "narumi-tel.jp"
      },
      {
        "base": "雪月堂印刷",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Setsugetsu Printing Co., Ltd.",
        "domain": "setsugetsu-prt.co.jp"
      },
      {
        "base": "青葉総合研究所",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Aoba Research Institute Inc.",
        "domain": "aoba-ri.co.jp"
      },
      {
        "base": "菊水精機",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kikusui Machinery Co., Ltd.",
        "domain": "kikusui-mach.jp"
      }
    ],
    "deptModifiers": [
      "基盤設計",
      "第一事業",
      "第二事業",
      "先端応用",
      "事業推進",
      "海外展開",
      "研究企画",
      "開発統括",
      "運用保守",
      "購買調達",
      "知財戦略",
      "財務企画"
    ],
    "deptHeads": [
      "推進課",
      "戦略室",
      "運営部",
      "実装部",
      "基盤室",
      "研究課",
      "監査室"
    ],
    "titleModifiers": [
      "関東",
      "関西",
      "中部",
      "九州",
      "国内",
      "事業企画",
      "技術企画",
      "開発推進"
    ],
    "titleHeads": [
      "統括部長",
      "副本部長",
      "部次長",
      "副室長",
      "課長代理",
      "副参事",
      "副支店長",
      "営業所長",
      "副工場長"
    ],
    "bilingualTitles": [
      "Principal Systems Strategist",
      "Senior Alliance Coordinator",
      "Regional Delivery Manager",
      "Lead Infrastructure Advisor",
      "Staff Reliability Engineer",
      "Associate Product Planner",
      "Managing Client Partner",
      "Executive Quality Director",
      "Deputy Operations Supervisor",
      "Senior Procurement Specialist"
    ],
    "slogans": [
      "確かな技術で明日を拓く",
      "現場とともに進化する品質",
      "精密なものづくりを世界へ",
      "信頼と革新のパートナー",
      "持続可能な社会を支える技術",
      "挑戦する知性と誠実な実装"
    ],
    "addresses": [
      {
        "line1": "〒105-0011 東京都港区芝公園4-2-8",
        "line2": "芝パークタワー 14F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒163-0420 東京都新宿区西新宿2-1-1",
        "line2": "新宿三井ビルディング 20F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒100-0005 東京都千代田区丸の内1-8-2",
        "line2": "鉃鋼ビルディング 11F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "〒170-6015 東京都豊島区東池袋3-1-1",
        "line2": "サンシャイン60 15F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒106-6118 東京都港区六本木6-10-1",
        "line2": "六本木ヒルズ森タワー 18F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒107-6214 東京都港区赤坂9-7-1",
        "line2": "ミッドタウン・タワー 14F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "〒110-0015 東京都台東区東上野2-18-7",
        "line2": "上野第2ビル 6F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒530-0001 大阪府大阪市北区梅田1-13-1",
        "line2": "大阪梅田ツインタワーズ 19F",
        "telPre": "06-",
        "mobPre": "090-"
      },
      {
        "line1": "〒556-0011 大阪府大阪市浪速区難波中2-10-70",
        "line2": "なんばパークスタワー 15F",
        "telPre": "06-",
        "mobPre": "070-"
      }
    ]
  },
  "en": {
    "titleModClasses": {
      "dict": [
        "Centre",
        "Laboratory",
        "R&D",
        "HR",
        "IT",
        "Administration"
      ],
      "rank": [
        "Senior",
        "Lead",
        "Associate",
        "Assistant",
        "Managing",
        "Executive",
        "Deputy",
        "Junior",
        "Staff",
        "Interim",
        "Acting",
        "Visiting"
      ],
      "lone": [
        "Acre",
        "Alley",
        "Apex",
        "Arch",
        "Arena",
        "Atrium",
        "Attic",
        "Avenue",
        "Axis",
        "Badge",
        "Barge",
        "Barn",
        "Basin",
        "Beam",
        "Berth",
        "Blade",
        "Block",
        "Bluff",
        "Booth",
        "Border"
      ],
      "func": [
        "Aerodynamics",
        "Allocations",
        "Apparel",
        "Appliances",
        "Aquaculture",
        "Arbitrage",
        "Assays",
        "Assemblies",
        "Backups",
        "Ballistics",
        "Batteries",
        "Bearings",
        "Benchmarking",
        "Benefits",
        "Biofuels",
        "Blending",
        "Boilers",
        "Bookkeeping",
        "Brazing",
        "Broadband",
        "Bulkheads",
        "Casting",
        "Charters",
        "Chassis"
      ],
      "level": [
        "Advance",
        "Assigned",
        "Band I",
        "Band II",
        "Benchmark",
        "Charter",
        "Class A",
        "Class B",
        "Cluster",
        "Command",
        "Confirmed",
        "Continental"
      ]
    },
    "titleHeads": [
      "Officer",
      "Director",
      "Manager",
      "Engineer",
      "Architect",
      "President",
      "Consultant",
      "Analyst",
      "Specialist",
      "Counsel",
      "Lead",
      "Advisor",
      "Partner",
      "Associate",
      "Executive",
      "Coordinator",
      "Supervisor",
      "Representative",
      "Developer",
      "Designer",
      "Scientist",
      "Researcher",
      "Accountant",
      "Administrator",
      "Controller",
      "Strategist",
      "Planner",
      "Producer",
      "Editor",
      "Attorney",
      "Auditor",
      "Recruiter",
      "Technician",
      "Programmer",
      "Secretary",
      "Assistant",
      "Chairman",
      "Chairwoman",
      "Chairperson",
      "Principal",
      "Owner",
      "Founder",
      "Co-Founder",
      "Instructor",
      "Professor",
      "Lecturer",
      "Physician",
      "Treasurer",
      "Superintendent",
      "Liaison",
      "Practitioner",
      "Facilitator",
      "Estimator",
      "Inspector",
      "Investigator",
      "Curator",
      "Mediator",
      "Moderator",
      "Translator",
      "Evaluator",
      "Examiner",
      "Educator",
      "Negotiator",
      "Mentor",
      "Registrar",
      "Archivist",
      "Economist",
      "Therapist",
      "Pharmacist",
      "Psychologist",
      "Receptionist",
      "Journalist",
      "Technologist",
      "Publicist",
      "Chemist",
      "Biologist",
      "Geologist",
      "Trainer",
      "Buyer",
      "Dispatcher",
      "Reporter",
      "Writer",
      "Organizer",
      "Scheduler",
      "Surveyor",
      "Appraiser",
      "Underwriter",
      "Adjuster",
      "Photographer",
      "Teacher",
      "Lawyer",
      "Merchandiser",
      "Copywriter",
      "Statistician",
      "Clinician",
      "Librarian",
      "Electrician",
      "Attendant",
      "Agent",
      "Intern",
      "Clerk",
      "Trainee",
      "Notary",
      "Actuary",
      "Detective",
      "Nurse",
      "Foreman"
    ],
    "titleModWeights": {
      "plain": 0.18,
      "rank": 0.14,
      "rankFunc": 0.24,
      "func": 0.11,
      "level": 0.08,
      "lone": 0.17,
      "dict": 0.08
    },
    "deptSuffixes": [
      "2",
      "3",
      "4",
      "A",
      "B",
      "C"
    ],
    "lastNames": [
      "Abernathy",
      "Adkins",
      "Agnew",
      "Ames",
      "Anders",
      "Armitage",
      "Arnett",
      "Bain",
      "Baldock",
      "Banks",
      "Bannon",
      "Barclay",
      "Barlow",
      "Barnard",
      "Barnett",
      "Barrow",
      "Bartlett",
      "Bass",
      "Bassett",
      "Bateman",
      "Bauer",
      "Baxter",
      "Beach",
      "Beal",
      "Beard",
      "Beasley",
      "Beatty",
      "Beck",
      "Becker",
      "Beckett",
      "Bedford",
      "Beebe"
    ],
    "firstNames": [
      "Becky",
      "Bertha",
      "Beth",
      "Bianca",
      "Blanche",
      "Brad",
      "Brett",
      "Brittany",
      "Bryce",
      "Byron",
      "Cameron",
      "Candace",
      "Carla",
      "Carlos",
      "Carmen",
      "Carole",
      "Carrie",
      "Cary",
      "Casey",
      "Cassandra",
      "Cecilia",
      "Celia",
      "Chad",
      "Chase",
      "Chelsea",
      "Chester",
      "Clay",
      "Clifton",
      "Clint",
      "Clinton",
      "Clyde",
      "Cody"
    ],
    "middleInitials": [
      "A.C.",
      "A.D.",
      "A.E.",
      "A.G.",
      "A.H.",
      "A.L.",
      "A.N.",
      "A.P.",
      "A.S.",
      "B.A.",
      "B.E.",
      "C.A.",
      "C.B."
    ],
    "companies": [
      {
        "base": "Ashcroft",
        "suffix": "Corp.",
        "domain": "ashcroft-corp.com"
      },
      {
        "base": "Aspenwood",
        "suffix": "Ltd.",
        "domain": "aspenwood.net"
      },
      {
        "base": "Bayridge",
        "suffix": "Partners",
        "domain": "bayridge-ptn.com"
      },
      {
        "base": "Beechwood",
        "suffix": "Inc.",
        "domain": "beechwood.org"
      },
      {
        "base": "Bellweather",
        "suffix": "LLC",
        "domain": "bellweather.us"
      },
      {
        "base": "Birchcrest",
        "suffix": "Corp.",
        "domain": "birchcrest.com"
      },
      {
        "base": "Bramblegate",
        "suffix": "Inc.",
        "domain": "bramblegate.com"
      },
      {
        "base": "Bridgeport",
        "suffix": "Corp.",
        "domain": "bridgeport-ind.com"
      },
      {
        "base": "Brighthaven",
        "suffix": "Partners",
        "domain": "brighthaven.com"
      },
      {
        "base": "Brookhaven",
        "suffix": "Inc.",
        "domain": "brookhaven-sys.com"
      },
      {
        "base": "Buckingham",
        "suffix": "Ltd.",
        "domain": "buckingham-ltd.com"
      },
      {
        "base": "Calderwood",
        "suffix": "Corp.",
        "domain": "calderwood.com"
      },
      {
        "base": "Camdenhurst",
        "suffix": "Group",
        "domain": "camdenhurst.com"
      },
      {
        "base": "Canterfield",
        "suffix": "Inc.",
        "domain": "canterfield.net"
      },
      {
        "base": "Cedarvale",
        "suffix": "LLC",
        "domain": "cedarvale.us"
      },
      {
        "base": "Chalkhill",
        "suffix": "Co.",
        "domain": "chalkhill-co.com"
      },
      {
        "base": "Chapelwood",
        "suffix": "Corp.",
        "domain": "chapelwood.com"
      },
      {
        "base": "Clearbrook",
        "suffix": "Ltd.",
        "domain": "clearbrook.io"
      },
      {
        "base": "Cliffside",
        "suffix": "Partners",
        "domain": "cliffside-ptn.com"
      },
      {
        "base": "Cloverdale",
        "suffix": "Inc.",
        "domain": "cloverdale.com"
      },
      {
        "base": "Cobaltbay",
        "suffix": "LLC",
        "domain": "cobaltbay.net"
      },
      {
        "base": "Coldspring",
        "suffix": "Corp.",
        "domain": "coldspring.us"
      }
    ],
    "deptModifiers": [
      "Pacific",
      "Midwest",
      "Northeast",
      "Southern",
      "Western",
      "Coastal",
      "Highland",
      "Inland",
      "Harbor",
      "Maritime",
      "Continental",
      "Metropolitan"
    ],
    "deptHeads": [
      "Operations Unit",
      "Service Desk",
      "Support Hub",
      "Planning Office",
      "Advisory Group",
      "Strategy Wing",
      "Field Office"
    ],
    "slogans": [
      "Precision Engineered for Tomorrow",
      "Reliable Systems Built to Last",
      "Connecting Industry and Insight",
      "Crafted for Dependable Performance",
      "Practical Solutions Every Day",
      "Strength Through Steady Innovation"
    ],
    "addresses": [
      {
        "line1": "450 Market St, Suite 1200",
        "line2": "San Francisco, CA 94111",
        "telPre": "+1 415-555-",
        "mobPre": "+1 415-890-"
      },
      {
        "line1": "100 Federal St, Suite 900",
        "line2": "Boston, MA 02110",
        "telPre": "+1 617-555-",
        "mobPre": "+1 617-420-"
      },
      {
        "line1": "555 W Fifth St, Suite 3100",
        "line2": "Los Angeles, CA 90013",
        "telPre": "+1 213-555-",
        "mobPre": "+1 213-870-"
      },
      {
        "line1": "1700 Pacific Ave, Suite 1100",
        "line2": "Dallas, TX 75201",
        "telPre": "+1 214-555-",
        "mobPre": "+1 214-790-"
      },
      {
        "line1": "1000 Main St, Suite 2300",
        "line2": "Houston, TX 77002",
        "telPre": "+1 713-555-",
        "mobPre": "+1 713-640-"
      },
      {
        "line1": "201 E Washington St, Suite 800",
        "line2": "Phoenix, AZ 85004",
        "telPre": "+1 602-555-",
        "mobPre": "+1 602-730-"
      },
      {
        "line1": "1120 NW Couch St, Suite 700",
        "line2": "Portland, OR 97209",
        "telPre": "+1 503-555-",
        "mobPre": "+1 503-690-"
      },
      {
        "line1": "500 Woodward Ave, Suite 2100",
        "line2": "Detroit, MI 48226",
        "telPre": "+1 313-555-",
        "mobPre": "+1 313-750-"
      },
      {
        "line1": "201 S Tryon St, Suite 1300",
        "line2": "Charlotte, NC 28202",
        "telPre": "+1 704-555-",
        "mobPre": "+1 704-810-"
      }
    ],
    "titleModifiers": [
      "Acre",
      "Alley",
      "Apex",
      "Arch",
      "Arena",
      "Atrium",
      "Attic",
      "Avenue",
      "Axis",
      "Badge",
      "Barge",
      "Barn",
      "Basin",
      "Beam",
      "Berth",
      "Blade",
      "Block",
      "Bluff",
      "Booth",
      "Border",
      "Aerodynamics",
      "Allocations",
      "Apparel",
      "Appliances",
      "Aquaculture",
      "Arbitrage",
      "Assays",
      "Assemblies",
      "Backups",
      "Ballistics",
      "Batteries",
      "Bearings",
      "Benchmarking",
      "Benefits",
      "Biofuels",
      "Blending",
      "Boilers",
      "Bookkeeping",
      "Brazing",
      "Broadband",
      "Bulkheads",
      "Casting",
      "Charters",
      "Chassis",
      "Advance",
      "Assigned",
      "Band I",
      "Band II",
      "Benchmark",
      "Charter",
      "Class A",
      "Class B",
      "Cluster",
      "Command",
      "Confirmed",
      "Continental",
      "Senior",
      "Lead",
      "Associate",
      "Assistant",
      "Managing",
      "Executive",
      "Deputy",
      "Junior",
      "Staff",
      "Interim",
      "Acting",
      "Visiting"
    ]
  },
  "zh-CN": {
    "deptSuffixes": [
      "1",
      "2",
      "3",
      "A",
      "B",
      "I"
    ],
    "lastNames": [
      {
        "t": "轩辕",
        "r": "xuanyuan"
      },
      {
        "t": "仲孙",
        "r": "zhongsun"
      },
      {
        "t": "戎",
        "r": "rong"
      },
      {
        "t": "祖",
        "r": "zu"
      },
      {
        "t": "束",
        "r": "shu"
      },
      {
        "t": "幸",
        "r": "xing"
      },
      {
        "t": "韶",
        "r": "shao"
      },
      {
        "t": "薄",
        "r": "bo"
      },
      {
        "t": "印",
        "r": "yin"
      },
      {
        "t": "宿",
        "r": "su"
      },
      {
        "t": "怀",
        "r": "huai"
      },
      {
        "t": "鄂",
        "r": "e"
      },
      {
        "t": "索",
        "r": "suo"
      },
      {
        "t": "咸",
        "r": "xian"
      },
      {
        "t": "籍",
        "r": "ji"
      },
      {
        "t": "蔺",
        "r": "lin"
      },
      {
        "t": "屠",
        "r": "tu"
      },
      {
        "t": "蒙",
        "r": "meng"
      },
      {
        "t": "胥",
        "r": "xu"
      },
      {
        "t": "苍",
        "r": "cang"
      },
      {
        "t": "闻",
        "r": "wen"
      },
      {
        "t": "莘",
        "r": "shen"
      },
      {
        "t": "党",
        "r": "dang"
      },
      {
        "t": "贡",
        "r": "gong"
      },
      {
        "t": "劳",
        "r": "lao"
      },
      {
        "t": "冉",
        "r": "ran"
      },
      {
        "t": "宰",
        "r": "zai"
      },
      {
        "t": "雍",
        "r": "yong"
      },
      {
        "t": "寿",
        "r": "shou"
      },
      {
        "t": "燕",
        "r": "yan"
      },
      {
        "t": "冀",
        "r": "ji"
      },
      {
        "t": "浦",
        "r": "pu"
      }
    ],
    "firstNames": [
      {
        "t": "百川",
        "r": "baichuan"
      },
      {
        "t": "博容",
        "r": "borong"
      },
      {
        "t": "博远",
        "r": "boyuan"
      },
      {
        "t": "沧海",
        "r": "canghai"
      },
      {
        "t": "长风",
        "r": "changfeng"
      },
      {
        "t": "长青",
        "r": "changqing"
      },
      {
        "t": "朝晖",
        "r": "zhaohui"
      },
      {
        "t": "晨光",
        "r": "chenguang"
      },
      {
        "t": "澄明",
        "r": "chengming"
      },
      {
        "t": "初阳",
        "r": "chuyang"
      },
      {
        "t": "春晖",
        "r": "chunhui"
      },
      {
        "t": "德厚",
        "r": "dehou"
      },
      {
        "t": "德润",
        "r": "derun"
      },
      {
        "t": "端阳",
        "r": "duanyang"
      },
      {
        "t": "飞扬",
        "r": "feiyang"
      },
      {
        "t": "丰年",
        "r": "fengnian"
      },
      {
        "t": "奉先",
        "r": "fengxian"
      },
      {
        "t": "高远",
        "r": "gaoyuan"
      },
      {
        "t": "格致",
        "r": "gezhi"
      },
      {
        "t": "光霁",
        "r": "guangji"
      },
      {
        "t": "广益",
        "r": "guangyi"
      },
      {
        "t": "海川",
        "r": "haichuan"
      },
      {
        "t": "海岳",
        "r": "haiyue"
      },
      {
        "t": "涵蓄",
        "r": "hanxu"
      },
      {
        "t": "浩歌",
        "r": "haoge"
      },
      {
        "t": "和光",
        "r": "heguang"
      },
      {
        "t": "和顺",
        "r": "heshun"
      },
      {
        "t": "恒毅",
        "r": "hengyi"
      },
      {
        "t": "鸿渐",
        "r": "hongjian"
      },
      {
        "t": "厚德",
        "r": "houde"
      },
      {
        "t": "怀瑾",
        "r": "huaijin"
      },
      {
        "t": "焕章",
        "r": "huanzhang"
      }
    ],
    "enFirstNames": [
      "Aiden",
      "Bianca",
      "Brett",
      "Brittany",
      "Bryce",
      "Byron",
      "Candace",
      "Carla",
      "Carmen",
      "Cassandra",
      "Cecilia",
      "Celia",
      "Chad",
      "Chase"
    ],
    "companies": [
      {
        "base": "沧澜微电子",
        "suffix": "科技有限公司",
        "en": "Canglan Microelectronics Tech Co., Ltd.",
        "domain": "canglan-micro.cn"
      },
      {
        "base": "青岚精密仪器",
        "suffix": "有限公司",
        "en": "Qinglan Precision Instruments Ltd.",
        "domain": "qinglan-inst.cn"
      },
      {
        "base": "霁月智能装备",
        "suffix": "股份有限公司",
        "en": "Jiyue Intelligent Equipment Co., Ltd.",
        "domain": "jiyue-equip.cn"
      },
      {
        "base": "松涛新材料",
        "suffix": "科技有限公司",
        "en": "Songtao Advanced Materials Co., Ltd.",
        "domain": "songtao-mat.cn"
      },
      {
        "base": "雁鸣工业控制",
        "suffix": "有限公司",
        "en": "Yanming Industrial Control Ltd.",
        "domain": "yanming-ctrl.cn"
      },
      {
        "base": "云壑软件工程",
        "suffix": "有限公司",
        "en": "Yunhe Software Engineering Co., Ltd.",
        "domain": "yunhe-soft.cn"
      },
      {
        "base": "栖霞光电技术",
        "suffix": "股份有限公司",
        "en": "Qixia Optoelectronics Co., Ltd.",
        "domain": "qixia-opto.cn"
      },
      {
        "base": "澄海自动化",
        "suffix": "科技有限公司",
        "en": "Chenghai Automation Tech Co., Ltd.",
        "domain": "chenghai-auto.cn"
      },
      {
        "base": "枫桥物流供应链",
        "suffix": "有限公司",
        "en": "Fengqiao Supply Chain Co., Ltd.",
        "domain": "fengqiao-scm.cn"
      },
      {
        "base": "竹溪环境科技",
        "suffix": "有限公司",
        "en": "Zhuxi Environmental Tech Co., Ltd.",
        "domain": "zhuxi-env.cn"
      },
      {
        "base": "星汉生物医药",
        "suffix": "股份有限公司",
        "en": "Xinghan Biopharma Co., Ltd.",
        "domain": "xinghan-bio.cn"
      },
      {
        "base": "瀚海海洋工程",
        "suffix": "有限公司",
        "en": "Hanhai Marine Engineering Co., Ltd.",
        "domain": "hanhai-mar.cn"
      },
      {
        "base": "磐石流体机械",
        "suffix": "有限公司",
        "en": "Panshi Fluid Machinery Co., Ltd.",
        "domain": "panshi-fluid.cn"
      },
      {
        "base": "锦城数字测绘",
        "suffix": "科技有限公司",
        "en": "Jincheng Digital Mapping Co., Ltd.",
        "domain": "jincheng-map.cn"
      },
      {
        "base": "清河能源系统",
        "suffix": "股份有限公司",
        "en": "Qinghe Energy Systems Co., Ltd.",
        "domain": "qinghe-eng.cn"
      },
      {
        "base": "翠微声学科技",
        "suffix": "有限公司",
        "en": "Cuiwei Acoustics Tech Co., Ltd.",
        "domain": "cuiwei-aco.cn"
      },
      {
        "base": "朗润检验检测",
        "suffix": "有限公司",
        "en": "Langrun Testing & Inspection Ltd.",
        "domain": "langrun-tst.cn"
      },
      {
        "base": "东篱农业科技",
        "suffix": "有限公司",
        "en": "Dongli AgriTech Co., Ltd.",
        "domain": "dongli-agr.cn"
      },
      {
        "base": "望岳建筑规划",
        "suffix": "设计有限公司",
        "en": "Wangyue Architectural Design Co., Ltd.",
        "domain": "wangyue-arch.cn"
      },
      {
        "base": "流泉水务环保",
        "suffix": "有限公司",
        "en": "Liuquan Water & Eco Co., Ltd.",
        "domain": "liuquan-wtr.cn"
      },
      {
        "base": "凌霜低温设备",
        "suffix": "科技有限公司",
        "en": "Lingshuang Cryogenic Equip. Ltd.",
        "domain": "lingshuang-cry.cn"
      },
      {
        "base": "博雅印刷包装",
        "suffix": "有限公司",
        "en": "Boya Printing & Packaging Ltd.",
        "domain": "boya-pkg.cn"
      }
    ],
    "deptModifiers": [
      "西北区域",
      "东北区域",
      "华中区域",
      "港澳台",
      "前沿技术",
      "基础研究",
      "应用工程",
      "系统集成",
      "方案交付",
      "售前支持",
      "售后运维",
      "质量检验"
    ],
    "deptHeads": [
      "推进部",
      "统筹室",
      "运营处",
      "支持组",
      "研发科",
      "战略处",
      "管理科"
    ],
    "titleModifiers": [
      "挂职",
      "高阶",
      "主任级",
      "东北",
      "华中",
      "省区",
      "片区",
      "行业"
    ],
    "titleHeads": [
      "总工",
      "副总工",
      "总师",
      "副总师",
      "副研究员",
      "高级工",
      "主办",
      "协办",
      "核查员"
    ],
    "bilingualTitles": [
      "Chief Field Specialist",
      "Senior Operations Coordinator",
      "Lead Quality Inspector",
      "Staff Process Engineer",
      "Principal Design Strategist",
      "Regional Channel Advisor",
      "Deputy Supply Supervisor",
      "Associate Legal Counsel",
      "Executive Planning Director"
    ],
    "slogans": [
      "精益求精筑就可靠品质",
      "深耕实业服务产业升级",
      "以严谨工程创造长期价值",
      "稳健交付值得信赖的方案",
      "专注细节成就卓越制造",
      "用扎实技术解决实际难题"
    ],
    "addresses": [
      {
        "line1": "北京市东城区东直门南大街3号",
        "line2": "国华投资大厦 11层",
        "telPre": "010-",
        "mobPre": "+86 137 "
      },
      {
        "line1": "北京市丰台区丽泽路18号院1号楼",
        "line2": "丽泽SOHO 15层",
        "telPre": "010-",
        "mobPre": "+86 150 "
      },
      {
        "line1": "北京市大兴区荣华中路10号",
        "line2": "亦城国际中心A座 8层",
        "telPre": "010-",
        "mobPre": "+86 158 "
      },
      {
        "line1": "北京市石景山区实兴大街30号院",
        "line2": "西山汇3号楼 6层",
        "telPre": "010-",
        "mobPre": "+86 186 "
      },
      {
        "line1": "北京市顺义区空港泰安园6号楼",
        "line2": "临空经济中心 4层",
        "telPre": "010-",
        "mobPre": "+86 188 "
      },
      {
        "line1": "北京市昌平区回龙观东大街338号",
        "line2": "腾讯众创空间A座 5层",
        "telPre": "010-",
        "mobPre": "+86 135 "
      },
      {
        "line1": "上海市普陀区金沙江路1628号",
        "line2": "绿洲中环中心5号楼 9层",
        "telPre": "021-",
        "mobPre": "+86 188 "
      },
      {
        "line1": "广东省深圳市南山区深南大道9668号",
        "line2": "大冲商务中心A座 17层",
        "telPre": "0755-",
        "mobPre": "+86 138 "
      },
      {
        "line1": "广东省深圳市宝安区海秀路23号",
        "line2": "前海人寿金融中心 13层",
        "telPre": "0755-",
        "mobPre": "+86 136 "
      }
    ]
  },
  "zh-TW": {
    "deptSuffixes": [
      "1",
      "2",
      "3",
      "A",
      "B",
      "I"
    ],
    "lastNames": [
      {
        "t": "婁",
        "r": "lou"
      },
      {
        "t": "經",
        "r": "ching"
      },
      {
        "t": "鈕",
        "r": "niu"
      },
      {
        "t": "宮",
        "r": "kung"
      },
      {
        "t": "寧",
        "r": "ning"
      },
      {
        "t": "欒",
        "r": "luan"
      },
      {
        "t": "厲",
        "r": "li"
      },
      {
        "t": "戎",
        "r": "jung"
      },
      {
        "t": "祖",
        "r": "tsu"
      },
      {
        "t": "束",
        "r": "shu"
      },
      {
        "t": "幸",
        "r": "hsing"
      },
      {
        "t": "韶",
        "r": "shao"
      },
      {
        "t": "薄",
        "r": "po"
      },
      {
        "t": "印",
        "r": "yin"
      },
      {
        "t": "宿",
        "r": "su"
      },
      {
        "t": "懷",
        "r": "huai"
      },
      {
        "t": "鄂",
        "r": "o"
      },
      {
        "t": "索",
        "r": "so"
      },
      {
        "t": "咸",
        "r": "hsien"
      },
      {
        "t": "籍",
        "r": "chi"
      },
      {
        "t": "藺",
        "r": "lin"
      },
      {
        "t": "屠",
        "r": "tu"
      },
      {
        "t": "蒙",
        "r": "meng"
      },
      {
        "t": "胥",
        "r": "hsu"
      },
      {
        "t": "聞",
        "r": "wen"
      },
      {
        "t": "莘",
        "r": "hsin"
      },
      {
        "t": "黨",
        "r": "tang"
      },
      {
        "t": "貢",
        "r": "kung"
      },
      {
        "t": "勞",
        "r": "lao"
      },
      {
        "t": "冉",
        "r": "jan"
      },
      {
        "t": "宰",
        "r": "tsai"
      },
      {
        "t": "雍",
        "r": "yung"
      }
    ],
    "firstNames": [
      {
        "t": "安瀾",
        "r": "anlan"
      },
      {
        "t": "百川",
        "r": "paichuan"
      },
      {
        "t": "邦彥",
        "r": "pangyen"
      },
      {
        "t": "博容",
        "r": "pojung"
      },
      {
        "t": "博遠",
        "r": "poyuan"
      },
      {
        "t": "滄海",
        "r": "tsanghai"
      },
      {
        "t": "長風",
        "r": "changfeng"
      },
      {
        "t": "長青",
        "r": "changching"
      },
      {
        "t": "朝暉",
        "r": "chaohui"
      },
      {
        "t": "晨光",
        "r": "chenguang"
      },
      {
        "t": "澄明",
        "r": "chengming"
      },
      {
        "t": "初陽",
        "r": "chuyang"
      },
      {
        "t": "春暉",
        "r": "chunhui"
      },
      {
        "t": "達明",
        "r": "taming"
      },
      {
        "t": "德厚",
        "r": "tehou"
      },
      {
        "t": "德潤",
        "r": "tejun"
      },
      {
        "t": "東升",
        "r": "tungsheng"
      },
      {
        "t": "端陽",
        "r": "tuanyang"
      },
      {
        "t": "飛揚",
        "r": "feiyang"
      },
      {
        "t": "豐年",
        "r": "fengnien"
      },
      {
        "t": "風華",
        "r": "fenghua"
      },
      {
        "t": "奉先",
        "r": "fenghsien"
      },
      {
        "t": "高遠",
        "r": "kaoyuan"
      },
      {
        "t": "格致",
        "r": "kochih"
      },
      {
        "t": "光霽",
        "r": "kuangchi"
      },
      {
        "t": "廣益",
        "r": "kuangyi"
      },
      {
        "t": "海川",
        "r": "haichuan"
      },
      {
        "t": "海岳",
        "r": "haiyueh"
      },
      {
        "t": "涵蓄",
        "r": "hanhsu"
      },
      {
        "t": "浩歌",
        "r": "haoko"
      },
      {
        "t": "和光",
        "r": "hokuang"
      },
      {
        "t": "和順",
        "r": "hoshun"
      }
    ],
    "enFirstNames": [
      "Edith",
      "Elijah",
      "Elise",
      "Ella",
      "Eloise",
      "Elsa",
      "Erik",
      "Everett",
      "Ezra",
      "Flora",
      "Forest",
      "Forrest",
      "Fred",
      "Gail"
    ],
    "companies": [
      {
        "base": "玉山精密光電",
        "suffix": "股份有限公司",
        "en": "Yushan Precision Opto Co., Ltd.",
        "domain": "yushan-opto.tw"
      },
      {
        "base": "淡水海事工程",
        "suffix": "有限公司",
        "en": "Tamsui Marine Engineering Ltd.",
        "domain": "tamsui-mar.tw"
      },
      {
        "base": "阿里山生物科技",
        "suffix": "股份有限公司",
        "en": "Alishan BioTech Corp.",
        "domain": "alishan-bio.tw"
      },
      {
        "base": "太魯閣石材工藝",
        "suffix": "有限公司",
        "en": "Taroko Stone Craft Co., Ltd.",
        "domain": "taroko-stn.tw"
      },
      {
        "base": "日月潭智慧水務",
        "suffix": "股份有限公司",
        "en": "SunMoon Smart Water Corp.",
        "domain": "sunmoon-wt.tw"
      },
      {
        "base": "墾丁海洋感測",
        "suffix": "科技有限公司",
        "en": "Kenting Ocean Sensing Co., Ltd.",
        "domain": "kenting-sns.tw"
      },
      {
        "base": "鹿港傳統木藝",
        "suffix": "開發有限公司",
        "en": "Lukang Woodcraft Dev. Ltd.",
        "domain": "lukang-wd.tw"
      },
      {
        "base": "安平航運倉儲",
        "suffix": "股份有限公司",
        "en": "Anping Shipping Storage Corp.",
        "domain": "anping-shp.tw"
      },
      {
        "base": "打狗港埠機電",
        "suffix": "有限公司",
        "en": "Takao Port Mechatronics Ltd.",
        "domain": "takao-mch.tw"
      },
      {
        "base": "澎湖風電運維",
        "suffix": "科技有限公司",
        "en": "Penghu Wind Ops Tech Co., Ltd.",
        "domain": "penghu-wnd.tw"
      },
      {
        "base": "金門高粱發酵",
        "suffix": "設備有限公司",
        "en": "Kinmen Fermentation Equip. Ltd.",
        "domain": "kinmen-frm.tw"
      },
      {
        "base": "馬祖深海養殖",
        "suffix": "股份有限公司",
        "en": "Matsu Deepsea Aquaculture Ltd.",
        "domain": "matsu-aqu.tw"
      },
      {
        "base": "新竹微機電系統",
        "suffix": "股份有限公司",
        "en": "Hsinchu MEMS Corp.",
        "domain": "hsinchu-mems.tw"
      },
      {
        "base": "竹北半導體測試",
        "suffix": "科技有限公司",
        "en": "Zhubei Semi Testing Co., Ltd.",
        "domain": "zhubei-tst.tw"
      },
      {
        "base": "彰化五金扣件",
        "suffix": "工業有限公司",
        "en": "Changhua Fastener Ind. Ltd.",
        "domain": "changhua-fst.tw"
      },
      {
        "base": "員林橡膠密封",
        "suffix": "股份有限公司",
        "en": "Yuanlin Rubber Seals Corp.",
        "domain": "yuanlin-rbr.tw"
      },
      {
        "base": "斗六農機自動化",
        "suffix": "科技有限公司",
        "en": "Douliu Agri Automation Co., Ltd.",
        "domain": "douliu-agr.tw"
      },
      {
        "base": "嘉義林業遙測",
        "suffix": "資訊有限公司",
        "en": "Chiayi Forest Telemetry Ltd.",
        "domain": "chiayi-tel.tw"
      },
      {
        "base": "善化太陽能模組",
        "suffix": "股份有限公司",
        "en": "Shanhua Solar Modules Corp.",
        "domain": "shanhua-slr.tw"
      },
      {
        "base": "岡山螺絲模具",
        "suffix": "精密有限公司",
        "en": "Gangshan Fastener Molds Ltd.",
        "domain": "gangshan-mld.tw"
      },
      {
        "base": "鳳山冷鏈物流",
        "suffix": "設備有限公司",
        "en": "Fengshan ColdChain Equip. Ltd.",
        "domain": "fengshan-cc.tw"
      },
      {
        "base": "屏東熱帶生技",
        "suffix": "股份有限公司",
        "en": "Pingtung Tropical Bio Corp.",
        "domain": "pingtung-bio.tw"
      }
    ],
    "deptModifiers": [
      "北區營運",
      "中區營運",
      "南區營運",
      "東區營運",
      "離岸業務",
      "亞太市場",
      "北美業務",
      "歐洲業務",
      "前瞻技術",
      "基礎研發",
      "應用工程",
      "專案交付"
    ],
    "deptHeads": [
      "統籌室",
      "支援組",
      "研發科",
      "策略處",
      "管理科",
      "規劃室",
      "交付處"
    ],
    "titleModifiers": [
      "派駐",
      "高階",
      "主任級",
      "亞太",
      "北美",
      "歐洲",
      "縣市",
      "區處"
    ],
    "titleHeads": [
      "總工程師",
      "副總工",
      "總設計師",
      "副總設",
      "副研究員",
      "高級技師",
      "主辦",
      "協辦",
      "評審員"
    ],
    "bilingualTitles": [
      "Chief Field Specialist",
      "Senior Operations Coordinator",
      "Lead Quality Inspector",
      "Staff Process Engineer",
      "Principal Design Strategist",
      "Regional Channel Advisor",
      "Deputy Supply Supervisor",
      "Associate Legal Counsel",
      "Executive Planning Director"
    ],
    "slogans": [
      "精益求精鑄就可靠品質",
      "深耕實業服務產業升級",
      "以嚴謹工程創造長期價值",
      "穩健交付值得信賴的方案",
      "專注細節成就卓越製造",
      "用扎實技術解決實際難題"
    ],
    "addresses": [
      {
        "line1": "台北市信義區松仁路100號",
        "line2": "南山廣場 18樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 912 "
      },
      {
        "line1": "台北市大安區敦化南路二段76號",
        "line2": "敦南摩天大樓 12樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 921 "
      },
      {
        "line1": "台北市內湖區瑞光路358巷30弄",
        "line2": "瑞光科技大樓 6樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 955 "
      },
      {
        "line1": "台北市南港區三重路19之11號",
        "line2": "南港軟體園區E棟 7樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 968 "
      },
      {
        "line1": "台北市松山區復興北路99號",
        "line2": "犇亞商務中心 11樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 972 "
      },
      {
        "line1": "台北市大同區承德路一段17號",
        "line2": "京站辦公大樓 10樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 911 "
      },
      {
        "line1": "台北市士林區中山北路五段500號",
        "line2": "士林科教商辦 5樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 922 "
      },
      {
        "line1": "新北市汐止區新台五路一段93號",
        "line2": "遠雄U-TOWN A棟 15樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 937 "
      },
      {
        "line1": "新北市中和區建一路166號",
        "line2": "遠東世紀廣場 9樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 952 "
      }
    ]
  }
} /*P60_VOCAB_END*/;
const PHONE_LABELS = {
  ja: {
    main: ["TEL ", "Tel. ", "T: ", "電話 "],
    direct: ["直通 ", "Direct ", "直通: "],
    mobile: ["携帯 ", "Mobile ", "携帯: "],
    fax: ["FAX ", "F: ", "Fax. "]
  },
  "zh-CN": {
    main: ["TEL ", "Tel. ", "T: ", "电话 "],
    direct: ["直通 ", "Direct ", "直线 "],
    mobile: ["手机 ", "Mobile ", "M: "],
    fax: ["FAX ", "F: ", "传真 "]
  },
  "zh-TW": {
    main: ["TEL ", "Tel. ", "T: ", "電話 "],
    direct: ["直通 ", "Direct ", "直通: "],
    mobile: ["手機 ", "Mobile ", "M: "],
    fax: ["FAX ", "F: ", "傳真 "]
  },
  en: {
    main: ["TEL ", "Tel. ", "T: ", "T. "],
    direct: ["Direct: ", "DID: ", "D.L. "],
    mobile: ["Mobile: ", "Cell: ", "M: "],
    fax: ["FAX ", "F: ", "Fax. "]
  }
};

const DEPT_TITLE_SEPS = [" ", "\u3000", " | ", " / ", "・", "／"];
const DEPT_SEP_KIND_MAP = {
  " ": "space",
  "\u3000": "ideographic",
  " | ": "pipe",
  " / ": "slash",
  "・": "dot",
  "／": "fullwidthSlash"
};
const EN_DEPT_SEP_WEIGHTS = [
  [" ", 0.40],
  ["\u3000", 0.10],
  [" | ", 0.18],
  [" / ", 0.14],
  ["・", 0.09],
  ["／", 0.09]
];
const ZH_DEPT_SEP_WEIGHTS = [
  [" | ", 0.30],
  [" ", 0.18],
  ["\u3000", 0.12],
  [" / ", 0.14],
  ["・", 0.13],
  ["／", 0.13]
];
const P60_EN_DEPT_MID_RANKS = ["Staff", "Lead", "Assistant", "Associate", "Deputy", "Junior"];
const URL_LABELS = ["", "URL: ", "Web: ", "HP: "];

function pickWeighted(rng, entries) {
  let total = 0;
  for (let i = 0; i < entries.length; i++) total += entries[i][1];
  let r = rng() * total;
  for (let i = 0; i < entries.length - 1; i++) {
    if (r < entries[i][1]) return entries[i][0];
    r -= entries[i][1];
  }
  return entries[entries.length - 1][0];
}

function pickDeptTitleSep(rng, lang, deptClass, isOneLine, isTitleBeforeDept) {
  if (lang === "ja") {
    return pickFrom(rng, DEPT_TITLE_SEPS);
  }
  let entries = lang === "en" ? EN_DEPT_SEP_WEIGHTS : ZH_DEPT_SEP_WEIGHTS;
  if (deptClass === "suffix" && isOneLine && !isTitleBeforeDept) {
    entries = entries.filter(([sep]) => sep !== " " && sep !== "\u3000");
  }
  return pickWeighted(rng, entries);
}

function digitsOnly(s) {
  return String(s || "").replace(/\D/g, "");
}

function formatPhone(rng, lang, pre) {
  const d4 = () => String(1000 + Math.floor(rng() * 9000));
  const d3 = () => String(100 + Math.floor(rng() * 900));
  if (lang === "ja") {
    if (pre === "090-" || pre === "080-" || pre === "070-") {
      return `${pre}${d4()}-${d4()}`;
    }
    return `${pre}${d4()}-${d4()}`;
  }
  if (lang === "zh-CN") {
    if (pre.startsWith("+86 ")) {
      return `${pre}${d4()} ${d4()}`;
    }
    return `${pre}${d4()}${d4()}`;
  }
  if (lang === "zh-TW") {
    if (pre.startsWith("+886 9")) {
      return `${pre}${d3()} ${d3()}`;
    }
    return `${pre}${d4()} ${d4()}`;
  }
  // en
  const res = pre.startsWith("+44 7700 ") ? `${pre}${d4()}` : `${pre}${d4()}`;
  if (digitsOnly(res).length < 10) {
    throw new Error(`en 电话位数不足 10: pre="${pre}", res="${res}"`);
  }
  return res;
}

function buildDepartment(rng, lang) {
  const v = S53_VOCAB[lang];
  const mod = pickFrom(rng, v.deptModifiers);
  const head = pickFrom(rng, v.deptHeads);
  if (lang === "en") {
    const clsRoll = rng();
    const midRank = pickFrom(rng, P60_EN_DEPT_MID_RANKS);
    const suffix = pickFrom(rng, v.deptSuffixes);
    if (clsRoll < 0.66) {
      return { text: `${mod} ${head}`, mod, head, deptClass: "plain" };
    }
    if (clsRoll < 0.83) {
      return { text: `${mod} ${midRank} ${head}`, mod, head, deptClass: "midRank" };
    }
    return { text: `${mod} ${head} ${suffix}`, mod, head, deptClass: "suffix" };
  }
  if (lang === "zh-CN" || lang === "zh-TW") {
    const clsRoll = rng();
    const suffix = pickFrom(rng, v.deptSuffixes);
    if (clsRoll < 0.78) {
      return { text: `${mod}${head}`, mod, head, deptClass: "plain" };
    }
    return { text: `${mod}${head}${suffix}`, mod, head, deptClass: "suffix" };
  }
  return { text: `${mod}${head}`, mod, head, deptClass: "plain" };
}

function createDrawBag(rng, items) {
  let bag = [];
  let idx = 0;
  return function drawNext() {
    if (idx >= bag.length) {
      bag = shuffleWithRng(rng, items);
      idx = 0;
    }
    return bag[idx++];
  };
}

const P60_HEADS_HIGH_SET = new Set([
  "director", "officer", "president", "chief", "head", "vp", "evp", "svp", "gm",
  "chairman", "chairwoman", "chairperson", "partner", "founder", "co-founder",
  "owner", "principal", "controller", "treasurer", "superintendent",
  "ceo", "coo", "cfo", "cto", "cio", "cmo", "cso", "cpo", "cro", "clo",
  "chro", "ciso", "cdo", "cco", "cao"
]);

const P60_RANK_BANNED_HEADS_SET = new Set([
  "intern", "trainee", "clerk", "attendant", "foreman",
  "founder", "co-founder", "owner", "chairman", "chairwoman", "chairperson"
]);

function createEnTitleContext(rng, v) {
  const headsNonHigh = v.titleHeads.filter(h => !P60_HEADS_HIGH_SET.has(String(h).toLowerCase()));
  const rankHeads = v.titleHeads.filter(h => !P60_RANK_BANNED_HEADS_SET.has(String(h).toLowerCase()));
  return {
    headsNonHigh,
    rankHeads,
    headAllDraw: createDrawBag(rng, v.titleHeads),
    rankHeadDraw: createDrawBag(rng, rankHeads),
    headNonHighDraw: createDrawBag(rng, headsNonHigh),
    leadDraws: {
      rank: createDrawBag(rng, v.titleModClasses.rank),
      func: createDrawBag(rng, v.titleModClasses.func),
      level: createDrawBag(rng, v.titleModClasses.level),
      lone: createDrawBag(rng, v.titleModClasses.lone),
      dict: createDrawBag(rng, v.titleModClasses.dict)
    },
    lastLead: ""
  };
}

function pickEnTitleClass(rng, weights) {
  return pickWeighted(rng, [
    ["plain", weights.plain],
    ["rank", weights.rank],
    ["rankFunc", weights.rankFunc],
    ["func", weights.func],
    ["level", weights.level],
    ["lone", weights.lone],
    ["dict", weights.dict]
  ]);
}

function buildSingleTitle(rng, lang, excludeText, enTitleCtx) {
  const v = S53_VOCAB[lang];
  if (lang === "en") {
    const headsNonHigh = enTitleCtx
      ? enTitleCtx.headsNonHigh
      : v.titleHeads.filter(h => !P60_HEADS_HIGH_SET.has(String(h).toLowerCase()));
    const rankHeads = enTitleCtx
      ? enTitleCtx.rankHeads
      : v.titleHeads.filter(h => !P60_RANK_BANNED_HEADS_SET.has(String(h).toLowerCase()));
    const lastLead = enTitleCtx ? enTitleCtx.lastLead : "";

    for (let tries = 0; tries < 30; tries++) {
      const modClass = pickEnTitleClass(rng, v.titleModWeights);
      let head = "";
      let lead = "";
      let func = "";
      let mod = "";
      let text = "";

      if (modClass === "plain") {
        head = enTitleCtx ? enTitleCtx.headAllDraw() : pickFrom(rng, v.titleHeads);
        text = head;
      } else if (modClass === "rank") {
        lead = enTitleCtx ? enTitleCtx.leadDraws.rank() : pickFrom(rng, v.titleModClasses.rank);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.rank.length > 1) {
          lead = enTitleCtx.leadDraws.rank();
        }
        head = enTitleCtx ? enTitleCtx.rankHeadDraw() : pickFrom(rng, rankHeads);
        if (head.toLowerCase() === lead.toLowerCase()) {
          head = enTitleCtx ? enTitleCtx.rankHeadDraw() : pickFrom(rng, rankHeads);
        }
        if (head.toLowerCase() === lead.toLowerCase()) continue;
        mod = lead;
        text = `${lead} ${head}`;
      } else if (modClass === "rankFunc") {
        lead = enTitleCtx ? enTitleCtx.leadDraws.rank() : pickFrom(rng, v.titleModClasses.rank);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.rank.length > 1) {
          lead = enTitleCtx.leadDraws.rank();
        }
        func = enTitleCtx ? enTitleCtx.leadDraws.func() : pickFrom(rng, v.titleModClasses.func);
        head = enTitleCtx ? enTitleCtx.rankHeadDraw() : pickFrom(rng, rankHeads);
        if (head.toLowerCase() === lead.toLowerCase()) {
          head = enTitleCtx ? enTitleCtx.rankHeadDraw() : pickFrom(rng, rankHeads);
        }
        if (head.toLowerCase() === lead.toLowerCase()) continue;
        mod = `${lead} ${func}`;
        text = `${lead} ${func} ${head}`;
      } else if (modClass === "func") {
        lead = enTitleCtx ? enTitleCtx.leadDraws.func() : pickFrom(rng, v.titleModClasses.func);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.func.length > 1) {
          lead = enTitleCtx.leadDraws.func();
        }
        head = enTitleCtx ? enTitleCtx.headAllDraw() : pickFrom(rng, v.titleHeads);
        func = lead;
        mod = lead;
        text = `${lead} ${head}`;
      } else if (modClass === "level") {
        lead = enTitleCtx ? enTitleCtx.leadDraws.level() : pickFrom(rng, v.titleModClasses.level);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.level.length > 1) {
          lead = enTitleCtx.leadDraws.level();
        }
        head = enTitleCtx ? enTitleCtx.headAllDraw() : pickFrom(rng, v.titleHeads);
        mod = lead;
        text = `${lead} ${head}`;
      } else if (modClass === "lone") {
        lead = enTitleCtx ? enTitleCtx.leadDraws.lone() : pickFrom(rng, v.titleModClasses.lone);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.lone.length > 1) {
          lead = enTitleCtx.leadDraws.lone();
        }
        head = enTitleCtx ? enTitleCtx.headNonHighDraw() : pickFrom(rng, headsNonHigh);
        mod = lead;
        text = `${lead} ${head}`;
      } else {
        lead = enTitleCtx ? enTitleCtx.leadDraws.dict() : pickFrom(rng, v.titleModClasses.dict);
        if (enTitleCtx && lead === lastLead && v.titleModClasses.dict.length > 1) {
          lead = enTitleCtx.leadDraws.dict();
        }
        head = "Manager";
        mod = lead;
        text = `${lead} Manager`;
      }

      if (text !== excludeText && (!lead || lead !== lastLead)) {
        if (enTitleCtx) enTitleCtx.lastLead = lead;
        return { text, mod, head, modClass, lead, func };
      }
    }

    const fallbackOrder = ["lone", "func", "level", "rank", "rankFunc", "dict", "plain"];
    for (const avoidRepeat of [true, false]) {
      for (const modClass of fallbackOrder) {
        if (modClass === "plain") {
          for (const head of v.titleHeads) {
            if (head !== excludeText) {
              if (enTitleCtx) enTitleCtx.lastLead = "";
              return { text: head, mod: "", head, modClass: "plain", lead: "", func: "" };
            }
          }
          continue;
        }
        if (modClass === "rankFunc") {
          for (const lead of v.titleModClasses.rank) {
            if (avoidRepeat && lead === lastLead) continue;
            for (const func of v.titleModClasses.func) {
              for (const head of rankHeads) {
                if (head.toLowerCase() === lead.toLowerCase()) continue;
                const text = `${lead} ${func} ${head}`;
                if (text !== excludeText) {
                  if (enTitleCtx) enTitleCtx.lastLead = lead;
                  return { text, mod: `${lead} ${func}`, head, modClass: "rankFunc", lead, func };
                }
              }
            }
          }
          continue;
        }
        const mods = v.titleModClasses[modClass];
        const headPool = modClass === "dict"
          ? ["Manager"]
          : (modClass === "lone" ? headsNonHigh : (modClass === "rank" ? rankHeads : v.titleHeads));
        for (const lead of mods) {
          if (avoidRepeat && lead === lastLead) continue;
          for (const head of headPool) {
            if (modClass === "rank" && head.toLowerCase() === lead.toLowerCase()) continue;
            const text = `${lead} ${head}`;
            if (text !== excludeText) {
              const func = modClass === "func" ? lead : "";
              if (enTitleCtx) enTitleCtx.lastLead = lead;
              return { text, mod: lead, head, modClass, lead, func };
            }
          }
        }
      }
    }
    throw new Error("en buildSingleTitle 无法避开 excludeText");
  }
  for (let tries = 0; tries < 20; tries++) {
    const mod = pickFrom(rng, v.titleModifiers);
    const head = pickFrom(rng, v.titleHeads);
    const text = `${mod}${head}`;
    if (text !== excludeText) {
      return { text, mod, head };
    }
  }
  for (const mod of v.titleModifiers) {
    for (const head of v.titleHeads) {
      const text = `${mod}${head}`;
      if (text !== excludeText) {
        return { text, mod, head };
      }
    }
  }
  throw new Error(`${lang} buildSingleTitle 无法避开 excludeText`);
}

function assignBucketTemplates(rng, lang, count) {
  const pool = lang === "ja"
    ? [...S53_SEEN_TEMPLATES_COMMON, S53_UNSEEN_TEMPLATE, S53_JA_VERTICAL_TEMPLATE]
    : [...S53_SEEN_TEMPLATES_COMMON, S53_UNSEEN_TEMPLATE];
  const templates = [];
  for (let i = 0; i < count; i++) {
    templates.push(pool[i % pool.length]);
  }
  return shuffleWithRng(rng, templates);
}

function isFeatureCompatible(featList, cand) {
  if (featList.includes(cand)) return false;
  if (cand === "title_only" && (featList.includes("dept_title_one_line") || featList.includes("title_before_dept"))) {
    return false;
  }
  if ((cand === "dept_title_one_line" || cand === "title_before_dept") && featList.includes("title_only")) {
    return false;
  }
  return true;
}

function assignBucketFeatures(rng, lang, count) {
  const applicable = S53_APPLICABLE_FEATURES[lang];
  const minCount = 14;
  const featureSets = Array.from({ length: count }, () => []);

  if (lang === "ja") {
    const order = shuffleWithRng(rng, applicable);
    for (const feat of order) {
      let assigned = 0;
      const indices = shuffleWithRng(rng, Array.from({ length: count }, (_, i) => i));
      indices.sort((a, b) => featureSets[a].length - featureSets[b].length);
      for (const idx of indices) {
        if (assigned >= minCount) break;
        if (featureSets[idx].length >= 3) continue;
        if (!isFeatureCompatible(featureSets[idx], feat)) continue;
        featureSets[idx].push(feat);
        assigned++;
      }
      if (assigned < minCount) {
        throw new Error(`特征下限无法满足: m/${lang}/${feat}`);
      }
    }

    for (let i = 0; i < count; i++) {
      const targetLen = Math.max(featureSets[i].length, 1 + Math.floor(rng() * 3));
      const shuffledPool = shuffleWithRng(rng, applicable);
      for (const cand of shuffledPool) {
        if (featureSets[i].length >= targetLen) break;
        if (isFeatureCompatible(featureSets[i], cand)) {
          featureSets[i].push(cand);
        }
      }
      featureSets[i].sort();
    }

    return shuffleWithRng(rng, featureSets);
  }

  // en 约 90、zh-CN / zh-TW 各约 75 张一行式卡片，同时保证不含 title_before_dept 下限与其余特征 >= 14
  const oneLineTarget = lang === "en" ? 90 : 75;
  const deptFirstFloor = lang === "en" ? 80 : 65;

  const oneLineIndices = shuffleWithRng(rng, Array.from({ length: count }, (_, i) => i));
  for (let k = 0; k < oneLineTarget; k++) {
    featureSets[oneLineIndices[k]].push("dept_title_one_line");
  }

  const remainingFeats = shuffleWithRng(rng, applicable.filter(f => f !== "dept_title_one_line"));
  for (const feat of remainingFeats) {
    let assigned = 0;
    const indices = shuffleWithRng(rng, Array.from({ length: count }, (_, i) => i));
    indices.sort((a, b) => {
      if (feat === "title_before_dept") {
        const aOne = featureSets[a].includes("dept_title_one_line") ? 1 : 0;
        const bOne = featureSets[b].includes("dept_title_one_line") ? 1 : 0;
        if (aOne !== bOne) return aOne - bOne;
      }
      return featureSets[a].length - featureSets[b].length;
    });
    for (const idx of indices) {
      if (assigned >= minCount) break;
      if (featureSets[idx].length >= 3) continue;
      if (!isFeatureCompatible(featureSets[idx], feat)) continue;
      featureSets[idx].push(feat);
      assigned++;
    }
    if (assigned < minCount) {
      throw new Error(`特征下限无法满足: m/${lang}/${feat}`);
    }
  }

  let oneLineDeptFirstCount = featureSets.filter(
    fs => fs.includes("dept_title_one_line") && !fs.includes("title_before_dept")
  ).length;

  for (let i = 0; i < count; i++) {
    const targetLen = Math.max(featureSets[i].length, 1 + Math.floor(rng() * 3));
    const shuffledPool = shuffleWithRng(rng, applicable);
    for (const cand of shuffledPool) {
      if (featureSets[i].length >= targetLen) break;
      if (cand === "dept_title_one_line") continue;
      if (!isFeatureCompatible(featureSets[i], cand)) continue;
      if (cand === "title_before_dept" && featureSets[i].includes("dept_title_one_line")) {
        if (oneLineDeptFirstCount <= deptFirstFloor) continue;
        oneLineDeptFirstCount--;
      }
      featureSets[i].push(cand);
    }
    featureSets[i].sort();
  }

  return shuffleWithRng(rng, featureSets);
}

function buildSplitCases(setName, seed, usedPairs) {
  const rng = createRng(seed);
  const splitList = [];

  for (const lang of S53_LANGS) {
    const count = S53_SET_QUOTAS[setName];
    const templates = assignBucketTemplates(rng, lang, count);
    const featAssignments = assignBucketFeatures(rng, lang, count);
    const v = S53_VOCAB[lang];
    const enTitleCtx = lang === "en" ? createEnTitleContext(rng, v) : null;

    for (let i = 0; i < count; i++) {
      const template_id = templates[i];
      const features = featAssignments[i];
      const pal = S53_PALETTES[Math.floor(rng() * S53_PALETTES.length)];

      // 姓名与公司选择（确保与基础公司名组合全局唯一）
      let lnObj, fnObj, coObj, fullNameStr, lastName, firstName, middleInitial = "", emailUser = "";
      let coDisplay = "";
      let enNameStr = "";

      for (let attempt = 0; attempt < 200; attempt++) {
        lnObj = pickFrom(rng, v.lastNames);
        fnObj = pickFrom(rng, v.firstNames);
        coObj = pickFrom(rng, v.companies);

        if (lang === "en") {
          const fnBase = fnObj;
          const lnBase = lnObj;
          middleInitial = features.includes("name_middle_initial") ? pickFrom(rng, v.middleInitials) : "";
          const rawFirst = middleInitial ? `${fnBase} ${middleInitial}` : fnBase;
          const rawLast = lnBase;
          if (features.includes("name_all_caps")) {
            firstName = rawFirst.toUpperCase();
            lastName = rawLast.toUpperCase();
          } else {
            firstName = rawFirst;
            lastName = rawLast;
          }
          fullNameStr = `${firstName} ${lastName}`;
          emailUser = `${fnBase.toLowerCase()}.${lnBase.toLowerCase()}`;
        } else {
          lastName = lnObj.t;
          firstName = fnObj.t;
          fullNameStr = lang === "ja" ? `${lastName} ${firstName}` : `${lastName}${firstName}`;
          emailUser = `${fnObj.r}.${lnObj.r}`;
          if (lang === "ja") {
            enNameStr = `${fnObj.r.charAt(0).toUpperCase() + fnObj.r.slice(1)} ${lnObj.r.charAt(0).toUpperCase() + lnObj.r.slice(1)}`;
          } else {
            const enFn = pickFrom(rng, v.enFirstNames);
            const enLn = lnObj.r.charAt(0).toUpperCase() + lnObj.r.slice(1);
            enNameStr = `${enFn} ${enLn}`;
          }
        }

        const pairKey = `${lang}|${fullNameStr.toLowerCase()}|${coObj.base}`;
        if (!usedPairs.has(pairKey)) {
          usedPairs.add(pairKey);
          break;
        }
        if (attempt === 199) {
          throw new Error(`无法找到不重复的 (姓名, 公司) 组合: ${setName}/${lang}/${i}`);
        }
      }

      if (features.includes("company_no_suffix")) {
        coDisplay = coObj.base;
      } else if (coObj.prefixSuffix) {
        coDisplay = `${coObj.suffix}${coObj.base}`;
      } else {
        coDisplay = lang === "en" ? `${coObj.base} ${coObj.suffix}` : `${coObj.base}${coObj.suffix}`;
      }

      // 部门与职位
      let deptStr = "";
      let deptMeta = null;
      if (!features.includes("title_only")) {
        deptMeta = buildDepartment(rng, lang);
        deptStr = deptMeta.text;
      }

      const isOneLine = features.includes("dept_title_one_line");
      const isTitleBeforeDept = features.includes("title_before_dept");
      const deptClass = deptMeta ? deptMeta.deptClass : "none";

      const ti1 = buildSingleTitle(rng, lang, "", enTitleCtx);
      let ti2 = null;
      if (features.includes("multi_title")) {
        ti2 = buildSingleTitle(rng, lang, ti1.text, enTitleCtx);
      }
      const titleExpected = ti2 ? `${ti1.text}\n${ti2.text}` : ti1.text;
      const multiTitleInline = ti2 && (rng() < 0.45);
      const multiTitleSep = lang === "ja" || lang === "zh-CN" || lang === "zh-TW"
        ? pickFrom(rng, ["・", " / ", "、"])
        : pickFrom(rng, [" / ", " | ", ", "]);
      const deptTitleSep = pickDeptTitleSep(rng, lang, deptClass, isOneLine, isTitleBeforeDept);
      const deptSepKind = isOneLine ? DEPT_SEP_KIND_MAP[deptTitleSep] : "none";

      // 双语副行（ja, zh-CN, zh-TW）
      let bilingualCo = "";
      let bilingualTitle = "";
      let bilingualName = "";
      if (features.includes("zh_with_en_name")) {
        bilingualName = enNameStr;
      }
      if (features.includes("bilingual")) {
        const mode = Math.floor(rng() * 3);
        if (mode === 0) {
          bilingualCo = coObj.en;
        } else if (mode === 1) {
          bilingualTitle = pickFrom(rng, v.bilingualTitles);
        } else {
          bilingualCo = coObj.en;
          if (!bilingualName) bilingualName = enNameStr;
        }
      }

      // 口号（装饰文本，不进 expected）
      let sloganStr = "";
      if (rng() < 0.35) {
        sloganStr = pickFrom(rng, v.slogans);
      }

      // 地址
      const addrObj = pickFrom(rng, v.addresses);
      const isTwoLineAddr = features.includes("addr_two_lines");
      const addrLine1 = addrObj.line1;
      const addrLine2 = addrObj.line2;
      const addrExpected = `${addrLine1} ${addrLine2}`;

      // 电话 / 直通 / 手机 / 传真
      const labels = PHONE_LABELS[lang];
      const mainNum = formatPhone(rng, lang, addrObj.telPre);
      let directNum = "";
      let mobileNum = "";
      let faxNum = "";
      if (features.includes("multi_phone")) {
        const extras = shuffleWithRng(rng, ["direct", "mobile", "fax"]);
        const extraCount = 1 + Math.floor(rng() * 3); // 含 main 共 2-4 个号码
        for (let k = 0; k < extraCount; k++) {
          const kind = extras[k];
          if (kind === "direct") directNum = formatPhone(rng, lang, addrObj.telPre);
          else if (kind === "mobile") mobileNum = formatPhone(rng, lang, addrObj.mobPre);
          else if (kind === "fax") faxNum = formatPhone(rng, lang, addrObj.telPre);
        }
      }

      const mainLabel = pickFrom(rng, labels.main);
      const directLabel = directNum ? pickFrom(rng, labels.direct) : "";
      const mobileLabel = mobileNum ? pickFrom(rng, labels.mobile) : "";
      const faxLabel = faxNum ? pickFrom(rng, labels.fax) : "";

      // 邮箱与网址
      const emailStr = `${emailUser}@${coObj.domain}`;
      let webStr = "";
      let webLabel = "";
      if (features.includes("with_url")) {
        webStr = rng() < 0.5 ? `https://www.${coObj.domain}` : `www.${coObj.domain}`;
        webLabel = pickFrom(rng, URL_LABELS);
      }

      // 字体尺寸（确保 company_hero 严格满足 coFontSize > nameFontSize）
      const isHeroCo = features.includes("company_hero");
      const nameFontSize = isHeroCo ? 50 : 72;
      const coFontSize = isHeroCo ? 68 : 44;

      // 物理拍摄扰动参数（clean 约 20%，其余 80% 启用完整重度扰动）
      const isClean = rng() < 0.2;
      let distortion;
      if (isClean) {
        distortion = {
          type: "clean",
          jpeg_quality: Number((0.86 + rng() * 0.04).toFixed(2))
        };
      } else {
        const sign = rng() < 0.5 ? -1 : 1;
        const rotDeg = Number((sign * (1.5 + rng() * 2.5)).toFixed(2)); // ±1.5..4.0°
        const blurPx = Number((0.6 + rng() * 0.8).toFixed(2)); // 0.6..1.4px
        const noiseLevel = Number((0.04 + rng() * 0.05).toFixed(3));
        const bgTones = ["#d6d3cd", "#cbd5e1", "#d4c9b8", "#cbd0d6", "#e2ddd5"];
        const cornerPct = () => [
          Number(((rng() - 0.5) * 0.036).toFixed(4)), // <= ±1.8% (< 2%)
          Number(((rng() - 0.5) * 0.036).toFixed(4))
        ];
        distortion = {
          type: "photo",
          rotation_deg: rotDeg,
          blur_px: blurPx,
          noise_level: noiseLevel,
          shadow_type: rng() < 0.5 ? "radial" : "linear",
          perspective_pct: {
            tl: cornerPct(),
            tr: cornerPct(),
            br: cornerPct(),
            bl: cornerPct()
          },
          margin_px: Math.round(96 + rng() * 32), // 96..128px 留边
          bg_tone: pickFrom(rng, bgTones),
          jpeg_quality: Number((0.80 + rng() * 0.10).toFixed(2))
        };
      }

      const expected = {
        lastName,
        firstName,
        lastNameKana: "", // ja 不印假名行，全部置空
        firstNameKana: "",
        company: coDisplay,
        department: deptStr,
        title: titleExpected,
        phoneMain: mainNum,
        phoneDirect: directNum,
        phoneMobile: mobileNum,
        fax: faxNum,
        email: emailStr,
        website: webStr,
        address: addrExpected,
        extraNotes: ""
      };

      const render = {
        co: coDisplay,
        bilingualCo,
        slogan: sloganStr,
        dept: deptStr,
        titles: ti2 ? [ti1.text, ti2.text] : [ti1.text],
        multiTitleInline,
        multiTitleSep,
        deptTitleSep,
        bilingualTitle,
        name: fullNameStr,
        bilingualName,
        addrLine1,
        addrLine2,
        isTwoLineAddr,
        addrSingle: addrExpected,
        mainLine: `${mainLabel}${mainNum}`,
        directLine: directNum ? `${directLabel}${directNum}` : "",
        mobileLine: mobileNum ? `${mobileLabel}${mobileNum}` : "",
        faxLine: faxNum ? `${faxLabel}${faxNum}` : "",
        emailLine: `E-mail: ${emailStr}`,
        webLine: webStr ? `${webLabel}${webStr}` : "",
        nameFontSize,
        coFontSize,
        decorativeTexts: [sloganStr, bilingualCo, bilingualTitle, bilingualName].filter(Boolean)
      };

      splitList.push({
        set: setName,
        lang,
        template_id,
        features,
        palette: pal,
        distortion,
        origin: "s53m",
        expected,
        render,
        _meta: {
          deptMod: deptMeta ? deptMeta.mod : "",
          deptHead: deptMeta ? deptMeta.head : "",
          deptClass,
          deptSepKind,
          titleMods: ti2 ? [ti1.mod, ti2.mod] : [ti1.mod],
          titleHeads: ti2 ? [ti1.head, ti2.head] : [ti1.head],
          titleModClass: ti2 ? [ti1.modClass || "", ti2.modClass || ""] : [ti1.modClass || ""],
          titleLead: ti2 ? [ti1.lead || "", ti2.lead || ""] : [ti1.lead || ""],
          titleFunc: ti2 ? [ti1.func || "", ti2.func || ""] : [ti1.func || ""]
        }
      });
    }
  }
  return splitList;
}

function build600Cases() {
  const usedPairs = new Set();
  const mCases = buildSplitCases("m", S53_SEEDS.m, usedPairs);

  const shuffleRng = createRng(S53_SEEDS.shuffle);
  const shuffled = shuffleWithRng(shuffleRng, mCases);

  return shuffled.map((item, idx) => {
    const id = "s53m_" + String(idx + 1).padStart(4, "0");
    return {
      id,
      image_filename: `${id}.jpg`,
      ...item
    };
  });
}

// --- 渲染辅助（纯 Canvas 2D 接口，不依赖具体 canvas 库）---

function resolveFont(fontResolver, isBold) {
  if (typeof fontResolver === "function") return fontResolver(isBold);
  return isBold ? "bold sans-serif" : "sans-serif";
}

function setCanvasFont(ctx, fontSize, isBold, fontResolver) {
  const family = resolveFont(fontResolver, isBold);
  const weightPrefix = typeof fontResolver === "function" ? "" : (isBold ? "bold " : "");
  ctx.font = `${weightPrefix}${fontSize}px ${family}`;
}

function drawFittedText(ctx, text, x, y, maxWidth, fontSize, isBold, color, fontResolver, align = "left") {
  if (!text) return 0;
  let fs = Math.max(20, fontSize);
  setCanvasFont(ctx, fs, isBold, fontResolver);
  let w = ctx.measureText(text).width;
  while (w > maxWidth && fs > 20) {
    fs = Math.max(20, fs - 2);
    setCanvasFont(ctx, fs, isBold, fontResolver);
    w = ctx.measureText(text).width;
  }
  ctx.fillStyle = color;
  ctx.textAlign = align;
  ctx.fillText(text, x, y);
  ctx.textAlign = "left";
  return fs;
}

function drawVerticalColumn(ctx, text, x, startY, maxH, fontSize, isBold, color, fontResolver) {
  if (!text) return;
  const chars = Array.from(text);
  let fs = fontSize;
  let step = fs * 1.15;
  while (chars.length * step > maxH && fs > 18) {
    fs -= 2;
    step = fs * 1.15;
  }
  const family = resolveFont(fontResolver, isBold);
  const weightPrefix = typeof fontResolver === "function" ? "" : (isBold ? "bold " : "");
  ctx.font = `${weightPrefix}${fs}px ${family}`;
  ctx.fillStyle = color;
  ctx.textAlign = "center";
  let y = startY;
  for (const ch of chars) {
    if (ch === " " || ch === "\u3000") {
      y += fs * 0.65;
      continue;
    }
    if (ch === "ー" || ch === "―" || ch === "－") {
      ctx.save();
      ctx.translate(x, y - fs * 0.32);
      ctx.rotate(Math.PI / 2);
      ctx.fillText(ch, 0, fs * 0.32);
      ctx.restore();
    } else {
      ctx.fillText(ch, x, y);
    }
    y += step;
  }
  ctx.textAlign = "left";
}

function buildRoleLines(card) {
  const r = card.render;
  const feats = card.features;
  const lines = [];
  const titleText = r.titles.length > 1 && r.multiTitleInline
    ? r.titles.join(r.multiTitleSep)
    : null;

  if (feats.includes("title_only")) {
    if (titleText) {
      lines.push({ text: titleText, bold: true, role: "title" });
    } else {
      for (const t of r.titles) lines.push({ text: t, bold: true, role: "title" });
    }
  } else if (feats.includes("dept_title_one_line")) {
    const tStr = r.titles.join(r.multiTitleSep);
    const combined = feats.includes("title_before_dept")
      ? `${tStr}${r.deptTitleSep}${r.dept}`
      : `${r.dept}${r.deptTitleSep}${tStr}`;
    lines.push({ text: combined, bold: false, role: "dept_title" });
  } else if (feats.includes("title_before_dept")) {
    if (titleText) lines.push({ text: titleText, bold: true, role: "title" });
    else for (const t of r.titles) lines.push({ text: t, bold: true, role: "title" });
    if (r.dept) lines.push({ text: r.dept, bold: false, role: "dept" });
  } else {
    if (r.dept) lines.push({ text: r.dept, bold: false, role: "dept" });
    if (titleText) lines.push({ text: titleText, bold: true, role: "title" });
    else for (const t of r.titles) lines.push({ text: t, bold: true, role: "title" });
  }

  if (r.bilingualTitle) {
    lines.push({ text: r.bilingualTitle, bold: false, role: "bilingual_title" });
  }
  return lines;
}

function resolveContactGroups(ctx, card, fontResolver, maxW) {
  const r = card.render;
  const left = [r.mainLine, r.directLine, r.mobileLine, r.faxLine].filter(Boolean);
  const right = [r.emailLine, r.webLine].filter(Boolean);
  if (r.isTwoLineAddr) {
    if (r.addrLine1) right.push(r.addrLine1);
    if (r.addrLine2) right.push(r.addrLine2);
  } else if (r.addrSingle) {
    setCanvasFont(ctx, 20, false, fontResolver);
    if (ctx.measureText(r.addrSingle).width > maxW && r.addrLine1 && r.addrLine2) {
      right.push(r.addrLine1, r.addrLine2);
    } else {
      right.push(r.addrSingle);
    }
  }
  return { left, right };
}

function drawContactBlockTwoCol(ctx, card, pal, fontResolver, leftX, rightX, startY, maxH, colW) {
  const { left, right } = resolveContactGroups(ctx, card, fontResolver, colW);
  const maxRows = Math.max(left.length, right.length, 1);
  const step = Math.min(38, Math.floor(maxH / maxRows));
  const fs = Math.min(24, Math.max(20, step - 10));
  for (let i = 0; i < left.length; i++) {
    drawFittedText(ctx, left[i], leftX, startY + i * step, colW, fs, false, pal.secondary, fontResolver, "left");
  }
  for (let i = 0; i < right.length; i++) {
    drawFittedText(ctx, right[i], rightX, startY + i * step, colW, fs, false, pal.secondary, fontResolver, "left");
  }
}

function drawContactBlockSingleCol(ctx, card, pal, fontResolver, x, startY, maxH, maxW, align = "left") {
  const { left, right } = resolveContactGroups(ctx, card, fontResolver, maxW);
  const all = [...left, ...right];
  const step = Math.min(38, Math.floor(maxH / Math.max(all.length, 1)));
  const fs = Math.min(25, Math.max(20, step - 10));
  for (let i = 0; i < all.length; i++) {
    drawFittedText(ctx, all[i], x, startY + i * step, maxW, fs, false, pal.secondary, fontResolver, align);
  }
}

function drawIdentityBlock(ctx, card, pal, fontResolver, x, startY, maxW, align = "left") {
  const r = card.render;
  const roleLines = buildRoleLines(card);
  let y = startY;
  const isHeroCo = card.features.includes("company_hero");
  const nameFs = r.nameFontSize;
  const roleFs = isHeroCo ? 26 : 28;
  const roleStep = 36;

  for (const rl of roleLines) {
    drawFittedText(ctx, rl.text, x, y, maxW, rl.role === "bilingual_title" ? 22 : roleFs, rl.bold, pal.secondary, fontResolver, align);
    y += roleStep;
  }
  y += 14 + Math.round(nameFs * 0.85);
  drawFittedText(ctx, r.name, x, y, maxW, nameFs, true, pal.primary, fontResolver, align);
  if (r.bilingualName) {
    y += 44;
    drawFittedText(ctx, r.bilingualName, x, y, maxW, 25, false, pal.secondary, fontResolver, align);
  }
  return y;
}

const S53_TEMPLATES = {
  S53_T1_LEFT_BAR(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(88, 74, 10, 120);

    drawFittedText(ctx, r.co, 124, 134, w - 220, r.coFontSize, true, pal.primary, fontResolver);
    let topY = 178;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 124, topY, w - 220, 24, false, pal.secondary, fontResolver);
      topY += 34;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 124, topY, w - 220, 22, false, pal.accent, fontResolver);
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, 124, 285, w - 220, "left");
    ctx.fillStyle = "#cbd5e1";
    ctx.fillRect(124, 580, w - 248, 2);
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 124, 780, 635, 230, 620);
  },

  S53_T2_TOP_BAND(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    const bandH = 228;
    ctx.fillStyle = pal.brandBg;
    ctx.fillRect(0, 0, w, bandH);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(0, bandH - 6, w, 6);
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, bandH, w, h - bandH);

    const bandTextColor = pal.brandText || pal.primary;
    drawFittedText(ctx, r.co, 110, 115, w - 220, r.coFontSize, true, bandTextColor, fontResolver);
    let subY = 165;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 110, subY, w - 220, 24, false, bandTextColor, fontResolver);
      subY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 110, subY, w - 220, 22, false, pal.accent, fontResolver);
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, 110, 315, w - 220, "left");
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 110, 770, 625, 240, 630);
  },

  S53_T3_CENTER_CLEAN(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(0, 0, w, 14);

    drawFittedText(ctx, r.co, w / 2, 115, w - 200, r.coFontSize, true, pal.primary, fontResolver, "center");
    let topY = 158;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, w / 2, topY, w - 220, 23, false, pal.secondary, fontResolver, "center");
      topY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, w / 2, topY, w - 220, 22, false, pal.accent, fontResolver, "center");
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, w / 2, 260, w - 220, "center");
    ctx.fillStyle = "#e2e8f0";
    ctx.fillRect(180, 565, w - 360, 2);
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 130, 780, 620, 245, 620);
  },

  S53_T4_RIGHT_ACCENT(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(w - 28, 0, 28, h);

    const rx = w - 105;
    drawFittedText(ctx, r.co, rx, 120, w - 220, r.coFontSize, true, pal.primary, fontResolver, "right");
    let topY = 165;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, rx, topY, w - 220, 23, false, pal.secondary, fontResolver, "right");
      topY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, rx, topY, w - 220, 22, false, pal.accent, fontResolver, "right");
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, rx, 265, w - 220, "right");
    drawContactBlockSingleCol(ctx, card, pal, fontResolver, rx, 580, 285, w - 220, "right");
  },

  S53_T5_SPLIT_PANEL(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    const colW = 520;
    ctx.fillStyle = pal.brandBg;
    ctx.fillRect(0, 0, colW, h);
    ctx.fillStyle = pal.bg;
    ctx.fillRect(colW, 0, w - colW, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(colW - 8, 0, 8, h);

    const bandTextColor = pal.brandText || pal.primary;
    drawFittedText(ctx, r.co, 64, 170, colW - 110, Math.min(r.coFontSize, 52), true, bandTextColor, fontResolver);
    let sideY = 225;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 64, sideY, colW - 110, 22, false, bandTextColor, fontResolver);
      sideY += 38;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 64, sideY, colW - 110, 21, false, pal.accent, fontResolver);
    }

    const rx = colW + 76;
    const rightW = w - rx - 76;
    drawIdentityBlock(ctx, card, pal, fontResolver, rx, 155, rightW, "left");
    drawContactBlockSingleCol(ctx, card, pal, fontResolver, rx, 495, 360, rightW, "left");
  },

  S53_T6_HERO_HEADER(ctx, w, h, card, pal, fontResolver) {
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);

    if (card.features.includes("company_hero")) {
      // company_hero：公司大号标题置顶
      drawFittedText(ctx, r.co, 110, 140, w - 220, r.coFontSize, true, pal.primary, fontResolver);
      let y = 185;
      if (r.bilingualCo) {
        drawFittedText(ctx, r.bilingualCo, 110, y, w - 220, 24, false, pal.secondary, fontResolver);
        y += 32;
      }
      if (r.slogan) {
        drawFittedText(ctx, r.slogan, 110, y, w - 220, 22, false, pal.accent, fontResolver);
      }
      ctx.fillStyle = pal.accent;
      ctx.fillRect(110, 245, w - 220, 4);
      drawIdentityBlock(ctx, card, pal, fontResolver, 110, 310, w - 220, "left");
      drawContactBlockTwoCol(ctx, card, pal, fontResolver, 110, 770, 610, 245, 630);
    } else {
      // 标准顶部姓名大标题
      drawFittedText(ctx, r.name, 110, 155, w - 220, r.nameFontSize, true, pal.primary, fontResolver);
      let y = 205;
      if (r.bilingualName) {
        drawFittedText(ctx, r.bilingualName, 110, y, w - 220, 26, false, pal.secondary, fontResolver);
        y += 38;
      }
      const roleLines = buildRoleLines(card);
      for (const rl of roleLines) {
        drawFittedText(ctx, rl.text, 110, y, w - 220, 28, rl.bold, pal.accent, fontResolver);
        y += 36;
      }
      ctx.fillStyle = "#cbd5e1";
      ctx.fillRect(110, 390, w - 220, 3);
      drawFittedText(ctx, r.co, 110, 465, w - 220, r.coFontSize, true, pal.primary, fontResolver);
      let cy = 505;
      if (r.bilingualCo) {
        drawFittedText(ctx, r.bilingualCo, 110, cy, w - 220, 22, false, pal.secondary, fontResolver);
        cy += 30;
      }
      if (r.slogan) {
        drawFittedText(ctx, r.slogan, 110, cy, w - 220, 21, false, pal.secondary, fontResolver);
      }
      drawContactBlockTwoCol(ctx, card, pal, fontResolver, 110, 770, 605, 250, 630);
    }
  },

  S53_T7_UNSEEN_CORNER(ctx, w, h, card, pal, fontResolver) {
    // 双角斜切几何装饰 + 内框 + 底栏（s53m 中全库照常参与轮转）
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);

    ctx.fillStyle = pal.accent;
    ctx.beginPath();
    ctx.moveTo(0, 0);
    ctx.lineTo(240, 0);
    ctx.lineTo(0, 180);
    ctx.closePath();
    ctx.fill();

    ctx.fillStyle = pal.brandBg;
    ctx.beginPath();
    ctx.moveTo(w, h);
    ctx.lineTo(w - 320, h);
    ctx.lineTo(w, h - 220);
    ctx.closePath();
    ctx.fill();

    ctx.strokeStyle = "#cbd5e1";
    ctx.lineWidth = 3;
    ctx.strokeRect(48, 48, w - 96, h - 96);

    drawFittedText(ctx, r.co, 160, 130, w - 280, r.coFontSize, true, pal.primary, fontResolver);
    let topY = 172;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 160, topY, w - 280, 23, false, pal.secondary, fontResolver);
      topY += 32;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 160, topY, w - 280, 21, false, pal.accent, fontResolver);
    }

    drawIdentityBlock(ctx, card, pal, fontResolver, 160, 275, w - 300, "left");
    drawContactBlockTwoCol(ctx, card, pal, fontResolver, 160, 780, 580, 240, 580);
  },

  S53_T8_JA_VERTICAL(ctx, w, h, card, pal, fontResolver) {
    // 日文竖排模板 (914 x 1600)
    const r = card.render;
    ctx.fillStyle = pal.bg;
    ctx.fillRect(0, 0, w, h);
    ctx.fillStyle = pal.accent;
    ctx.fillRect(0, 0, w, 16);

    const maxVertH = 770;
    const isHeroCo = card.features.includes("company_hero");
    drawVerticalColumn(ctx, r.co, w - 125, 110, maxVertH, isHeroCo ? 52 : 42, true, pal.primary, fontResolver);

    let colX = w - 225;
    const feats = card.features;
    if (feats.includes("dept_title_one_line")) {
      const tStr = r.titles.join(r.multiTitleSep);
      const combined = feats.includes("title_before_dept")
        ? `${tStr}${r.deptTitleSep}${r.dept}`
        : `${r.dept}${r.deptTitleSep}${tStr}`;
      drawVerticalColumn(ctx, combined, colX, 150, maxVertH - 40, 28, false, pal.secondary, fontResolver);
      colX -= 80;
    } else if (feats.includes("title_before_dept")) {
      for (const t of r.titles) {
        drawVerticalColumn(ctx, t, colX, 150, maxVertH - 40, 28, true, pal.accent, fontResolver);
        colX -= 65;
      }
      if (r.dept) {
        drawVerticalColumn(ctx, r.dept, colX, 150, maxVertH - 40, 26, false, pal.secondary, fontResolver);
        colX -= 70;
      }
    } else {
      if (r.dept) {
        drawVerticalColumn(ctx, r.dept, colX, 150, maxVertH - 40, 26, false, pal.secondary, fontResolver);
        colX -= 70;
      }
      for (const t of r.titles) {
        drawVerticalColumn(ctx, t, colX, 150, maxVertH - 40, 28, true, pal.accent, fontResolver);
        colX -= 65;
      }
    }

    const nameX = Math.min(colX - 45, w - 470);
    drawVerticalColumn(ctx, r.name, nameX, 170, maxVertH - 60, isHeroCo ? 46 : 74, true, pal.primary, fontResolver);

    // 英文副行与口号横向放在中段，保证英文字母易读
    let midY = 935;
    if (r.bilingualCo) {
      drawFittedText(ctx, r.bilingualCo, 80, midY, w - 160, 24, false, pal.secondary, fontResolver);
      midY += 36;
    }
    if (r.bilingualTitle) {
      drawFittedText(ctx, r.bilingualTitle, 80, midY, w - 160, 24, false, pal.secondary, fontResolver);
      midY += 36;
    }
    if (r.bilingualName) {
      drawFittedText(ctx, r.bilingualName, 80, midY, w - 160, 24, false, pal.secondary, fontResolver);
      midY += 36;
    }
    if (r.slogan) {
      drawFittedText(ctx, r.slogan, 80, midY, w - 160, 22, false, pal.accent, fontResolver);
      midY += 36;
    }

    ctx.fillStyle = "#cbd5e1";
    ctx.fillRect(80, Math.max(midY + 6, 1020), w - 160, 2);
    const contactStartY = Math.max(midY + 48, 1065);
    drawContactBlockSingleCol(ctx, card, pal, fontResolver, 80, contactStartY, h - contactStartY - 50, w - 160, "left");
  }
};

function renderCardContent(ctx, w, h, card, fontResolver) {
  const fn = S53_TEMPLATES[card.template_id];
  if (!fn) {
    throw new Error(`未知模板: ${card.template_id}`);
  }
  fn(ctx, w, h, card, card.palette, fontResolver);
}

function getCardDimensions(templateId) {
  if (templateId === S53_JA_VERTICAL_TEMPLATE) {
    return { w: 914, h: 1600 };
  }
  return { w: 1600, h: 914 };
}

function formatForGroundTruth(card) {
  return {
    id: card.id,
    set: card.set,
    features: card.features,
    image_filename: card.image_filename,
    lang: card.lang,
    template_id: card.template_id,
    distortion: card.distortion,
    origin: card.origin,
    expected: card.expected
  };
}

function formatForManifest(card) {
  return {
    id: card.id,
    lang: card.lang,
    set: card.set,
    template_id: card.template_id,
    features: card.features
  };
}

function computeSplitSummary(cards) {
  const bySet = {};
  const byLangSet = {};
  const byLangTemplate = {};
  const byLangFeature = {};
  for (const c of cards) {
    bySet[c.set] = (bySet[c.set] || 0) + 1;
    byLangSet[c.lang] = byLangSet[c.lang] || { m: 0 };
    byLangSet[c.lang][c.set]++;

    byLangTemplate[c.lang] = byLangTemplate[c.lang] || {};
    byLangTemplate[c.lang][c.template_id] = (byLangTemplate[c.lang][c.template_id] || 0) + 1;

    byLangFeature[c.lang] = byLangFeature[c.lang] || {};
    for (const f of c.features) {
      byLangFeature[c.lang][f] = byLangFeature[c.lang][f] || { m: 0, total: 0 };
      byLangFeature[c.lang][f][c.set]++;
      byLangFeature[c.lang][f].total++;
    }
  }
  return {
    seeds: S53_SEEDS,
    total: cards.length,
    bySet,
    byLangSet,
    byLangTemplate,
    byLangFeature
  };
}

const exported53 = {
  S53_SEEDS,
  S53_LANGS,
  S53_SETS,
  S53_SET_QUOTAS,
  S53_SEEN_TEMPLATES_COMMON,
  S53_UNSEEN_TEMPLATE,
  S53_JA_VERTICAL_TEMPLATE,
  S53_ALL_TEMPLATES,
  S53_ALL_FEATURES,
  S53_APPLICABLE_FEATURES,
  S53_ALLOWED_PHONE_PREFIXES,
  S53_PALETTES,
  S53_VOCAB,
  S53_TEMPLATES,
  createRng,
  build600Cases,
  renderCardContent,
  getCardDimensions,
  formatForGroundTruth,
  formatForManifest,
  computeSplitSummary
};

if (typeof module !== "undefined" && module.exports) {
  module.exports = exported53;
}
if (typeof window !== "undefined") {
  Object.assign(window, exported53);
}
