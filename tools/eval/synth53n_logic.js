// P53n 合成名片生成器纯逻辑模块（不依赖 canvas，可在 Node require 或 vm 沙盒运行）
// 用法：
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/render53n.js tools/eval/output/s53n
//   P53_CANVAS=~/meishiire-ws/p53-node/node_modules/@napi-rs/canvas node tools/eval/validate53n.js tools/eval/output/s53n

const S53_SEEDS = {
  n: 5385,
  shuffle: 5386
};

const S53_LANGS = ["ja", "en", "zh-CN", "zh-TW"];
const S53_SETS = ["n"];
const S53_SET_QUOTAS = { n: 150 }; // 每语言 150，合计 600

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
const S53_VOCAB = /*P61_VOCAB_BEGIN*/ {
  "ja": {
    "lastNames": [
      {
        "t": "麻生",
        "r": "aso"
      },
      {
        "t": "荒井",
        "r": "arai"
      },
      {
        "t": "新垣",
        "r": "aragaki"
      },
      {
        "t": "栗飯原",
        "r": "aihara"
      },
      {
        "t": "青柳",
        "r": "aoyagi"
      },
      {
        "t": "赤松",
        "r": "akamatsu"
      },
      {
        "t": "秋本",
        "r": "akimoto"
      },
      {
        "t": "芥川",
        "r": "akutagawa"
      },
      {
        "t": "池内",
        "r": "ikeuchi"
      },
      {
        "t": "池谷",
        "r": "iketani"
      },
      {
        "t": "石垣",
        "r": "ishigaki"
      },
      {
        "t": "石塚",
        "r": "ishizuka"
      },
      {
        "t": "石山",
        "r": "ishiyama"
      },
      {
        "t": "出光",
        "r": "idemitsu"
      },
      {
        "t": "乾",
        "r": "inui"
      },
      {
        "t": "井口",
        "r": "iguchi"
      },
      {
        "t": "井田",
        "r": "ida"
      },
      {
        "t": "井手",
        "r": "ide"
      },
      {
        "t": "入江",
        "r": "irie"
      },
      {
        "t": "岩佐",
        "r": "iwasa"
      },
      {
        "t": "岩下",
        "r": "iwashita"
      },
      {
        "t": "岩瀬",
        "r": "iwase"
      },
      {
        "t": "潮田",
        "r": "ushioda"
      },
      {
        "t": "内村",
        "r": "uchimura"
      },
      {
        "t": "梅沢",
        "r": "umezawa"
      },
      {
        "t": "梅本",
        "r": "umemoto"
      },
      {
        "t": "浦野",
        "r": "urano"
      },
      {
        "t": "江崎",
        "r": "ezaki"
      },
      {
        "t": "海老原",
        "r": "ebihara"
      },
      {
        "t": "大岩",
        "r": "oiwa"
      },
      {
        "t": "大浦",
        "r": "oura"
      },
      {
        "t": "大江",
        "r": "oe"
      }
    ],
    "firstNames": [
      {
        "t": "明子",
        "r": "akiko"
      },
      {
        "t": "章雄",
        "r": "akio"
      },
      {
        "t": "篤史",
        "r": "atsushi"
      },
      {
        "t": "亜美",
        "r": "ami"
      },
      {
        "t": "勇太",
        "r": "yuta"
      },
      {
        "t": "育子",
        "r": "ikuko"
      },
      {
        "t": "一輝",
        "r": "kazuki"
      },
      {
        "t": "修司",
        "r": "shuji"
      },
      {
        "t": "和宏",
        "r": "kazuhiro"
      },
      {
        "t": "勝美",
        "r": "katsumi"
      },
      {
        "t": "雅也",
        "r": "masaya"
      },
      {
        "t": "雅子",
        "r": "masako"
      },
      {
        "t": "義明",
        "r": "yoshiaki"
      },
      {
        "t": "恭子",
        "r": "kyoko"
      },
      {
        "t": "謙二",
        "r": "kenji"
      },
      {
        "t": "孝明",
        "r": "takaaki"
      },
      {
        "t": "孝之",
        "r": "takayuki"
      },
      {
        "t": "幸子",
        "r": "sachiko"
      },
      {
        "t": "康夫",
        "r": "yasuo"
      },
      {
        "t": "弘子",
        "r": "hiroko"
      },
      {
        "t": "克彦",
        "r": "katsuhiko"
      },
      {
        "t": "咲希",
        "r": "saki"
      },
      {
        "t": "聡子",
        "r": "satoko"
      },
      {
        "t": "悟",
        "r": "satoru"
      },
      {
        "t": "繁樹",
        "r": "shigeki"
      },
      {
        "t": "忍",
        "r": "shinobu"
      },
      {
        "t": "淳一",
        "r": "junichi"
      },
      {
        "t": "淳史",
        "r": "atsushi"
      },
      {
        "t": "正一",
        "r": "shoichi"
      },
      {
        "t": "正彦",
        "r": "masahiko"
      },
      {
        "t": "昭夫",
        "r": "akio"
      },
      {
        "t": "信一",
        "r": "shinichi"
      }
    ],
    "companies": [
      {
        "base": "黒川計測機工",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Kurokawa Metrology Works Co., Ltd.",
        "domain": "kurokawa-metro.jp"
      },
      {
        "base": "白峰精密製作所",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Shiramine Precision Mfg. Corp.",
        "domain": "shiramine-mfg.co.jp"
      },
      {
        "base": "緑ヶ丘環境設計",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Midorigaoka Environmental Design Inc.",
        "domain": "midori-env.jp"
      },
      {
        "base": "神田橋物流倉庫",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kandabashi Logistics & Storage Ltd.",
        "domain": "kandabashi-logi.jp"
      },
      {
        "base": "潮見海洋調査",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Shiomi Marine Survey Co., Ltd.",
        "domain": "shiomi-marine.co.jp"
      },
      {
        "base": "高輪光学機器",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Takanawa Optical Instruments Inc.",
        "domain": "takanawa-opt.jp"
      },
      {
        "base": "若葉食品工業",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Wakaba Food Industries Co., Ltd.",
        "domain": "wakaba-foods.co.jp"
      },
      {
        "base": "常盤橋建材",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Tokiwabashi Building Materials Corp.",
        "domain": "tokiwabashi-bm.jp"
      },
      {
        "base": "星野電機工業",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Hoshino Electric Works Co., Ltd.",
        "domain": "hoshino-elec.co.jp"
      },
      {
        "base": "八重洲会計事務所",
        "suffix": "有限会社",
        "prefixSuffix": false,
        "en": "Yaesu Accounting Services Ltd.",
        "domain": "yaesu-acct.jp"
      },
      {
        "base": "千歳航空整備",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Chitose Aviation Maintenance Co., Ltd.",
        "domain": "chitose-av.co.jp"
      },
      {
        "base": "隅田川鉄工所",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Sumidagawa Iron Works Inc.",
        "domain": "sumida-iron.jp"
      },
      {
        "base": "武蔵野バイオ技研",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Musashino Bio Research Corp.",
        "domain": "musashino-bio.co.jp"
      },
      {
        "base": "中之島水産加工",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Nakanoshima Marine Processing Ltd.",
        "domain": "nakanoshima-mar.jp"
      },
      {
        "base": "富士見都市開発",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Fujimi Urban Development Inc.",
        "domain": "fujimi-urban.co.jp"
      },
      {
        "base": "京橋印刷工芸",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Kyobashi Print & Craft Co., Ltd.",
        "domain": "kyobashi-print.jp"
      },
      {
        "base": "名城精密金型",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Meijo Precision Die Corp.",
        "domain": "meijo-die.co.jp"
      },
      {
        "base": "博多港湾荷役",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Hakata Port Stevedoring Ltd.",
        "domain": "hakata-port.jp"
      },
      {
        "base": "札幌寒冷地設備",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Sapporo Cold Climate Systems Inc.",
        "domain": "sapporo-ccs.co.jp"
      },
      {
        "base": "横浜港海運代理",
        "suffix": "株式会社",
        "prefixSuffix": false,
        "en": "Yokohama Port Agency Co., Ltd.",
        "domain": "yokohama-pa.jp"
      },
      {
        "base": "霞が関政策総研",
        "suffix": "株式会社",
        "prefixSuffix": true,
        "en": "Kasumigaseki Policy Institute Inc.",
        "domain": "kasumi-policy.co.jp"
      },
      {
        "base": "六本木音響工房",
        "suffix": "合同会社",
        "prefixSuffix": false,
        "en": "Roppongi Acoustic Studio LLC",
        "domain": "roppongi-ac.jp"
      }
    ],
    "deptModifiers": [
      "都市整備",
      "精密測定",
      "海洋調査",
      "物流統括",
      "社会基盤",
      "航空整備",
      "資源循環",
      "地域連携",
      "品質検証",
      "防災対策",
      "施設保全",
      "設備稼働"
    ],
    "deptHeads": [
      "企画局",
      "開発局",
      "営業局",
      "総務課",
      "経理課",
      "業務課",
      "製造課"
    ],
    "titleModifiers": [
      "専門",
      "特別",
      "常任",
      "駐在",
      "派遣",
      "現場",
      "環境",
      "調査"
    ],
    "titleHeads": [
      "副所長",
      "班長",
      "作業長",
      "職長",
      "推進役",
      "執行役",
      "監督",
      "検査員",
      "調査員"
    ],
    "bilingualTitles": [
      "Lead Metrology Specialist",
      "Principal Process Advisor",
      "Field Safety Coordinator",
      "Plant Reliability Lead",
      "Senior Tooling Technician",
      "Regional Freight Planner",
      "Site Inspection Supervisor",
      "Marine Survey Officer",
      "Quality Control Examiner",
      "Facilities Maintenance Lead"
    ],
    "slogans": [
      "確かな計測が、未来の品質をつくる",
      "現場の声に寄り添う、ものづくりの力",
      "精度へのこだわりを、すべての製品へ",
      "地域と社会を結ぶ、確かな物流網",
      "自然との調和を目指した技術革新",
      "誠実な対話から生まれる、長く続く信頼"
    ],
    "addresses": [
      {
        "line1": "〒103-0027 東京都中央区日本橋1-4-1",
        "line2": "日本橋一丁目ビル 9F",
        "telPre": "03-",
        "mobPre": "080-"
      },
      {
        "line1": "〒105-0001 東京都港区虎ノ門1-23-1",
        "line2": "虎ノ門ヒルズ森タワー 18F",
        "telPre": "03-",
        "mobPre": "070-"
      },
      {
        "line1": "〒108-0075 東京都港区港南2-15-1",
        "line2": "品川インターシティA棟 11F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒160-0023 東京都新宿区西新宿2-1-1",
        "line2": "新宿三井ビルディング 22F",
        "telPre": "03-",
        "mobPre": "090-"
      },
      {
        "line1": "〒530-0005 大阪府大阪市北区中之島3-2-4",
        "line2": "中之島フェスティバルタワー 20F",
        "telPre": "06-",
        "mobPre": "080-"
      },
      {
        "line1": "〒541-0053 大阪府大阪市中央区本町3-5-7",
        "line2": "御堂筋本町ビル 9F",
        "telPre": "06-",
        "mobPre": "090-"
      },
      {
        "line1": "〒542-0076 大阪府大阪市中央区難波5-1-60",
        "line2": "なんばスカイオ 15F",
        "telPre": "06-",
        "mobPre": "080-"
      },
      {
        "line1": "〒545-6001 大阪府大阪市阿倍野区阿倍野筋1-1-43",
        "line2": "あべのハルカス 28F",
        "telPre": "06-",
        "mobPre": "070-"
      },
      {
        "line1": "〒532-0003 大阪府大阪市淀川区宮原3-4-30",
        "line2": "ニッセイ新大阪ビル 11F",
        "telPre": "06-",
        "mobPre": "090-"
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
        "Apron",
        "Balsa",
        "Banner",
        "Belfry",
        "Blanket",
        "Bonfire",
        "Bonnet",
        "Bridle",
        "Broom",
        "Bucket",
        "Bungalow",
        "Burrow",
        "Butter",
        "Cabin",
        "Camel",
        "Camphor",
        "Canary",
        "Canopy",
        "Canvas",
        "Carpet"
      ],
      "func": [
        "Trade",
        "Asset",
        "Fleet",
        "Media",
        "Cargo",
        "Lease",
        "Store",
        "Route",
        "Craft",
        "Print",
        "Steel",
        "Pulse",
        "Scale",
        "Trust",
        "Yield",
        "Smart",
        "Logic",
        "Cyber",
        "Voice",
        "Video",
        "Image",
        "Sound",
        "Light",
        "Power"
      ],
      "level": [
        "Fourth",
        "Fifth",
        "Grade",
        "Tier",
        "Class",
        "Elite",
        "Outer",
        "Inner",
        "Upper",
        "Lower",
        "Ultra",
        "Micro"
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
      "Calloway",
      "Kessler",
      "Langley",
      "Taggart",
      "Underhill",
      "Wakefield",
      "Yarbrough",
      "Faraday",
      "Garrison",
      "Hargrove",
      "Judd",
      "Kendrick",
      "Latham",
      "Norwood",
      "Osborne",
      "Sargent",
      "Yeager",
      "Bradford",
      "Dennison",
      "Goddard",
      "Hathaway",
      "Inman",
      "Kinsley",
      "Lockwood",
      "Northrup",
      "Osgood",
      "Pritchard",
      "Quinlan",
      "Shepherd",
      "Townsend",
      "Usher",
      "Vaughan"
    ],
    "firstNames": [
      "Tessa",
      "Uriah",
      "Ximena",
      "Yusuf",
      "Abram",
      "Delia",
      "Emmett",
      "Lorelei",
      "Reid",
      "Tobias",
      "Una",
      "Willa",
      "Clarissa",
      "Hector",
      "Lachlan",
      "Quinn",
      "Serena",
      "Zane",
      "Corbin",
      "Daria",
      "Laurel",
      "Paloma",
      "Raphael",
      "Zelda",
      "Fabian",
      "Jonas",
      "Kendra",
      "Leander",
      "Madeline",
      "Noel",
      "Percy",
      "Rhiannon"
    ],
    "middleInitials": [
      "E.T.",
      "H.L.",
      "M.D.",
      "P.C.",
      "T.A.",
      "W.E.",
      "D.S.",
      "E.W.",
      "F.H.",
      "G.K.",
      "K.B.",
      "L.C.",
      "M.G."
    ],
    "companies": [
      {
        "base": "Northbridge Foundry",
        "suffix": "Inc.",
        "domain": "northbridgefoundry.com"
      },
      {
        "base": "Redwood Meridian",
        "suffix": "LLC",
        "domain": "redwoodmeridian.com"
      },
      {
        "base": "Copperfield Valve",
        "suffix": "Corp.",
        "domain": "copperfieldvalve.com"
      },
      {
        "base": "Silvercreek Optics",
        "suffix": "Inc.",
        "domain": "silvercreekoptics.com"
      },
      {
        "base": "Ironbark Timber",
        "suffix": "Co.",
        "domain": "ironbarktimber.com"
      },
      {
        "base": "Clearwater Dredging",
        "suffix": "LLC",
        "domain": "clearwaterdredge.com"
      },
      {
        "base": "Stonegate Masonry",
        "suffix": "Inc.",
        "domain": "stonegatemasonry.com"
      },
      {
        "base": "Windward Rigging",
        "suffix": "Corp.",
        "domain": "windwardrigging.com"
      },
      {
        "base": "Bramblewood Packaging",
        "suffix": "LLC",
        "domain": "bramblewoodpack.com"
      },
      {
        "base": "Oakridge Tooling",
        "suffix": "Inc.",
        "domain": "oakridgetooling.com"
      },
      {
        "base": "Beaconhill Freight",
        "suffix": "Co.",
        "domain": "beaconhillfreight.com"
      },
      {
        "base": "Maplewood Millwork",
        "suffix": "LLC",
        "domain": "maplewoodmill.com"
      },
      {
        "base": "Coldspring Hydraulics",
        "suffix": "Inc.",
        "domain": "coldspringhyd.com"
      },
      {
        "base": "Harborview Chandlery",
        "suffix": "Ltd.",
        "domain": "harborviewchand.com"
      },
      {
        "base": "Sunridge Agronomy",
        "suffix": "Corp.",
        "domain": "sunridgeagronomy.com"
      },
      {
        "base": "Ashford Bearings",
        "suffix": "Inc.",
        "domain": "ashfordbearings.com"
      },
      {
        "base": "Brookstone Ceramics",
        "suffix": "LLC",
        "domain": "brookstoneceram.com"
      },
      {
        "base": "Ridgecrest Surveying",
        "suffix": "Inc.",
        "domain": "ridgecrestsurv.com"
      },
      {
        "base": "Saltmarsh Fisheries",
        "suffix": "Co.",
        "domain": "saltmarshfish.com"
      },
      {
        "base": "Briarcliff Textiles",
        "suffix": "Ltd.",
        "domain": "briarclifftex.com"
      },
      {
        "base": "Timberline Cranes",
        "suffix": "Inc.",
        "domain": "timberlinecranes.com"
      },
      {
        "base": "Riverbend Aggregates",
        "suffix": "LLC",
        "domain": "riverbendagg.com"
      }
    ],
    "deptModifiers": [
      "Grid",
      "Marine",
      "Optics",
      "Carbon",
      "Thermal",
      "Transit",
      "Textile",
      "Alloy",
      "Ceramic",
      "Polymer",
      "Photon",
      "Seismic"
    ],
    "deptHeads": [
      "Crew",
      "Post",
      "Yard",
      "Bay",
      "Ring",
      "Node",
      "Pool"
    ],
    "slogans": [
      "Precision metalwork built for decades",
      "Steady logistics across every mile",
      "Crafted timber from managed forests",
      "Reliable hydraulics under heavy load",
      "Honest stonework laid to last",
      "Clean glazing for bright workplaces"
    ],
    "addresses": [
      {
        "line1": "111 S Main St, Suite 800",
        "line2": "Salt Lake City, UT 84111",
        "telPre": "+1 801-555-",
        "mobPre": "+1 801-890-"
      },
      {
        "line1": "150 Fourth Ave N, Suite 1300",
        "line2": "Nashville, TN 37219",
        "telPre": "+1 615-555-",
        "mobPre": "+1 615-890-"
      },
      {
        "line1": "111 Monument Cir, Suite 1600",
        "line2": "Indianapolis, IN 46204",
        "telPre": "+1 317-555-",
        "mobPre": "+1 317-890-"
      },
      {
        "line1": "525 William Penn Pl, Suite 1000",
        "line2": "Pittsburgh, PA 15219",
        "telPre": "+1 412-555-",
        "mobPre": "+1 412-890-"
      },
      {
        "line1": "390 N Orange Ave, Suite 1400",
        "line2": "Orlando, FL 32801",
        "telPre": "+1 407-555-",
        "mobPre": "+1 407-890-"
      },
      {
        "line1": "150 Fayetteville St, Suite 900",
        "line2": "Raleigh, NC 27601",
        "telPre": "+1 919-555-",
        "mobPre": "+1 919-890-"
      },
      {
        "line1": "211 N Broadway, Suite 1500",
        "line2": "St. Louis, MO 63102",
        "telPre": "+1 314-555-",
        "mobPre": "+1 314-890-"
      },
      {
        "line1": "1200 Main St, Suite 1800",
        "line2": "Kansas City, MO 64105",
        "telPre": "+1 816-555-",
        "mobPre": "+1 816-890-"
      },
      {
        "line1": "400 W Market St, Suite 1100",
        "line2": "Louisville, KY 40202",
        "telPre": "+1 502-555-",
        "mobPre": "+1 502-890-"
      }
    ],
    "titleModifiers": [
      "Apron",
      "Balsa",
      "Banner",
      "Belfry",
      "Blanket",
      "Bonfire",
      "Bonnet",
      "Bridle",
      "Broom",
      "Bucket",
      "Bungalow",
      "Burrow",
      "Butter",
      "Cabin",
      "Camel",
      "Camphor",
      "Canary",
      "Canopy",
      "Canvas",
      "Carpet",
      "Trade",
      "Asset",
      "Fleet",
      "Media",
      "Cargo",
      "Lease",
      "Store",
      "Route",
      "Craft",
      "Print",
      "Steel",
      "Pulse",
      "Scale",
      "Trust",
      "Yield",
      "Smart",
      "Logic",
      "Cyber",
      "Voice",
      "Video",
      "Image",
      "Sound",
      "Light",
      "Power",
      "Fourth",
      "Fifth",
      "Grade",
      "Tier",
      "Class",
      "Elite",
      "Outer",
      "Inner",
      "Upper",
      "Lower",
      "Ultra",
      "Micro",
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
        "t": "丰",
        "r": "feng"
      },
      {
        "t": "戈",
        "r": "ge"
      },
      {
        "t": "居",
        "r": "ju"
      },
      {
        "t": "况",
        "r": "kuang"
      },
      {
        "t": "匡",
        "r": "kuang"
      },
      {
        "t": "乐",
        "r": "le"
      },
      {
        "t": "楼",
        "r": "lou"
      },
      {
        "t": "麦",
        "r": "mai"
      },
      {
        "t": "农",
        "r": "nong"
      },
      {
        "t": "时",
        "r": "shi"
      },
      {
        "t": "艾",
        "r": "ai"
      },
      {
        "t": "贲",
        "r": "ben"
      },
      {
        "t": "别",
        "r": "bie"
      },
      {
        "t": "宾",
        "r": "bin"
      },
      {
        "t": "伯",
        "r": "bo"
      },
      {
        "t": "步",
        "r": "bu"
      },
      {
        "t": "操",
        "r": "cao"
      },
      {
        "t": "晁",
        "r": "chao"
      },
      {
        "t": "巢",
        "r": "chao"
      },
      {
        "t": "谌",
        "r": "chen"
      },
      {
        "t": "承",
        "r": "cheng"
      },
      {
        "t": "迟",
        "r": "chi"
      },
      {
        "t": "崇",
        "r": "chong"
      },
      {
        "t": "初",
        "r": "chu"
      },
      {
        "t": "楚",
        "r": "chu"
      },
      {
        "t": "慈",
        "r": "ci"
      },
      {
        "t": "丛",
        "r": "cong"
      },
      {
        "t": "刀",
        "r": "dao"
      },
      {
        "t": "到",
        "r": "dao"
      },
      {
        "t": "道",
        "r": "dao"
      },
      {
        "t": "德",
        "r": "de"
      },
      {
        "t": "邸",
        "r": "di"
      }
    ],
    "firstNames": [
      {
        "t": "安邦",
        "r": "anbang"
      },
      {
        "t": "北辰",
        "r": "beichen"
      },
      {
        "t": "滨海",
        "r": "binhai"
      },
      {
        "t": "伯涛",
        "r": "botao"
      },
      {
        "t": "昌平",
        "r": "changping"
      },
      {
        "t": "长征",
        "r": "changzheng"
      },
      {
        "t": "春晓",
        "r": "chunxiao"
      },
      {
        "t": "丹青",
        "r": "danqing"
      },
      {
        "t": "德胜",
        "r": "desheng"
      },
      {
        "t": "登科",
        "r": "dengke"
      },
      {
        "t": "栋梁",
        "r": "dongliang"
      },
      {
        "t": "恩泽",
        "r": "enze"
      },
      {
        "t": "凤鸣",
        "r": "fengming"
      },
      {
        "t": "富强",
        "r": "fuqiang"
      },
      {
        "t": "耕耘",
        "r": "gengyun"
      },
      {
        "t": "公明",
        "r": "gongming"
      },
      {
        "t": "光辉",
        "r": "guanghui"
      },
      {
        "t": "国柱",
        "r": "guozhu"
      },
      {
        "t": "海波",
        "r": "haibo"
      },
      {
        "t": "含笑",
        "r": "hanxiao"
      },
      {
        "t": "汉林",
        "r": "hanlin"
      },
      {
        "t": "恒远",
        "r": "hengyuan"
      },
      {
        "t": "红霞",
        "r": "hongxia"
      },
      {
        "t": "宏图",
        "r": "hongtu"
      },
      {
        "t": "华清",
        "r": "huaqing"
      },
      {
        "t": "怀民",
        "r": "huaimin"
      },
      {
        "t": "焕然",
        "r": "huanran"
      },
      {
        "t": "继业",
        "r": "jiye"
      },
      {
        "t": "家驹",
        "r": "jiaju"
      },
      {
        "t": "嘉禾",
        "r": "jiahe"
      },
      {
        "t": "建功",
        "r": "jiangong"
      },
      {
        "t": "剑锋",
        "r": "jianfeng"
      }
    ],
    "enFirstNames": [
      "Abel",
      "Dana",
      "Faye",
      "Gene",
      "Hope",
      "Joan",
      "Kent",
      "Lois",
      "Mark",
      "Nell",
      "Omar",
      "Paul",
      "Rose",
      "Sean"
    ],
    "companies": [
      {
        "base": "云港检测站",
        "suffix": "有限公司",
        "en": "Yungang Testing Station Co., Ltd.",
        "domain": "yungangtest.cn"
      },
      {
        "base": "蓝天测绘队",
        "suffix": "有限公司",
        "en": "Blue Sky Surveying Team Co., Ltd.",
        "domain": "blueskysurv.cn"
      },
      {
        "base": "星河经贸办",
        "suffix": "有限公司",
        "en": "Xinghe Trade Services Co., Ltd.",
        "domain": "xinghetrade.cn"
      },
      {
        "base": "华东勘察队",
        "suffix": "有限责任公司",
        "en": "Huadong Survey Crew Ltd.",
        "domain": "huadongsurv.cn"
      },
      {
        "base": "绿洲监测站",
        "suffix": "有限公司",
        "en": "Oasis Monitoring Station Co., Ltd.",
        "domain": "oasismonitor.cn"
      },
      {
        "base": "江南招商办",
        "suffix": "有限公司",
        "en": "Jiangnan Investment Liaison Ltd.",
        "domain": "jiangnaninv.cn"
      },
      {
        "base": "北辰施工队",
        "suffix": "有限公司",
        "en": "Example Construction Crew Co., Ltd.",
        "domain": "examplecrew.cn"
      },
      {
        "base": "海风气象站",
        "suffix": "有限公司",
        "en": "Haifeng Weather Station Ltd.",
        "domain": "haifengmet.cn"
      },
      {
        "base": "长虹督导办",
        "suffix": "有限公司",
        "en": "Changhong Inspection Office Co., Ltd.",
        "domain": "changhonginsp.cn"
      },
      {
        "base": "锦绣救援队",
        "suffix": "有限公司",
        "en": "Jinxiu Rescue Squad Co., Ltd.",
        "domain": "jinxiurescue.cn"
      },
      {
        "base": "青山水文站",
        "suffix": "有限公司",
        "en": "Qingshan Hydro Station Ltd.",
        "domain": "qingshanhyd.cn"
      },
      {
        "base": "金桥筹备办",
        "suffix": "有限公司",
        "en": "Jinqiao Project Office Co., Ltd.",
        "domain": "jinqiaoproj.cn"
      },
      {
        "base": "松柏水利工程",
        "suffix": "有限公司",
        "en": "Songbai Water Engineering Co., Ltd.",
        "domain": "songbaiwater.cn"
      },
      {
        "base": "天坛精密仪器",
        "suffix": "股份有限公司",
        "en": "Tiantan Precision Instruments Corp.",
        "domain": "tiantaninst.cn"
      },
      {
        "base": "黄浦航运代理",
        "suffix": "有限公司",
        "en": "Huangpu Shipping Agency Ltd.",
        "domain": "huangpuship.cn"
      },
      {
        "base": "紫金山光学",
        "suffix": "有限公司",
        "en": "Zijinshan Optics Co., Ltd.",
        "domain": "zijinoptics.cn"
      },
      {
        "base": "钱塘纺织机械",
        "suffix": "股份有限公司",
        "en": "Qiantang Textile Machinery Corp.",
        "domain": "qiantangtex.cn"
      },
      {
        "base": "珠江冷链物流",
        "suffix": "有限公司",
        "en": "Zhujiang Cold Chain Logistics Ltd.",
        "domain": "zhujiangcold.cn"
      },
      {
        "base": "峨眉生物发酵",
        "suffix": "有限公司",
        "en": "Emei Bio-Fermentation Co., Ltd.",
        "domain": "emeibioferm.cn"
      },
      {
        "base": "太行重工铸造",
        "suffix": "有限责任公司",
        "en": "Taihang Heavy Foundry Ltd.",
        "domain": "taihangcast.cn"
      },
      {
        "base": "洞庭淡水养殖",
        "suffix": "有限公司",
        "en": "Dongting Aquaculture Co., Ltd.",
        "domain": "dongtingaqua.cn"
      },
      {
        "base": "鄱阳陶瓷烧制",
        "suffix": "有限公司",
        "en": "Poyang Ceramic Kilns Ltd.",
        "domain": "poyangkilns.cn"
      }
    ],
    "deptModifiers": [
      "生态",
      "核电",
      "航空",
      "水利",
      "测绘",
      "安防",
      "仓储",
      "港口",
      "铁路",
      "矿产",
      "农林",
      "气象"
    ],
    "deptHeads": [
      "作业队",
      "勘探队",
      "监测站",
      "督查办",
      "招商办",
      "业务科室",
      "行政办公厅"
    ],
    "titleModifiers": [
      "分管",
      "值班",
      "带班",
      "特派",
      "巡回",
      "跟线",
      "一线班",
      "工艺"
    ],
    "titleHeads": [
      "站长",
      "队长",
      "副站长",
      "分站长",
      "总队长",
      "大队长",
      "副队长",
      "总领队",
      "副领队"
    ],
    "bilingualTitles": [
      "Senior Field Station Chief",
      "Regional Survey Team Leader",
      "Principal Metrology Engineer",
      "Lead Hydrology Inspector",
      "Cold Chain Operations Lead",
      "Port Tugboat Dispatch Chief",
      "Subsea Cable Project Lead",
      "Solar Mount Design Advisor",
      "Ceramic Kiln Process Lead"
    ],
    "slogans": [
      "精益求精做实业，脚踏实地谋发展",
      "严守质量生命线，筑牢安全防火墙",
      "以毫米级精度，服务现代化工程",
      "扎根生产一线，锤炼过硬本领",
      "诚信立企百年计，匠心铸就精品路",
      "科技赋能传统产业，绿色引领未来"
    ],
    "addresses": [
      {
        "line1": "北京市丰台区丽泽路16号院",
        "line2": "汇亚大厦 15层",
        "telPre": "010-",
        "mobPre": "+86 135-"
      },
      {
        "line1": "北京市大兴区荣华中路8号",
        "line2": "力宝广场写字楼 10层",
        "telPre": "010-",
        "mobPre": "+86 150-"
      },
      {
        "line1": "北京市通州区新华东街289号",
        "line2": "运河商务中心 6层",
        "telPre": "010-",
        "mobPre": "+86 158-"
      },
      {
        "line1": "北京市顺义区空港泰安园6号",
        "line2": "航空产业大厦 5层",
        "telPre": "010-",
        "mobPre": "+86 188-"
      },
      {
        "line1": "上海市黄浦区南京西路388号",
        "line2": "仙乐斯广场 16层",
        "telPre": "021-",
        "mobPre": "+86 139-"
      },
      {
        "line1": "上海市徐汇区漕溪北路331号",
        "line2": "中金国际广场 14层",
        "telPre": "021-",
        "mobPre": "+86 137-"
      },
      {
        "line1": "上海市杨浦区淞沪路303号",
        "line2": "创智天地广场 8层",
        "telPre": "021-",
        "mobPre": "+86 150-"
      },
      {
        "line1": "上海市闵行区申虹路958号",
        "line2": "富力中心 7层",
        "telPre": "021-",
        "mobPre": "+86 188-"
      },
      {
        "line1": "广东省深圳市福田区深南大道6008号",
        "line2": "特区报业大厦 17层",
        "telPre": "0755-",
        "mobPre": "+86 138-"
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
        "t": "豐",
        "r": "feng"
      },
      {
        "t": "戈",
        "r": "ko"
      },
      {
        "t": "居",
        "r": "chu"
      },
      {
        "t": "況",
        "r": "kuang"
      },
      {
        "t": "匡",
        "r": "kuang"
      },
      {
        "t": "樓",
        "r": "lou"
      },
      {
        "t": "農",
        "r": "nung"
      },
      {
        "t": "談",
        "r": "tan"
      },
      {
        "t": "衛",
        "r": "wei"
      },
      {
        "t": "鄔",
        "r": "wu"
      },
      {
        "t": "遊",
        "r": "yu"
      },
      {
        "t": "艾",
        "r": "ai"
      },
      {
        "t": "貝",
        "r": "pei"
      },
      {
        "t": "別",
        "r": "pieh"
      },
      {
        "t": "賓",
        "r": "pin"
      },
      {
        "t": "伯",
        "r": "po"
      },
      {
        "t": "步",
        "r": "pu"
      },
      {
        "t": "操",
        "r": "tsao"
      },
      {
        "t": "晁",
        "r": "chao"
      },
      {
        "t": "巢",
        "r": "chao"
      },
      {
        "t": "諶",
        "r": "chen"
      },
      {
        "t": "承",
        "r": "cheng"
      },
      {
        "t": "遲",
        "r": "chih"
      },
      {
        "t": "崇",
        "r": "chung"
      },
      {
        "t": "初",
        "r": "chu"
      },
      {
        "t": "楚",
        "r": "chu"
      },
      {
        "t": "慈",
        "r": "tzu"
      },
      {
        "t": "叢",
        "r": "tsung"
      },
      {
        "t": "刀",
        "r": "tao"
      },
      {
        "t": "到",
        "r": "tao"
      },
      {
        "t": "道",
        "r": "tao"
      },
      {
        "t": "德",
        "r": "te"
      }
    ],
    "firstNames": [
      {
        "t": "安邦",
        "r": "anpang"
      },
      {
        "t": "寶柱",
        "r": "paochu"
      },
      {
        "t": "北辰",
        "r": "peichen"
      },
      {
        "t": "濱海",
        "r": "pinhai"
      },
      {
        "t": "冰潔",
        "r": "pingchieh"
      },
      {
        "t": "伯濤",
        "r": "potao"
      },
      {
        "t": "昌平",
        "r": "changping"
      },
      {
        "t": "長征",
        "r": "changcheng"
      },
      {
        "t": "春曉",
        "r": "chunhsiao"
      },
      {
        "t": "翠華",
        "r": "tsuihua"
      },
      {
        "t": "丹青",
        "r": "tanching"
      },
      {
        "t": "德勝",
        "r": "tesheng"
      },
      {
        "t": "登科",
        "r": "tengko"
      },
      {
        "t": "棟樑",
        "r": "tungliang"
      },
      {
        "t": "恩澤",
        "r": "entse"
      },
      {
        "t": "豐收",
        "r": "fengshou"
      },
      {
        "t": "鳳鳴",
        "r": "fengming"
      },
      {
        "t": "富強",
        "r": "fuchiang"
      },
      {
        "t": "剛強",
        "r": "kangchiang"
      },
      {
        "t": "耕耘",
        "r": "kengyun"
      },
      {
        "t": "公明",
        "r": "kungming"
      },
      {
        "t": "光輝",
        "r": "kuanghui"
      },
      {
        "t": "國柱",
        "r": "kuochu"
      },
      {
        "t": "海波",
        "r": "haipo"
      },
      {
        "t": "含笑",
        "r": "hanhsiao"
      },
      {
        "t": "漢林",
        "r": "hanlin"
      },
      {
        "t": "恆遠",
        "r": "hengyuan"
      },
      {
        "t": "紅霞",
        "r": "hunghsia"
      },
      {
        "t": "宏圖",
        "r": "hungtu"
      },
      {
        "t": "華清",
        "r": "huaching"
      },
      {
        "t": "懷民",
        "r": "huaimin"
      },
      {
        "t": "煥然",
        "r": "huanjan"
      }
    ],
    "enFirstNames": [
      "Abel",
      "Dana",
      "Faye",
      "Gene",
      "Hope",
      "Joan",
      "Kent",
      "Lois",
      "Mark",
      "Nell",
      "Omar",
      "Paul",
      "Rose",
      "Sean"
    ],
    "companies": [
      {
        "base": "飛鷹勘測隊",
        "suffix": "有限公司",
        "en": "Feiying Survey Team Ltd.",
        "domain": "feiyingsurv.tw"
      },
      {
        "base": "港灣氣象站",
        "suffix": "股份有限公司",
        "en": "Harbor Weather Station Corp.",
        "domain": "harborwx.tw"
      },
      {
        "base": "遠景經貿辦",
        "suffix": "有限公司",
        "en": "Yuanjing Trade Office Ltd.",
        "domain": "yuanjingtrd.tw"
      },
      {
        "base": "青嶼救援隊",
        "suffix": "有限公司",
        "en": "Qingyu Rescue Squad Ltd.",
        "domain": "qingyuresc.tw"
      },
      {
        "base": "東岸水文站",
        "suffix": "股份有限公司",
        "en": "Eastcoast Hydro Station Corp.",
        "domain": "eastcoasthyd.tw"
      },
      {
        "base": "天際工商辦",
        "suffix": "有限公司",
        "en": "Tianji Commerce Liaison Ltd.",
        "domain": "tianjilia.tw"
      },
      {
        "base": "山嵐測繪隊",
        "suffix": "有限公司",
        "en": "Shanlan Mapping Crew Ltd.",
        "domain": "shanlanmap.tw"
      },
      {
        "base": "南岬觀測站",
        "suffix": "有限公司",
        "en": "Nanjia Observation Post Ltd.",
        "domain": "nanjiaobs.tw"
      },
      {
        "base": "新陽專案辦",
        "suffix": "有限公司",
        "en": "Xinyang Project Office Ltd.",
        "domain": "xinyangproj.tw"
      },
      {
        "base": "藍海巡檢隊",
        "suffix": "股份有限公司",
        "en": "Blue Ocean Patrol Corp.",
        "domain": "bluepatrol.tw"
      },
      {
        "base": "綠島檢驗站",
        "suffix": "有限公司",
        "en": "Green Island Lab Station Ltd.",
        "domain": "greenislab.tw"
      },
      {
        "base": "金門聯檢辦",
        "suffix": "有限公司",
        "en": "Kinmen Joint Office Ltd.",
        "domain": "kinmenjoint.tw"
      },
      {
        "base": "大甲精密齒輪",
        "suffix": "股份有限公司",
        "en": "Dajia Precision Gears Corp.",
        "domain": "dajiagear.tw"
      },
      {
        "base": "彰化紡織染整",
        "suffix": "有限公司",
        "en": "Changhua Textile Dyeing Ltd.",
        "domain": "changhuady.tw"
      },
      {
        "base": "鹿港木雕工藝",
        "suffix": "有限公司",
        "en": "Lukang Woodcarving Studio Ltd.",
        "domain": "lukangwood.tw"
      },
      {
        "base": "鶯歌陶瓷窯業",
        "suffix": "股份有限公司",
        "en": "Yingge Ceramic Kilns Corp.",
        "domain": "yinggekiln.tw"
      },
      {
        "base": "三峽茶業精製",
        "suffix": "有限公司",
        "en": "Sanxia Tea Refining Ltd.",
        "domain": "sanxiatea.tw"
      },
      {
        "base": "淡水航運碼頭",
        "suffix": "有限公司",
        "en": "Tamsui Harbor Pier Ltd.",
        "domain": "tamsuipier.tw"
      },
      {
        "base": "基隆冷凍漁業",
        "suffix": "股份有限公司",
        "en": "Keelung Cold Fishery Corp.",
        "domain": "keelungfish.tw"
      },
      {
        "base": "蘇澳造船修護",
        "suffix": "有限公司",
        "en": "Suao Ship Repair Ltd.",
        "domain": "suaoship.tw"
      },
      {
        "base": "花蓮大理石材",
        "suffix": "股份有限公司",
        "en": "Hualien Marble Stone Corp.",
        "domain": "hualienmarb.tw"
      },
      {
        "base": "臺東釋迦果園",
        "suffix": "有限公司",
        "en": "Taitung Sugar-Apple Farms Ltd.",
        "domain": "taitungfarm.tw"
      }
    ],
    "deptModifiers": [
      "生態",
      "核能",
      "水利",
      "測繪",
      "安控",
      "倉儲",
      "港務",
      "鐵道",
      "礦業",
      "農林",
      "氣象",
      "環保"
    ],
    "deptHeads": [
      "作業隊",
      "勘探隊",
      "檢驗站",
      "觀測站",
      "綜合辦",
      "業務科室",
      "行政辦公廳"
    ],
    "titleModifiers": [
      "分管",
      "駐外",
      "專職",
      "兼職",
      "帶班",
      "特派",
      "巡迴",
      "跟線"
    ],
    "titleHeads": [
      "站長",
      "隊長",
      "副站長",
      "分站長",
      "總隊長",
      "大隊長",
      "副隊長",
      "總領隊",
      "副領隊"
    ],
    "bilingualTitles": [
      "Senior Field Station Chief",
      "Regional Survey Team Leader",
      "Principal Metrology Engineer",
      "Lead Hydrology Inspector",
      "Cold Chain Operations Lead",
      "Port Tugboat Dispatch Chief",
      "Subsea Cable Project Lead",
      "Solar Mount Design Advisor",
      "Ceramic Kiln Process Lead"
    ],
    "slogans": [
      "精益求精做實業，腳踏實地謀發展",
      "嚴守品質生命線，築牢工安防火牆",
      "以毫米級精度，服務現代化工程",
      "深耕製造現場，鍛造過硬工藝",
      "誠信立業百年計，匠心鑄就精品路",
      "科技賦能傳統工藝，綠色引領未來"
    ],
    "addresses": [
      {
        "line1": "臺北市大安區敦化南路二段99號",
        "line2": "敦南商業大樓 11樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 918-"
      },
      {
        "line1": "臺北市中山區南京東路三段168號",
        "line2": "南京商業大樓 9樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 920-"
      },
      {
        "line1": "臺北市松山區民生東路三段131號",
        "line2": "民生金融大樓 12樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 928-"
      },
      {
        "line1": "臺北市南港區三重路19-11號",
        "line2": "南港軟體園區E棟 8樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 933-"
      },
      {
        "line1": "新北市汐止區新台五路一段75號",
        "line2": "遠東世界中心A棟 13樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 939-"
      },
      {
        "line1": "新北市中和區建一路150號",
        "line2": "遠東世紀廣場G棟 7樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 952-"
      },
      {
        "line1": "新北市三重區重新路五段609巷10號",
        "line2": "湯城園區商業樓 5樓",
        "telPre": "+886 2 ",
        "mobPre": "+886 955-"
      },
      {
        "line1": "桃園市中壢區中央西路一段120號",
        "line2": "中壢商辦大樓 9樓",
        "telPre": "+886 3 ",
        "mobPre": "+886 918-"
      },
      {
        "line1": "新竹市東區光復路二段295號",
        "line2": "帝國經貿大樓 14樓",
        "telPre": "+886 3 ",
        "mobPre": "+886 920-"
      }
    ]
  }
} /*P61_VOCAB_END*/;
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
const P61_EN_DEPT_MID_RANKS = ["Staff", "Lead", "Assistant", "Associate", "Deputy", "Junior"];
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
    const midRank = pickFrom(rng, P61_EN_DEPT_MID_RANKS);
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

const P61_HEADS_HIGH_SET = new Set([
  "director", "officer", "president", "chief", "head", "vp", "evp", "svp", "gm",
  "chairman", "chairwoman", "chairperson", "partner", "founder", "co-founder",
  "owner", "principal", "controller", "treasurer", "superintendent",
  "ceo", "coo", "cfo", "cto", "cio", "cmo", "cso", "cpo", "cro", "clo",
  "chro", "ciso", "cdo", "cco", "cao"
]);

const P61_RANK_BANNED_HEADS_SET = new Set([
  "intern", "trainee", "clerk", "attendant", "foreman",
  "founder", "co-founder", "owner", "chairman", "chairwoman", "chairperson"
]);

function createEnTitleContext(rng, v) {
  const headsNonHigh = v.titleHeads.filter(h => !P61_HEADS_HIGH_SET.has(String(h).toLowerCase()));
  const rankHeads = v.titleHeads.filter(h => !P61_RANK_BANNED_HEADS_SET.has(String(h).toLowerCase()));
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
      : v.titleHeads.filter(h => !P61_HEADS_HIGH_SET.has(String(h).toLowerCase()));
    const rankHeads = enTitleCtx
      ? enTitleCtx.rankHeads
      : v.titleHeads.filter(h => !P61_RANK_BANNED_HEADS_SET.has(String(h).toLowerCase()));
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
        throw new Error(`特征下限无法满足: n/${lang}/${feat}`);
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
      throw new Error(`特征下限无法满足: n/${lang}/${feat}`);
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
        origin: "s53n",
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
  const nCases = buildSplitCases("n", S53_SEEDS.n, usedPairs);

  const shuffleRng = createRng(S53_SEEDS.shuffle);
  const shuffled = shuffleWithRng(shuffleRng, nCases);

  return shuffled.map((item, idx) => {
    const id = "s53n_" + String(idx + 1).padStart(4, "0");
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
    // 双角斜切几何装饰 + 内框 + 底栏（s53n 中全库照常参与轮转）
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
    byLangSet[c.lang] = byLangSet[c.lang] || { n: 0 };
    byLangSet[c.lang][c.set]++;

    byLangTemplate[c.lang] = byLangTemplate[c.lang] || {};
    byLangTemplate[c.lang][c.template_id] = (byLangTemplate[c.lang][c.template_id] || 0) + 1;

    byLangFeature[c.lang] = byLangFeature[c.lang] || {};
    for (const f of c.features) {
      byLangFeature[c.lang][f] = byLangFeature[c.lang][f] || { n: 0, total: 0 };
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
