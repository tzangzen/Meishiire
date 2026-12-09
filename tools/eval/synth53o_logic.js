// P53o 合成名片生成器纯逻辑模块（不依赖 canvas，可在 Node require 或 vm 沙盒运行）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53o.js tools/eval/output/s53o
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53o.js tools/eval/output/s53o

const S53_SEEDS = {
  o: 5391,
  shuffle: 5392
};

const S53_LANGS = ["ja", "en", "zh-CN", "zh-TW"];
const S53_SETS = ["o"];
const S53_SET_QUOTAS = { o: 150 }; // 每语言 150，合计 600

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
  "name_title_one_line",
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
    "name_title_one_line",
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
    "name_title_one_line",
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
const S53_VOCAB = /*P62_VOCAB_BEGIN*/ {
  "ja": {
    "lastNames": [
      {
        "t": "大熊",
        "r": "okuma"
      },
      {
        "t": "大倉",
        "r": "okura"
      },
      {
        "t": "大河内",
        "r": "okouchi"
      },
      {
        "t": "大関",
        "r": "ozeki"
      },
      {
        "t": "大谷",
        "r": "otani"
      },
      {
        "t": "大槻",
        "r": "otsuki"
      },
      {
        "t": "大坪",
        "r": "otsubo"
      },
      {
        "t": "大沼",
        "r": "onuma"
      },
      {
        "t": "大畑",
        "r": "ohata"
      },
      {
        "t": "大原",
        "r": "ohara"
      },
      {
        "t": "大平",
        "r": "ohira"
      },
      {
        "t": "大前",
        "r": "omae"
      },
      {
        "t": "大町",
        "r": "omachi"
      },
      {
        "t": "大山",
        "r": "oyama"
      },
      {
        "t": "岡村",
        "r": "okamura"
      },
      {
        "t": "岡山",
        "r": "okayama"
      },
      {
        "t": "沖田",
        "r": "okita"
      },
      {
        "t": "荻野",
        "r": "ogino"
      },
      {
        "t": "奥山",
        "r": "okuyama"
      },
      {
        "t": "小栗",
        "r": "oguri"
      },
      {
        "t": "押切",
        "r": "oshikiri"
      },
      {
        "t": "小田",
        "r": "oda"
      },
      {
        "t": "織田",
        "r": "oda"
      },
      {
        "t": "小原",
        "r": "ohara"
      },
      {
        "t": "尾上",
        "r": "onoue"
      },
      {
        "t": "小畑",
        "r": "obata"
      },
      {
        "t": "恩田",
        "r": "onda"
      },
      {
        "t": "甲斐",
        "r": "kai"
      },
      {
        "t": "海部",
        "r": "kaifu"
      },
      {
        "t": "各務",
        "r": "kagami"
      },
      {
        "t": "垣内",
        "r": "kakiuchi"
      },
      {
        "t": "柿本",
        "r": "kakimoto"
      }
    ],
    "firstNames": [
      {
        "t": "信彦",
        "r": "nobuhiko"
      },
      {
        "t": "真理子",
        "r": "mariko"
      },
      {
        "t": "進一",
        "r": "shinichi"
      },
      {
        "t": "清一",
        "r": "seiichi"
      },
      {
        "t": "誠司",
        "r": "seiji"
      },
      {
        "t": "千秋",
        "r": "chiaki"
      },
      {
        "t": "大介",
        "r": "daisuke"
      },
      {
        "t": "泰明",
        "r": "yasuaki"
      },
      {
        "t": "泰弘",
        "r": "yasuhiro"
      },
      {
        "t": "隆司",
        "r": "takashi"
      },
      {
        "t": "隆之",
        "r": "takayuki"
      },
      {
        "t": "卓也",
        "r": "takuya"
      },
      {
        "t": "拓真",
        "r": "takuma"
      },
      {
        "t": "忠彦",
        "r": "tadahiko"
      },
      {
        "t": "知子",
        "r": "tomoko"
      },
      {
        "t": "知宏",
        "r": "tomohiro"
      },
      {
        "t": "千佳",
        "r": "chika"
      },
      {
        "t": "千夏",
        "r": "chinatsu"
      },
      {
        "t": "鉄平",
        "r": "teppei"
      },
      {
        "t": "哲郎",
        "r": "tetsuro"
      },
      {
        "t": "典明",
        "r": "noriaki"
      },
      {
        "t": "敏夫",
        "r": "toshio"
      },
      {
        "t": "敏彦",
        "r": "toshihiko"
      },
      {
        "t": "直人",
        "r": "naoto"
      },
      {
        "t": "直子",
        "r": "naoko"
      },
      {
        "t": "奈々",
        "r": "nana"
      },
      {
        "t": "夏美",
        "r": "natsumi"
      },
      {
        "t": "伸行",
        "r": "nobuyuki"
      },
      {
        "t": "法子",
        "r": "noriko"
      },
      {
        "t": "博史",
        "r": "hiroshi"
      },
      {
        "t": "裕之",
        "r": "hiroyuki"
      },
      {
        "t": "裕美",
        "r": "hiromi"
      }
    ],
    "companies": [
      {
        "base": "御茶ノ水医療機器",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Ochanomizu Medical Devices Corp.",
        "domain": "ochanomizu-med.co.jp"
      },
      {
        "base": "大手町情報処理",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Otemachi Data Processing Inc.",
        "domain": "otemachi-dp.jp"
      },
      {
        "base": "新橋産業機械",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Shimbashi Industrial Machinery Ltd.",
        "domain": "shimbashi-im.co.jp"
      },
      {
        "base": "恵比寿映像制作",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Ebisu Motion Pictures Co., Ltd.",
        "domain": "ebisu-mp.jp"
      },
      {
        "base": "目黒川繊維商事",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Megurogawa Textile Trading Inc.",
        "domain": "meguro-tex.co.jp"
      },
      {
        "base": "代官山建築設計",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Daikanyama Architectural Studio Ltd.",
        "domain": "daikanyama-arch.jp"
      },
      {
        "base": "赤坂通信機材",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Akasaka Telecom Gear Corp.",
        "domain": "akasaka-tg.co.jp"
      },
      {
        "base": "麻布十番製菓",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Azabu Confectionery Co., Ltd.",
        "domain": "azabu-conf.jp"
      },
      {
        "base": "市ヶ谷地図情報",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Ichigaya Cartography Systems Inc.",
        "domain": "ichigaya-map.co.jp"
      },
      {
        "base": "四谷教育出版",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Yotsuya Educational Press Ltd.",
        "domain": "yotsuya-edu.jp"
      },
      {
        "base": "飯田橋化学薬品",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Iidabashi Chemical Supply Corp.",
        "domain": "iidabashi-chem.co.jp"
      },
      {
        "base": "水道橋金属加工",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Suidobashi Metal Works Inc.",
        "domain": "suidobashi-mw.jp"
      },
      {
        "base": "御徒町宝飾工芸",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Okachimachi Jewelry Craft Ltd.",
        "domain": "okachi-craft.co.jp"
      },
      {
        "base": "秋葉原半導体商事",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Akihabara Semiconductor Trading Co.",
        "domain": "akiba-semi.jp"
      },
      {
        "base": "上野文具製作",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Ueno Stationery Mfg. Inc.",
        "domain": "ueno-stat.co.jp"
      },
      {
        "base": "浅草皮革製品",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Asakusa Leather Goods Ltd.",
        "domain": "asakusa-lg.jp"
      },
      {
        "base": "錦糸町包装資材",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kinshicho Packaging Supply Corp.",
        "domain": "kinshicho-pkg.co.jp"
      },
      {
        "base": "亀戸計装制御",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Kameido Instrumentation Inc.",
        "domain": "kameido-inst.jp"
      },
      {
        "base": "大崎電力制御",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Osaki Power Controls Ltd.",
        "domain": "osaki-pc.co.jp"
      },
      {
        "base": "五反田電子部品",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Gotanda Electronic Parts Co.",
        "domain": "gotanda-ep.jp"
      },
      {
        "base": "蒲田鋳造工業",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kamata Foundry Industries Inc.",
        "domain": "kamata-foundry.co.jp"
      },
      {
        "base": "大森航空部品",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Omori Aero Components Ltd.",
        "domain": "omori-aero.jp"
      }
    ],
    "deptModifiers": [
      "工程管理",
      "製品検査",
      "原価分析",
      "貿易実務",
      "通関業務",
      "法規対応",
      "知財調査",
      "契約審査",
      "販路開拓",
      "情報保全",
      "基盤運用",
      "通信網"
    ],
    "deptHeads": [
      "検査課",
      "保全部",
      "整備部",
      "調達部",
      "購買部",
      "物流部",
      "運輸部"
    ],
    "titleModifiers": [
      "整備",
      "購買",
      "運行",
      "地域",
      "解析",
      "試験",
      "検査",
      "監査"
    ],
    "titleHeads": [
      "事務員",
      "一般職",
      "総合職",
      "技術職",
      "管理職",
      "担当官",
      "調査官",
      "検査官",
      "監理官"
    ],
    "bilingualTitles": [
      "Export Customs Specialist",
      "Materials Testing Analyst",
      "Thermal Systems Engineer",
      "Grid Operations Planner",
      "Acoustic Design Advisor",
      "Packaging Standards Lead",
      "Warehouse Flow Coordinator",
      "Vendor Audit Specialist",
      "Inventory Control Analyst",
      "Environmental Compliance Lead"
    ],
    "slogans": [
      "安全第一の姿勢で、インフラを支える",
      "一ミクロンの誤差も許さない職人魂",
      "伝統の技と先端工学の融合",
      "暮らしの基盤を、見えないところから守る",
      "迅速な対応と、揺るぎない技術力",
      "次世代へつなぐ、持続可能な産業づくり"
    ],
    "addresses": [
      {
        "line1": "〒540-6001 大阪府大阪市中央区城見1-2-27",
        "line2": "クリスタルタワー 17F",
        "telPre": "06-",
        "mobPre": "090-"
      },
      {
        "line1": "〒450-6001 愛知県名古屋市中村区名駅1-1-4",
        "line2": "JRセントラルタワーズ 26F",
        "telPre": "052-",
        "mobPre": "080-"
      },
      {
        "line1": "〒450-6301 愛知県名古屋市中村区名駅1-1-1",
        "line2": "JPタワー名古屋 19F",
        "telPre": "052-",
        "mobPre": "070-"
      },
      {
        "line1": "〒450-0002 愛知県名古屋市中村区名駅4-7-1",
        "line2": "ミッドランドスクエア 21F",
        "telPre": "052-",
        "mobPre": "090-"
      },
      {
        "line1": "〒460-0003 愛知県名古屋市中区錦2-4-15",
        "line2": "ORE錦二丁目ビル 8F",
        "telPre": "052-",
        "mobPre": "070-"
      },
      {
        "line1": "〒460-0022 愛知県名古屋市中区金山1-17-1",
        "line2": "アスナル金山オフィス 5F",
        "telPre": "052-",
        "mobPre": "080-"
      },
      {
        "line1": "〒453-6101 愛知県名古屋市中村区平池町4-60-12",
        "line2": "グローバルゲート 14F",
        "telPre": "052-",
        "mobPre": "070-"
      },
      {
        "line1": "〒460-0002 愛知県名古屋市中区丸の内2-18-25",
        "line2": "丸の内KTビル 7F",
        "telPre": "052-",
        "mobPre": "090-"
      },
      {
        "line1": "〒464-0850 愛知県名古屋市千種区今池5-1-5",
        "line2": "名古屋センタープラザ 6F",
        "telPre": "052-",
        "mobPre": "080-"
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
        "Carrot",
        "Carton",
        "Cascade",
        "Cashew",
        "Castle",
        "Celery",
        "Chapel",
        "Chimney",
        "Cinnamon",
        "Citron",
        "Clover",
        "Cobble",
        "Coconut",
        "Coffee",
        "Comet",
        "Compass",
        "Condor",
        "Conifer",
        "Coral",
        "Corner"
      ],
      "func": [
        "Water",
        "Waste",
        "Clean",
        "Urban",
        "Rural",
        "Civic",
        "Naval",
        "Space",
        "Earth",
        "Metal",
        "Broad",
        "Radio",
        "Robot",
        "Drone",
        "Motor",
        "Drive",
        "Brake",
        "Wheel",
        "Train",
        "Plane",
        "Sourcing",
        "Staffing",
        "Packing",
        "Shipping"
      ],
      "level": [
        "Macro",
        "Mega",
        "Hyper",
        "Super",
        "Proto",
        "Alpha",
        "Beta",
        "Gamma",
        "Delta",
        "Omega",
        "Peak",
        "Base"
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
      "York",
      "Ziegler",
      "Cartwright",
      "Drummond",
      "Finley",
      "Granger",
      "Holbrook",
      "Ives",
      "Jorgensen",
      "Kavanagh",
      "Livingston",
      "Montague",
      "Peabody",
      "Rutherford",
      "Sinclair",
      "Treadwell",
      "Umstead",
      "Vickers",
      "Westbrook",
      "Blackwood",
      "Edgerton",
      "Gillespie",
      "Hawthorne",
      "Iverson",
      "Jagger",
      "Lombard",
      "Nicholson",
      "Oliphant",
      "Pickering",
      "Quaid",
      "Renshaw",
      "Stanhope"
    ],
    "firstNames": [
      "Brenna",
      "Jillian",
      "Kurt",
      "Leona",
      "Matthias",
      "Nadine",
      "Roland",
      "Simone",
      "Terence",
      "Colette",
      "Eliza",
      "Kristen",
      "Monica",
      "Olga",
      "Tamara",
      "Whitney",
      "Heidi",
      "Ingrid",
      "Martha",
      "Pamela",
      "Virginia",
      "Yvaine",
      "Beatrix",
      "Conrad",
      "Ephraim",
      "Frida",
      "Gustav",
      "Helga",
      "Ivor",
      "Johanna",
      "Kaspar",
      "Linnea"
    ],
    "middleInitials": [
      "N.J.",
      "P.L.",
      "R.N.",
      "S.P.",
      "T.R.",
      "W.V.",
      "C.T.",
      "D.W.",
      "E.B.",
      "F.C.",
      "G.D.",
      "H.F.",
      "J.G."
    ],
    "companies": [
      {
        "base": "Highland Boilers",
        "suffix": "Corp.",
        "domain": "highlandboilers.com"
      },
      {
        "base": "Crestview Acoustics",
        "suffix": "Inc.",
        "domain": "crestviewacoustics.com"
      },
      {
        "base": "Foxhollow Apiaries",
        "suffix": "LLC",
        "domain": "foxhollowapiaries.com"
      },
      {
        "base": "Millbrook Fasteners",
        "suffix": "Inc.",
        "domain": "millbrookfast.com"
      },
      {
        "base": "Seabrook Marine",
        "suffix": "Co.",
        "domain": "seabrookmarine.com"
      },
      {
        "base": "Hawthorn Printing",
        "suffix": "LLC",
        "domain": "hawthornprint.com"
      },
      {
        "base": "Meadowlark Dairy",
        "suffix": "Co.",
        "domain": "meadowlarkdairy.com"
      },
      {
        "base": "Granitebay Quarries",
        "suffix": "Corp.",
        "domain": "granitebayquarry.com"
      },
      {
        "base": "Alderwood Cabinetry",
        "suffix": "LLC",
        "domain": "alderwoodcab.com"
      },
      {
        "base": "Cedarpoint Logistics",
        "suffix": "Inc.",
        "domain": "cedarpointlogi.com"
      },
      {
        "base": "Willowbrook Paper",
        "suffix": "Co.",
        "domain": "willowbrookpaper.com"
      },
      {
        "base": "Sandstone Paving",
        "suffix": "LLC",
        "domain": "sandstonepaving.com"
      },
      {
        "base": "Lockwood Gaskets",
        "suffix": "Inc.",
        "domain": "lockwoodgaskets.com"
      },
      {
        "base": "Fairview Coldchain",
        "suffix": "Corp.",
        "domain": "fairviewcold.com"
      },
      {
        "base": "Deepwater Salvage",
        "suffix": "LLC",
        "domain": "deepwatersalvage.com"
      },
      {
        "base": "Thornhill Saddlery",
        "suffix": "Co.",
        "domain": "thornhillsaddle.com"
      },
      {
        "base": "Blueridge Glassworks",
        "suffix": "Inc.",
        "domain": "blueridgeglass.com"
      },
      {
        "base": "Lakeshore Turbines",
        "suffix": "Corp.",
        "domain": "lakeshoreturbine.com"
      },
      {
        "base": "Westfield Silos",
        "suffix": "LLC",
        "domain": "westfieldsilos.com"
      },
      {
        "base": "Eastport Stevedores",
        "suffix": "Inc.",
        "domain": "eastportsteve.com"
      },
      {
        "base": "Northstar Smelting",
        "suffix": "Co.",
        "domain": "northstarsmelt.com"
      },
      {
        "base": "Southwind Charter",
        "suffix": "LLC",
        "domain": "southwindcharter.com"
      }
    ],
    "deptModifiers": [
      "Geodesy",
      "Hydro",
      "Solar",
      "Turbine",
      "Piston",
      "Radar",
      "Sonar",
      "Laser",
      "Plasma",
      "Cryo",
      "Vacuum",
      "Boiler"
    ],
    "deptHeads": [
      "Track",
      "Line",
      "Vault",
      "Forge",
      "Clinic",
      "Camp",
      "Tower"
    ],
    "slogans": [
      "Measured tolerances in every batch",
      "Trusted harbor rigging since day one",
      "Practical tooling for busy shop floors",
      "Durable coatings against harsh weather",
      "Fresh grain milled with care daily",
      "Clear optical paths for lab accuracy"
    ],
    "addresses": [
      {
        "line1": "1620 Dodge St, Suite 900",
        "line2": "Omaha, NE 68102",
        "telPre": "+1 402-555-",
        "mobPre": "+1 402-890-"
      },
      {
        "line1": "800 W Main St, Suite 600",
        "line2": "Boise, ID 83702",
        "telPre": "+1 208-555-",
        "mobPre": "+1 208-890-"
      },
      {
        "line1": "300 S Fourth St, Suite 1000",
        "line2": "Las Vegas, NV 89101",
        "telPre": "+1 702-555-",
        "mobPre": "+1 702-890-"
      },
      {
        "line1": "201 Third St NW, Suite 700",
        "line2": "Albuquerque, NM 87102",
        "telPre": "+1 505-555-",
        "mobPre": "+1 505-890-"
      },
      {
        "line1": "901 E Byrd St, Suite 1200",
        "line2": "Richmond, VA 23219",
        "telPre": "+1 804-555-",
        "mobPre": "+1 804-890-"
      },
      {
        "line1": "54 State St, Suite 500",
        "line2": "Albany, NY 12207",
        "telPre": "+1 518-555-",
        "mobPre": "+1 518-890-"
      },
      {
        "line1": "50 Fountain Plaza, Suite 800",
        "line2": "Buffalo, NY 14202",
        "telPre": "+1 716-555-",
        "mobPre": "+1 716-890-"
      },
      {
        "line1": "127 Public Sq, Suite 1600",
        "line2": "Cleveland, OH 44114",
        "telPre": "+1 216-555-",
        "mobPre": "+1 216-890-"
      },
      {
        "line1": "221 E Fourth St, Suite 1100",
        "line2": "Cincinnati, OH 45202",
        "telPre": "+1 513-555-",
        "mobPre": "+1 513-890-"
      }
    ],
    "titleModifiers": [
      "Carrot",
      "Carton",
      "Cascade",
      "Cashew",
      "Castle",
      "Celery",
      "Chapel",
      "Chimney",
      "Cinnamon",
      "Citron",
      "Clover",
      "Cobble",
      "Coconut",
      "Coffee",
      "Comet",
      "Compass",
      "Condor",
      "Conifer",
      "Coral",
      "Corner",
      "Water",
      "Waste",
      "Clean",
      "Urban",
      "Rural",
      "Civic",
      "Naval",
      "Space",
      "Earth",
      "Metal",
      "Broad",
      "Radio",
      "Robot",
      "Drone",
      "Motor",
      "Drive",
      "Brake",
      "Wheel",
      "Train",
      "Plane",
      "Sourcing",
      "Staffing",
      "Packing",
      "Shipping",
      "Macro",
      "Mega",
      "Hyper",
      "Super",
      "Proto",
      "Alpha",
      "Beta",
      "Gamma",
      "Delta",
      "Omega",
      "Peak",
      "Base",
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
    "titleHeadClasses": {
      "mgmt": [
        "经理",
        "总监",
        "主管",
        "副经理",
        "副总监",
        "负责人"
      ],
      "exec": [
        "总经理",
        "副总经理",
        "总裁",
        "副总裁",
        "董事长",
        "执行董事",
        "合伙人",
        "首席执行官"
      ],
      "pro": [
        "工程师",
        "设计师",
        "顾问",
        "分析师",
        "专员",
        "会计师",
        "律师",
        "研究员",
        "架构师",
        "讲师"
      ],
      "rank": [
        "主任",
        "副主任",
        "科长",
        "处长",
        "部长",
        "组长",
        "所长",
        "院长",
        "副处长",
        "副科长"
      ],
      "st58": [
        "站长",
        "队长",
        "领队",
        "副站长",
        "副队长"
      ]
    },
    "titleHeads": [
      "经理",
      "总监",
      "主管",
      "副经理",
      "副总监",
      "负责人",
      "总经理",
      "副总经理",
      "总裁",
      "副总裁",
      "董事长",
      "执行董事",
      "合伙人",
      "首席执行官",
      "工程师",
      "设计师",
      "顾问",
      "分析师",
      "专员",
      "会计师",
      "律师",
      "研究员",
      "架构师",
      "讲师",
      "主任",
      "副主任",
      "科长",
      "处长",
      "部长",
      "组长",
      "所长",
      "院长",
      "副处长",
      "副科长",
      "站长",
      "队长",
      "领队",
      "副站长",
      "副队长"
    ],
    "deptHeadClasses": {
      "single": [
        "部",
        "处",
        "科",
        "室",
        "组",
        "队",
        "站",
        "办"
      ],
      "compound": [
        "中心",
        "事业部",
        "办公室",
        "研究院",
        "研究所",
        "工作室",
        "科室",
        "办公厅",
        "委员会",
        "项目组"
      ]
    },
    "deptHeads": [
      "部",
      "处",
      "科",
      "室",
      "组",
      "队",
      "站",
      "办",
      "中心",
      "事业部",
      "办公室",
      "研究院",
      "研究所",
      "工作室",
      "科室",
      "办公厅",
      "委员会",
      "项目组"
    ],
    "lastNames": [
      {
        "t": "王",
        "r": "wang",
        "w": 3
      },
      {
        "t": "李",
        "r": "li",
        "w": 3
      },
      {
        "t": "张",
        "r": "zhang",
        "w": 3
      },
      {
        "t": "刘",
        "r": "liu",
        "w": 3
      },
      {
        "t": "陈",
        "r": "chen",
        "w": 3
      },
      {
        "t": "杨",
        "r": "yang",
        "w": 3
      },
      {
        "t": "黄",
        "r": "huang",
        "w": 3
      },
      {
        "t": "赵",
        "r": "zhao",
        "w": 3
      },
      {
        "t": "吴",
        "r": "wu",
        "w": 3
      },
      {
        "t": "周",
        "r": "zhou",
        "w": 3
      },
      {
        "t": "徐",
        "r": "xu",
        "w": 3
      },
      {
        "t": "孙",
        "r": "sun",
        "w": 3
      },
      {
        "t": "马",
        "r": "ma",
        "w": 3
      },
      {
        "t": "朱",
        "r": "zhu",
        "w": 3
      },
      {
        "t": "胡",
        "r": "hu",
        "w": 3
      },
      {
        "t": "郭",
        "r": "guo",
        "w": 3
      },
      {
        "t": "何",
        "r": "he",
        "w": 3
      },
      {
        "t": "林",
        "r": "lin",
        "w": 3
      },
      {
        "t": "高",
        "r": "gao",
        "w": 3
      },
      {
        "t": "罗",
        "r": "luo",
        "w": 3
      },
      {
        "t": "郑",
        "r": "zheng",
        "w": 2
      },
      {
        "t": "梁",
        "r": "liang",
        "w": 2
      },
      {
        "t": "谢",
        "r": "xie",
        "w": 2
      },
      {
        "t": "宋",
        "r": "song",
        "w": 2
      },
      {
        "t": "唐",
        "r": "tang",
        "w": 2
      },
      {
        "t": "许",
        "r": "xu",
        "w": 2
      },
      {
        "t": "韩",
        "r": "han",
        "w": 2
      },
      {
        "t": "邓",
        "r": "deng",
        "w": 2
      },
      {
        "t": "冯",
        "r": "feng",
        "w": 2
      },
      {
        "t": "曹",
        "r": "cao",
        "w": 2
      },
      {
        "t": "彭",
        "r": "peng",
        "w": 2
      },
      {
        "t": "曾",
        "r": "zeng",
        "w": 2
      },
      {
        "t": "肖",
        "r": "xiao",
        "w": 2
      },
      {
        "t": "田",
        "r": "tian",
        "w": 2
      },
      {
        "t": "董",
        "r": "dong",
        "w": 2
      },
      {
        "t": "潘",
        "r": "pan",
        "w": 2
      },
      {
        "t": "袁",
        "r": "yuan",
        "w": 2
      },
      {
        "t": "蔡",
        "r": "cai",
        "w": 2
      },
      {
        "t": "蒋",
        "r": "jiang",
        "w": 2
      },
      {
        "t": "余",
        "r": "yu",
        "w": 2
      },
      {
        "t": "于",
        "r": "yu",
        "w": 2
      },
      {
        "t": "杜",
        "r": "du",
        "w": 2
      },
      {
        "t": "叶",
        "r": "ye",
        "w": 2
      },
      {
        "t": "程",
        "r": "cheng",
        "w": 2
      },
      {
        "t": "魏",
        "r": "wei",
        "w": 2
      },
      {
        "t": "苏",
        "r": "su",
        "w": 2
      },
      {
        "t": "吕",
        "r": "lv",
        "w": 2
      },
      {
        "t": "丁",
        "r": "ding",
        "w": 2
      },
      {
        "t": "任",
        "r": "ren",
        "w": 2
      },
      {
        "t": "卢",
        "r": "lu",
        "w": 2
      },
      {
        "t": "姚",
        "r": "yao",
        "w": 2
      },
      {
        "t": "沈",
        "r": "shen",
        "w": 2
      },
      {
        "t": "钟",
        "r": "zhong",
        "w": 2
      },
      {
        "t": "姜",
        "r": "jiang",
        "w": 2
      },
      {
        "t": "崔",
        "r": "cui",
        "w": 2
      },
      {
        "t": "谭",
        "r": "tan",
        "w": 2
      },
      {
        "t": "陆",
        "r": "lu",
        "w": 2
      },
      {
        "t": "范",
        "r": "fan",
        "w": 2
      },
      {
        "t": "汪",
        "r": "wang",
        "w": 2
      },
      {
        "t": "廖",
        "r": "liao",
        "w": 2
      },
      {
        "t": "石",
        "r": "shi",
        "w": 1
      },
      {
        "t": "金",
        "r": "jin",
        "w": 1
      },
      {
        "t": "韦",
        "r": "wei",
        "w": 1
      },
      {
        "t": "贾",
        "r": "jia",
        "w": 1
      },
      {
        "t": "夏",
        "r": "xia",
        "w": 1
      },
      {
        "t": "付",
        "r": "fu",
        "w": 1
      },
      {
        "t": "方",
        "r": "fang",
        "w": 1
      },
      {
        "t": "邹",
        "r": "zou",
        "w": 1
      },
      {
        "t": "熊",
        "r": "xiong",
        "w": 1
      },
      {
        "t": "白",
        "r": "bai",
        "w": 1
      },
      {
        "t": "孟",
        "r": "meng",
        "w": 1
      },
      {
        "t": "秦",
        "r": "qin",
        "w": 1
      },
      {
        "t": "邱",
        "r": "qiu",
        "w": 1
      },
      {
        "t": "侯",
        "r": "hou",
        "w": 1
      },
      {
        "t": "江",
        "r": "jiang",
        "w": 1
      },
      {
        "t": "尹",
        "r": "yin",
        "w": 1
      },
      {
        "t": "薛",
        "r": "xue",
        "w": 1
      },
      {
        "t": "闫",
        "r": "yan",
        "w": 1
      },
      {
        "t": "段",
        "r": "duan",
        "w": 1
      },
      {
        "t": "雷",
        "r": "lei",
        "w": 1
      },
      {
        "t": "龙",
        "r": "long",
        "w": 1
      },
      {
        "t": "黎",
        "r": "li",
        "w": 1
      },
      {
        "t": "史",
        "r": "shi",
        "w": 1
      },
      {
        "t": "陶",
        "r": "tao",
        "w": 1
      },
      {
        "t": "贺",
        "r": "he",
        "w": 1
      },
      {
        "t": "毛",
        "r": "mao",
        "w": 1
      },
      {
        "t": "郝",
        "r": "hao",
        "w": 1
      },
      {
        "t": "顾",
        "r": "gu",
        "w": 1
      },
      {
        "t": "龚",
        "r": "gong",
        "w": 1
      },
      {
        "t": "邵",
        "r": "shao",
        "w": 1
      },
      {
        "t": "万",
        "r": "wan",
        "w": 1
      },
      {
        "t": "覃",
        "r": "qin",
        "w": 1
      },
      {
        "t": "武",
        "r": "wu",
        "w": 1
      },
      {
        "t": "钱",
        "r": "qian",
        "w": 1
      },
      {
        "t": "戴",
        "r": "dai",
        "w": 1
      },
      {
        "t": "严",
        "r": "yan",
        "w": 1
      },
      {
        "t": "欧",
        "r": "ou",
        "w": 1
      },
      {
        "t": "莫",
        "r": "mo",
        "w": 1
      },
      {
        "t": "孔",
        "r": "kong",
        "w": 1
      },
      {
        "t": "向",
        "r": "xiang",
        "w": 1
      }
    ],
    "seenHeads": [
      "经理",
      "总监",
      "主管",
      "负责人",
      "副总经理",
      "总裁",
      "副总裁",
      "执行董事",
      "合伙人",
      "工程师",
      "设计师",
      "顾问",
      "分析师",
      "专员",
      "会计师",
      "律师",
      "研究员",
      "架构师",
      "讲师",
      "主任",
      "组长",
      "站长",
      "队长",
      "领队",
      "副站长",
      "副队长",
      "部",
      "处",
      "科",
      "室",
      "组",
      "中心",
      "事业部",
      "办公室",
      "研究院",
      "研究所",
      "工作室",
      "办公厅",
      "委员会",
      "项目组"
    ],
    "seenLastNames": [
      "王",
      "李",
      "张",
      "刘",
      "陈",
      "杨",
      "黄",
      "赵",
      "吴",
      "周",
      "徐",
      "孙",
      "马",
      "朱",
      "胡",
      "郭",
      "何",
      "林",
      "高",
      "罗",
      "郑",
      "梁",
      "谢",
      "宋",
      "唐",
      "许",
      "韩",
      "邓",
      "冯",
      "曹",
      "彭",
      "曾",
      "肖",
      "田",
      "董",
      "潘",
      "袁",
      "蔡",
      "蒋",
      "余",
      "于",
      "杜",
      "叶",
      "程",
      "魏",
      "苏",
      "吕",
      "丁",
      "任",
      "卢",
      "姚",
      "沈",
      "钟",
      "姜",
      "崔",
      "谭",
      "陆",
      "范",
      "汪",
      "廖",
      "石",
      "金",
      "韦",
      "贾",
      "夏",
      "方",
      "邹",
      "熊",
      "白",
      "孟",
      "秦",
      "邱",
      "侯",
      "江",
      "尹",
      "薛",
      "段",
      "雷",
      "龙",
      "黎",
      "史",
      "陶",
      "贺",
      "毛",
      "郝",
      "顾",
      "龚",
      "邵",
      "万",
      "覃",
      "武",
      "钱",
      "戴",
      "严",
      "欧",
      "莫",
      "孔",
      "向"
    ],
    "deptSuffixes": [
      "1",
      "2",
      "3",
      "A",
      "B",
      "I"
    ],
    "firstNames": [
      {
        "t": "江涛",
        "r": "jiangtao"
      },
      {
        "t": "金凤",
        "r": "jinfeng"
      },
      {
        "t": "锦城",
        "r": "jincheng"
      },
      {
        "t": "劲松",
        "r": "jingsong"
      },
      {
        "t": "静姝",
        "r": "jingshu"
      },
      {
        "t": "敬业",
        "r": "jingye"
      },
      {
        "t": "九霄",
        "r": "jiuxiao"
      },
      {
        "t": "开朗",
        "r": "kailang"
      },
      {
        "t": "凯旋",
        "r": "kaixuan"
      },
      {
        "t": "康宁",
        "r": "kangning"
      },
      {
        "t": "克勤",
        "r": "keqin"
      },
      {
        "t": "昆仑",
        "r": "kunlun"
      },
      {
        "t": "兰心",
        "r": "lanxin"
      },
      {
        "t": "连城",
        "r": "liancheng"
      },
      {
        "t": "良才",
        "r": "liangcai"
      },
      {
        "t": "林森",
        "r": "linsen"
      },
      {
        "t": "灵犀",
        "r": "lingxi"
      },
      {
        "t": "凌云",
        "r": "lingyun"
      },
      {
        "t": "柳青",
        "r": "liuqing"
      },
      {
        "t": "龙飞",
        "r": "longfei"
      },
      {
        "t": "茂才",
        "r": "maocai"
      },
      {
        "t": "梅芳",
        "r": "meifang"
      },
      {
        "t": "民安",
        "r": "minan"
      },
      {
        "t": "敏锐",
        "r": "minrui"
      },
      {
        "t": "明达",
        "r": "mingda"
      },
      {
        "t": "铭记",
        "r": "mingji"
      },
      {
        "t": "墨涵",
        "r": "mohan"
      },
      {
        "t": "南山",
        "r": "nanshan"
      },
      {
        "t": "宁远",
        "r": "ningyuan"
      },
      {
        "t": "培元",
        "r": "peiyuan"
      },
      {
        "t": "佩兰",
        "r": "peilan"
      },
      {
        "t": "鹏程",
        "r": "pengcheng"
      }
    ],
    "enFirstNames": [
      "Tina",
      "Vera",
      "Wade",
      "Zack",
      "Bess",
      "Dawn",
      "Fran",
      "Hank",
      "Inez",
      "Kate",
      "Leon",
      "Mary",
      "Opal",
      "Pete"
    ],
    "companies": [
      {
        "base": "秦岭森林抚育",
        "suffix": "有限公司",
        "en": "Qinling Forestry Services Co., Ltd.",
        "domain": "qinlingfor.cn"
      },
      {
        "base": "渤海风电运维",
        "suffix": "有限公司",
        "en": "Bohai Wind Maintenance Ltd.",
        "domain": "bohaiwind.cn"
      },
      {
        "base": "银杏中药饮片",
        "suffix": "股份有限公司",
        "en": "Yinxing Herbal Slices Corp.",
        "domain": "yinxingherb.cn"
      },
      {
        "base": "红枫木业加工",
        "suffix": "有限公司",
        "en": "Hongfeng Timber Processing Co., Ltd.",
        "domain": "hongfengwood.cn"
      },
      {
        "base": "白桦造纸原料",
        "suffix": "有限公司",
        "en": "Baihua Paper Pulp Ltd.",
        "domain": "baihuapulp.cn"
      },
      {
        "base": "青铜冶炼工艺",
        "suffix": "有限公司",
        "en": "Qingtong Smelting Tech Co., Ltd.",
        "domain": "qingtongsmelt.cn"
      },
      {
        "base": "玉泉矿泉灌装",
        "suffix": "有限公司",
        "en": "Yuquan Spring Bottling Ltd.",
        "domain": "yuquanbottle.cn"
      },
      {
        "base": "金穗粮食烘干",
        "suffix": "有限公司",
        "en": "Jinsui Grain Drying Co., Ltd.",
        "domain": "jinsuigrain.cn"
      },
      {
        "base": "丰年农机配件",
        "suffix": "有限责任公司",
        "en": "Fengnian Agri-Parts Ltd.",
        "domain": "fengnianagri.cn"
      },
      {
        "base": "宏图测绘航空",
        "suffix": "有限公司",
        "en": "Hongtu Aerial Survey Co., Ltd.",
        "domain": "hongtuair.cn"
      },
      {
        "base": "远航远洋捕捞",
        "suffix": "有限公司",
        "en": "Yuanhang Deep-Sea Fishery Ltd.",
        "domain": "yuanhangfish.cn"
      },
      {
        "base": "晨曦光伏支架",
        "suffix": "有限公司",
        "en": "Chenxi Solar Mounts Co., Ltd.",
        "domain": "chenxisolar.cn"
      },
      {
        "base": "明月玻璃器皿",
        "suffix": "有限公司",
        "en": "Mingyue Glassware Ltd.",
        "domain": "mingyueglass.cn"
      },
      {
        "base": "翠竹家居编织",
        "suffix": "有限公司",
        "en": "Cuizhu Bamboo Weaving Co., Ltd.",
        "domain": "cuizhuweave.cn"
      },
      {
        "base": "碧海海水淡化",
        "suffix": "股份有限公司",
        "en": "Bihai Desalination Corp.",
        "domain": "bihaidesal.cn"
      },
      {
        "base": "丹霞地貌旅游",
        "suffix": "有限公司",
        "en": "Danxia Scenic Operations Ltd.",
        "domain": "danxiatour.cn"
      },
      {
        "base": "雪峰滑雪索道",
        "suffix": "有限公司",
        "en": "Xuefeng Ski Lift Co., Ltd.",
        "domain": "xuefenglifts.cn"
      },
      {
        "base": "南海海底电缆",
        "suffix": "有限公司",
        "en": "Nanhai Subsea Cables Ltd.",
        "domain": "nanhaicable.cn"
      },
      {
        "base": "西湖丝绸印染",
        "suffix": "有限公司",
        "en": "Xihu Silk Dyeing Co., Ltd.",
        "domain": "xihusilk.cn"
      },
      {
        "base": "灵隐禅茶种植",
        "suffix": "有限公司",
        "en": "Lingyin Tea Estates Ltd.",
        "domain": "lingyintea.cn"
      },
      {
        "base": "鼓浪屿钢琴厂",
        "suffix": "有限公司",
        "en": "Gulangyu Piano Works Co., Ltd.",
        "domain": "gulangpiano.cn"
      },
      {
        "base": "武夷岩茶烘焙",
        "suffix": "有限公司",
        "en": "Wuyi Tea Roasting Ltd.",
        "domain": "wuyiroast.cn"
      }
    ],
    "deptModifiers": [
      "环保",
      "能源",
      "通信",
      "光电",
      "制冷",
      "暖通",
      "焊接",
      "铸造",
      "锻压",
      "注塑",
      "冲压",
      "装配",
      "质检",
      "计量",
      "风控",
      "合规"
    ],
    "titleModifiers": [
      "设备",
      "动力",
      "电气",
      "土建",
      "暖通",
      "给排",
      "结构",
      "预算",
      "造价",
      "招采",
      "合同",
      "质检"
    ],
    "bilingualTitles": [
      "Heavy Foundry Quality Chief",
      "Rare Earth Separation Lead",
      "Aviation Fastener Specialist",
      "Bridge Testing Coordinator",
      "Hydro Gate Maintenance Lead",
      "Auto Harness Line Supervisor",
      "Carbide Tooling Specialist",
      "Motor Coil Winding Lead",
      "Optical Alignment Inspector"
    ],
    "slogans": [
      "高效协同保畅通，精准调度促生产",
      "用心做好每件产品，真诚服务每位客户",
      "稳中求进提质效，务实创新开新局",
      "守护绿水青山，践行低碳工艺",
      "科学管理降成本，精细作业提品质",
      "专业团队高效响应，全天候保障运行"
    ],
    "addresses": [
      {
        "line1": "广东省深圳市罗湖区深南东路5002号",
        "line2": "信兴广场地王大厦 20层",
        "telPre": "0755-",
        "mobPre": "+86 136-"
      },
      {
        "line1": "广东省深圳市宝安区兴华一路19号",
        "line2": "前海hop国际 12层",
        "telPre": "0755-",
        "mobPre": "+86 137-"
      },
      {
        "line1": "广东省深圳市龙岗区龙翔大道7188号",
        "line2": "万科大厦 10层",
        "telPre": "0755-",
        "mobPre": "+86 135-"
      },
      {
        "line1": "广东省深圳市南山区科苑南路3099号",
        "line2": "储能大厦 15层",
        "telPre": "0755-",
        "mobPre": "+86 158-"
      },
      {
        "line1": "广东省深圳市龙华区梅龙大道989号",
        "line2": "星河盛世商务楼 8层",
        "telPre": "0755-",
        "mobPre": "+86 186-"
      },
      {
        "line1": "广东省深圳市光明区观光路3009号",
        "line2": "招商局智慧城 6层",
        "telPre": "0755-",
        "mobPre": "+86 188-"
      },
      {
        "line1": "浙江省杭州市上城区解放东路48号",
        "line2": "钱江新城华成大厦 14层",
        "telPre": "0571-",
        "mobPre": "+86 138-"
      },
      {
        "line1": "浙江省杭州市滨江区江南大道3880号",
        "line2": "华荣时代大厦 9层",
        "telPre": "0571-",
        "mobPre": "+86 136-"
      },
      {
        "line1": "浙江省杭州市拱墅区密渡桥路15号",
        "line2": "新世纪大厦 13层",
        "telPre": "0571-",
        "mobPre": "+86 137-"
      }
    ]
  },
  "zh-TW": {
    "titleHeadClasses": {
      "mgmt": [
        "經理",
        "總監",
        "主管",
        "副理",
        "協理",
        "負責人"
      ],
      "exec": [
        "總經理",
        "副總經理",
        "總裁",
        "副總裁",
        "董事長",
        "執行董事",
        "合夥人",
        "執行長"
      ],
      "pro": [
        "工程師",
        "設計師",
        "顧問",
        "分析師",
        "專員",
        "會計師",
        "律師",
        "研究員",
        "架構師",
        "講師"
      ],
      "rank": [
        "主任",
        "副主任",
        "科長",
        "處長",
        "部長",
        "組長",
        "所長",
        "院長",
        "副處長",
        "課長"
      ],
      "st58": [
        "站長",
        "隊長",
        "領隊",
        "副站長",
        "副隊長"
      ]
    },
    "titleHeads": [
      "經理",
      "總監",
      "主管",
      "副理",
      "協理",
      "負責人",
      "總經理",
      "副總經理",
      "總裁",
      "副總裁",
      "董事長",
      "執行董事",
      "合夥人",
      "執行長",
      "工程師",
      "設計師",
      "顧問",
      "分析師",
      "專員",
      "會計師",
      "律師",
      "研究員",
      "架構師",
      "講師",
      "主任",
      "副主任",
      "科長",
      "處長",
      "部長",
      "組長",
      "所長",
      "院長",
      "副處長",
      "課長",
      "站長",
      "隊長",
      "領隊",
      "副站長",
      "副隊長"
    ],
    "deptHeadClasses": {
      "single": [
        "部",
        "處",
        "科",
        "室",
        "組",
        "課",
        "隊",
        "站",
        "辦"
      ],
      "compound": [
        "中心",
        "事業部",
        "辦公室",
        "研究院",
        "研究所",
        "工作室",
        "科室",
        "辦公廳",
        "委員會",
        "專案組"
      ]
    },
    "deptHeads": [
      "部",
      "處",
      "科",
      "室",
      "組",
      "課",
      "隊",
      "站",
      "辦",
      "中心",
      "事業部",
      "辦公室",
      "研究院",
      "研究所",
      "工作室",
      "科室",
      "辦公廳",
      "委員會",
      "專案組"
    ],
    "lastNames": [
      {
        "t": "陳",
        "r": "chen",
        "w": 3
      },
      {
        "t": "林",
        "r": "lin",
        "w": 3
      },
      {
        "t": "黃",
        "r": "huang",
        "w": 3
      },
      {
        "t": "張",
        "r": "zhang",
        "w": 3
      },
      {
        "t": "李",
        "r": "li",
        "w": 3
      },
      {
        "t": "王",
        "r": "wang",
        "w": 3
      },
      {
        "t": "吳",
        "r": "wu",
        "w": 3
      },
      {
        "t": "劉",
        "r": "liu",
        "w": 3
      },
      {
        "t": "蔡",
        "r": "cai",
        "w": 3
      },
      {
        "t": "楊",
        "r": "yang",
        "w": 3
      },
      {
        "t": "許",
        "r": "xu",
        "w": 3
      },
      {
        "t": "鄭",
        "r": "zheng",
        "w": 3
      },
      {
        "t": "謝",
        "r": "xie",
        "w": 3
      },
      {
        "t": "洪",
        "r": "hong",
        "w": 3
      },
      {
        "t": "郭",
        "r": "guo",
        "w": 3
      },
      {
        "t": "邱",
        "r": "qiu",
        "w": 3
      },
      {
        "t": "曾",
        "r": "zeng",
        "w": 3
      },
      {
        "t": "廖",
        "r": "liao",
        "w": 3
      },
      {
        "t": "賴",
        "r": "lai",
        "w": 3
      },
      {
        "t": "徐",
        "r": "xu",
        "w": 3
      },
      {
        "t": "周",
        "r": "zhou",
        "w": 2
      },
      {
        "t": "葉",
        "r": "ye",
        "w": 2
      },
      {
        "t": "蘇",
        "r": "su",
        "w": 2
      },
      {
        "t": "莊",
        "r": "zhuang",
        "w": 2
      },
      {
        "t": "呂",
        "r": "lv",
        "w": 2
      },
      {
        "t": "江",
        "r": "jiang",
        "w": 2
      },
      {
        "t": "何",
        "r": "he",
        "w": 2
      },
      {
        "t": "蕭",
        "r": "xiao",
        "w": 2
      },
      {
        "t": "羅",
        "r": "luo",
        "w": 2
      },
      {
        "t": "高",
        "r": "gao",
        "w": 2
      },
      {
        "t": "潘",
        "r": "pan",
        "w": 2
      },
      {
        "t": "簡",
        "r": "jian",
        "w": 2
      },
      {
        "t": "朱",
        "r": "zhu",
        "w": 2
      },
      {
        "t": "鍾",
        "r": "zhong",
        "w": 2
      },
      {
        "t": "游",
        "r": "you",
        "w": 2
      },
      {
        "t": "彭",
        "r": "peng",
        "w": 2
      },
      {
        "t": "詹",
        "r": "zhan",
        "w": 2
      },
      {
        "t": "胡",
        "r": "hu",
        "w": 2
      },
      {
        "t": "施",
        "r": "shi",
        "w": 2
      },
      {
        "t": "沈",
        "r": "shen",
        "w": 2
      },
      {
        "t": "余",
        "r": "yu",
        "w": 2
      },
      {
        "t": "盧",
        "r": "lu",
        "w": 2
      },
      {
        "t": "梁",
        "r": "liang",
        "w": 2
      },
      {
        "t": "趙",
        "r": "zhao",
        "w": 2
      },
      {
        "t": "顏",
        "r": "yan",
        "w": 2
      },
      {
        "t": "柯",
        "r": "ke",
        "w": 2
      },
      {
        "t": "翁",
        "r": "weng",
        "w": 2
      },
      {
        "t": "魏",
        "r": "wei",
        "w": 2
      },
      {
        "t": "孫",
        "r": "sun",
        "w": 2
      },
      {
        "t": "戴",
        "r": "dai",
        "w": 2
      },
      {
        "t": "范",
        "r": "fan",
        "w": 2
      },
      {
        "t": "方",
        "r": "fang",
        "w": 2
      },
      {
        "t": "宋",
        "r": "song",
        "w": 2
      },
      {
        "t": "鄧",
        "r": "deng",
        "w": 2
      },
      {
        "t": "杜",
        "r": "du",
        "w": 2
      },
      {
        "t": "傅",
        "r": "fu",
        "w": 2
      },
      {
        "t": "侯",
        "r": "hou",
        "w": 2
      },
      {
        "t": "曹",
        "r": "cao",
        "w": 2
      },
      {
        "t": "薛",
        "r": "xue",
        "w": 2
      },
      {
        "t": "丁",
        "r": "ding",
        "w": 2
      },
      {
        "t": "卓",
        "r": "zhuo",
        "w": 1
      },
      {
        "t": "阮",
        "r": "ruan",
        "w": 1
      },
      {
        "t": "馬",
        "r": "ma",
        "w": 1
      },
      {
        "t": "董",
        "r": "dong",
        "w": 1
      },
      {
        "t": "温",
        "r": "wen",
        "w": 1
      },
      {
        "t": "唐",
        "r": "tang",
        "w": 1
      },
      {
        "t": "藍",
        "r": "lan",
        "w": 1
      },
      {
        "t": "石",
        "r": "shi",
        "w": 1
      },
      {
        "t": "蔣",
        "r": "jiang",
        "w": 1
      },
      {
        "t": "古",
        "r": "gu",
        "w": 1
      },
      {
        "t": "紀",
        "r": "ji",
        "w": 1
      },
      {
        "t": "姚",
        "r": "yao",
        "w": 1
      },
      {
        "t": "連",
        "r": "lian",
        "w": 1
      },
      {
        "t": "馮",
        "r": "feng",
        "w": 1
      },
      {
        "t": "歐",
        "r": "ou",
        "w": 1
      },
      {
        "t": "程",
        "r": "cheng",
        "w": 1
      },
      {
        "t": "湯",
        "r": "tang",
        "w": 1
      },
      {
        "t": "田",
        "r": "tian",
        "w": 1
      },
      {
        "t": "康",
        "r": "kang",
        "w": 1
      },
      {
        "t": "姜",
        "r": "jiang",
        "w": 1
      },
      {
        "t": "白",
        "r": "bai",
        "w": 1
      },
      {
        "t": "汪",
        "r": "wang",
        "w": 1
      },
      {
        "t": "鄒",
        "r": "zou",
        "w": 1
      },
      {
        "t": "尤",
        "r": "you",
        "w": 1
      },
      {
        "t": "巫",
        "r": "wu",
        "w": 1
      },
      {
        "t": "黎",
        "r": "li",
        "w": 1
      },
      {
        "t": "涂",
        "r": "tu",
        "w": 1
      },
      {
        "t": "龔",
        "r": "gong",
        "w": 1
      },
      {
        "t": "嚴",
        "r": "yan",
        "w": 1
      },
      {
        "t": "韓",
        "r": "han",
        "w": 1
      },
      {
        "t": "袁",
        "r": "yuan",
        "w": 1
      },
      {
        "t": "金",
        "r": "jin",
        "w": 1
      },
      {
        "t": "童",
        "r": "tong",
        "w": 1
      },
      {
        "t": "陸",
        "r": "lu",
        "w": 1
      },
      {
        "t": "夏",
        "r": "xia",
        "w": 1
      },
      {
        "t": "柳",
        "r": "liu",
        "w": 1
      },
      {
        "t": "邵",
        "r": "shao",
        "w": 1
      },
      {
        "t": "孔",
        "r": "kong",
        "w": 1
      },
      {
        "t": "倪",
        "r": "ni",
        "w": 1
      },
      {
        "t": "包",
        "r": "bao",
        "w": 1
      }
    ],
    "seenHeads": [
      "經理",
      "總監",
      "主管",
      "副理",
      "協理",
      "負責人",
      "總經理",
      "副總經理",
      "合夥人",
      "執行長",
      "工程師",
      "設計師",
      "顧問",
      "分析師",
      "專員",
      "會計師",
      "律師",
      "研究員",
      "架構師",
      "講師",
      "主任",
      "處長",
      "部長",
      "組長",
      "所長",
      "課長",
      "站長",
      "隊長",
      "領隊",
      "副站長",
      "副隊長",
      "部",
      "處",
      "科",
      "室",
      "組",
      "課",
      "中心",
      "事業部",
      "辦公室",
      "研究院",
      "研究所",
      "工作室",
      "委員會",
      "專案組"
    ],
    "seenLastNames": [
      "陳",
      "林",
      "黃",
      "張",
      "李",
      "王",
      "吳",
      "劉",
      "蔡",
      "楊",
      "許",
      "鄭",
      "謝",
      "洪",
      "郭",
      "邱",
      "曾",
      "廖",
      "賴",
      "徐",
      "周",
      "葉",
      "蘇",
      "莊",
      "呂",
      "江",
      "何",
      "蕭",
      "羅",
      "高",
      "潘",
      "簡",
      "朱",
      "鍾",
      "游",
      "彭",
      "詹",
      "胡",
      "施",
      "沈",
      "余",
      "盧",
      "梁",
      "趙",
      "顏",
      "柯",
      "翁",
      "魏",
      "孫",
      "戴",
      "范",
      "方",
      "宋",
      "鄧",
      "杜",
      "傅",
      "侯",
      "曹",
      "薛",
      "丁",
      "卓",
      "阮",
      "馬",
      "董",
      "温",
      "唐",
      "藍",
      "石",
      "蔣",
      "古",
      "紀",
      "姚",
      "連",
      "馮",
      "歐",
      "程",
      "湯",
      "田",
      "康",
      "姜",
      "白",
      "汪",
      "鄒",
      "尤",
      "巫",
      "黎",
      "涂",
      "龔",
      "嚴",
      "韓",
      "袁",
      "金",
      "童",
      "陸",
      "夏",
      "柳",
      "邵",
      "孔",
      "倪",
      "包"
    ],
    "deptSuffixes": [
      "1",
      "2",
      "3",
      "A",
      "B",
      "I"
    ],
    "firstNames": [
      {
        "t": "繼業",
        "r": "chiyeh"
      },
      {
        "t": "家駒",
        "r": "chiachu"
      },
      {
        "t": "劍鋒",
        "r": "chienfeng"
      },
      {
        "t": "江濤",
        "r": "chiangtao"
      },
      {
        "t": "金鳳",
        "r": "chinfeng"
      },
      {
        "t": "錦城",
        "r": "chincheng"
      },
      {
        "t": "勁松",
        "r": "chinsung"
      },
      {
        "t": "靜姝",
        "r": "chingshu"
      },
      {
        "t": "敬業",
        "r": "chingyeh"
      },
      {
        "t": "九霄",
        "r": "chiuhsiao"
      },
      {
        "t": "開朗",
        "r": "kailang"
      },
      {
        "t": "凱旋",
        "r": "kaihsuan"
      },
      {
        "t": "康寧",
        "r": "kangning"
      },
      {
        "t": "克勤",
        "r": "kochin"
      },
      {
        "t": "崑崙",
        "r": "kunlun"
      },
      {
        "t": "蘭心",
        "r": "lanhsin"
      },
      {
        "t": "麗娟",
        "r": "lichuan"
      },
      {
        "t": "連城",
        "r": "liencheng"
      },
      {
        "t": "良才",
        "r": "liangtsai"
      },
      {
        "t": "林森",
        "r": "linsen"
      },
      {
        "t": "靈犀",
        "r": "linghsi"
      },
      {
        "t": "凌雲",
        "r": "lingyun"
      },
      {
        "t": "柳青",
        "r": "liuching"
      },
      {
        "t": "龍飛",
        "r": "lungfei"
      },
      {
        "t": "茂才",
        "r": "maotsai"
      },
      {
        "t": "梅芳",
        "r": "meifang"
      },
      {
        "t": "夢琪",
        "r": "mengchi"
      },
      {
        "t": "民安",
        "r": "minan"
      },
      {
        "t": "敏銳",
        "r": "minjui"
      },
      {
        "t": "明達",
        "r": "mingta"
      },
      {
        "t": "銘記",
        "r": "mingchi"
      },
      {
        "t": "墨涵",
        "r": "mohan"
      }
    ],
    "enFirstNames": [
      "Tina",
      "Vera",
      "Wade",
      "Zack",
      "Bess",
      "Dawn",
      "Fran",
      "Hank",
      "Inez",
      "Kate",
      "Leon",
      "Mary",
      "Opal",
      "Pete"
    ],
    "companies": [
      {
        "base": "屏東熱帶水產",
        "suffix": "有限公司",
        "en": "Pingtung Tropical Aqua Ltd.",
        "domain": "pingtungaq.tw"
      },
      {
        "base": "高雄貨櫃裝卸",
        "suffix": "股份有限公司",
        "en": "Kaohsiung Container Stevedore Corp.",
        "domain": "khsteved.tw"
      },
      {
        "base": "岡山螺絲扣件",
        "suffix": "有限公司",
        "en": "Gangshan Fastener Works Ltd.",
        "domain": "gangshanfst.tw"
      },
      {
        "base": "臺南光學鏡片",
        "suffix": "股份有限公司",
        "en": "Tainan Optical Lenses Corp.",
        "domain": "tainanlens.tw"
      },
      {
        "base": "安平鹽田生技",
        "suffix": "有限公司",
        "en": "Anping Saltpan Biotech Ltd.",
        "domain": "anpingsalt.tw"
      },
      {
        "base": "嘉義阿里山茶",
        "suffix": "有限公司",
        "en": "Chiayi Mountain Tea Ltd.",
        "domain": "chiayitea.tw"
      },
      {
        "base": "雲林農業機械",
        "suffix": "股份有限公司",
        "en": "Yunlin Agri-Machinery Corp.",
        "domain": "yunlinagri.tw"
      },
      {
        "base": "南投竹藝工坊",
        "suffix": "有限公司",
        "en": "Nantou Bamboo Crafts Ltd.",
        "domain": "nantoucraft.tw"
      },
      {
        "base": "豐原漆器製作",
        "suffix": "有限公司",
        "en": "Fengyuan Lacquerware Ltd.",
        "domain": "fengyuanlac.tw"
      },
      {
        "base": "大里塑膠射出",
        "suffix": "股份有限公司",
        "en": "Dali Plastic Injection Corp.",
        "domain": "dalimold.tw"
      },
      {
        "base": "苗栗銅鑼杭菊",
        "suffix": "有限公司",
        "en": "Miaoli Chrysanthemum Co. Ltd.",
        "domain": "miaolichrys.tw"
      },
      {
        "base": "新竹玻璃吹製",
        "suffix": "股份有限公司",
        "en": "Hsinchu Glassblowing Corp.",
        "domain": "hsinchugls.tw"
      },
      {
        "base": "竹北半導體材",
        "suffix": "有限公司",
        "en": "Zhubei Wafer Materials Ltd.",
        "domain": "zhubeiwaf.tw"
      },
      {
        "base": "中壢印刷電路",
        "suffix": "股份有限公司",
        "en": "Zhongli Circuit Boards Corp.",
        "domain": "zhonglipcb.tw"
      },
      {
        "base": "大溪豆乾食品",
        "suffix": "有限公司",
        "en": "Daxi Tofu Delicacies Ltd.",
        "domain": "daxitofu.tw"
      },
      {
        "base": "板橋精密沖壓",
        "suffix": "股份有限公司",
        "en": "Banqiao Metal Stamping Corp.",
        "domain": "banqiaostp.tw"
      },
      {
        "base": "三重電機馬達",
        "suffix": "有限公司",
        "en": "Sanchong Electric Motors Ltd.",
        "domain": "sanchongmtr.tw"
      },
      {
        "base": "新莊模具開發",
        "suffix": "有限公司",
        "en": "Xinzhuang Tooling Dev. Ltd.",
        "domain": "xinzhuangtl.tw"
      },
      {
        "base": "中和電子組裝",
        "suffix": "股份有限公司",
        "en": "Zhonghe EMS Assembly Corp.",
        "domain": "zhongheems.tw"
      },
      {
        "base": "永和文具出版",
        "suffix": "有限公司",
        "en": "Yonghe Stationery Press Ltd.",
        "domain": "yonghepress.tw"
      },
      {
        "base": "新店精密量測",
        "suffix": "有限公司",
        "en": "Xindian Metrology Ltd.",
        "domain": "xindianmet.tw"
      },
      {
        "base": "汐止伺服器殼",
        "suffix": "股份有限公司",
        "en": "Xizhi Server Chassis Corp.",
        "domain": "xizhichas.tw"
      }
    ],
    "deptModifiers": [
      "能源",
      "電信",
      "光電",
      "冷凍",
      "空調",
      "焊接",
      "鑄造",
      "鍛壓",
      "射出",
      "沖壓",
      "組裝",
      "品檢",
      "計量",
      "風控",
      "法遵",
      "智財"
    ],
    "titleModifiers": [
      "一線",
      "基層",
      "製程",
      "設備",
      "動力",
      "電氣",
      "土木",
      "空調",
      "給水",
      "結構",
      "預算",
      "估價"
    ],
    "bilingualTitles": [
      "Heavy Foundry Quality Chief",
      "Rare Earth Separation Lead",
      "Aviation Fastener Specialist",
      "Bridge Testing Coordinator",
      "Hydro Gate Maintenance Lead",
      "Auto Harness Line Supervisor",
      "Carbide Tooling Specialist",
      "Motor Coil Winding Lead",
      "Optical Alignment Inspector"
    ],
    "slogans": [
      "高效協同保暢通，精準調度促生產",
      "用心做好每件產品，真誠服務每位客戶",
      "穩健踏實提質效，務實創新開新局",
      "守護青山綠水，落實低碳製程",
      "科學管理降成本，精細作業提品質",
      "專業團隊即時應變，全天候穩定運作"
    ],
    "addresses": [
      {
        "line1": "新竹縣竹北市光明六路東一段265號",
        "line2": "竹北經貿廣場 10樓",
        "telPre": "+886 3 ",
        "mobPre": "+886 928-"
      },
      {
        "line1": "桃園市蘆竹區南崁路一段99號",
        "line2": "南崁物流中心 6樓",
        "telPre": "+886 3 ",
        "mobPre": "+886 932-"
      },
      {
        "line1": "桃園市平鎮區環南路二段11號",
        "line2": "平鎮商務大樓 5樓",
        "telPre": "+886 3 ",
        "mobPre": "+886 935-"
      },
      {
        "line1": "新竹市香山區牛埔東路188號",
        "line2": "香山產業園區 4樓",
        "telPre": "+886 3 ",
        "mobPre": "+886 937-"
      },
      {
        "line1": "桃園市楊梅區中山北路二段256號",
        "line2": "楊梅企業中心 6樓",
        "telPre": "+886 3 ",
        "mobPre": "+886 939-"
      },
      {
        "line1": "臺中市西屯區臺灣大道三段658號",
        "line2": "七期經貿廣場 18樓",
        "telPre": "+886 4 ",
        "mobPre": "+886 912-"
      },
      {
        "line1": "臺中市西區公益路155巷9號",
        "line2": "勤美商業大樓 10樓",
        "telPre": "+886 4 ",
        "mobPre": "+886 918-"
      },
      {
        "line1": "臺中市北區雙十路二段101號",
        "line2": "育才商辦中心 8樓",
        "telPre": "+886 4 ",
        "mobPre": "+886 920-"
      },
      {
        "line1": "臺中市南屯區文心路一段218號",
        "line2": "豐邑市政都心 15樓",
        "telPre": "+886 4 ",
        "mobPre": "+886 922-"
      }
    ]
  }
} /*P62_VOCAB_END*/;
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
const ZH_TITLE_CLASS_WEIGHTS = [
  ["mgmt", 0.28],
  ["exec", 0.10],
  ["pro", 0.27],
  ["rank", 0.17],
  ["st58", 0.18]
];
const ZH_DEPT_CLASS_WEIGHTS = [
  ["single", 0.55],
  ["compound", 0.45]
];
const ZH_NAME_TITLE_SEP_WEIGHTS = [
  ["\u3000", 0.45],
  ["  ", 0.25],
  [" | ", 0.15],
  [" / ", 0.15]
];
const P62_EN_DEPT_MID_RANKS = ["Staff", "Lead", "Assistant", "Associate", "Deputy", "Junior"];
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

function pickWeightedLastName(rng, lastNames) {
  let total = 0;
  for (let i = 0; i < lastNames.length; i++) total += lastNames[i].w || 1;
  let r = rng() * total;
  for (let i = 0; i < lastNames.length - 1; i++) {
    const w = lastNames[i].w || 1;
    if (r < w) return lastNames[i];
    r -= w;
  }
  return lastNames[lastNames.length - 1];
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

function buildDepartment(rng, lang, zhDeptCtx) {
  const v = S53_VOCAB[lang];
  const mod = pickFrom(rng, v.deptModifiers);
  if (lang === "en") {
    const head = pickFrom(rng, v.deptHeads);
    const clsRoll = rng();
    const midRank = pickFrom(rng, P62_EN_DEPT_MID_RANKS);
    const suffix = pickFrom(rng, v.deptSuffixes);
    if (clsRoll < 0.66) {
      return { text: `${mod} ${head}`, mod, head, deptClass: "plain", headClass: "none" };
    }
    if (clsRoll < 0.83) {
      return { text: `${mod} ${midRank} ${head}`, mod, head, deptClass: "midRank", headClass: "none" };
    }
    return { text: `${mod} ${head} ${suffix}`, mod, head, deptClass: "suffix", headClass: "none" };
  }
  if (lang === "zh-CN" || lang === "zh-TW") {
    const headClass = pickWeighted(rng, ZH_DEPT_CLASS_WEIGHTS);
    const head = zhDeptCtx
      ? zhDeptCtx.headDraws[headClass]()
      : pickFrom(rng, v.deptHeadClasses[headClass]);
    const clsRoll = rng();
    const suffix = pickFrom(rng, v.deptSuffixes);
    if (clsRoll < 0.78) {
      return { text: `${mod}${head}`, mod, head, deptClass: "plain", headClass };
    }
    return { text: `${mod}${head}${suffix}`, mod, head, deptClass: "suffix", headClass };
  }
  const head = pickFrom(rng, v.deptHeads);
  return { text: `${mod}${head}`, mod, head, deptClass: "plain", headClass: "none" };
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

const P62_HEADS_HIGH_SET = new Set([
  "director", "officer", "president", "chief", "head", "vp", "evp", "svp", "gm",
  "chairman", "chairwoman", "chairperson", "partner", "founder", "co-founder",
  "owner", "principal", "controller", "treasurer", "superintendent",
  "ceo", "coo", "cfo", "cto", "cio", "cmo", "cso", "cpo", "cro", "clo",
  "chro", "ciso", "cdo", "cco", "cao"
]);

const P62_RANK_BANNED_HEADS_SET = new Set([
  "intern", "trainee", "clerk", "attendant", "foreman",
  "founder", "co-founder", "owner", "chairman", "chairwoman", "chairperson"
]);

function createEnTitleContext(rng, v) {
  const headsNonHigh = v.titleHeads.filter(h => !P62_HEADS_HIGH_SET.has(String(h).toLowerCase()));
  const rankHeads = v.titleHeads.filter(h => !P62_RANK_BANNED_HEADS_SET.has(String(h).toLowerCase()));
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

function createZhDeptContext(rng, v) {
  return {
    headDraws: {
      single: createDrawBag(rng, v.deptHeadClasses.single),
      compound: createDrawBag(rng, v.deptHeadClasses.compound)
    }
  };
}

function createZhTitleContext(rng, v) {
  return {
    headDraws: {
      mgmt: createDrawBag(rng, v.titleHeadClasses.mgmt),
      exec: createDrawBag(rng, v.titleHeadClasses.exec),
      pro: createDrawBag(rng, v.titleHeadClasses.pro),
      rank: createDrawBag(rng, v.titleHeadClasses.rank),
      st58: createDrawBag(rng, v.titleHeadClasses.st58)
    }
  };
}

function buildSingleTitle(rng, lang, excludeText, titleCtx, forceHeadClass) {
  const v = S53_VOCAB[lang];
  const enTitleCtx = lang === "en" ? titleCtx : null;
  if (lang === "en") {
    const headsNonHigh = enTitleCtx
      ? enTitleCtx.headsNonHigh
      : v.titleHeads.filter(h => !P62_HEADS_HIGH_SET.has(String(h).toLowerCase()));
    const rankHeads = enTitleCtx
      ? enTitleCtx.rankHeads
      : v.titleHeads.filter(h => !P62_RANK_BANNED_HEADS_SET.has(String(h).toLowerCase()));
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
  if (lang === "zh-CN" || lang === "zh-TW") {
    for (let tries = 0; tries < 20; tries++) {
      const headClass = forceHeadClass || pickWeighted(rng, ZH_TITLE_CLASS_WEIGHTS);
      const head = titleCtx
        ? titleCtx.headDraws[headClass]()
        : pickFrom(rng, v.titleHeadClasses[headClass]);
      const mod = headClass === "exec" ? "" : pickFrom(rng, v.titleModifiers);
      const text = `${mod}${head}`;
      if (text !== excludeText) {
        return { text, mod, head, headClass };
      }
    }
    const fallbackClasses = forceHeadClass ? [forceHeadClass] : ["mgmt", "pro", "rank", "st58", "exec"];
    for (const headClass of fallbackClasses) {
      for (const head of v.titleHeadClasses[headClass]) {
        if (headClass === "exec") {
          if (head !== excludeText) {
            return { text: head, mod: "", head, headClass };
          }
        } else {
          for (const mod of v.titleModifiers) {
            const text = `${mod}${head}`;
            if (text !== excludeText) {
              return { text, mod, head, headClass };
            }
          }
        }
      }
    }
    throw new Error(`${lang} buildSingleTitle 无法避开 excludeText`);
  }
  for (let tries = 0; tries < 20; tries++) {
    const mod = pickFrom(rng, v.titleModifiers);
    const head = pickFrom(rng, v.titleHeads);
    const text = `${mod}${head}`;
    if (text !== excludeText) {
      return { text, mod, head, headClass: "" };
    }
  }
  for (const mod of v.titleModifiers) {
    for (const head of v.titleHeads) {
      const text = `${mod}${head}`;
      if (text !== excludeText) {
        return { text, mod, head, headClass: "" };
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
  if (cand === "title_only" && (
    featList.includes("dept_title_one_line") ||
    featList.includes("title_before_dept") ||
    featList.includes("name_title_one_line")
  )) {
    return false;
  }
  if ((cand === "dept_title_one_line" || cand === "title_before_dept") && (
    featList.includes("title_only") ||
    featList.includes("name_title_one_line")
  )) {
    return false;
  }
  if (cand === "name_title_one_line" && (
    featList.includes("dept_title_one_line") ||
    featList.includes("title_before_dept") ||
    featList.includes("title_only") ||
    featList.includes("multi_title")
  )) {
    return false;
  }
  if (cand === "multi_title" && featList.includes("name_title_one_line")) {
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
        throw new Error(`特征下限无法满足: o/${lang}/${feat}`);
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

  // en 约 90、zh-CN / zh-TW 各约 75 张一行式卡片，zh 各预分配 30 张 name_title_one_line，同时保证不含 title_before_dept 下限与其余特征 >= 14
  const oneLineTarget = lang === "en" ? 90 : 75;
  const nameTitleTarget = (lang === "zh-CN" || lang === "zh-TW") ? 30 : 0;
  const deptFirstFloor = lang === "en" ? 80 : 65;

  const oneLineIndices = shuffleWithRng(rng, Array.from({ length: count }, (_, i) => i));
  for (let k = 0; k < oneLineTarget; k++) {
    featureSets[oneLineIndices[k]].push("dept_title_one_line");
  }
  for (let k = oneLineTarget; k < oneLineTarget + nameTitleTarget; k++) {
    featureSets[oneLineIndices[k]].push("name_title_one_line");
  }

  const remainingFeats = shuffleWithRng(
    rng,
    applicable.filter(f => f !== "dept_title_one_line" && f !== "name_title_one_line")
  );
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
      throw new Error(`特征下限无法满足: o/${lang}/${feat}`);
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
      if (cand === "dept_title_one_line" || cand === "name_title_one_line") continue;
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
    const isZh = lang === "zh-CN" || lang === "zh-TW";
    const enTitleCtx = lang === "en" ? createEnTitleContext(rng, v) : null;
    const zhDeptCtx = isZh ? createZhDeptContext(rng, v) : null;
    const zhTitleCtx = isZh ? createZhTitleContext(rng, v) : null;
    const seenHeadsSet = isZh ? new Set(v.seenHeads || []) : null;
    const seenLastNamesSet = isZh ? new Set(v.seenLastNames || []) : null;
    const forcedSt58Indices = new Set();
    if (isZh) {
      for (let idx = 0; idx < featAssignments.length; idx++) {
        if (featAssignments[idx].includes("name_title_one_line")) {
          forcedSt58Indices.add(idx);
          if (forcedSt58Indices.size >= 9) break;
        }
      }
      if (forcedSt58Indices.size < 9) {
        throw new Error(`name_title_one_line 强制 st58 数量不足 9: ${lang}=${forcedSt58Indices.size}`);
      }
    }

    for (let i = 0; i < count; i++) {
      const template_id = templates[i];
      const features = featAssignments[i];
      const pal = S53_PALETTES[Math.floor(rng() * S53_PALETTES.length)];

      // 姓名与公司选择（确保与基础公司名组合全局唯一）
      let lnObj, fnObj, coObj, fullNameStr, lastName, firstName, middleInitial = "", emailUser = "";
      let coDisplay = "";
      let enNameStr = "";

      for (let attempt = 0; attempt < 200; attempt++) {
        lnObj = isZh ? pickWeightedLastName(rng, v.lastNames) : pickFrom(rng, v.lastNames);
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
        deptMeta = buildDepartment(rng, lang, zhDeptCtx);
        deptStr = deptMeta.text;
      }

      const isOneLine = features.includes("dept_title_one_line");
      const isTitleBeforeDept = features.includes("title_before_dept");
      const deptClass = deptMeta ? deptMeta.deptClass : "none";
      const deptHeadClass = deptMeta ? (deptMeta.headClass || "none") : "none";

      const titleCtx = lang === "en" ? enTitleCtx : (isZh ? zhTitleCtx : null);
      const forcedHeadClass = forcedSt58Indices.has(i) ? "st58" : "";
      const ti1 = buildSingleTitle(rng, lang, "", titleCtx, forcedHeadClass);
      let ti2 = null;
      if (features.includes("multi_title")) {
        ti2 = buildSingleTitle(rng, lang, ti1.text, titleCtx, "");
      }
      const titleExpected = ti2 ? `${ti1.text}\n${ti2.text}` : ti1.text;
      const multiTitleInline = ti2 && (rng() < 0.45);
      const multiTitleSep = lang === "ja" || lang === "zh-CN" || lang === "zh-TW"
        ? pickFrom(rng, ["・", " / ", "、"])
        : pickFrom(rng, [" / ", " | ", ", "]);
      const deptTitleSep = pickDeptTitleSep(rng, lang, deptClass, isOneLine, isTitleBeforeDept);
      const deptSepKind = isOneLine ? DEPT_SEP_KIND_MAP[deptTitleSep] : "none";
      const nameTitleSep = features.includes("name_title_one_line")
        ? pickWeighted(rng, ZH_NAME_TITLE_SEP_WEIGHTS)
        : "";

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
        nameTitleSep,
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
        origin: "s53o",
        expected,
        render,
        _meta: {
          deptMod: deptMeta ? deptMeta.mod : "",
          deptHead: deptMeta ? deptMeta.head : "",
          deptClass,
          deptHeadClass,
          deptSepKind,
          titleMods: ti2 ? [ti1.mod, ti2.mod] : [ti1.mod],
          titleHeads: ti2 ? [ti1.head, ti2.head] : [ti1.head],
          titleHeadClass: ti2 ? [ti1.headClass || "", ti2.headClass || ""] : [ti1.headClass || ""],
          titleHeadSeen: Boolean(seenHeadsSet && (seenHeadsSet.has(ti1.head) || (ti2 && seenHeadsSet.has(ti2.head)))),
          deptHeadSeen: Boolean(seenHeadsSet && deptMeta && seenHeadsSet.has(deptMeta.head)),
          lastNameSeen: Boolean(seenLastNamesSet && seenLastNamesSet.has(lastName)),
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
  const oCases = buildSplitCases("o", S53_SEEDS.o, usedPairs);

  const shuffleRng = createRng(S53_SEEDS.shuffle);
  const shuffled = shuffleWithRng(shuffleRng, oCases);

  return shuffled.map((item, idx) => {
    const id = "s53o_" + String(idx + 1).padStart(4, "0");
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

  if (feats.includes("name_title_one_line")) {
    if (r.dept) lines.push({ text: r.dept, bold: false, role: "dept" });
  } else if (feats.includes("title_only")) {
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

function drawNameTitleOneLine(ctx, name, sepTitle, x, y, maxWidth, nameFontSize, titleFontSize, nameColor, titleColor, fontResolver, align = "left") {
  let nameFs = Math.max(20, nameFontSize);
  let titleFs = Math.max(20, titleFontSize);
  const measurePair = () => {
    setCanvasFont(ctx, nameFs, true, fontResolver);
    const nw = ctx.measureText(name).width;
    setCanvasFont(ctx, titleFs, true, fontResolver);
    const tw = ctx.measureText(sepTitle).width;
    return { nw, tw };
  };
  let { nw, tw } = measurePair();
  while (nw + tw > maxWidth && (nameFs > 20 || titleFs > 20)) {
    if (nameFs > 20) nameFs = Math.max(20, nameFs - 2);
    if (titleFs > 20 && nameFs - titleFs < 24) titleFs = Math.max(20, titleFs - 1);
    ({ nw, tw } = measurePair());
  }
  const totalW = nw + tw;
  let startX = x;
  if (align === "center") {
    startX = x - totalW / 2;
  } else if (align === "right") {
    startX = x - totalW;
  }
  ctx.textAlign = "left";
  setCanvasFont(ctx, nameFs, true, fontResolver);
  ctx.fillStyle = nameColor;
  ctx.fillText(name, startX, y);
  setCanvasFont(ctx, titleFs, true, fontResolver);
  ctx.fillStyle = titleColor;
  ctx.fillText(sepTitle, startX + nw, y);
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
  if (card.features.includes("name_title_one_line")) {
    drawNameTitleOneLine(
      ctx, r.name, `${r.nameTitleSep}${r.titles[0]}`,
      x, y, maxW, nameFs, roleFs, pal.primary, pal.secondary, fontResolver, align
    );
  } else {
    drawFittedText(ctx, r.name, x, y, maxW, nameFs, true, pal.primary, fontResolver, align);
  }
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
      if (card.features.includes("name_title_one_line")) {
        drawNameTitleOneLine(
          ctx, r.name, `${r.nameTitleSep}${r.titles[0]}`,
          110, 155, w - 220, r.nameFontSize, 28, pal.primary, pal.accent, fontResolver, "left"
        );
      } else {
        drawFittedText(ctx, r.name, 110, 155, w - 220, r.nameFontSize, true, pal.primary, fontResolver);
      }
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
    // 双角斜切几何装饰 + 内框 + 底栏（s53o 中全库照常参与轮转）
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
    byLangSet[c.lang] = byLangSet[c.lang] || { o: 0 };
    byLangSet[c.lang][c.set]++;

    byLangTemplate[c.lang] = byLangTemplate[c.lang] || {};
    byLangTemplate[c.lang][c.template_id] = (byLangTemplate[c.lang][c.template_id] || 0) + 1;

    byLangFeature[c.lang] = byLangFeature[c.lang] || {};
    for (const f of c.features) {
      byLangFeature[c.lang][f] = byLangFeature[c.lang][f] || { o: 0, total: 0 };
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
